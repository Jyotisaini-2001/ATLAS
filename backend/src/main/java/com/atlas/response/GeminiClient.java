package com.atlas.response;

import java.util.List;

public interface GeminiClient {
    boolean isConfigured();

    String generate(String questionText, List<KnowledgeExcerpt> excerpts);

    record KnowledgeExcerpt(String id, String title, String category, String content) {}
}
