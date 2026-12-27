import { apiClient } from './client';
import { SupportTicket, SupportTicketMessage } from '../types';

export interface SupportTicketCreatePayload {
  category: string;
  subject: string;
  description: string;
  priority?: string;
}

export const supportApi = {
  getMyTickets: (): Promise<SupportTicket[]> => {
    return apiClient.get<SupportTicket[]>('/api/support/tickets');
  },

  createTicket: (payload: SupportTicketCreatePayload): Promise<SupportTicket> => {
    return apiClient.post<SupportTicket>('/api/support/tickets', payload);
  },

  getTicketDetails: (ticketId: string): Promise<{ ticket: SupportTicket; messages: SupportTicketMessage[] }> => {
    return apiClient.get<{ ticket: SupportTicket; messages: SupportTicketMessage[] }>(`/api/support/tickets/${ticketId}`);
  },

  addMessage: (ticketId: string, message: string): Promise<SupportTicketMessage> => {
    return apiClient.post<SupportTicketMessage>(`/api/support/tickets/${ticketId}/messages`, { message });
  },

  closeTicket: (ticketId: string): Promise<SupportTicket> => {
    return apiClient.put<SupportTicket>(`/api/support/tickets/${ticketId}/close`, {});
  },

  reopenTicket: (ticketId: string): Promise<SupportTicket> => {
    return apiClient.put<SupportTicket>(`/api/support/tickets/${ticketId}/reopen`, {});
  }
};
