package com.atlas.document;

import java.io.IOException;
import java.nio.file.*;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class DocumentStorage {
    private final Path root;
    public DocumentStorage(@Value("${atlas.document-storage-path}") String root) throws IOException {
        this.root = Path.of(root).toAbsolutePath().normalize();
        Files.createDirectories(this.root);
    }

    public String write(byte[] bytes) throws IOException {
        String key = UUID.randomUUID() + ".bin";
        try {
            Files.write(path(key), bytes, StandardOpenOption.CREATE_NEW);
            return key;
        } catch (IOException exception) {
            Files.deleteIfExists(path(key));
            throw exception;
        }
    }

    private Path path(String key) {
        if (!key.matches("[0-9a-f-]{36}\\.bin")) throw new IllegalArgumentException("Invalid storage key");
        return root.resolve(key);
    }

    public Resource read(String key) {
        var file = path(key);
        if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS) || !Files.isReadable(file)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "The stored file is unavailable.");
        }
        return new FileSystemResource(file);
    }

    public void removeUncommitted(String key) {
        try { Files.deleteIfExists(path(key)); }
        catch (IOException exception) { throw new IllegalStateException("Could not clean up uncommitted upload", exception); }
    }
}
