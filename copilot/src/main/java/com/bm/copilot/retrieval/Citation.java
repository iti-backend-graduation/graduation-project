package com.bm.copilot.retrieval;

import java.util.UUID;

/** Where a piece of evidence comes from. Markdown files have no page, so they are cited by section. */
public record Citation(String documentName, Integer page, String section, UUID chunkId) {
    public Citation(String documentName, Integer page, String section) {
        this(documentName, page, section, null);
    }
}
