package org.gomsv.domain;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;

public record Post(long id, String author, String title, String content, State state, OffsetDateTime createdAt,
                   Category category, LocalDateTime startsAt, String venue) {

    public enum Category {
        LECTURE, WORKSHOP, FESTIVAL, MEETUP, SPORTS, EXHIBITION
    }

    public enum State {
        DRAFT, PENDING, PUBLISHED, REJECTED
    }
}
