package com.atlas.rfp;

import static com.atlas.rfp.RfpDtos.*;
import com.atlas.common.PageView;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api") @Validated
public class RfpController {
    private final RfpService service;
    public RfpController(RfpService service) { this.service = service; }
    @GetMapping("/rfps")
    public PageView<ProjectView> list(@RequestParam(required = false) @Size(max = 200) String search,
        @RequestParam(required = false) ProjectStatus status,
        @RequestParam(defaultValue = "0") @Min(0) int page,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
        @RequestParam(defaultValue = "createdAt") String sort) {
        return service.list(search, status, page, size, sort);
    }
    @PostMapping("/rfps")
    public ResponseEntity<ProjectView> create(@Valid @RequestBody ProjectInput input) {
        var result = service.create(input);
        return ResponseEntity.created(URI.create("/api/rfps/" + result.id())).body(result);
    }
    @GetMapping("/rfps/{id}") public ProjectView get(@PathVariable UUID id) { return service.get(id); }
    @PutMapping("/rfps/{id}") public ProjectView update(@PathVariable UUID id, @Valid @RequestBody ProjectInput input) {
        return service.update(id, input);
    }
    @DeleteMapping("/rfps/{id}") public ResponseEntity<Void> delete(@PathVariable UUID id) {
        service.delete(id); return ResponseEntity.noContent().build();
    }
    @GetMapping("/rfps/{id}/questions")
    public PageView<QuestionView> questions(@PathVariable UUID id,
        @RequestParam(defaultValue = "0") @Min(0) int page,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return service.questions(id, page, size);
    }
    @PostMapping("/rfps/{id}/questions")
    public ResponseEntity<QuestionView> addQuestion(@PathVariable UUID id, @Valid @RequestBody QuestionInput input) {
        var result = service.addQuestion(id, input);
        return ResponseEntity.created(URI.create("/api/rfps/" + id + "/questions")).body(result);
    }
    @PutMapping("/questions/{id}")
    public QuestionView updateQuestion(@PathVariable UUID id, @Valid @RequestBody QuestionInput input) {
        return service.updateQuestion(id, input);
    }
    @DeleteMapping("/questions/{id}") public ResponseEntity<Void> deleteQuestion(@PathVariable UUID id) {
        service.deleteQuestion(id); return ResponseEntity.noContent().build();
    }
}
