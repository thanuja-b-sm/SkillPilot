package com.skillpilot;

import com.skillpilot.entity.SupportTicket;
import com.skillpilot.entity.SupportTicketMessage;
import com.skillpilot.entity.User;
import com.skillpilot.entity.UserRole;
import com.skillpilot.exception.BadRequestException;
import com.skillpilot.exception.UnauthorizedException;
import com.skillpilot.repository.SupportTicketMessageRepository;
import com.skillpilot.repository.SupportTicketRepository;
import com.skillpilot.service.AdminAuditService;
import com.skillpilot.service.SupportTicketService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SupportTicketServiceTest {

    @Mock
    private SupportTicketRepository ticketRepository;

    @Mock
    private SupportTicketMessageRepository messageRepository;

    @Mock
    private AdminAuditService auditService;

    private SupportTicketService ticketService;

    private User student;
    private User admin;

    @BeforeEach
    void setUp() {
        ticketService = new SupportTicketService(ticketRepository, messageRepository, auditService);

        student = User.builder().id("student-1").email("student@test.com").role(UserRole.STUDENT).build();
        admin = User.builder().id("admin-1").email("admin@test.com").role(UserRole.ADMIN).build();
    }

    @Test
    @DisplayName("Should create support ticket and initial message")
    void testCreateTicket() {
        when(ticketRepository.save(any(SupportTicket.class))).thenAnswer(i -> i.getArgument(0));
        when(messageRepository.save(any(SupportTicketMessage.class))).thenAnswer(i -> i.getArgument(0));

        SupportTicket ticket = ticketService.createTicket(
                student, "TECHNICAL", "Cannot load roadmap", "The roadmap page is stuck", "HIGH"
        );

        assertNotNull(ticket);
        assertEquals("OPEN", ticket.getStatus());
        assertEquals("HIGH", ticket.getPriority());
        assertEquals("TECHNICAL", ticket.getCategory());
        verify(messageRepository, times(1)).save(any(SupportTicketMessage.class));
    }

    @Test
    @DisplayName("Should reject empty subject or description")
    void testRejectEmptyTicket() {
        assertThrows(BadRequestException.class, () ->
                ticketService.createTicket(student, "GENERAL", "", "Some description", "LOW")
        );
        assertThrows(BadRequestException.class, () ->
                ticketService.createTicket(student, "GENERAL", "Some subject", "  ", "LOW")
        );
    }

    @Test
    @DisplayName("Should prevent students from posting internal notes")
    void testRejectStudentInternalNote() {
        SupportTicket ticket = SupportTicket.builder().id("t-1").user(student).status("OPEN").build();
        when(ticketRepository.findById("t-1")).thenReturn(Optional.of(ticket));

        assertThrows(BadRequestException.class, () ->
                ticketService.addMessage("t-1", student, "Private note", true)
        );
    }

    @Test
    @DisplayName("Should allow admin to update ticket status with audit logging")
    void testAdminUpdateStatus() {
        SupportTicket ticket = SupportTicket.builder().id("t-1").ticketNumber("TICK-101").user(student).status("OPEN").build();
        when(ticketRepository.findById("t-1")).thenReturn(Optional.of(ticket));
        when(ticketRepository.save(any(SupportTicket.class))).thenAnswer(i -> i.getArgument(0));

        SupportTicket updated = ticketService.updateStatus("t-1", "RESOLVED", admin, "127.0.0.1");

        assertEquals("RESOLVED", updated.getStatus());
        verify(auditService, times(1)).record(
                eq("admin-1"), eq("admin@test.com"), eq("TICKET_STATUS_CHANGE"),
                eq("SUPPORT_TICKET"), eq("t-1"), anyString(), anyString(), eq("SUCCESS"), eq("127.0.0.1")
        );
    }
}
