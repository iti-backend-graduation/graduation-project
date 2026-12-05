package com.bm.copilot.retrieval;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Small metadata-aware reranker that favors candidate documents whose names match query terms.
 */
final class MetadataReranker {

    private static final double NAME_MATCH_BOOST = 0.0005;
    private static final double SECTION_MATCH_BOOST = 0.00025;
    private static final double CONTENT_MATCH_BOOST = 0.0001;

    private MetadataReranker() {
    }

    static List<RetrievedChunk> rerank(String query, List<RetrievedChunk> candidates, int topK) {
        Set<String> queryTerms = terms(query);
        return candidates.stream()
                .map(chunk -> new ScoredChunk(chunk, adjustedScore(queryTerms, chunk)))
                .sorted((left, right) -> {
                    int scoreOrder = Double.compare(right.score(), left.score());
                    if (scoreOrder != 0) {
                        return scoreOrder;
                    }
                    int nameOrder = left.chunk().citation().documentName()
                            .compareToIgnoreCase(right.chunk().citation().documentName());
                    return nameOrder != 0 ? nameOrder
                            : left.chunk().chunkId().compareTo(right.chunk().chunkId());
                })
                .limit(topK)
                .map(scored -> new RetrievedChunk(scored.chunk().chunkId(), scored.chunk().text(),
                        scored.chunk().citation(), scored.score()))
                .toList();
    }

    private static double adjustedScore(Set<String> queryTerms, RetrievedChunk chunk) {
        return chunk.score()
                + overlap(queryTerms, terms(chunk.citation().documentName())) * NAME_MATCH_BOOST
                + overlap(queryTerms, terms(chunk.citation().section())) * SECTION_MATCH_BOOST
                + overlap(queryTerms, terms(chunk.text())) * CONTENT_MATCH_BOOST;
    }

    private static Set<String> terms(String value) {
        if (value == null) {
            return Set.of();
        }
        return Arrays.stream(value.toLowerCase(Locale.ROOT).replaceFirst("\\.[^.]+$", "")
                        .split("[^a-z0-9]+"))
                .filter(term -> term.length() > 2)
                .collect(Collectors.toSet());
    }

    private static int overlap(Set<String> queryTerms, Set<String> metadataTerms) {
        return (int) queryTerms.stream().filter(metadataTerms::contains).count();
    }

    private record ScoredChunk(RetrievedChunk chunk, double score) {
    }
}
