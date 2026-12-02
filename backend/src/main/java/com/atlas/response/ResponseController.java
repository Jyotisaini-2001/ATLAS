package com.atlas.response;

import static com.atlas.response.ResponseDtos.*;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
public class ResponseController {
    private final ResponseService service;

    public ResponseController(ResponseService service) {
        this.service = service;
    }

    @GetMapping("/api/reviews/queue")
    public List<QueueItem> queue() {
        return service.reviewQueue();
    }

    @GetMapping("/api/rfps/{projectId}/responses")
    public List<ResponseView> list(@PathVariable UUID projectId) {
        return service.listForProject(projectId);
    }

    @GetMapping("/api/rfps/{projectId}/questions/{questionId}/response")
    public ResponseView get(@PathVariable UUID projectId, @PathVariable UUID questionId) {
        return service.get(projectId, questionId);
    }

    @GetMapping("/api/rfps/{projectId}/questions/{questionId}/response/history")
    public List<ReviewEventView> history(@PathVariable UUID projectId, @PathVariable UUID questionId) {
        return service.history(projectId, questionId);
    }

    @PostMapping("/api/rfps/{projectId}/questions/{questionId}/generate")
    public ResponseView generate(@PathVariable UUID projectId, @PathVariable UUID questionId) {
        return service.generate(projectId, questionId);
    }

    @PutMapping("/api/rfps/{projectId}/questions/{questionId}/response")
    public ResponseView update(@PathVariable UUID projectId, @PathVariable UUID questionId,
            @Valid @RequestBody ResponseInput input) {
        return service.update(projectId, questionId, input);
    }

    @PostMapping("/api/rfps/{projectId}/questions/{questionId}/response/submit")
    public ResponseView submit(@PathVariable UUID projectId, @PathVariable UUID questionId) {
        return service.submit(projectId, questionId);
    }

    @PostMapping("/api/rfps/{projectId}/questions/{questionId}/response/claim")
    public ResponseView claim(@PathVariable UUID projectId, @PathVariable UUID questionId) {
        return service.claim(projectId, questionId);
    }

    @PostMapping("/api/rfps/{projectId}/questions/{questionId}/response/approve")
    public ResponseView approve(@PathVariable UUID projectId, @PathVariable UUID questionId,
            @RequestBody(required = false) @Valid ReviewNoteInput input) {
        return service.approve(projectId, questionId, input == null ? new ReviewNoteInput(null) : input);
    }

    @PostMapping("/api/rfps/{projectId}/questions/{questionId}/response/request-changes")
    public ResponseView requestChanges(@PathVariable UUID projectId, @PathVariable UUID questionId,
            @Valid @RequestBody ChangesRequestInput input) {
        return service.requestChanges(projectId, questionId, input);
    }

    @PostMapping("/api/rfps/{projectId}/generate")
    public List<ResponseView> generateMissing(@PathVariable UUID projectId) {
        return service.generateMissing(projectId);
    }
}
