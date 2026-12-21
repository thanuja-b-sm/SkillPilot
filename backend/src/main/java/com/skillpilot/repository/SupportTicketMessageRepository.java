package com.skillpilot.repository;

import com.skillpilot.entity.SupportTicketMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SupportTicketMessageRepository extends JpaRepository<SupportTicketMessage, String> {
    List<SupportTicketMessage> findByTicketIdOrderByCreatedAtAsc(String ticketId);
    List<SupportTicketMessage> findByTicketIdAndIsInternalNoteFalseOrderByCreatedAtAsc(String ticketId);
}
