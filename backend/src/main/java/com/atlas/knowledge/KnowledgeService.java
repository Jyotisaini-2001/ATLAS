package com.atlas.knowledge;

import com.atlas.common.PageView;
import com.atlas.config.DevelopmentOrganization;
import static com.atlas.knowledge.KnowledgeDtos.*;
import jakarta.persistence.criteria.JoinType;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class KnowledgeService {
    private final KnowledgeRepository entries;
    private final DevelopmentOrganization organization;

    public KnowledgeService(KnowledgeRepository entries, DevelopmentOrganization organization) {
        this.entries = entries;
        this.organization = organization;
    }

    public PageView<EntryView> list(String search, KnowledgeStatus status, String category,
            String tag, int page, int size, String sort) {
        if (!Set.of("updatedAt", "createdAt", "title", "reviewDate").contains(sort)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported sort field.");
        }
        UUID organizationId = organization.current().getId();
        Specification<KnowledgeEntry> spec = (root, query, cb) ->
            cb.equal(root.get("organization").get("id"), organizationId);
        // Archived entries are retained and available through the explicit Archived filter.
        spec = spec.and((root, query, cb) -> status == null
            ? cb.notEqual(root.get("status"), KnowledgeStatus.ARCHIVED)
            : cb.equal(root.get("status"), status));
        if (category != null && !category.isBlank()) {
            spec = spec.and((root, query, cb) -> cb.equal(cb.lower(root.get("category")),
                category.trim().toLowerCase(Locale.ROOT)));
        }
        if (tag != null && !tag.isBlank()) {
            spec = spec.and((root, query, cb) -> {
                query.distinct(true);
                return cb.equal(root.join("tags"), tag.trim().toLowerCase(Locale.ROOT));
            });
        }
        if (search != null && !search.isBlank()) {
            String term = "%" + search.trim().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
            spec = spec.and((root, query, cb) -> {
                query.distinct(true);
                return cb.or(
                    cb.like(cb.lower(root.get("title")), term, '\\'),
                    cb.like(cb.lower(root.get("content")), term, '\\'),
                    cb.like(cb.lower(root.get("category")), term, '\\'),
                    cb.like(root.join("tags", JoinType.LEFT), term, '\\'));
            });
        }
        var direction = sort.endsWith("At") ? Sort.Direction.DESC : Sort.Direction.ASC;
        var ordering = Sort.by(direction, sort).and(Sort.by("id"));
        return PageView.from(entries.findAll(spec, PageRequest.of(page, size, ordering)).map(EntryView::from));
    }

    public List<String> categories() {
        return entries.findCategories(organization.current().getId());
    }

    private KnowledgeEntry entry(UUID id) {
        return entries.findByIdAndOrganizationId(id, organization.current().getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Knowledge entry not found."));
    }

    public EntryView get(UUID id) { return EntryView.from(entry(id)); }

    @Transactional
    public EntryView create(EntryInput input) {
        var entry = new KnowledgeEntry();
        entry.organization = organization.current();
        apply(entry, input);
        return EntryView.from(entries.saveAndFlush(entry));
    }

    @Transactional
    public EntryView createFromDocument(com.atlas.document.Document document, EntryInput input) {
        if (!document.getOrganizationId().equals(organization.current().getId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found.");
        }
        if (input.status() != KnowledgeStatus.DRAFT) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Imported knowledge must start as Draft.");
        }
        var entry = new KnowledgeEntry();
        entry.organization = organization.current();
        entry.sourceDocument = document;
        apply(entry, input);
        return EntryView.from(entries.saveAndFlush(entry));
    }

    @Transactional
    public EntryView update(UUID id, EntryInput input) {
        var entry = entry(id);
        apply(entry, input);
        entry.markEdited();
        return EntryView.from(entries.saveAndFlush(entry));
    }

    private void apply(KnowledgeEntry entry, EntryInput input) {
        entry.title = input.title().trim();
        entry.content = input.content().trim();
        entry.category = input.category().trim();
        entry.status = input.status();
        entry.sourceReference = input.sourceReference() == null ? null : input.sourceReference().trim();
        entry.reviewDate = input.reviewDate();
        entry.tags.clear();
        input.tags().stream().map(String::trim).map(tag -> tag.toLowerCase(Locale.ROOT))
            .distinct().forEach(entry.tags::add);
    }

    @Transactional
    public void archive(UUID id) {
        var entry = entry(id);
        entry.status = KnowledgeStatus.ARCHIVED;
        entries.saveAndFlush(entry);
    }
}
