package com.chatsphere.report.dto;

import java.time.Instant;
import java.util.UUID;

import com.chatsphere.message.entity.Message;
import com.chatsphere.report.entity.Report;

public record ReportResponse(
    UUID id,
    UUID reporterId,
    UUID reportedUserId,
    UUID messageId,
    String reason,
    String reviewStatus,
    Instant createdAt,
    Instant resolvedAt
) {
    public static ReportResponse from(Report r) {
        return new ReportResponse(
            r.getId(),
            r.getReporter().getId(),
            r.getReportedUser().getId(),
            r.getReportedMessage() != null ? r.getReportedMessage().getId() : null,
            r.getReason(),
            r.getReviewStatus(),
            r.getCreatedAt(),
            r.getResolvedAt()
        );
    }
}