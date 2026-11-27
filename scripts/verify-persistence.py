"""Verify persisted records are readable by a fresh Java application process.

Run after `mvn verify`, with backend/.env exported and the main app running.
Only the temporary child process is stopped. No existing server is interrupted.
"""
import json
import os
from pathlib import Path
import socket
import subprocess
import time
import urllib.error
import urllib.request
import uuid

ROOT = Path(__file__).resolve().parent.parent
MAIN = f"http://127.0.0.1:{os.environ.get('SERVER_PORT', '8080')}"


def request(base, path, method="GET", data=None):
    body = json.dumps(data).encode() if data is not None else None
    req = urllib.request.Request(base + path, data=body, method=method,
                                 headers={"Content-Type": "application/json"})
    with urllib.request.urlopen(req, timeout=5) as response:
        content = response.read()
        return json.loads(content) if content else None


project_id = None
child = None
try:
    project = request(MAIN, "/api/rfps", "POST", {
        "title": "Persistence smoke test " + str(uuid.uuid4()),
        "customerName": "Temporary verification data", "description": "",
        "deadline": None, "status": "DRAFT",
    })
    project_id = project["id"]
    question = request(MAIN, f"/api/rfps/{project_id}/questions", "POST", {
        "section": "Verification", "questionText": "Persist across JVM instances?", "displayOrder": 0,
    })
    with socket.socket() as sock:
        sock.bind(("127.0.0.1", 0))
        port = sock.getsockname()[1]
    fresh = f"http://127.0.0.1:{port}"
    java_home = os.environ.get("JAVA_HOME")
    java = str(Path(java_home) / "bin/java") if java_home else "java"
    log_path = ROOT / "backend/target/persistence-check.log"
    with log_path.open("w") as log:
        child = subprocess.Popen([
            java, "-jar", str(ROOT / "backend/target/atlas-0.1.0-SNAPSHOT.jar"),
            f"--server.port={port}", "--spring.jpa.hibernate.ddl-auto=validate",
        ], stdout=log, stderr=subprocess.STDOUT, cwd=ROOT)
        for attempt in range(60):
            if child.poll() is not None:
                raise RuntimeError(f"Fresh application failed. See {log_path}")
            try:
                request(fresh, "/api/health")
                loaded = request(fresh, f"/api/rfps/{project_id}")
                loaded_questions = request(fresh, f"/api/rfps/{project_id}/questions")
                assert loaded["title"] == project["title"], "Project was not persisted"
                assert loaded_questions["content"][0]["id"] == question["id"], "Question was not persisted"
                print("PASS: a fresh Java process retrieved the saved project and question from PostgreSQL.")
                break
            except (urllib.error.URLError, TimeoutError):
                time.sleep(0.5)
        else:
            raise RuntimeError(f"Fresh application did not become ready. See {log_path}")
finally:
    if child is not None:
        child.terminate()
        try:
            child.wait(timeout=15)
        except subprocess.TimeoutExpired:
            child.kill()
            child.wait()
    if project_id is not None:
        request(MAIN, f"/api/rfps/{project_id}", "DELETE")
        print("Temporary smoke-test project and question removed.")
