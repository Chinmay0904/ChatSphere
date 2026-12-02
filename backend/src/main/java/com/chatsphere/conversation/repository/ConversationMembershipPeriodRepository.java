package com.chatsphere.conversation.repository;

import com.chatsphere.conversation.entity.ConversationMembershipPeriod;
import com.chatsphere.conversation.entity.ConversationParticipant;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ConversationMembershipPeriodRepository
        extends JpaRepository<ConversationMembershipPeriod, UUID> {

    List<ConversationMembershipPeriod> findByConversationIdAndUserIdOrderByJoinedAtAsc(
            UUID conversationId, UUID userId);

    Optional<ConversationMembershipPeriod>
    findFirstByConversationIdAndUserIdAndLeftAtIsNullOrderByJoinedAtDesc(
            UUID conversationId, UUID userId);

    Optional<ConversationMembershipPeriod> findFirstByConversationIdAndUserIdOrderByJoinedAtDesc(
            UUID conversationId, UUID userId);

    long countByConversationIdAndLeftAtIsNullAndRole(UUID conversationId,
                                                     ConversationParticipant.Role role);

    @Modifying
    @Query("""
            update ConversationMembershipPeriod p
            set p.leftAt = :leftAt, p.leftSequence = :leftSequence,
                p.removedBy = :removedBy, p.removalReason = :reason
            where p.id = :id
            """)
    int close(@Param("id") UUID id,
              @Param("leftAt") Instant leftAt,
              @Param("leftSequence") long leftSequence,
              @Param("removedBy") com.chatsphere.user.entity.User removedBy,
              @Param("reason") String reason);

    @Modifying
    @Query("""
            update ConversationMembershipPeriod p
            set p.role = :role
            where p.conversation.id = :conversationId
              and p.user.id = :userId
              and p.leftAt is null
            """)
    int updateOpenRole(@Param("conversationId") UUID conversationId,
                       @Param("userId") UUID userId,
                       @Param("role") ConversationParticipant.Role role);
}
