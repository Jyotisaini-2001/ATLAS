package com.atlas.knowledge;

import com.atlas.common.PageView;
import static com.atlas.knowledge.KnowledgeDtos.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/knowledge")
@Validated
public class KnowledgeController {
    private final KnowledgeService service;

    public KnowledgeController(KnowledgeService service) { this.service = service; }

    @GetMapping
    public PageView<EntryView> list(
        @RequestParam(required = false) @Size(max = 200) String search,
        @RequestParam(required = false) KnowledgeStatus status,
        @RequestParam(required = false) @Size(max = 100) String category,
        @RequestParam(required = false) @Size(max = 50) String tag,
        @RequestParam(defaultValue = "0") @Min(0) int page,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
        @RequestParam(defaultValue = "updatedAt") String sort) {
        return service.list(search, status, category, tag, page, size, sort);
    }

    @GetMapping("/categories") public List<String> categories() { return service.categories(); }
    @GetMapping("/{id}") public EntryView get(@PathVariable UUID id) { return service.get(id); }

    @PostMapping
    public ResponseEntity<EntryView> create(@Valid @RequestBody EntryInput input) {
        var entry = service.create(input);
        return ResponseEntity.created(URI.create("/api/knowledge/" + entry.id())).body(entry);
    }

    @PutMapping("/{id}")
    public EntryView update(@PathVariable UUID id, @Valid @RequestBody EntryInput input) {
        return service.update(id, input);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> archive(@PathVariable UUID id) {
        service.archive(id);
        return ResponseEntity.noContent().build();
    }
}
