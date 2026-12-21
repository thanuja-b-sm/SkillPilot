package com.skillpilot.service;

import com.skillpilot.entity.SupportTicket;
import com.skillpilot.entity.SupportTicketMessage;
import com.skillpilot.entity.User;
import com.skillpilot.exception.BadRequestException;
import com.skillpilot.exception.ResourceNotFoundException;
import com.skillpilot.exception.UnauthorizedException;
import com.skillpilot.repository.SupportTicketMessageRepository;
import com.skillpilot.repository.SupportTicketRepository;
import lombok.Builder;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class SupportTicketService {

    private final SupportTicketRepository ticketRepository;
    private final SupportTicketMessageRepository messageRepository;
    private final AdminAuditService auditService;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.skillpilot.service.analytics.ProductAnalyticsService analyticsService;

    @Getter
    @Builder
    public static class TicketSummaryStats {
        private final long openCount;
        private final long inProgressCount;
        private final long waitingForUserCount;
        private final long resolvedCount;
        private final long closedCount;
        private final long totalCount;
    }

    @Transactional
    public SupportTicket createTicket(User user, String category, String subject, String description, String priority) {
        if (subject == null || subject.isBlank()) {
            throw new BadRequestException("Ticket subject cannot be empty.");
        }
        if (description == null || description.isBlank()) {
            throw new BadRequestException("Ticket description cannot be empty.");
        }

        String ticketNumber = "TICK-" + System.currentTimeMillis() % 1000000;
        String finalPriority = (priority != null && !priority.isBlank()) ? priority.toUpperCase() : "MEDIUM";
        String finalCategory = (category != null && !category.isBlank()) ? category : "GENERAL";

        SupportTicket ticket = SupportTicket.builder()
                .id(UUID.randomUUID().toString())
                .ticketNumber(ticketNumber)
                .user(user)
                .category(finalCategory)
                .subject(subject.trim())
                .description(description.trim())
                .priority(finalPriority)
                .status("OPEN")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        SupportTicket savedTicket = ticketRepository.save(ticket);

        // Add initial message
        SupportTicketMessage initialMsg = SupportTicketMessage.builder()
                .id(UUID.randomUUID().toString())
                .ticket(savedTicket)
                .senderId(user.getId())
                .senderRole(user.getRole() != null ? user.getRole().name() : "STUDENT")
                .message(description.trim())
                .isInternalNote(false)
                .createdAt(LocalDateTime.now())
                .build();

        messageRepository.save(initialMsg);

        log.info("Created support ticket {} for user {}", ticketNumber, user.getEmail());

        if (analyticsService != null) {
            try {
                analyticsService.recordEvent(
                        com.skillpilot.service.analytics.ProductEventTaxonomy.SUPPORT_TICKET_CREATED,
                        user.getId(),
                        "BACKEND",
                        "SUPPORT",
                        "SUPPORT_TICKET",
                        savedTicket.getId(),
                        java.util.Map.of("category", finalCategory, "priority", finalPriority, "ticketNumber", ticketNumber),
                        null,
                        null
                );
            } catch (Exception ignored) {}
        }

        return savedTicket;
    }

    @Transactional(readOnly = true)
    public List<SupportTicket> getUserTickets(String userId) {
        return ticketRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    @Transactional(readOnly = true)
    public Page<SupportTicket> getAllTickets(String status, Pageable pageable) {
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            return ticketRepository.findByStatusOrderByCreatedAtDesc(status.toUpperCase(), pageable);
        }
        return ticketRepository.findAllByOrderByCreatedAtDesc(pageable);
    }

    @Transactional(readOnly = true)
    public SupportTicket getTicketById(String ticketId, User requester) {
        SupportTicket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Support ticket not found: " + ticketId));

        boolean isAdmin = "ADMIN".equalsIgnoreCase(requester.getRole() != null ? requester.getRole().name() : "");
        if (!isAdmin && !ticket.getUser().getId().equals(requester.getId())) {
            throw new UnauthorizedException("You do not have permission to view this ticket.");
        }
        return ticket;
    }

    @Transactional(readOnly = true)
    public List<SupportTicketMessage> getTicketMessages(String ticketId, User requester) {
        SupportTicket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Support ticket not found: " + ticketId));

        boolean isAdmin = "ADMIN".equalsIgnoreCase(requester.getRole() != null ? requester.getRole().name() : "");
        if (!isAdmin && !ticket.getUser().getId().equals(requester.getId())) {
            throw new UnauthorizedException("You do not have permission to view this ticket's messages.");
        }

        List<SupportTicketMessage> messages = messageRepository.findByTicketIdOrderByCreatedAtAsc(ticketId);
        if (!isAdmin) {
            // Filter out internal notes for non-admin users
            return messages.stream().filter(m -> !Boolean.TRUE.equals(m.getIsInternalNote())).toList();
        }
        return messages;
    }

    @Transactional
    public SupportTicketMessage addMessage(String ticketId, User sender, String messageText, boolean isInternalNote) {
        if (messageText == null || messageText.isBlank()) {
            throw new BadRequestException("Message content cannot be empty.");
        }

        SupportTicket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Support ticket not found: " + ticketId));

        boolean isAdmin = "ADMIN".equalsIgnoreCase(sender.getRole() != null ? sender.getRole().name() : "");
        if (!isAdmin && !ticket.getUser().getId().equals(sender.getId())) {
            throw new UnauthorizedException("You do not have permission to reply to this ticket.");
        }

        if (!isAdmin && isInternalNote) {
            throw new BadRequestException("Students cannot submit internal notes.");
        }

        SupportTicketMessage msg = SupportTicketMessage.builder()
                .id(UUID.randomUUID().toString())
                .ticket(ticket)
                .senderId(sender.getId())
                .senderRole(isAdmin ? "ADMIN" : "STUDENT")
                .message(messageText.trim())
                .isInternalNote(isInternalNote)
                .createdAt(LocalDateTime.now())
                .build();

        SupportTicketMessage saved = messageRepository.save(msg);

        // Update ticket updated_at and status if appropriate
        ticket.setUpdatedAt(LocalDateTime.now());
        if (isAdmin && !isInternalNote && "OPEN".equalsIgnoreCase(ticket.getStatus())) {
            ticket.setStatus("IN_PROGRESS");
        } else if (!isAdmin && "WAITING_FOR_USER".equalsIgnoreCase(ticket.getStatus())) {
            ticket.setStatus("IN_PROGRESS");
        }
        ticketRepository.save(ticket);

        if (analyticsService != null) {
            try {
                analyticsService.recordEvent(
                        com.skillpilot.service.analytics.ProductEventTaxonomy.SUPPORT_TICKET_REPLIED,
                        sender.getId(),
                        "BACKEND",
                        "SUPPORT",
                        "SUPPORT_TICKET",
                        ticketId,
                        java.util.Map.of("senderRole", isAdmin ? "ADMIN" : "STUDENT", "isInternalNote", isInternalNote),
                        null,
                        null
                );
            } catch (Exception ignored) {}
        }

        return saved;
    }

    @Transactional
    public SupportTicket updateStatus(String ticketId, String newStatus, User admin, String clientIp) {
        SupportTicket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Support ticket not found: " + ticketId));

        String beforeStatus = ticket.getStatus();
        String normalizedStatus = newStatus.toUpperCase();

        Set<String> validStatuses = Set.of("OPEN", "IN_PROGRESS", "WAITING_FOR_USER", "RESOLVED", "CLOSED");
        if (!validStatuses.contains(normalizedStatus)) {
            throw new BadRequestException("Invalid status: " + newStatus + ". Valid statuses: " + validStatuses);
        }

        ticket.setStatus(normalizedStatus);
        ticket.setUpdatedAt(LocalDateTime.now());
        SupportTicket saved = ticketRepository.save(ticket);

        auditService.record(
                admin.getId(),
                admin.getEmail(),
                "TICKET_STATUS_CHANGE",
                "SUPPORT_TICKET",
                ticketId,
                "Status: " + beforeStatus,
                "Status: " + normalizedStatus,
                "SUCCESS",
                clientIp
        );

        if (analyticsService != null) {
            try {
                if ("RESOLVED".equalsIgnoreCase(normalizedStatus) || "CLOSED".equalsIgnoreCase(normalizedStatus)) {
                    analyticsService.recordEvent(
                            com.skillpilot.service.analytics.ProductEventTaxonomy.SUPPORT_TICKET_RESOLVED,
                            ticket.getUser() != null ? ticket.getUser().getId() : admin.getId(),
                            "BACKEND",
                            "SUPPORT",
                            "SUPPORT_TICKET",
                            ticketId,
                            java.util.Map.of("status", normalizedStatus, "category", ticket.getCategory()),
                            null,
                            null
                    );
                } else if ("OPEN".equalsIgnoreCase(normalizedStatus) && ("RESOLVED".equalsIgnoreCase(beforeStatus) || "CLOSED".equalsIgnoreCase(beforeStatus))) {
                    analyticsService.recordEvent(
                            com.skillpilot.service.analytics.ProductEventTaxonomy.SUPPORT_TICKET_REOPENED,
                            ticket.getUser() != null ? ticket.getUser().getId() : admin.getId(),
                            "BACKEND",
                            "SUPPORT",
                            "SUPPORT_TICKET",
                            ticketId,
                            java.util.Map.of("previousStatus", beforeStatus),
                            null,
                            null
                    );
                }
            } catch (Exception ignored) {}
        }

        log.info("Ticket {} status changed from {} to {} by admin {}", ticket.getTicketNumber(), beforeStatus, normalizedStatus, admin.getEmail());
        return saved;
    }

    @Transactional
    public SupportTicket closeTicketByUser(String ticketId, User user) {
        SupportTicket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Support ticket not found: " + ticketId));

        boolean isAdmin = "ADMIN".equalsIgnoreCase(user.getRole() != null ? user.getRole().name() : "");
        if (!isAdmin && !ticket.getUser().getId().equals(user.getId())) {
            throw new UnauthorizedException("You do not have permission to close this ticket.");
        }

        ticket.setStatus("CLOSED");
        ticket.setUpdatedAt(LocalDateTime.now());
        SupportTicket saved = ticketRepository.save(ticket);
        log.info("Ticket {} closed by user {}", ticket.getTicketNumber(), user.getEmail());
        return saved;
    }

    @Transactional
    public SupportTicket reopenTicketByUser(String ticketId, User user) {
        SupportTicket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Support ticket not found: " + ticketId));

        boolean isAdmin = "ADMIN".equalsIgnoreCase(user.getRole() != null ? user.getRole().name() : "");
        if (!isAdmin && !ticket.getUser().getId().equals(user.getId())) {
            throw new UnauthorizedException("You do not have permission to reopen this ticket.");
        }

        ticket.setStatus("OPEN");
        ticket.setUpdatedAt(LocalDateTime.now());
        SupportTicket saved = ticketRepository.save(ticket);
        log.info("Ticket {} reopened by user {}", ticket.getTicketNumber(), user.getEmail());
        return saved;
    }

    @Transactional
    public SupportTicket assignAdmin(String ticketId, String adminId, User admin, String clientIp) {
        SupportTicket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Support ticket not found: " + ticketId));

        String beforeAdmin = ticket.getAssignedAdminId() != null ? ticket.getAssignedAdminId() : "Unassigned";
        ticket.setAssignedAdminId(adminId);
        ticket.setUpdatedAt(LocalDateTime.now());
        SupportTicket saved = ticketRepository.save(ticket);

        auditService.record(
                admin.getId(),
                admin.getEmail(),
                "TICKET_ASSIGN",
                "SUPPORT_TICKET",
                ticketId,
                "Assigned to: " + beforeAdmin,
                "Assigned to: " + adminId,
                "SUCCESS",
                clientIp
        );

        return saved;
    }

    @Transactional(readOnly = true)
    public TicketSummaryStats getTicketStats() {
        return TicketSummaryStats.builder()
                .openCount(ticketRepository.countByStatus("OPEN"))
                .inProgressCount(ticketRepository.countByStatus("IN_PROGRESS"))
                .waitingForUserCount(ticketRepository.countByStatus("WAITING_FOR_USER"))
                .resolvedCount(ticketRepository.countByStatus("RESOLVED"))
                .closedCount(ticketRepository.countByStatus("CLOSED"))
                .totalCount(ticketRepository.count())
                .build();
    }
}
