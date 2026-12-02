package com.chatsphere.conversation.entity;

import com.chatsphere.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * One authorized membership window. The row is closed, never deleted, so an eligible previous
 * member can still read messages up to {@link #leftSequence} without seeing later traffic.
 */
@Entity
@Table(name = "conversation_membership_periods")
@Getter
@Setter
@NoArgsConstructor
public class ConversationMembershipPeriod {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conversation_id", nullable = false)
    private Conversation conversation;

    public Conversation getConversation() { return conversation; }
    public void setConversation(Conversation conversation) { this.conversation = conversation; }

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 16)
    private ConversationParticipant.Role role = ConversationParticipant.Role.MEMBER;

    @Column(name = "joined_at", nullable = false)
    private Instant joinedAt;

    @Column(name = "left_at")
    private Instant leftAt;

    @Column(name = "joined_sequence", nullable = false)
    private long joinedSequence;

    @Column(name = "left_sequence")
    private Long leftSequence;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "removed_by")
    private User removedBy;

    @Column(name = "removal_reason", length = 32)
    private String removalReason;

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public ConversationParticipant.Role getRole() { return role; }
    public void setRole(ConversationParticipant.Role role) { this.role = role; }

    public Instant getJoinedAt() { return joinedAt; }
    public void setJoinedAt(Instant joinedAt) { this.joinedAt = joinedAt; }

    public Instant getLeftAt() { return leftAt; }
    public void setLeftAt(Instant leftAt) { this.leftAt = leftAt; }

    public long getJoinedSequence() { return joinedSequence; }
    public void setJoinedSequence(long joinedSequence) { this.joinedSequence = joinedSequence; }

    public Long getLeftSequence() { return leftSequence; }
    public void setLeftSequence(Long leftSequence) { this.leftSequence = leftSequence; }

    public User getRemovedBy() { return removedBy; }
    public void setRemovedBy(User removedBy) { this.removedBy = removedBy; }

    public String getRemovalReason() { return removalReason; }
    public void setRemovalReason(String removalReason) { this.removalReason = removalReason; }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void initialize() {
        Instant now = Instant.now();
        if (joinedAt == null) {
            joinedAt = now;
        }
        if (createdAt == null) {
            createdAt = now;
        }
    }
}
