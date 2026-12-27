import React, { useState, useEffect, useCallback, useMemo } from 'react';
import { useApp } from '../context/AppContext';
import { supportApi } from '../api';
import { SupportTicket, SupportTicketMessage } from '../types';
import { 
  LifeBuoy, 
  Plus, 
  Search, 
  Filter, 
  MessageSquare, 
  Clock, 
  CheckCircle2, 
  AlertCircle, 
  Send, 
  X, 
  ChevronRight, 
  ArrowLeft,
  User,
  Shield,
  RefreshCw,
  FolderOpen,
  Lock,
  RotateCcw
} from 'lucide-react';

type StatusFilter = 'ALL' | 'OPEN' | 'IN_PROGRESS' | 'WAITING_FOR_USER' | 'RESOLVED' | 'CLOSED';

const CATEGORIES = [
  { value: 'GENERAL', label: 'General Inquiry' },
  { value: 'ROADMAP', label: 'Roadmap & Milestones' },
  { value: 'CAREER_MATCH', label: 'Career Matching' },
  { value: 'TECHNICAL', label: 'Technical Issue' },
  { value: 'ACCOUNT', label: 'Account & Security' }
];

const PRIORITIES = [
  { value: 'LOW', label: 'Low' },
  { value: 'MEDIUM', label: 'Medium' },
  { value: 'HIGH', label: 'High' },
  { value: 'URGENT', label: 'Urgent' }
];

export const SupportPage: React.FC = () => {
  const { userProfile, showToast, navigateTo } = useApp();

  const [tickets, setTickets] = useState<SupportTicket[]>([]);
  const [selectedTicket, setSelectedTicket] = useState<SupportTicket | null>(null);
  const [messages, setMessages] = useState<SupportTicketMessage[]>([]);
  const [isLoadingTickets, setIsLoadingTickets] = useState(false);
  const [isLoadingDetails, setIsLoadingDetails] = useState(false);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [isSendingMessage, setIsSendingMessage] = useState(false);

  // Filter & Search
  const [statusFilter, setStatusFilter] = useState<StatusFilter>('ALL');
  const [searchQuery, setSearchQuery] = useState('');

  // Modals & Panels
  const [isCreateModalOpen, setIsCreateModalOpen] = useState(false);

  // Create form state
  const [newSubject, setNewSubject] = useState('');
  const [newCategory, setNewCategory] = useState('GENERAL');
  const [newPriority, setNewPriority] = useState('MEDIUM');
  const [newDescription, setNewDescription] = useState('');

  // Conversation reply state
  const [replyMessage, setReplyMessage] = useState('');

  // Fetch Tickets
  const loadTickets = useCallback(async () => {
    setIsLoadingTickets(true);
    try {
      const data = await supportApi.getMyTickets();
      setTickets(Array.isArray(data) ? data : []);
    } catch (err: any) {
      showToast(err.message || 'Failed to load support tickets', 'error');
    } finally {
      setIsLoadingTickets(false);
    }
  }, [showToast]);

  useEffect(() => {
    loadTickets();
  }, [loadTickets]);

  // Load Ticket Details & Messages
  const loadTicketDetails = useCallback(async (ticketId: string) => {
    setIsLoadingDetails(true);
    try {
      const details = await supportApi.getTicketDetails(ticketId);
      setSelectedTicket(details.ticket);
      setMessages(details.messages || []);
    } catch (err: any) {
      showToast(err.message || 'Failed to load ticket conversation', 'error');
    } finally {
      setIsLoadingDetails(false);
    }
  }, [showToast]);

  // Handle Create Ticket
  const handleCreateTicket = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!newSubject.trim()) {
      showToast('Please enter a ticket subject.', 'error');
      return;
    }
    if (!newDescription.trim()) {
      showToast('Please describe your issue.', 'error');
      return;
    }

    setIsSubmitting(true);
    try {
      const created = await supportApi.createTicket({
        subject: newSubject.trim(),
        category: newCategory,
        priority: newPriority,
        description: newDescription.trim()
      });
      showToast(`Support ticket ${created.ticketNumber} created successfully.`, 'success');
      setIsCreateModalOpen(false);
      setNewSubject('');
      setNewDescription('');
      setNewCategory('GENERAL');
      setNewPriority('MEDIUM');
      await loadTickets();
      // Auto open created ticket
      loadTicketDetails(created.id);
    } catch (err: any) {
      showToast(err.message || 'Failed to create support ticket', 'error');
    } finally {
      setIsSubmitting(false);
    }
  };

  // Handle Send Reply
  const handleSendMessage = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedTicket || !replyMessage.trim()) return;

    setIsSendingMessage(true);
    try {
      const newMsg = await supportApi.addMessage(selectedTicket.id, replyMessage.trim());
      setMessages(prev => [...prev, newMsg]);
      setReplyMessage('');
      // Refresh status if ticket transitioned to IN_PROGRESS
      loadTicketDetails(selectedTicket.id);
      loadTickets();
      showToast('Reply dispatched to support team.', 'success');
    } catch (err: any) {
      showToast(err.message || 'Failed to send reply', 'error');
    } finally {
      setIsSendingMessage(false);
    }
  };

  // Handle Close Ticket
  const handleCloseTicket = async () => {
    if (!selectedTicket) return;
    try {
      const updated = await supportApi.closeTicket(selectedTicket.id);
      setSelectedTicket(updated);
      await loadTickets();
      showToast(`Ticket ${updated.ticketNumber} has been closed.`, 'info');
    } catch (err: any) {
      showToast(err.message || 'Failed to close ticket', 'error');
    }
  };

  // Handle Reopen Ticket
  const handleReopenTicket = async () => {
    if (!selectedTicket) return;
    try {
      const updated = await supportApi.reopenTicket(selectedTicket.id);
      setSelectedTicket(updated);
      await loadTickets();
      showToast(`Ticket ${updated.ticketNumber} reopened.`, 'success');
    } catch (err: any) {
      showToast(err.message || 'Failed to reopen ticket', 'error');
    }
  };

  // Filtered tickets
  const filteredTickets = useMemo(() => {
    return tickets.filter(t => {
      const matchesStatus = statusFilter === 'ALL' || t.status === statusFilter;
      const matchesQuery = !searchQuery.trim() || 
        t.subject.toLowerCase().includes(searchQuery.toLowerCase()) ||
        t.ticketNumber.toLowerCase().includes(searchQuery.toLowerCase()) ||
        t.category.toLowerCase().includes(searchQuery.toLowerCase());
      return matchesStatus && matchesQuery;
    });
  }, [tickets, statusFilter, searchQuery]);

  const getStatusBadge = (status: string) => {
    switch (status) {
      case 'OPEN':
        return <span className="px-2 py-0.5 rounded-full text-[11px] font-bold bg-sky-50 text-sky-700 border border-sky-200">Open</span>;
      case 'IN_PROGRESS':
        return <span className="px-2 py-0.5 rounded-full text-[11px] font-bold bg-blue-50 text-blue-700 border border-blue-200">In Progress</span>;
      case 'WAITING_FOR_USER':
        return <span className="px-2 py-0.5 rounded-full text-[11px] font-bold bg-amber-50 text-amber-700 border border-amber-200">Awaiting Your Reply</span>;
      case 'RESOLVED':
        return <span className="px-2 py-0.5 rounded-full text-[11px] font-bold bg-emerald-50 text-emerald-700 border border-emerald-200">Resolved</span>;
      case 'CLOSED':
        return <span className="px-2 py-0.5 rounded-full text-[11px] font-bold bg-slate-100 text-slate-600 border border-slate-200">Closed</span>;
      default:
        return <span className="px-2 py-0.5 rounded-full text-[11px] font-bold bg-slate-100 text-slate-700">{status}</span>;
    }
  };

  const getPriorityBadge = (priority: string) => {
    switch (priority) {
      case 'URGENT':
        return <span className="px-2 py-0.5 rounded-md text-[10px] font-extrabold uppercase tracking-wider bg-rose-50 text-rose-700 border border-rose-200">Urgent</span>;
      case 'HIGH':
        return <span className="px-2 py-0.5 rounded-md text-[10px] font-bold uppercase tracking-wider bg-amber-50 text-amber-700 border border-amber-200">High</span>;
      case 'MEDIUM':
        return <span className="px-2 py-0.5 rounded-md text-[10px] font-medium uppercase tracking-wider bg-slate-100 text-slate-700">Medium</span>;
      case 'LOW':
        return <span className="px-2 py-0.5 rounded-md text-[10px] font-medium uppercase tracking-wider bg-slate-50 text-slate-500">Low</span>;
      default:
        return <span className="px-2 py-0.5 rounded-md text-[10px] text-slate-600">{priority}</span>;
    }
  };

  return (
    <div className="max-w-6xl mx-auto space-y-6 text-left pb-16">
      {/* Header Banner */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 pb-4 border-b border-slate-200">
        <div>
          <div className="flex items-center gap-2">
            <span className="text-xs font-bold text-blue-600 uppercase tracking-wider bg-blue-50 px-2.5 py-1 rounded-md border border-blue-200 flex items-center gap-1.5">
              <LifeBuoy className="w-3.5 h-3.5" /> Support Center
            </span>
            <span className="text-xs text-slate-400">&bull;</span>
            <span className="text-xs text-slate-500 font-medium">Platform Assistance & Ticket Hub</span>
          </div>
          <h1 className="text-2xl sm:text-3xl font-extrabold text-slate-950 mt-1.5">
            Help & User Support
          </h1>
          <p className="text-xs sm:text-sm text-slate-600 mt-1">
            Have questions regarding your roadmap, algorithm matches, or technical issues? Submit a ticket and our platform engineering and advisory team will assist you.
          </p>
        </div>

        <div className="flex items-center gap-2 shrink-0">
          <button
            onClick={() => loadTickets()}
            disabled={isLoadingTickets}
            className="p-2.5 bg-slate-100 hover:bg-slate-200 text-slate-700 rounded-xl transition-colors cursor-pointer"
            title="Refresh Tickets"
          >
            <RefreshCw className={`w-4 h-4 ${isLoadingTickets ? 'animate-spin' : ''}`} />
          </button>
          <button
            onClick={() => setIsCreateModalOpen(true)}
            className="px-4 py-2.5 bg-blue-600 hover:bg-blue-700 text-white text-xs font-bold rounded-xl shadow-xs transition-colors flex items-center gap-1.5 cursor-pointer"
          >
            <Plus className="w-4 h-4" />
            <span>Create New Ticket</span>
          </button>
        </div>
      </div>

      {/* Main Workspace: 2-Column Split View */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
        {/* Left Column: Tickets List (5 cols) */}
        <div className="lg:col-span-5 bg-white rounded-3xl p-5 border border-slate-200 shadow-xs space-y-4">
          <div className="flex items-center justify-between">
            <h2 className="text-sm font-bold text-slate-950 flex items-center gap-2">
              <MessageSquare className="w-4 h-4 text-blue-600" />
              <span>My Support Tickets</span>
              <span className="px-2 py-0.5 rounded-full text-xs font-bold bg-slate-100 text-slate-700">
                {tickets.length}
              </span>
            </h2>
          </div>

          {/* Search Box */}
          <div className="relative">
            <Search className="w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
            <input
              type="text"
              placeholder="Search by ticket #, subject..."
              value={searchQuery}
              onChange={e => setSearchQuery(e.target.value)}
              className="w-full pl-9 pr-3.5 py-2 bg-slate-50 border border-slate-200 rounded-xl text-xs text-slate-900 focus:outline-none focus:ring-2 focus:ring-blue-600"
            />
          </div>

          {/* Filter Tabs */}
          <div className="flex flex-wrap gap-1.5 pb-2 border-b border-slate-100">
            {(['ALL', 'OPEN', 'IN_PROGRESS', 'WAITING_FOR_USER', 'RESOLVED', 'CLOSED'] as StatusFilter[]).map(st => (
              <button
                key={st}
                onClick={() => setStatusFilter(st)}
                className={`px-2.5 py-1 rounded-lg text-[11px] font-bold transition-all cursor-pointer ${
                  statusFilter === st
                    ? 'bg-blue-600 text-white shadow-xs'
                    : 'bg-slate-50 text-slate-600 hover:bg-slate-100'
                }`}
              >
                {st === 'ALL' ? 'All' : st === 'WAITING_FOR_USER' ? 'Awaiting' : st.replace('_', ' ')}
              </button>
            ))}
          </div>

          {/* Ticket Cards List */}
          <div className="space-y-2.5 max-h-[620px] overflow-y-auto pr-1">
            {isLoadingTickets ? (
              <div className="p-8 text-center text-xs text-slate-400 animate-pulse">
                Loading your support tickets...
              </div>
            ) : filteredTickets.length === 0 ? (
              <div className="p-8 text-center bg-slate-50 rounded-2xl border border-dashed border-slate-200 space-y-2">
                <FolderOpen className="w-6 h-6 text-slate-400 mx-auto" />
                <p className="text-xs font-medium text-slate-600">No support tickets found</p>
                <p className="text-[11px] text-slate-400">
                  {searchQuery ? 'Try adjusting your search criteria.' : 'Need assistance? Create your first ticket above.'}
                </p>
              </div>
            ) : (
              filteredTickets.map(t => {
                const isSelected = selectedTicket?.id === t.id;
                return (
                  <div
                    key={t.id}
                    onClick={() => loadTicketDetails(t.id)}
                    className={`p-3.5 rounded-2xl border transition-all cursor-pointer text-left ${
                      isSelected
                        ? 'bg-blue-50/70 border-blue-300 ring-2 ring-blue-500/20'
                        : 'bg-white border-slate-200 hover:border-slate-300 hover:bg-slate-50/50'
                    }`}
                  >
                    <div className="flex items-center justify-between gap-2 mb-1.5">
                      <div className="flex items-center gap-1.5">
                        <span className="font-mono text-[11px] font-bold text-slate-500">{t.ticketNumber}</span>
                        {getPriorityBadge(t.priority)}
                      </div>
                      {getStatusBadge(t.status)}
                    </div>

                    <h3 className="text-xs font-bold text-slate-900 leading-snug line-clamp-1 mb-1">
                      {t.subject}
                    </h3>

                    <div className="flex items-center justify-between text-[11px] text-slate-400 pt-1 border-t border-slate-100">
                      <span>Category: <strong className="font-semibold text-slate-600">{t.category}</strong></span>
                      <span className="flex items-center gap-1">
                        <Clock className="w-3 h-3 text-slate-400" />
                        {new Date(t.updatedAt).toLocaleDateString()}
                      </span>
                    </div>
                  </div>
                );
              })
            )}
          </div>
        </div>

        {/* Right Column: Ticket Conversation & Details (7 cols) */}
        <div className="lg:col-span-7 bg-white rounded-3xl border border-slate-200 shadow-xs flex flex-col min-h-[640px]">
          {selectedTicket ? (
            <div className="flex-1 flex flex-col h-full">
              {/* Conversation Top Header */}
              <div className="p-5 border-b border-slate-100 bg-slate-50/50 rounded-t-3xl">
                <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                  <div>
                    <div className="flex items-center gap-2 mb-1">
                      <span className="font-mono text-xs font-bold text-blue-700 bg-blue-100/70 px-2 py-0.5 rounded-md">
                        {selectedTicket.ticketNumber}
                      </span>
                      {getStatusBadge(selectedTicket.status)}
                      {getPriorityBadge(selectedTicket.priority)}
                    </div>
                    <h2 className="text-base font-extrabold text-slate-950">
                      {selectedTicket.subject}
                    </h2>
                    <p className="text-[11px] text-slate-500 mt-0.5">
                      Category: <span className="font-semibold text-slate-700">{selectedTicket.category}</span> • Created {new Date(selectedTicket.createdAt).toLocaleString()}
                    </p>
                  </div>

                  {/* Ticket Lifecycle Actions */}
                  <div className="flex items-center gap-2 self-start sm:self-center">
                    {['OPEN', 'IN_PROGRESS', 'WAITING_FOR_USER'].includes(selectedTicket.status) ? (
                      <button
                        type="button"
                        onClick={handleCloseTicket}
                        className="px-3 py-1.5 bg-slate-100 hover:bg-slate-200 text-slate-700 text-xs font-bold rounded-xl transition-colors cursor-pointer flex items-center gap-1.5"
                      >
                        <CheckCircle2 className="w-3.5 h-3.5 text-emerald-600" />
                        <span>Close Ticket</span>
                      </button>
                    ) : (
                      <button
                        type="button"
                        onClick={handleReopenTicket}
                        className="px-3 py-1.5 bg-blue-50 hover:bg-blue-100 text-blue-700 text-xs font-bold rounded-xl transition-colors cursor-pointer flex items-center gap-1.5 border border-blue-200"
                      >
                        <RotateCcw className="w-3.5 h-3.5 text-blue-600" />
                        <span>Reopen Ticket</span>
                      </button>
                    )}
                  </div>
                </div>
              </div>

              {/* Conversation Messages Body */}
              <div className="flex-1 p-5 overflow-y-auto space-y-4 max-h-[440px] bg-white">
                {isLoadingDetails ? (
                  <div className="p-8 text-center text-xs text-slate-400 animate-pulse">
                    Loading conversation messages...
                  </div>
                ) : messages.length === 0 ? (
                  <div className="p-8 text-center text-xs text-slate-400">
                    No conversation messages found.
                  </div>
                ) : (
                  messages.map(m => {
                    const isAdminMsg = m.senderRole === 'ADMIN';
                    return (
                      <div
                        key={m.id}
                        className={`flex flex-col ${isAdminMsg ? 'items-start' : 'items-end'}`}
                      >
                        <div className="flex items-center gap-1.5 text-[11px] text-slate-400 mb-1 px-1">
                          {isAdminMsg ? (
                            <>
                              <span className="font-bold text-slate-900 flex items-center gap-1">
                                <Shield className="w-3.5 h-3.5 text-blue-600" />
                                SkillPilot Support Engineer
                              </span>
                              <span>&bull;</span>
                            </>
                          ) : (
                            <>
                              <span className="font-bold text-slate-700">You ({userProfile.name || 'User'})</span>
                              <span>&bull;</span>
                            </>
                          )}
                          <span>{new Date(m.createdAt).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}</span>
                        </div>

                        <div
                          className={`max-w-[85%] rounded-2xl px-4 py-3 text-xs leading-relaxed ${
                            isAdminMsg
                              ? 'bg-slate-900 text-slate-100 rounded-tl-xs shadow-xs'
                              : 'bg-blue-600 text-white rounded-tr-xs shadow-xs'
                          }`}
                        >
                          <p className="whitespace-pre-wrap">{m.message}</p>
                        </div>
                      </div>
                    );
                  })
                )}
              </div>

              {/* Reply Input Box */}
              <div className="p-4 border-t border-slate-100 bg-slate-50/60 rounded-b-3xl">
                {selectedTicket.status === 'CLOSED' ? (
                  <div className="p-3 bg-slate-100 rounded-2xl text-center text-xs text-slate-500 font-medium flex items-center justify-center gap-2">
                    <Lock className="w-4 h-4 text-slate-400" />
                    <span>This ticket is closed. Click "Reopen Ticket" above to continue this discussion.</span>
                  </div>
                ) : (
                  <form onSubmit={handleSendMessage} className="space-y-2">
                    <div className="relative">
                      <textarea
                        rows={2}
                        value={replyMessage}
                        onChange={e => setReplyMessage(e.target.value)}
                        placeholder="Write a reply to the support team..."
                        className="w-full px-3.5 py-2.5 bg-white border border-slate-200 rounded-2xl text-xs text-slate-900 focus:outline-none focus:ring-2 focus:ring-blue-600 resize-none pr-12"
                      />
                      <button
                        type="submit"
                        disabled={isSendingMessage || !replyMessage.trim()}
                        className="absolute right-2.5 bottom-3.5 p-2 bg-blue-600 hover:bg-blue-700 disabled:bg-slate-200 text-white rounded-xl shadow-xs transition-colors cursor-pointer"
                        title="Send Message"
                      >
                        <Send className="w-3.5 h-3.5" />
                      </button>
                    </div>
                    <span className="text-[10px] text-slate-400 block px-1">
                      Our platform administrators receive your updates directly in the Support Queue.
                    </span>
                  </form>
                )}
              </div>
            </div>
          ) : (
            <div className="flex-1 flex flex-col items-center justify-center p-12 text-center space-y-3">
              <div className="w-14 h-14 rounded-2xl bg-blue-50 text-blue-600 flex items-center justify-center border border-blue-100 shadow-xs">
                <LifeBuoy className="w-7 h-7" />
              </div>
              <h3 className="text-base font-bold text-slate-900">Select a Ticket to View Conversation</h3>
              <p className="text-xs text-slate-500 max-w-sm">
                Choose any support ticket from the list on the left to review admin responses, provide additional details, or check ticket resolution status.
              </p>
            </div>
          )}
        </div>
      </div>

      {/* CREATE TICKET MODAL */}
      {isCreateModalOpen && (
        <div className="fixed inset-0 z-50 bg-slate-950/60 backdrop-blur-xs flex items-center justify-center p-4">
          <div className="bg-white rounded-3xl max-w-lg w-full p-6 sm:p-8 space-y-6 shadow-2xl border border-slate-200 animate-in fade-in zoom-in-95 duration-150">
            <div className="flex items-center justify-between pb-3 border-b border-slate-100">
              <div className="flex items-center gap-2.5">
                <div className="w-8 h-8 rounded-xl bg-blue-600 text-white flex items-center justify-center font-bold text-xs shadow-xs">
                  <LifeBuoy className="w-4 h-4" />
                </div>
                <div>
                  <h3 className="text-base font-bold text-slate-950">Create Support Ticket</h3>
                  <span className="text-[10px] text-slate-400">Directly routed to SkillPilot platform operations</span>
                </div>
              </div>
              <button
                type="button"
                onClick={() => setIsCreateModalOpen(false)}
                className="p-1.5 rounded-lg text-slate-400 hover:text-slate-700 hover:bg-slate-100 transition-colors cursor-pointer"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <form onSubmit={handleCreateTicket} className="space-y-4">
              <div>
                <label className="block text-xs font-bold text-slate-800 mb-1">Subject / Summary *</label>
                <input
                  type="text"
                  required
                  placeholder="e.g. Issue completing AWS foundational milestone task"
                  value={newSubject}
                  onChange={e => setNewSubject(e.target.value)}
                  className="w-full px-3.5 py-2.5 bg-slate-50 border border-slate-200 rounded-xl text-xs text-slate-900 focus:outline-none focus:ring-2 focus:ring-blue-600"
                />
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-bold text-slate-800 mb-1">Category</label>
                  <select
                    value={newCategory}
                    onChange={e => setNewCategory(e.target.value)}
                    className="w-full px-3.5 py-2.5 bg-slate-50 border border-slate-200 rounded-xl text-xs text-slate-900 focus:outline-none focus:ring-2 focus:ring-blue-600"
                  >
                    {CATEGORIES.map(c => (
                      <option key={c.value} value={c.value}>{c.label}</option>
                    ))}
                  </select>
                </div>

                <div>
                  <label className="block text-xs font-bold text-slate-800 mb-1">Priority</label>
                  <select
                    value={newPriority}
                    onChange={e => setNewPriority(e.target.value)}
                    className="w-full px-3.5 py-2.5 bg-slate-50 border border-slate-200 rounded-xl text-xs text-slate-900 focus:outline-none focus:ring-2 focus:ring-blue-600"
                  >
                    {PRIORITIES.map(p => (
                      <option key={p.value} value={p.value}>{p.label}</option>
                    ))}
                  </select>
                </div>
              </div>

              <div>
                <label className="block text-xs font-bold text-slate-800 mb-1">Detailed Description *</label>
                <textarea
                  required
                  rows={4}
                  placeholder="Please describe what occurred, including specific milestones, career titles, or error messages encountered..."
                  value={newDescription}
                  onChange={e => setNewDescription(e.target.value)}
                  className="w-full px-3.5 py-2.5 bg-slate-50 border border-slate-200 rounded-xl text-xs text-slate-900 focus:outline-none focus:ring-2 focus:ring-blue-600 resize-none"
                />
              </div>

              <div className="pt-2 flex items-center justify-end gap-2.5 border-t border-slate-100">
                <button
                  type="button"
                  onClick={() => setIsCreateModalOpen(false)}
                  className="px-4 py-2 bg-slate-100 hover:bg-slate-200 text-slate-700 text-xs font-bold rounded-xl transition-colors cursor-pointer"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={isSubmitting}
                  className="px-4 py-2 bg-blue-600 hover:bg-blue-700 disabled:bg-blue-400 text-white text-xs font-bold rounded-xl shadow-xs transition-colors cursor-pointer flex items-center gap-1.5"
                >
                  {isSubmitting ? 'Submitting...' : 'Submit Ticket'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
};
