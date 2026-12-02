package com.atlas.response;

import com.atlas.common.BaseEntity;
import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "review_events", indexes = @Index(name = "idx_review_event_response", columnList = "response_id,created_at"))
public class ReviewEvent extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "response_id", nullable = false)
    QuestionResponse response;

    @Column(nullable = false)
    UUID actorUserId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    ReviewAction action;

    @Column(length = 2000)
    String note;

    protected ReviewEvent() {}

    public ReviewEvent(QuestionResponse response, UUID actorUserId, ReviewAction action, String note) {
        this.response = response;
        this.actorUserId = actorUserId;
        this.action = action;
        this.note = note;
    }

    public QuestionResponse getResponse() { return response; }
    public UUID getActorUserId() { return actorUserId; }
    public ReviewAction getAction() { return action; }
    public String getNote() { return note; }
}
