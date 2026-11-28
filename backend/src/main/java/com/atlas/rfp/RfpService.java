package com.atlas.rfp;

import com.atlas.config.DevelopmentOrganization;
import com.atlas.common.PageView;
import static com.atlas.rfp.RfpDtos.*;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class RfpService {
    private final ProjectRepository projects;
    private final QuestionRepository questions;
    private final DevelopmentOrganization organization;
    public RfpService(ProjectRepository projects, QuestionRepository questions, DevelopmentOrganization organization) {
        this.projects = projects; this.questions = questions; this.organization = organization;
    }
    public PageView<ProjectView> list(String search, ProjectStatus status, int page, int size, String sort) {
        if (!Set.of("createdAt", "title", "deadline", "updatedAt").contains(sort)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported sort field.");
        }
        UUID orgId = organization.current().getId();
        Specification<RfpProject> spec = (root, query, cb) -> cb.equal(root.get("organization").get("id"), orgId);
        if (status != null) spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        if (search != null && !search.isBlank()) {
            String term = "%" + search.trim().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
            spec = spec.and((root, query, cb) -> cb.or(
                cb.like(cb.lower(root.get("title")), term, '\\'),
                cb.like(cb.lower(root.get("customerName")), term, '\\')));
        }
        Sort ordering = Sort.by(sort.equals("createdAt") || sort.equals("updatedAt")
            ? Sort.Direction.DESC : Sort.Direction.ASC, sort).and(Sort.by("id"));
        return PageView.from(projects.findAll(spec, PageRequest.of(page, size, ordering)).map(ProjectView::from));
    }
    private RfpProject project(UUID id) {
        return projects.findByIdAndOrganizationId(id, organization.current().getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found."));
    }
    public ProjectView get(UUID id) { return ProjectView.from(project(id)); }
    @Transactional
    public ProjectView create(ProjectInput input) {
        var project = new RfpProject(); project.organization = organization.current();
        apply(project, input);
        return ProjectView.from(projects.saveAndFlush(project));
    }
    @Transactional
    public ProjectView update(UUID id, ProjectInput input) {
        var project = project(id); apply(project, input);
        return ProjectView.from(projects.saveAndFlush(project));
    }
    private void apply(RfpProject p, ProjectInput input) {
        p.title = input.title().trim(); p.customerName = input.customerName().trim();
        p.description = input.description(); p.deadline = input.deadline(); p.status = input.status();
    }
    @Transactional
    public void delete(UUID id) {
        var project = project(id);
        questions.deleteByProjectId(id);
        questions.flush();
        projects.delete(project);
    }
    public PageView<QuestionView> questions(UUID id, int page, int size) {
        project(id);
        return PageView.from(questions.findByProjectId(id, PageRequest.of(page, size,
            Sort.by("displayOrder", "createdAt", "id"))).map(QuestionView::from));
    }
    private RfpQuestion question(UUID id) {
        return questions.findByIdAndProjectOrganizationId(id, organization.current().getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Question not found."));
    }
    @Transactional
    public QuestionView addQuestion(UUID projectId, QuestionInput input) {
        var q = new RfpQuestion(); q.project = project(projectId); apply(q, input);
        return QuestionView.from(questions.saveAndFlush(q));
    }
    @Transactional
    public QuestionView updateQuestion(UUID id, QuestionInput input) {
        var q = question(id); apply(q, input);
        return QuestionView.from(questions.saveAndFlush(q));
    }
    private void apply(RfpQuestion q, QuestionInput input) {
        q.section = input.section().trim(); q.questionText = input.questionText().trim();
        q.displayOrder = input.displayOrder();
    }
    @Transactional
    public void deleteQuestion(UUID id) { questions.delete(question(id)); }
}
