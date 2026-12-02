package com.chatsphere.conversation.repository;

import com.chatsphere.conversation.entity.ConversationParticipant;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ConversationParticipantRepository
        extends JpaRepository<ConversationParticipant, ConversationParticipant.ParticipantId> {

    @Query("select p from ConversationParticipant p where p.id.userId = :userId")
    List<ConversationParticipant> findByUserId(@Param("userId") UUID userId);

    @Query("""
            select case when count(p) > 0 then true else false end
            from ConversationParticipant p
            where p.id.conversationId = :conversationId and p.id.userId = :userId
            """)
    boolean existsByConversationIdAndUserId(@Param("conversationId") UUID conversationId,
                                            @Param("userId") UUID userId);

    /** Participants (with their user rows) for a batch of conversations, avoiding N+1 reads. */
    @Query("""
            select p from ConversationParticipant p
            join fetch p.user
            where p.id.conversationId in :conversationIds
            order by p.joinedAt asc
            """)
    List<ConversationParticipant> findByConversationIds(
            @Param("conversationIds") Collection<UUID> conversationIds);

    @Query("select count(p) from ConversationParticipant p where p.id.conversationId = :conversationId")
    long countByConversationId(@Param("conversationId") UUID conversationId);

    @Query("""
            select p from ConversationParticipant p
            join fetch p.user
            where p.id.conversationId = :conversationId
            order by p.joinedAt asc
            """)
    List<ConversationParticipant> findMembers(@Param("conversationId") UUID conversationId);

    @Query("""
            select p from ConversationParticipant p
            join fetch p.user
            where p.id.conversationId = :conversationId and p.id.userId = :userId
            """)
    java.util.Optional<ConversationParticipant> findMember(
            @Param("conversationId") UUID conversationId, @Param("userId") UUID userId);

    long countByConversationIdAndRole(UUID conversationId, ConversationParticipant.Role role);

    @Query("select p.id.userId from ConversationParticipant p where p.id.conversationId = :conversationId")
    List<UUID> findUserIdsByConversationId(@Param("conversationId") UUID conversationId);

    /** Usernames are the STOMP Principal names, used for /user/queue destinations. */
    @Query("""
            select p.user.username from ConversationParticipant p
            where p.id.conversationId = :conversationId
            """)
    List<String> findUsernamesByConversationId(@Param("conversationId") UUID conversationId);

    @Query("select p from ConversationParticipant p where p.id.conversationId = :conversationId and p.id.userId = :userId")
    Optional<ConversationParticipant> findByConversationIdAndUserId(@Param("conversationId") UUID conversationId,
                                                                  @Param("userId") UUID userId);

    @Query("select count(p) from ConversationParticipant p where p.id.userId = :userId and p.id.conversationId = :conversationId")
    boolean existsByUserIdAndConversationId(@Param("userId") UUID userId, @Param("conversationId") UUID conversationId);

    @Modifying
    @Query(value = """
            INSERT INTO conversation_participants (conversation_id, user_id, role, joined_at)
            VALUES (:conversationId, :userId, 'MEMBER', now())
            ON CONFLICT (conversation_id, user_id) DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(@Param("conversationId") UUID conversationId,
                       @Param("userId") UUID userId);

    @Modifying
    @Query("""
            update ConversationParticipant p
            set p.lastReadAt = :readAt
            where p.id.conversationId = :conversationId
              and p.id.userId = :userId
              and (p.lastReadAt is null or p.lastReadAt < :readAt)
            """)
    void markRead(@Param("conversationId") UUID conversationId,
                 @Param("userId") UUID userId,
                 @Param("readAt") Instant readAt);
}
