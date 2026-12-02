package com.atlas.response;

import com.atlas.knowledge.KnowledgeEntry;
import com.atlas.knowledge.KnowledgeRepository;
import com.atlas.knowledge.KnowledgeStatus;
import com.atlas.response.GeminiClient.KnowledgeExcerpt;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

@Component
public class KnowledgeRetriever {
    private static final Pattern TOKEN = Pattern.compile("[a-z0-9]{3,}");
    private static final int MAX_CANDIDATES = 8;
    private static final int MAX_CONTENT_CHARS = 2500;
    private static final int MAX_SCAN = 200;

    private final KnowledgeRepository entries;

    public KnowledgeRetriever(KnowledgeRepository entries) {
        this.entries = entries;
    }

    public List<KnowledgeExcerpt> findApproved(UUID organizationId, String questionText) {
        Set<String> tokens = tokens(questionText);
        Specification<KnowledgeEntry> spec = (root, query, cb) -> cb.and(
            cb.equal(root.get("organization").get("id"), organizationId),
            cb.equal(root.get("status"), KnowledgeStatus.APPROVED));
        List<KnowledgeEntry> approved = entries.findAll(spec).stream().limit(MAX_SCAN).toList();
        return approved.stream()
            .map(entry -> Map.entry(entry, score(entry, tokens)))
            .sorted((left, right) -> Integer.compare(right.getValue(), left.getValue()))
            .filter(item -> item.getValue() > 0 || tokens.isEmpty())
            .limit(MAX_CANDIDATES)
            .map(item -> toExcerpt(item.getKey()))
            .toList();
    }

    private static KnowledgeExcerpt toExcerpt(KnowledgeEntry entry) {
        String content = entry.getContent() == null ? "" : entry.getContent();
        if (content.length() > MAX_CONTENT_CHARS) {
            content = content.substring(0, MAX_CONTENT_CHARS) + "…";
        }
        return new KnowledgeExcerpt(entry.getId().toString(), entry.getTitle(), entry.getCategory(), content);
    }

    private static int score(KnowledgeEntry entry, Set<String> tokens) {
        if (tokens.isEmpty()) return 1;
        String haystack = (entry.getTitle() + " " + entry.getCategory() + " " + entry.getContent() + " "
            + String.join(" ", entry.getTags())).toLowerCase(Locale.ROOT);
        int score = 0;
        for (String token : tokens) {
            if (haystack.contains(token)) score += 1;
        }
        return score;
    }

    private static Set<String> tokens(String text) {
        if (text == null || text.isBlank()) return Set.of();
        return TOKEN.matcher(text.toLowerCase(Locale.ROOT)).results()
            .map(match -> match.group())
            .filter(token -> !STOP.contains(token))
            .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private static final Set<String> STOP = Set.of(
        "the", "and", "for", "are", "with", "that", "this", "from", "your", "have",
        "what", "when", "where", "which", "does", "do", "how", "can", "will", "please",
        "provide", "describe", "about", "into", "our", "any", "all");
}
