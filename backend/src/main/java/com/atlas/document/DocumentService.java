package com.atlas.document;

import com.atlas.common.PageView;
import com.atlas.config.DevelopmentOrganization;
import com.atlas.knowledge.*;
import static com.atlas.document.DocumentDtos.*;
import java.io.IOException;
import java.nio.charset.*;
import java.util.*;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class DocumentService {
    private static final long MAX_SIZE = 10 * 1024 * 1024;
    private final DocumentRepository documents;
    private final DocumentStorage storage;
    private final DevelopmentOrganization organization;
    private final KnowledgeService knowledge;
    private final DocumentTextExtractor extractor;

    public DocumentService(DocumentRepository documents, DocumentStorage storage,
            DevelopmentOrganization organization, KnowledgeService knowledge, DocumentTextExtractor extractor) {
        this.documents = documents; this.storage = storage;
        this.organization = organization; this.knowledge = knowledge; this.extractor = extractor;
    }

    private Document document(UUID id) {
        return documents.findByIdAndOrganization_Id(id, organization.current().getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found."));
    }

    public PageView<DocumentView> list(String search, String category, String format, boolean archived,
            int page, int size, String sort) {
        if (!Set.of("createdAt", "updatedAt", "title", "sizeBytes").contains(sort)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported sort field.");
        }
        UUID organizationId = organization.current().getId();
        Specification<Document> spec = (root, query, cb) -> cb.and(
            cb.equal(root.get("organization").get("id"), organizationId), cb.equal(root.get("archived"), archived));
        if (category != null && !category.isBlank()) {
            spec = spec.and((root, query, cb) -> cb.equal(cb.lower(root.get("category")), category.trim().toLowerCase(Locale.ROOT)));
        }
        if (format != null && !format.isBlank()) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("format"), format.toUpperCase(Locale.ROOT)));
        }
        if (search != null && !search.isBlank()) {
            String term = "%" + search.trim().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
            spec = spec.and((root, query, cb) -> {
                query.distinct(true);
                return cb.or(cb.like(cb.lower(root.get("title")), term, '\\'),
                    cb.like(cb.lower(root.get("fileName")), term, '\\'),
                    cb.like(cb.lower(root.get("description")), term, '\\'),
                    cb.like(root.join("tags", jakarta.persistence.criteria.JoinType.LEFT), term, '\\'));
            });
        }
        var ordering = Sort.by(sort.equals("title") ? Sort.Direction.ASC : Sort.Direction.DESC, sort).and(Sort.by("id"));
        return PageView.from(documents.findAll(spec, PageRequest.of(page, size, ordering)).map(DocumentView::from));
    }

    public DocumentDetail get(UUID id) {
        var document = document(id);
        return new DocumentDetail(DocumentView.from(document), document.extractedText);
    }

    @Transactional
    public DocumentView upload(MultipartFile file, Metadata metadata) {
        String name = file.getOriginalFilename();
        if (name == null || name.isBlank() || name.lastIndexOf('.') <= 0 || name.length() > 200 || name.contains("/") || name.contains("\\")
                || name.chars().anyMatch(Character::isISOControl)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use a file name of up to 200 characters without path separators.");
        }
        if (file.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The file is empty.");
        if (file.getSize() > MAX_SIZE) throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Files must be 10 MiB or smaller.");
        String extension = name.substring(name.lastIndexOf('.') + 1).toUpperCase(Locale.ROOT);
        if (!Set.of("TXT", "MD", "PDF", "DOCX", "XLSX").contains(extension)) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Upload a TXT, MD, PDF, DOCX, or XLSX file.");
        }
        try {
            byte[] bytes = file.getBytes();
            if (extension.equals("PDF")) {
                if (bytes.length < 5 || !new String(bytes, 0, 5, StandardCharsets.US_ASCII).equals("%PDF-")) {
                    throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "The file does not have a PDF header.");
                }
            } else if (extension.equals("DOCX") || extension.equals("XLSX")) {
                boolean zip = bytes.length >= 4 && bytes[0] == 'P' && bytes[1] == 'K' && bytes[2] == 3 && bytes[3] == 4;
                if (!zip && !(extension.equals("DOCX") && DocumentTextExtractor.isOle(bytes))) {
                    throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Upload a valid DOCX or XLSX container.");
                }
            }
            var document = new Document();
            document.organization = organization.current();
            document.fileName = name; document.format = extension; document.sizeBytes = bytes.length;
            applyExtraction(document, extractor.extract(extension, bytes));
            apply(document, metadata);
            document.storageKey = storage.write(bytes);
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED) storage.removeUncommitted(document.storageKey);
                }
            });
            return DocumentView.from(documents.saveAndFlush(document));
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "The document could not be stored.");
        }
    }

    private void applyExtraction(Document document, DocumentTextExtractor.Extraction result) {
        document.extractedText = result.text();
        document.textTruncated = result.truncated();
        document.extractionStatus = result.status();
        document.extractionMessage = result.message();
    }

    @Transactional
    public DocumentDetail extract(UUID id) {
        var document = document(id);
        if (document.archived) throw new ResponseStatusException(HttpStatus.CONFLICT, "Restore the document before extracting text.");
        if (!Set.of("TXT", "MD", "PDF", "DOCX").contains(document.format)) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Text extraction for this format is not available yet.");
        }
        try (var input = storage.read(document.storageKey).getInputStream()) {
            byte[] bytes = input.readNBytes((int) MAX_SIZE + 1);
            if (bytes.length > MAX_SIZE) throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Files must be 10 MiB or smaller.");
            applyExtraction(document, extractor.extract(document.format, bytes));
            document.markEdited();
            documents.saveAndFlush(document);
            return new DocumentDetail(DocumentView.from(document), document.extractedText);
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "The stored document could not be read.");
        }
    }

    private void apply(Document document, Metadata metadata) {
        document.title = metadata.title().trim(); document.category = metadata.category().trim();
        document.description = metadata.description() == null ? null : metadata.description().trim();
        document.tags.clear();
        metadata.tags().stream().map(String::trim).map(tag -> tag.toLowerCase(Locale.ROOT)).distinct().forEach(document.tags::add);
    }

    @Transactional public DocumentView update(UUID id, Metadata metadata) {
        var document = document(id); apply(document, metadata); document.markEdited();
        return DocumentView.from(documents.saveAndFlush(document));
    }
    @Transactional public void archive(UUID id) { document(id).archived = true; }
    @Transactional public DocumentView restore(UUID id) {
        var document = document(id); document.archived = false;
        return DocumentView.from(documents.saveAndFlush(document));
    }
    public record Download(Resource resource, String name, long size) {}
    public Download download(UUID id) {
        var document = document(id);
        return new Download(storage.read(document.storageKey), document.fileName, document.sizeBytes);
    }
    @Transactional public KnowledgeDtos.EntryView importKnowledge(UUID id, KnowledgeDtos.EntryInput input) {
        var document = document(id);
        if (document.archived) throw new ResponseStatusException(HttpStatus.CONFLICT, "Restore the document before importing knowledge.");
        if (document.extractedText == null) throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "No extracted text is available. Extract readable text before importing knowledge.");
        return knowledge.createFromDocument(document, input);
    }
}
