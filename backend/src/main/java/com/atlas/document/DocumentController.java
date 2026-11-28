package com.atlas.document;

import com.atlas.common.PageView;
import com.atlas.knowledge.KnowledgeDtos;
import static com.atlas.document.DocumentDtos.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController @RequestMapping("/api/documents") @Validated
public class DocumentController {
    private final DocumentService service;
    public DocumentController(DocumentService service) { this.service = service; }
    @GetMapping public PageView<DocumentView> list(
        @RequestParam(required = false) @Size(max = 200) String search,
        @RequestParam(required = false) @Size(max = 100) String category,
        @RequestParam(required = false) @Size(max = 10) String format,
        @RequestParam(defaultValue = "false") boolean archived,
        @RequestParam(defaultValue = "0") @Min(0) int page,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
        @RequestParam(defaultValue = "createdAt") String sort) {
        return service.list(search, category, format, archived, page, size, sort);
    }
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<DocumentView> upload(@RequestPart("file") MultipartFile file, @Valid @RequestPart("metadata") Metadata metadata) {
        var document = service.upload(file, metadata);
        return ResponseEntity.created(URI.create("/api/documents/" + document.id())).body(document);
    }
    @GetMapping("/{id}") public DocumentDetail get(@PathVariable UUID id) { return service.get(id); }
    @PutMapping("/{id}") public DocumentView update(@PathVariable UUID id, @Valid @RequestBody Metadata metadata) { return service.update(id, metadata); }
    @DeleteMapping("/{id}") public ResponseEntity<Void> archive(@PathVariable UUID id) { service.archive(id); return ResponseEntity.noContent().build(); }
    @PostMapping("/{id}/restore") public DocumentView restore(@PathVariable UUID id) { return service.restore(id); }
    @PostMapping("/{id}/extract") public DocumentDetail extract(@PathVariable UUID id) { return service.extract(id); }
    @GetMapping("/{id}/download") public ResponseEntity<Resource> download(@PathVariable UUID id) {
        var download = service.download(id);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_OCTET_STREAM).contentLength(download.size())
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(download.name(), StandardCharsets.UTF_8).build().toString())
            .header("X-Content-Type-Options", "nosniff").body(download.resource());
    }
    @PostMapping("/{id}/knowledge") public ResponseEntity<KnowledgeDtos.EntryView> importKnowledge(
            @PathVariable UUID id, @Valid @RequestBody KnowledgeDtos.EntryInput input) {
        var entry = service.importKnowledge(id, input);
        return ResponseEntity.created(URI.create("/api/knowledge/" + entry.id())).body(entry);
    }
}
