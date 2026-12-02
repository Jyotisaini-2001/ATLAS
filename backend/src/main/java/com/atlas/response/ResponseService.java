package com.atlas.response;

import com.atlas.auth.OrganizationContext;
import com.atlas.auth.UserAccount;
import com.atlas.auth.UserAccountRepository;
import com.atlas.knowledge.KnowledgeRepository;
import com.atlas.rfp.ProjectRepository;
import com.atlas.rfp.QuestionRepository;
import com.atlas.rfp.RfpQuestion;
import static com.atlas.response.ResponseDtos.*;
import java.time.Instant;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class ResponseService {
    private final QuestionResponseRepository responses;
    private final ReviewEventRepository events;
    private final QuestionRepository questions;
    private final ProjectRepository projects;
    private final KnowledgeRepository knowledge;
    private final UserAccountRepository users;
    private final KnowledgeRetriever retriever;
    private final GeminiClient gemini;
    private final OrganizationContext organization;

    public ResponseService(QuestionResponseRepository responses, ReviewEventRepository events,
            QuestionRepository questions, ProjectRepository projects, KnowledgeRepository knowledge,
            UserAccountRepository users, KnowledgeRetriever retriever, GeminiClient gemini,
            OrganizationContext organization) {
        this.responses = responses;
        this.events = events;
        this.questions = questions;
        this.projects = projects;
        this.knowledge = knowledge;
        this.users = users;
        this.retriever = retriever;
        this.gemini = gemini;
        this.organization = organization;
    }

    public ResponseView get(UUID projectId, UUID questionId) {
        requireProject(projectId);
        return view(requireResponse(questionId));
    }

    public List<ResponseView> listForProject(UUID projectId) {
        requireProject(projectId);
        return responses.findByProject(projectId, organization.organizationId()).stream()
            .map(this::view).toList();
    }

    public List<QueueItem> reviewQueue() {
        return responses.findQueue(organization.organizationId(), ResponseStatus.IN_REVIEW).stream()
            .map(this::queueItem).toList();
    }

    public List<ReviewEventView> history(UUID projectId, UUID questionId) {
        requireProject(projectId);
        QuestionResponse response = requireResponse(questionId);
        return events.findByResponseIdOrderByCreatedAtAscIdAsc(response.getId()).stream()
            .map(this::eventView).toList();
    }

    @Transactional
    public ResponseView generate(UUID projectId, UUID questionId) {
        RfpQuestion question = requireQuestion(projectId, questionId);
        QuestionResponse existing = responses
            .findByQuestionIdAndQuestionProjectOrganizationId(questionId, organization.organizationId())
            .orElse(null);
        if (existing != null && existing.status == ResponseStatus.IN_REVIEW) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Withdraw from review before regenerating.");
        }
        var excerpts = retriever.findApproved(organization.organizationId(), question.getQuestionText());
        if (excerpts.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                "No approved knowledge matched this question. Approve relevant knowledge entries first.");
        }
        String answer = gemini.generate(question.getQuestionText(), excerpts);
        QuestionResponse response = existing == null ? new QuestionResponse() : existing;
        response.question = question;
        response.answerText = answer;
        response.status = ResponseStatus.DRAFT;
        response.model = gemini instanceof HttpGeminiClient http ? http.modelName() : "stub";
        response.generatedAt = Instant.now();
        response.generatedByUserId = organization.userId();
        response.reviewerUserId = null;
        response.reviewedAt = null;
        response.reviewNote = null;
        response.citedKnowledgeIds.clear();
        excerpts.forEach(item -> response.citedKnowledgeIds.add(UUID.fromString(item.id())));
        QuestionResponse saved = responses.saveAndFlush(response);
        record(saved, ReviewAction.EDITED, "Generated a new draft with Gemini");
        return view(saved);
    }

    @Transactional
    public ResponseView update(UUID projectId, UUID questionId, ResponseInput input) {
        requireProject(projectId);
        QuestionResponse response = requireResponse(questionId);
        if (response.status != ResponseStatus.DRAFT && response.status != ResponseStatus.CHANGES_REQUESTED
                && response.status != ResponseStatus.READY) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Only draft or changes-requested answers can be edited. Withdraw from review first if needed.");
        }
        response.answerText = input.answerText().trim();
        if (response.status == ResponseStatus.READY) {
            response.status = ResponseStatus.DRAFT;
        }
        QuestionResponse saved = responses.saveAndFlush(response);
        record(saved, ReviewAction.EDITED, null);
        return view(saved);
    }

    @Transactional
    public ResponseView submit(UUID projectId, UUID questionId) {
        requireProject(projectId);
        QuestionResponse response = requireResponse(questionId);
        if (response.answerText == null || response.answerText.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Add an answer before submitting for review.");
        }
        if (response.status != ResponseStatus.DRAFT && response.status != ResponseStatus.CHANGES_REQUESTED
                && response.status != ResponseStatus.READY) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This answer is already in review or approved.");
        }
        response.status = ResponseStatus.IN_REVIEW;
        response.submittedAt = Instant.now();
        response.submittedByUserId = organization.userId();
        response.reviewerUserId = null;
        response.reviewedAt = null;
        QuestionResponse saved = responses.saveAndFlush(response);
        record(saved, ReviewAction.SUBMITTED, null);
        return view(saved);
    }

    @Transactional
    public ResponseView claim(UUID projectId, UUID questionId) {
        requireProject(projectId);
        QuestionResponse response = requireResponse(questionId);
        if (response.status != ResponseStatus.IN_REVIEW) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only answers in review can be claimed.");
        }
        if (response.reviewerUserId != null && !response.reviewerUserId.equals(organization.userId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Another reviewer already claimed this answer.");
        }
        response.reviewerUserId = organization.userId();
        QuestionResponse saved = responses.saveAndFlush(response);
        record(saved, ReviewAction.CLAIMED, null);
        return view(saved);
    }

    @Transactional
    public ResponseView approve(UUID projectId, UUID questionId, ReviewNoteInput input) {
        requireProject(projectId);
        QuestionResponse response = requireResponse(questionId);
        if (response.status != ResponseStatus.IN_REVIEW) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only answers in review can be approved.");
        }
        response.status = ResponseStatus.APPROVED;
        response.reviewerUserId = organization.userId();
        response.reviewedAt = Instant.now();
        response.reviewNote = blankToNull(input == null ? null : input.note());
        QuestionResponse saved = responses.saveAndFlush(response);
        record(saved, ReviewAction.APPROVED, response.reviewNote);
        return view(saved);
    }

    @Transactional
    public ResponseView requestChanges(UUID projectId, UUID questionId, ChangesRequestInput input) {
        requireProject(projectId);
        QuestionResponse response = requireResponse(questionId);
        if (response.status != ResponseStatus.IN_REVIEW) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only answers in review can receive change requests.");
        }
        response.status = ResponseStatus.CHANGES_REQUESTED;
        response.reviewerUserId = organization.userId();
        response.reviewedAt = Instant.now();
        response.reviewNote = input.note().trim();
        QuestionResponse saved = responses.saveAndFlush(response);
        record(saved, ReviewAction.CHANGES_REQUESTED, response.reviewNote);
        return view(saved);
    }

    @Transactional
    public List<ResponseView> generateMissing(UUID projectId) {
        requireProject(projectId);
        var existing = new HashSet<UUID>();
        responses.findByProject(projectId, organization.organizationId())
            .forEach(item -> existing.add(item.getQuestion().getId()));
        List<ResponseView> created = new ArrayList<>();
        questions.findByProjectId(projectId, org.springframework.data.domain.Pageable.unpaged())
            .forEach(question -> {
                if (!existing.contains(question.getId()) && created.size() < 20) {
                    created.add(generate(projectId, question.getId()));
                }
            });
        return created;
    }

    private void record(QuestionResponse response, ReviewAction action, String note) {
        events.save(new ReviewEvent(response, organization.userId(), action, note));
    }

    private ResponseView view(QuestionResponse response) {
        List<CitationView> citations = new ArrayList<>();
        for (UUID id : response.getCitedKnowledgeIds()) {
            knowledge.findByIdAndOrganizationId(id, organization.organizationId())
                .ifPresent(entry -> citations.add(new CitationView(entry.getId(), entry.getTitle(), entry.getCategory())));
        }
        var question = response.getQuestion();
        var project = question.getProject();
        return new ResponseView(response.getId(), question.getId(), project.getId(), project.getTitle(),
            question.getQuestionText(), question.getSection(), response.getAnswerText(), response.getStatus(),
            response.getModel(), response.getGeneratedAt(), response.getGeneratedByUserId(),
            response.getSubmittedAt(), response.getSubmittedByUserId(), name(response.getSubmittedByUserId()),
            response.getReviewerUserId(), name(response.getReviewerUserId()), response.getReviewedAt(),
            response.getReviewNote(), List.copyOf(response.getCitedKnowledgeIds()), citations,
            response.getCreatedAt(), response.getUpdatedAt());
    }

    private QueueItem queueItem(QuestionResponse response) {
        var question = response.getQuestion();
        var project = question.getProject();
        return new QueueItem(response.getId(), project.getId(), project.getTitle(), question.getId(),
            question.getSection(), question.getQuestionText(), response.getStatus(), response.getSubmittedAt(),
            name(response.getSubmittedByUserId()), name(response.getReviewerUserId()));
    }

    private ReviewEventView eventView(ReviewEvent event) {
        return new ReviewEventView(event.getId(), event.getAction().name(), event.getActorUserId(),
            name(event.getActorUserId()), event.getNote(), event.getCreatedAt());
    }

    private String name(UUID userId) {
        if (userId == null) return null;
        return users.findById(userId).map(UserAccount::getDisplayName).orElse("Unknown user");
    }

    private static String blankToNull(String value) {
        if (value == null || value.isBlank()) return null;
        return value.trim();
    }

    private void requireProject(UUID projectId) {
        projects.findByIdAndOrganizationId(projectId, organization.organizationId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found."));
    }

    private RfpQuestion requireQuestion(UUID projectId, UUID questionId) {
        requireProject(projectId);
        RfpQuestion question = questions.findByIdAndProjectOrganizationId(questionId, organization.organizationId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Question not found."));
        if (!question.getProject().getId().equals(projectId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Question not found.");
        }
        return question;
    }

    private QuestionResponse requireResponse(UUID questionId) {
        return responses.findByQuestionIdAndQuestionProjectOrganizationId(questionId, organization.organizationId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Response not found."));
    }
}
