#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../backend"
if [[ ! -f .env ]]; then
  echo 'Create backend/.env using backend/.env.example before starting.' >&2
  exit 1
fi
set -a
source .env
set +a
if command -v brew >/dev/null 2>&1; then
  export JAVA_HOME="$(brew --prefix openjdk@21)/libexec/openjdk.jdk/Contents/Home"
  export PATH="$JAVA_HOME/bin:$PATH"
fi
exec mvn "$@"
