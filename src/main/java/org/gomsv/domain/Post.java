package org.gomsv.domain;

import java.time.OffsetDateTime;

public record Post(long id, String author, String title, String content, State state, OffsetDateTime createdAt) {

    public enum State {
        DRAFT, PENDING, PUBLISHED, REJECTED
    }
}
