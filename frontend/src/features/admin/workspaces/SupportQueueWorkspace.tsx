import React, { useState, useEffect, useCallback } from 'react';
import { 
  LifeBuoy, 
  Search, 
  MessageSquare, 
  UserCheck, 
  Clock, 
  CheckCircle2, 
  AlertCircle, 
  Send, 
  Lock, 
  Eye, 
  ChevronRight, 
  X,
  Filter,
  User,
  ShieldCheck
} from 'lucide-react';
import { useAdminCenter } from '../hooks/useAdminCenter';
import { SupportTicket, SupportTicketMessage } from '../types/admin.types';
import { useApp } from '../../../context/AppContext';

interface SupportQueueWorkspaceProps {
  adminCenter: ReturnType<typeof useAdminCenter>;
}

export const SupportQueueWorkspace: React.FC<SupportQueueWorkspaceProps> = ({ adminCenter }) => {
  const { 
    ticketsPage, 
    ticketStats, 
    isLoadingTickets, 
    loadTickets, 
    getTicketDetails, 
    addTicketMessage, 
    updateTicketStatus, 
    assignTicket 
  } = adminCenter;

  const { userProfile: currentAdmin, showToast } = useApp();

  const [statusFilter, setStatusFilter] = useState('ALL');
  const [currentPage, setCurrentPage] = useState(0);

  // Selected Ticket Drawer / Detail
  const [selectedTicketId, setSelectedTicketId] = useState<string | null>(null);
  const [activeTicket, setActiveTicket] = useState<SupportTicket | null>(null);
  const [ticketMessages, setTicketMessages] = useState<SupportTicketMessage[]>([]);
  const [isLoadingDetail, setIsLoadingDetail] = useState(false);

  // Message Composer
  const [composerText, setComposerText] = useState('');
  const [isInternalNote, setIsInternalNote] = useState(false);
  const [isSubmittingMessage, setIsSubmittingMessage] = useState(false);

  const fetchTickets = useCallback(() => {
    loadTickets(statusFilter === 'ALL' ? undefined : statusFilter, currentPage, 15);
  }, [loadTickets, statusFilter, currentPage]);

  useEffect(() => {
    fetchTickets();
  }, [fetchTickets]);

  const handleSelectTicket = async (ticketId: string) => {
    setSelectedTicketId(ticketId);
    setIsLoadingDetail(true);
    try {
      const details = await getTicketDetails(ticketId);
      setActiveTicket(details.ticket);
      setTicketMessages(details.messages || []);
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Failed to fetch ticket messages', 'error');
    } finally {
      setIsLoadingDetail(false);
    }
  };

  const handleSendMessage = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedTicketId || !composerText.trim()) return;

    setIsSubmittingMessage(true);
    try {
      const newMsg = await addTicketMessage(selectedTicketId, composerText.trim(), isInternalNote);

      setTicketMessages(prev => [...prev, newMsg]);

      setComposerText('');
      showToast(isInternalNote ? 'Internal note added.' : 'Reply sent to user.', 'success');
      fetchTickets();
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Failed to send message', 'error');
    } finally {
      setIsSubmittingMessage(false);
    }
  };

  const handleStatusChange = async (newStatus: string) => {
    if (!selectedTicketId) return;
    try {
      const updated = await updateTicketStatus(selectedTicketId, newStatus);
      setActiveTicket(updated);
      showToast(`Ticket status updated to ${newStatus}.`, 'success');
      fetchTickets();
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Failed to update status', 'error');
    }
  };

  const handleAssignToMe = async () => {
    if (!selectedTicketId || !currentAdmin?.id) return;
    try {
      const updated = await assignTicket(selectedTicketId, currentAdmin.id);
      setActiveTicket(updated);
      showToast(`Ticket assigned to ${currentAdmin.email || currentAdmin.name}.`, 'success');
      fetchTickets();
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Failed to assign ticket', 'error');
    }
  };

  const getPriorityBadgeClass = (priority: string) => {
    switch (priority) {
      case 'URGENT':
        return 'bg-rose-950/70 text-rose-300 border-rose-800';
      case 'HIGH':
        return 'bg-amber-950/70 text-amber-300 border-amber-800';
      case 'MEDIUM':
        return 'bg-indigo-950/70 text-indigo-300 border-indigo-800';
      default:
        return 'bg-slate-800 text-slate-300 border-slate-700';
    }
  };

  const getStatusBadgeClass = (status: string) => {
    switch (status) {
      case 'OPEN':
        return 'bg-emerald-950/60 text-emerald-300 border-emerald-800';
      case 'IN_PROGRESS':
        return 'bg-cyan-950/60 text-cyan-300 border-cyan-800';
      case 'RESOLVED':
        return 'bg-purple-950/60 text-purple-300 border-purple-800';
      case 'CLOSED':
        return 'bg-slate-800 text-slate-400 border-slate-700';
      default:
        return 'bg-slate-800 text-slate-300 border-slate-700';
    }
  };

  return (
    <div className="space-y-6">
      {/* Header & Stats Strip */}
      <div className="bg-slate-900 p-4 rounded-xl border border-slate-800 space-y-4">
        <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
          <div>
            <div className="flex items-center gap-2">
              <h2 className="text-lg font-bold text-white flex items-center gap-2">
                <LifeBuoy className="w-5 h-5 text-indigo-400" />
                Support Ticket & Resolution Center
              </h2>
              <span className="px-2 py-0.5 text-xs font-mono font-semibold rounded bg-indigo-950 text-indigo-300 border border-indigo-800">
                {ticketStats?.totalCount ?? 0} Total
              </span>
            </div>
            <p className="text-xs text-slate-400 mt-0.5">
              Review student inquiries, post public replies, record internal admin notes, and manage resolution statuses.
            </p>
          </div>
        </div>

        {/* Status Metrics Strip */}
        <div className="grid grid-cols-2 sm:grid-cols-5 gap-2.5 pt-3 border-t border-slate-800">
          <div className="bg-slate-950/60 p-2.5 rounded-lg border border-slate-800">
            <div className="text-[11px] text-slate-500">Open Tickets</div>
            <div className="text-base font-bold text-emerald-400 font-mono mt-0.5">
              {ticketStats?.openCount ?? 0}
            </div>
          </div>
          <div className="bg-slate-950/60 p-2.5 rounded-lg border border-slate-800">
            <div className="text-[11px] text-slate-500">In Progress</div>
            <div className="text-base font-bold text-cyan-400 font-mono mt-0.5">
              {ticketStats?.inProgressCount ?? 0}
            </div>
          </div>
          <div className="bg-slate-950/60 p-2.5 rounded-lg border border-slate-800">
            <div className="text-[11px] text-slate-500">Resolved</div>
            <div className="text-base font-bold text-purple-400 font-mono mt-0.5">
              {ticketStats?.resolvedCount ?? 0}
            </div>
          </div>
          <div className="bg-slate-950/60 p-2.5 rounded-lg border border-slate-800">
            <div className="text-[11px] text-slate-500">Closed</div>
            <div className="text-base font-bold text-slate-400 font-mono mt-0.5">
              {ticketStats?.closedCount ?? 0}
            </div>
          </div>
          <div className="bg-slate-950/60 p-2.5 rounded-lg border border-slate-800">
            <div className="text-[11px] text-slate-500">Waiting on User</div>
            <div className="text-base font-bold text-amber-400 font-mono mt-0.5">
              {ticketStats?.waitingForUserCount ?? 0}
            </div>
          </div>
        </div>
      </div>

      {/* Filter Bar */}
      <div className="flex flex-wrap gap-2 text-xs">
        {['ALL', 'OPEN', 'IN_PROGRESS', 'WAITING_FOR_USER', 'RESOLVED', 'CLOSED'].map((st) => (
          <button
            key={st}
            onClick={() => {
              setStatusFilter(st);
              setCurrentPage(0);
            }}
            className={`px-3 py-1.5 rounded-lg font-medium transition ${
              statusFilter === st
                ? 'bg-indigo-600 text-white'
                : 'bg-slate-900 text-slate-400 hover:text-white border border-slate-800'
            }`}
          >
            {st === 'ALL' ? 'All Tickets' : st.replace('_', ' ')}
          </button>
        ))}
      </div>

      {/* Main Grid: Queue on Left, Conversation on Right */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
        {/* Ticket Queue Column */}
        <div className={`${selectedTicketId ? 'lg:col-span-5' : 'lg:col-span-12'} transition-all`}>
          <div className="bg-slate-900 border border-slate-800 rounded-xl overflow-hidden shadow-sm">
            <div className="divide-y divide-slate-800/80">
              {ticketsPage?.content.map((t) => {
                const isSelected = selectedTicketId === t.id;
                return (
                  <div
                    key={t.id}
                    onClick={() => handleSelectTicket(t.id)}
                    className={`p-3.5 hover:bg-slate-850 cursor-pointer transition text-xs ${
                      isSelected ? 'bg-indigo-950/30 border-l-2 border-indigo-500' : ''
                    }`}
                  >
                    <div className="flex items-center justify-between gap-2 mb-1.5">
                      <div className="flex items-center gap-2">
                        <span className={`px-2 py-0.5 rounded text-[10px] font-semibold border ${getStatusBadgeClass(t.status)}`}>
                          {t.status.replace('_', ' ')}
                        </span>
                        <span className={`px-2 py-0.5 rounded text-[10px] font-semibold border ${getPriorityBadgeClass(t.priority)}`}>
                          {t.priority}
                        </span>
                      </div>
                      <span className="text-[11px] text-slate-500 font-mono">
                        {new Date(t.createdAt).toLocaleDateString()}
                      </span>
                    </div>

                    <div className="font-semibold text-white truncate">{t.subject}</div>
                    <p className="text-slate-400 line-clamp-1 mt-0.5 text-[11px]">{t.description}</p>

                    <div className="flex items-center justify-between mt-2 pt-2 border-t border-slate-800/60 text-[11px] text-slate-500">
                      <span>{t.userEmail}</span>
                      <span>
                        {t.assignedAdminId
                          ? t.assignedAdminId === currentAdmin?.id
                            ? 'Assigned to you'
                            : `Assigned (${t.assignedAdminId.slice(0, 8)})`
                          : 'Unassigned'}
                      </span>
                    </div>
                  </div>
                );
              })}

              {(!ticketsPage || ticketsPage.content.length === 0) && !isLoadingTickets && (
                <div className="py-12 text-center text-slate-500 text-xs">
                  No support tickets match the current filter.
                </div>
              )}
            </div>

            {/* Pagination */}
            {ticketsPage && ticketsPage.totalPages > 1 && (
              <div className="p-3 bg-slate-950/60 border-t border-slate-800 flex items-center justify-between text-xs text-slate-400">
                <span>
                  Page {ticketsPage.number + 1} of {ticketsPage.totalPages}
                </span>
                <div className="flex gap-1.5">
                  <button
                    disabled={ticketsPage.first}
                    onClick={() => setCurrentPage(p => Math.max(0, p - 1))}
                    className="px-2.5 py-1 bg-slate-850 hover:bg-slate-800 disabled:opacity-40 rounded text-slate-300"
                  >
                    Prev
                  </button>
                  <button
                    disabled={ticketsPage.last}
                    onClick={() => setCurrentPage(p => p + 1)}
                    className="px-2.5 py-1 bg-slate-850 hover:bg-slate-800 disabled:opacity-40 rounded text-slate-300"
                  >
                    Next
                  </button>
                </div>
              </div>
            )}
          </div>
        </div>

        {/* Ticket Detail & Thread Column */}
        {selectedTicketId && activeTicket && (
          <div className="lg:col-span-7 bg-slate-900 border border-slate-800 rounded-xl overflow-hidden shadow-md flex flex-col">
            {/* Header */}
            <div className="p-4 bg-slate-950/80 border-b border-slate-800 space-y-3">
              <div className="flex items-start justify-between gap-3">
                <div>
                  <div className="flex items-center gap-2">
                    <span className={`px-2 py-0.5 rounded text-[10px] font-semibold border ${getStatusBadgeClass(activeTicket.status)}`}>
                      {activeTicket.status.replace('_', ' ')}
                    </span>
                    <span className={`px-2 py-0.5 rounded text-[10px] font-semibold border ${getPriorityBadgeClass(activeTicket.priority)}`}>
                      {activeTicket.priority}
                    </span>
                    <span className="text-xs text-slate-400 font-mono">{activeTicket.category}</span>
                  </div>
                  <h3 className="text-base font-bold text-white mt-1">{activeTicket.subject}</h3>
                  <div className="text-xs text-slate-400 mt-0.5">
                    From: <strong className="text-slate-300">{activeTicket.userName}</strong> ({activeTicket.userEmail}) • {new Date(activeTicket.createdAt).toLocaleString()}
                  </div>
                </div>

                <button
                  onClick={() => setSelectedTicketId(null)}
                  className="p-1.5 hover:bg-slate-800 text-slate-400 hover:text-white rounded"
                >
                  <X className="w-4 h-4" />
                </button>
              </div>

              {/* Action Controls Bar */}
              <div className="flex flex-wrap items-center justify-between gap-2 pt-2 border-t border-slate-800/80 text-xs">
                <div className="flex items-center gap-2">
                  <span className="text-slate-500">Status:</span>
                  <select
                    value={activeTicket.status}
                    onChange={e => handleStatusChange(e.target.value)}
                    className="px-2 py-1 bg-slate-900 border border-slate-800 rounded text-slate-200 text-xs font-medium"
                  >
                    <option value="OPEN">OPEN</option>
                    <option value="IN_PROGRESS">IN_PROGRESS</option>
                    <option value="WAITING_FOR_USER">WAITING_FOR_USER</option>
                    <option value="RESOLVED">RESOLVED</option>
                    <option value="CLOSED">CLOSED</option>
                  </select>
                </div>

                <div className="flex items-center gap-2">
                  {activeTicket.assignedAdminId ? (
                    <span className="text-slate-400">
                      Assigned:{' '}
                      <strong className="text-indigo-400 font-mono">
                        {activeTicket.assignedAdminId === currentAdmin?.id ? currentAdmin.email : activeTicket.assignedAdminId}
                      </strong>
                    </span>
                  ) : (
                    <button
                      onClick={handleAssignToMe}
                      className="px-2.5 py-1 text-xs font-medium text-indigo-300 bg-indigo-950/60 hover:bg-indigo-900/60 border border-indigo-800/60 rounded"
                    >
                      Assign to Me
                    </button>
                  )}
                </div>
              </div>
            </div>

            {/* Conversation Messages Thread */}
            <div className="p-4 space-y-3 max-h-[420px] overflow-y-auto">
              {/* Original Ticket Description */}
              <div className="p-3 bg-slate-950/60 border border-slate-800 rounded-lg text-xs">
                <div className="flex items-center justify-between text-[11px] text-slate-400 mb-1">
                  <span className="font-semibold text-slate-300">{activeTicket.userName} (Student Description)</span>
                  <span className="font-mono">{new Date(activeTicket.createdAt).toLocaleTimeString()}</span>
                </div>
                <p className="text-slate-200 whitespace-pre-wrap">{activeTicket.description}</p>
              </div>

              {/* Message History */}
              {isLoadingDetail ? (
                <div className="py-4 text-center text-xs text-slate-500">Loading thread messages...</div>
              ) : ticketMessages.map((msg) => (
                <div
                  key={msg.id}
                  className={`p-3 rounded-lg border text-xs ${
                    msg.isInternalNote
                      ? 'bg-amber-950/25 border-amber-900/40'
                      : msg.senderRole === 'ADMIN'
                      ? 'bg-indigo-950/30 border-indigo-900/40 ml-4'
                      : 'bg-slate-950/60 border-slate-800 mr-4'
                  }`}
                >
                  <div className="flex items-center justify-between text-[11px] mb-1">
                    <div className="flex items-center gap-1.5 font-semibold">
                      {msg.isInternalNote ? (
                        <>
                          <Lock className="w-3.5 h-3.5 text-amber-400" />
                          <span className="text-amber-300">Internal Admin Note</span>
                        </>
                      ) : msg.senderRole === 'ADMIN' ? (
                        <>
                          <ShieldCheck className="w-3.5 h-3.5 text-indigo-400" />
                          <span className="text-indigo-300">Support Staff (ADMIN)</span>
                        </>
                      ) : (
                        <span className="text-slate-300">{activeTicket.userName} (Student)</span>
                      )}
                    </div>
                    <span className="text-slate-500 font-mono text-[10px]">
                      {new Date(msg.createdAt).toLocaleTimeString()}
                    </span>
                  </div>
                  <p className="text-slate-200 whitespace-pre-wrap">{msg.message}</p>
                </div>
              ))}
            </div>

            {/* Reply Composer */}
            <form onSubmit={handleSendMessage} className="p-4 bg-slate-950/80 border-t border-slate-800 space-y-3">
              <div className="flex items-center justify-between text-xs">
                <div className="flex items-center gap-3">
                  <label className="flex items-center gap-1.5 cursor-pointer text-slate-300">
                    <input
                      type="radio"
                      name="noteType"
                      checked={!isInternalNote}
                      onChange={() => setIsInternalNote(false)}
                      className="text-indigo-600 bg-slate-900 border-slate-800"
                    />
                    <Eye className="w-3.5 h-3.5 text-indigo-400" />
                    Public Reply to Student
                  </label>
                  <label className="flex items-center gap-1.5 cursor-pointer text-amber-300">
                    <input
                      type="radio"
                      name="noteType"
                      checked={isInternalNote}
                      onChange={() => setIsInternalNote(true)}
                      className="text-amber-500 bg-slate-900 border-slate-800"
                    />
                    <Lock className="w-3.5 h-3.5 text-amber-400" />
                    Internal Admin Note (Hidden from Student)
                  </label>
                </div>
              </div>

              <textarea
                rows={3}
                placeholder={isInternalNote ? 'Write internal note for staff review...' : 'Write message to student...'}
                value={composerText}
                onChange={e => setComposerText(e.target.value)}
                className={`w-full px-3 py-2 bg-slate-900 border rounded-lg text-slate-200 text-xs focus:outline-none ${
                  isInternalNote ? 'border-amber-900/60 focus:border-amber-500' : 'border-slate-800 focus:border-indigo-500'
                }`}
              />

              <div className="flex justify-end">
                <button
                  type="submit"
                  disabled={isSubmittingMessage || !composerText.trim()}
                  className={`px-4 py-1.5 rounded-lg text-xs font-semibold flex items-center gap-1.5 transition ${
                    isInternalNote
                      ? 'bg-amber-600 hover:bg-amber-500 text-slate-950 font-bold'
                      : 'bg-indigo-600 hover:bg-indigo-500 text-white'
                  }`}
                >
                  <Send className="w-3.5 h-3.5" />
                  {isInternalNote ? 'Post Internal Note' : 'Send Public Reply'}
                </button>
              </div>
            </form>
          </div>
        )}
      </div>
    </div>
  );
};
