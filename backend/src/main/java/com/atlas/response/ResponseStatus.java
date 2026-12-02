package com.atlas.response;

public enum ResponseStatus {
    DRAFT,
    IN_REVIEW,
    CHANGES_REQUESTED,
    APPROVED,
    /** @deprecated Prefer APPROVED via the review workflow. Kept for existing rows. */
    READY
}
