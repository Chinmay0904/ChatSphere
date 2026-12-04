package com.chatsphere.report.report;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.chatsphere.message.entity.Message;
import com.chatsphere.message.service.MessageService;
import com.chatsphere.report.dto.ReportRequest;
import com.chatsphere.report.dto.ReportResponse;
import com.chatsphere.report.entity.Report;
import com.chatsphere.report.repository.ReportRepository;
import com.chatsphere.user.entity.User;
import com.chatsphere.user.repository.UserRepository;

import java.time.Instant;

@RestController
@RequestMapping({"/api/v1/reports", "/api/reports"})
public class ReportController {

    private final ReportRepository reportRepository;
    private final UserRepository userRepository;
    private final MessageService messageService;

    public ReportController(ReportRepository reportRepository, UserRepository userRepository,
                           MessageService messageService) {
        this.reportRepository = reportRepository;
        this.userRepository = userRepository;
        this.messageService = messageService;
    }

    @PostMapping
    public ResponseEntity<ReportResponse> createReport(
        @AuthenticationPrincipal com.chatsphere.auth.AuthUserDetails currentUser,
        @RequestBody ReportRequest request
    ) {
        // Verify user can access the message
        if (!messageService.userHasAccessToMessage(currentUser.id(), request.messageId())) {
            return ResponseEntity.status(403).build();
        }

        // Check if user already reported this message
        if (reportRepository.findByReporterIdAndMessageIdQuery(currentUser.id(), request.messageId()).isPresent()) {
            return ResponseEntity.status(409).body(null);
        }

        User reporter = userRepository.getReferenceById(currentUser.id());

        // Get the message to find the reported user
        Optional<Message> messageOpt = messageService.getMessageById(request.messageId());
        if (!messageOpt.isPresent()) {
            return ResponseEntity.badRequest().build();
        }

        User reportedUser = messageOpt.get().getSender();

        Report report = new Report();
        report.setReporter(reporter);
        report.setReportedUser(reportedUser);
        report.setReportedMessage(messageOpt.get());
        report.setReason(request.reason());
        report.setReviewStatus("PENDING");

        Report saved = reportRepository.save(report);
        return ResponseEntity.ok(ReportResponse.from(saved));
    }

    @GetMapping("/my-reports")
    public ResponseEntity<List<ReportResponse>> getMyReports(
        @AuthenticationPrincipal com.chatsphere.auth.AuthUserDetails currentUser
    ) {
        List<Report> reports = reportRepository.findByReporterId(currentUser.id());
        return ResponseEntity.ok(reports.stream()
            .map(ReportResponse::from)
            .toList());
    }

        @GetMapping("/status/{reportId}")
    public ResponseEntity<String> getReportStatus(
        @AuthenticationPrincipal com.chatsphere.auth.AuthUserDetails currentUser,
        @PathVariable UUID reportId)
    {
        Report report = reportRepository.findById(reportId)
            .orElseThrow(() -> new IllegalArgumentException("Report not found"));

        // Only the reporter can check their report status
        if (!report.getReporter().getId().equals(currentUser.id())) {
            return ResponseEntity.status(403).build();
        }

        return ResponseEntity.ok(report.getReviewStatus());
    }

    @PatchMapping("/status/{reportId}")
    public ResponseEntity<Void> updateReportStatus(
            @AuthenticationPrincipal com.chatsphere.auth.AuthUserDetails currentUser,
            @PathVariable UUID reportId,
            @RequestBody ReportStatusUpdateRequest request) {
        Report report = reportRepository.findById(reportId)
            .orElseThrow(() -> new IllegalArgumentException("Report not found"));

        // Only the reporter can update their report status (for testing/demo)
        if (!report.getReporter().getId().equals(currentUser.id())) {
            return ResponseEntity.status(403).build();
        }

        // For now, only allow marking as resolved (would need admin role in production)
        if (request.newStatus().equals("RESOLVED")) {
            report.setReviewStatus("RESOLVED");
            report.setResolvedAt(Instant.now());
            reportRepository.save(report);
        }

        return ResponseEntity.noContent().build();
    }

    public record ReportStatusUpdateRequest(String newStatus) {}
}