package com.skillpilot.controller;

import com.skillpilot.dto.request.SupportTicketCreateRequest;
import com.skillpilot.dto.request.SupportTicketMessageRequest;
import com.skillpilot.dto.request.SupportTicketStatusRequest;
import com.skillpilot.dto.response.SupportTicketMessageResponse;
import com.skillpilot.dto.response.SupportTicketResponse;
import com.skillpilot.entity.SupportTicket;
import com.skillpilot.entity.SupportTicketMessage;
import com.skillpilot.security.SecurityUser;
import com.skillpilot.service.SupportTicketService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@Transactional
public class SupportTicketController {

    private final SupportTicketService ticketService;

    // =========================================================================
    // STUDENT / GENERAL USER SUPPORT ENDPOINTS
    // =========================================================================

    @GetMapping("/api/support/tickets")
    public ResponseEntity<List<SupportTicketResponse>> getMyTickets(@AuthenticationPrincipal SecurityUser user) {
        List<SupportTicket> list = ticketService.getUserTickets(user.getId());
        return ResponseEntity.ok(list.stream().map(this::toTicketResponse).toList());
    }

    @PostMapping("/api/support/tickets")
    public ResponseEntity<SupportTicketResponse> createTicket(
            @Valid @RequestBody SupportTicketCreateRequest req,
            @AuthenticationPrincipal SecurityUser user
    ) {
        SupportTicket ticket = ticketService.createTicket(
                user.getUser(),
                req.getCategory(),
                req.getSubject(),
                req.getDescription(),
                req.getPriority()
        );
        return new ResponseEntity<>(toTicketResponse(ticket), HttpStatus.CREATED);
    }

    @GetMapping("/api/support/tickets/{ticketId}")
    public ResponseEntity<Map<String, Object>> getMyTicketDetails(
            @PathVariable String ticketId,
            @AuthenticationPrincipal SecurityUser user
    ) {
        SupportTicket ticket = ticketService.getTicketById(ticketId, user.getUser());
        List<SupportTicketMessage> messages = ticketService.getTicketMessages(ticketId, user.getUser());

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("ticket", toTicketResponse(ticket));
        res.put("messages", messages.stream().map(this::toMessageResponse).toList());
        return ResponseEntity.ok(res);
    }

    @PostMapping("/api/support/tickets/{ticketId}/messages")
    public ResponseEntity<SupportTicketMessageResponse> addMyTicketMessage(
            @PathVariable String ticketId,
            @Valid @RequestBody SupportTicketMessageRequest req,
            @AuthenticationPrincipal SecurityUser user
    ) {
        SupportTicketMessage msg = ticketService.addMessage(
                ticketId,
                user.getUser(),
                req.getMessage(),
                false
        );
        return new ResponseEntity<>(toMessageResponse(msg), HttpStatus.CREATED);
    }

    @PutMapping("/api/support/tickets/{ticketId}/close")
    public ResponseEntity<SupportTicketResponse> closeTicket(
            @PathVariable String ticketId,
            @AuthenticationPrincipal SecurityUser user
    ) {
        SupportTicket ticket = ticketService.closeTicketByUser(ticketId, user.getUser());
        return ResponseEntity.ok(toTicketResponse(ticket));
    }

    @PutMapping("/api/support/tickets/{ticketId}/reopen")
    public ResponseEntity<SupportTicketResponse> reopenTicket(
            @PathVariable String ticketId,
            @AuthenticationPrincipal SecurityUser user
    ) {
        SupportTicket ticket = ticketService.reopenTicketByUser(ticketId, user.getUser());
        return ResponseEntity.ok(toTicketResponse(ticket));
    }

    // =========================================================================
    // ADMIN SUPPORT CENTER ENDPOINTS
    // =========================================================================

    @GetMapping("/api/admin/support-tickets")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Page<SupportTicketResponse>> getAdminTickets(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        Pageable pageable = PageRequest.of(page, size);
        Page<SupportTicket> tickets = ticketService.getAllTickets(status, pageable);
        return ResponseEntity.ok(tickets.map(this::toTicketResponse));
    }

    @GetMapping("/api/admin/support-tickets/stats")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SupportTicketService.TicketSummaryStats> getTicketStats() {
        return ResponseEntity.ok(ticketService.getTicketStats());
    }

    @GetMapping("/api/admin/support-tickets/{ticketId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> getAdminTicketDetails(
            @PathVariable String ticketId,
            @AuthenticationPrincipal SecurityUser user
    ) {
        SupportTicket ticket = ticketService.getTicketById(ticketId, user.getUser());
        List<SupportTicketMessage> messages = ticketService.getTicketMessages(ticketId, user.getUser());

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("ticket", toTicketResponse(ticket));
        res.put("messages", messages.stream().map(this::toMessageResponse).toList());
        return ResponseEntity.ok(res);
    }

    @PostMapping("/api/admin/support-tickets/{ticketId}/messages")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SupportTicketMessageResponse> addAdminTicketMessage(
            @PathVariable String ticketId,
            @Valid @RequestBody SupportTicketMessageRequest req,
            @AuthenticationPrincipal SecurityUser user
    ) {
        SupportTicketMessage msg = ticketService.addMessage(
                ticketId,
                user.getUser(),
                req.getMessage(),
                Boolean.TRUE.equals(req.getIsInternalNote())
        );
        return new ResponseEntity<>(toMessageResponse(msg), HttpStatus.CREATED);
    }

    @PutMapping("/api/admin/support-tickets/{ticketId}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SupportTicketResponse> updateTicketStatus(
            @PathVariable String ticketId,
            @Valid @RequestBody SupportTicketStatusRequest req,
            @AuthenticationPrincipal SecurityUser user,
            HttpServletRequest request
    ) {
        SupportTicket updated = ticketService.updateStatus(
                ticketId,
                req.getStatus(),
                user != null ? user.getUser() : null,
                request.getRemoteAddr()
        );
        return ResponseEntity.ok(toTicketResponse(updated));
    }

    @PutMapping("/api/admin/support-tickets/{ticketId}/assign")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SupportTicketResponse> assignTicket(
            @PathVariable String ticketId,
            @RequestParam String adminId,
            @AuthenticationPrincipal SecurityUser user,
            HttpServletRequest request
    ) {
        SupportTicket assigned = ticketService.assignAdmin(
                ticketId,
                adminId,
                user != null ? user.getUser() : null,
                request.getRemoteAddr()
        );
        return ResponseEntity.ok(toTicketResponse(assigned));
    }

    // --- MAPPERS ---
    private SupportTicketResponse toTicketResponse(SupportTicket t) {
        return SupportTicketResponse.builder()
                .id(t.getId())
                .ticketNumber(t.getTicketNumber())
                .userId(t.getUser().getId())
                .userName(t.getUser().getName())
                .userEmail(t.getUser().getEmail())
                .category(t.getCategory())
                .subject(t.getSubject())
                .description(t.getDescription())
                .priority(t.getPriority())
                .status(t.getStatus())
                .assignedAdminId(t.getAssignedAdminId())
                .createdAt(t.getCreatedAt())
                .updatedAt(t.getUpdatedAt())
                .build();
    }

    private SupportTicketMessageResponse toMessageResponse(SupportTicketMessage m) {
        return SupportTicketMessageResponse.builder()
                .id(m.getId())
                .ticketId(m.getTicket().getId())
                .senderId(m.getSenderId())
                .senderRole(m.getSenderRole())
                .message(m.getMessage())
                .isInternalNote(m.getIsInternalNote())
                .createdAt(m.getCreatedAt())
                .build();
    }
}
