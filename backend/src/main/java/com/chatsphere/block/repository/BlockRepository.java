package com.chatsphere.block.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.chatsphere.block.entity.Block;

@Repository
public interface BlockRepository extends JpaRepository<Block, UUID> {

    @Query("SELECT b FROM Block b WHERE b.blocker.id = :blockerId AND b.blockedUser.id = :blockedUserId")
    Optional<Block> findByBlockerIdAndBlockedUserId(
        @Param("blockerId") UUID blockerId,
        @Param("blockedUserId") UUID blockedUserId
    );

    @Query("SELECT b.blockedUser.id FROM Block b WHERE b.blocker.id = :blockerId")
    List<UUID> findBlockedUserIds(@Param("blockerId") UUID blockerId);

    @Query("SELECT COUNT(b) > 0 FROM Block b WHERE b.blocker.id = :blockerId AND b.blockedUser.id = :blockedUserId")
    boolean existsByBlockerIdAndBlockedUserId(
        @Param("blockerId") UUID blockerId,
        @Param("blockedUserId") UUID blockedUserId
    );

    List<Block> findByBlockerId(UUID blockerId);
}