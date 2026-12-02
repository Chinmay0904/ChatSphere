package com.chatsphere.message.entity;

import com.chatsphere.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Per-recipient delivered/read state. The sender never has a receipt row for their own message. */
@Entity
@Table(name = "message_receipts")
@Getter
@Setter
@NoArgsConstructor
public class MessageReceipt {

    @EmbeddedId
    private ReceiptId id;

    @MapsId("messageId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "message_id", nullable = false)
    private Message message;

    @MapsId("userId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    @Column(name = "read_at")
    private Instant readAt;

    @Embeddable
    @NoArgsConstructor
    @Getter
    @Setter
    @EqualsAndHashCode
    public static class ReceiptId implements Serializable {

        @Column(name = "message_id", nullable = false)
        private UUID messageId;

        @Column(name = "user_id", nullable = false)
        private UUID userId;

        public ReceiptId(UUID messageId, UUID userId) {
            this.messageId = messageId;
            this.userId = userId;
        }
    }
}
