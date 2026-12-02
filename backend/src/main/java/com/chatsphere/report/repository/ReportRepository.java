package com.chatsphere.report.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.chatsphere.report.entity.Report;

@Repository
public interface ReportRepository extends JpaRepository<Report, UUID> {

    @Query("SELECT r FROM Report r WHERE r.reporter.id = :reporterId")
    List<Report> findByReporterId(@Param("reporterId") UUID reporterId);

    @Query("SELECT r FROM Report r WHERE r.reportedUser.id = :reportedUserId")
    List<Report> findByReportedUserId(@Param("reportedUserId") UUID reportedUserId);

    @Query("SELECT r FROM Report r WHERE r.reportedMessage.id = :messageId")
    List<Report> findByMessageId(@Param("messageId") UUID messageId);

    @Query("SELECT r FROM Report r WHERE r.reviewStatus = :status")
    List<Report> findByReviewStatus(@Param("status") Report.ReviewStatus status);

    @Query("SELECT COUNT(r) FROM Report r WHERE r.reportedUser.id = :reportedUserId")
    long countByReportedUserId(@Param("reportedUserId") UUID reportedUserId);

    @Query("SELECT r FROM Report r WHERE r.reporter.id = :reporterId AND r.reportedMessage.id = :messageId")
    Optional<Report> findByReporterIdAndMessageIdQuery(@Param("reporterId") UUID reporterId, @Param("messageId") UUID messageId);

    List<Report> findByReporterIdAndReviewStatus(UUID reporterId, Report.ReviewStatus status);
}
