import React, { useState, useEffect, useCallback } from 'react';
import { 
  Users, 
  Search, 
  Shield, 
  CheckCircle2, 
  XCircle, 
  Key, 
  MapPin, 
  Compass, 
  Briefcase, 
  LifeBuoy, 
  X, 
  AlertTriangle,
  Lock,
  ChevronRight,
  ShieldCheck,
  UserX
} from 'lucide-react';
import { useAdminCenter } from '../hooks/useAdminCenter';
import { AdminUserSummary, AdminUserDetail } from '../types/admin.types';
import { useApp } from '../../../context/AppContext';

interface UserDirectoryWorkspaceProps {
  adminCenter: ReturnType<typeof useAdminCenter>;
}

export const UserDirectoryWorkspace: React.FC<UserDirectoryWorkspaceProps> = ({ adminCenter }) => {
  const { 
    usersPage, 
    isLoadingUsers, 
    searchUsers, 
    getUserDetail, 
    setUserActive, 
    setUserRole, 
    triggerPasswordReset 
  } = adminCenter;

  const { userProfile: currentAdminUser, showToast } = useApp();

  const [searchTerm, setSearchTerm] = useState('');
  const [roleFilter, setRoleFilter] = useState('ALL');
  const [statusFilter, setStatusFilter] = useState<'ALL' | 'ACTIVE' | 'DISABLED'>('ALL');
  const [currentPage, setCurrentPage] = useState(0);

  // Selected User Drawer
  const [selectedUserId, setSelectedUserId] = useState<string | null>(null);
  const [selectedUserDetail, setSelectedUserDetail] = useState<AdminUserDetail | null>(null);
  const [isLoadingDetail, setIsLoadingDetail] = useState(false);

  // Password reset notification modal
  const [resetModalData, setResetModalData] = useState<{ email: string; message: string } | null>(null);

  const fetchUsers = useCallback(() => {
    const activeBool = statusFilter === 'ALL' ? undefined : statusFilter === 'ACTIVE';
    searchUsers(searchTerm, roleFilter, activeBool, currentPage, 15);
  }, [searchUsers, searchTerm, roleFilter, statusFilter, currentPage]);

  useEffect(() => {
    fetchUsers();
  }, [fetchUsers]);

  const handleOpenUserDetail = async (userId: string) => {
    setSelectedUserId(userId);
    setIsLoadingDetail(true);
    try {
      const detail = await getUserDetail(userId);
      setSelectedUserDetail(detail);
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Failed to fetch user details', 'error');
    } finally {
      setIsLoadingDetail(false);
    }
  };

  const handleToggleActive = async () => {
    if (!selectedUserDetail) return;
    const isSelf = currentAdminUser?.email === selectedUserDetail.email;
    if (isSelf && selectedUserDetail.isActive) {
      showToast('You cannot disable your own active administrative account.', 'error');
      return;
    }

    const nextState = !selectedUserDetail.isActive;
    try {
      await setUserActive(selectedUserDetail.id, nextState);
      setSelectedUserDetail(prev => prev ? { ...prev, isActive: nextState } : null);
      fetchUsers();
    } catch {
      // toast in hook
    }
  };

  const handleToggleRole = async () => {
    if (!selectedUserDetail) return;
    const nextRole = selectedUserDetail.role === 'ADMIN' ? 'STUDENT' : 'ADMIN';
    const isSelf = currentAdminUser?.email === selectedUserDetail.email;

    if (isSelf && selectedUserDetail.role === 'ADMIN') {
      if (!window.confirm('WARNING: Demoting your own account will revoke your admin privileges immediately. Are you certain?')) {
        return;
      }
    }

    try {
      await setUserRole(selectedUserDetail.id, nextRole);
      setSelectedUserDetail(prev => prev ? { ...prev, role: nextRole } : null);
      fetchUsers();
    } catch {
      // toast in hook
    }
  };

  const handleTriggerReset = async () => {
    if (!selectedUserDetail) return;
    try {
      const res = await triggerPasswordReset(selectedUserDetail.id);
      setResetModalData({
        email: selectedUserDetail.email,
        message: res.message
      });
    } catch {
      // toast in hook
    }
  };

  return (
    <div className="space-y-6">
      {/* Header Strip */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 bg-slate-900 p-4 rounded-xl border border-slate-800">
        <div>
          <div className="flex items-center gap-2">
            <h2 className="text-lg font-bold text-white flex items-center gap-2">
              <Users className="w-5 h-5 text-indigo-400" />
              User Directory & Account Governance
            </h2>
            <span className="px-2 py-0.5 text-xs font-mono font-semibold rounded bg-indigo-950 text-indigo-300 border border-indigo-800">
              {usersPage?.totalElements ?? 0} Accounts Registered
            </span>
          </div>
          <p className="text-xs text-slate-400 mt-0.5">
            Audit user accounts, manage security roles, toggle account active states, and initiate credential resets.
          </p>
        </div>
      </div>

      {/* Search & Filters */}
      <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
        <div className="relative">
          <Search className="w-4 h-4 absolute left-3 top-2.5 text-slate-500" />
          <input
            type="text"
            placeholder="Search users by name or email..."
            value={searchTerm}
            onChange={e => {
              setSearchTerm(e.target.value);
              setCurrentPage(0);
            }}
            className="w-full pl-9 pr-3 py-2 text-xs bg-slate-900 border border-slate-800 rounded-lg text-slate-200 placeholder-slate-500 focus:outline-none focus:border-indigo-500"
          />
        </div>

        <div>
          <select
            value={roleFilter}
            onChange={e => {
              setRoleFilter(e.target.value);
              setCurrentPage(0);
            }}
            className="w-full px-3 py-2 text-xs bg-slate-900 border border-slate-800 rounded-lg text-slate-200 focus:outline-none focus:border-indigo-500"
          >
            <option value="ALL">All Roles</option>
            <option value="STUDENT">Student Only</option>
            <option value="ADMIN">Admin Only</option>
          </select>
        </div>

        <div>
          <select
            value={statusFilter}
            onChange={e => {
              setStatusFilter(e.target.value as any);
              setCurrentPage(0);
            }}
            className="w-full px-3 py-2 text-xs bg-slate-900 border border-slate-800 rounded-lg text-slate-200 focus:outline-none focus:border-indigo-500"
          >
            <option value="ALL">All Account Statuses</option>
            <option value="ACTIVE">Active Only</option>
            <option value="DISABLED">Disabled Only</option>
          </select>
        </div>
      </div>

      {/* Main Table + Drawer Grid */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
        {/* Users Table */}
        <div className={`${selectedUserId ? 'lg:col-span-7' : 'lg:col-span-12'} transition-all duration-200`}>
          <div className="bg-slate-900 border border-slate-800 rounded-xl overflow-hidden shadow-sm">
            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs text-slate-300">
                <thead className="bg-slate-950/70 text-slate-400 font-semibold border-b border-slate-800 text-[11px] uppercase tracking-wider">
                  <tr>
                    <th className="py-3 px-4">User</th>
                    <th className="py-3 px-3">Role</th>
                    <th className="py-3 px-3">Target Career</th>
                    <th className="py-3 px-3 text-center">Status</th>
                    <th className="py-3 px-4 text-right">Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-800/60">
                  {usersPage?.content.map((u) => {
                    const isSelected = selectedUserId === u.id;
                    return (
                      <tr
                        key={u.id}
                        onClick={() => handleOpenUserDetail(u.id)}
                        className={`hover:bg-slate-850 cursor-pointer transition ${
                          isSelected ? 'bg-indigo-950/30 border-l-2 border-indigo-500' : ''
                        }`}
                      >
                        <td className="py-3 px-4">
                          <div className="font-semibold text-white">{u.name || 'Unnamed'}</div>
                          <div className="text-[11px] text-slate-500 font-mono">{u.email}</div>
                        </td>

                        <td className="py-3 px-3">
                          <span className={`px-2 py-0.5 rounded text-[10px] font-semibold border ${
                            u.role === 'ADMIN' 
                              ? 'bg-purple-950/60 text-purple-300 border-purple-800' 
                              : 'bg-slate-800 text-slate-300 border-slate-700'
                          }`}>
                            {u.role}
                          </span>
                        </td>

                        <td className="py-3 px-3">
                          <span className="text-slate-300 font-medium">
                            {u.targetCareerTitle || <span className="text-slate-600 italic">None Selected</span>}
                          </span>
                        </td>

                        <td className="py-3 px-3 text-center">
                          {u.isActive ? (
                            <span className="inline-flex items-center gap-1 text-[11px] text-emerald-400 font-medium">
                              <CheckCircle2 className="w-3.5 h-3.5" />
                              Active
                            </span>
                          ) : (
                            <span className="inline-flex items-center gap-1 text-[11px] text-rose-400 font-medium">
                              <XCircle className="w-3.5 h-3.5" />
                              Disabled
                            </span>
                          )}
                        </td>

                        <td className="py-3 px-4 text-right" onClick={e => e.stopPropagation()}>
                          <button
                            onClick={() => handleOpenUserDetail(u.id)}
                            className="p-1.5 hover:bg-slate-800 text-slate-400 hover:text-white rounded transition"
                            title="Inspect User Account"
                          >
                            <ChevronRight className="w-4 h-4" />
                          </button>
                        </td>
                      </tr>
                    );
                  })}

                  {(!usersPage || usersPage.content.length === 0) && !isLoadingUsers && (
                    <tr>
                      <td colSpan={5} className="py-8 text-center text-slate-500">
                        No user accounts match your search parameters.
                      </td>
                    </tr>
                  )}
                </tbody>
              </table>
            </div>

            {/* Pagination controls */}
            {usersPage && usersPage.totalPages > 1 && (
              <div className="p-3 bg-slate-950/60 border-t border-slate-800 flex items-center justify-between text-xs text-slate-400">
                <span>
                  Page {usersPage.number + 1} of {usersPage.totalPages} ({usersPage.totalElements} users)
                </span>
                <div className="flex gap-1.5">
                  <button
                    disabled={usersPage.first}
                    onClick={() => setCurrentPage(p => Math.max(0, p - 1))}
                    className="px-2.5 py-1 bg-slate-850 hover:bg-slate-800 disabled:opacity-40 rounded text-slate-300"
                  >
                    Previous
                  </button>
                  <button
                    disabled={usersPage.last}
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

        {/* Selected User Detail Drawer */}
        {selectedUserId && selectedUserDetail && (
          <div className="lg:col-span-5 bg-slate-900 border border-slate-800 rounded-xl overflow-hidden shadow-md space-y-4">
            <div className="p-4 bg-slate-950/80 border-b border-slate-800 flex items-start justify-between">
              <div>
                <div className="flex items-center gap-2">
                  <h3 className="font-bold text-white text-base">{selectedUserDetail.name}</h3>
                  <span className={`px-2 py-0.5 rounded text-[10px] font-semibold border ${
                    selectedUserDetail.role === 'ADMIN'
                      ? 'bg-purple-950 text-purple-300 border-purple-800'
                      : 'bg-slate-800 text-slate-300 border-slate-700'
                  }`}>
                    {selectedUserDetail.role}
                  </span>
                </div>
                <div className="text-xs text-slate-400 font-mono mt-0.5">{selectedUserDetail.email}</div>
              </div>

              <button
                onClick={() => setSelectedUserId(null)}
                className="p-1.5 hover:bg-slate-800 text-slate-400 hover:text-white rounded"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <div className="p-4 space-y-4 text-xs">
              {/* Account Overview Cards */}
              <div className="grid grid-cols-2 gap-2.5">
                <div className="p-3 bg-slate-950/50 rounded-lg border border-slate-800">
                  <div className="text-[11px] text-slate-500">Account State</div>
                  <div className="text-sm font-bold mt-0.5">
                    {selectedUserDetail.isActive ? (
                      <span className="text-emerald-400">ACTIVE</span>
                    ) : (
                      <span className="text-rose-400">DISABLED</span>
                    )}
                  </div>
                  <div className="text-[10px] text-slate-500 mt-1">
                    Joined: {new Date(selectedUserDetail.createdAt).toLocaleDateString()}
                  </div>
                </div>

                <div className="p-3 bg-slate-950/50 rounded-lg border border-slate-800">
                  <div className="text-[11px] text-slate-500">Target Career</div>
                  <div className="text-sm font-bold text-white mt-0.5 truncate">
                    {selectedUserDetail.targetCareerTitle || 'None Selected'}
                  </div>
                  <div className="text-[10px] text-indigo-400 mt-1">
                    Roadmaps: {selectedUserDetail.roadmapsCount}
                  </div>
                </div>
              </div>

              {/* Verification & Profile Stats */}
              <div className="p-3 bg-slate-950/40 rounded-lg border border-slate-800 space-y-1.5">
                <div className="flex justify-between text-slate-300">
                  <span>Email Verification:</span>
                  <span className="font-mono font-semibold text-white">
                    {selectedUserDetail.isVerified ? 'Verified' : 'Unverified'}
                  </span>
                </div>
                <div className="flex justify-between text-slate-300">
                  <span>Education / Major:</span>
                  <span className="font-mono font-semibold text-white truncate max-w-[180px]">
                    {selectedUserDetail.majorFieldOfStudy || selectedUserDetail.degreeLevel || selectedUserDetail.education || 'Not set'}
                  </span>
                </div>
                <div className="flex justify-between text-slate-300">
                  <span>Support Tickets Submitted:</span>
                  <span className="font-mono font-semibold text-white">{selectedUserDetail.supportTicketsCount}</span>
                </div>
              </div>

              {/* Account Governance Controls */}
              <div className="pt-3 border-t border-slate-800 space-y-2.5">
                <div className="text-xs font-semibold text-slate-300 uppercase tracking-wider">
                  Administrative Governance
                </div>

                {/* Enable / Disable Button */}
                <button
                  onClick={handleToggleActive}
                  className={`w-full py-2 px-3 rounded-lg text-xs font-medium flex items-center justify-center gap-2 transition border ${
                    selectedUserDetail.isActive
                      ? 'bg-rose-950/30 hover:bg-rose-900/40 text-rose-300 border-rose-900/50'
                      : 'bg-emerald-950/30 hover:bg-emerald-900/40 text-emerald-300 border-emerald-900/50'
                  }`}
                >
                  {selectedUserDetail.isActive ? (
                    <>
                      <UserX className="w-4 h-4" />
                      Disable User Account
                    </>
                  ) : (
                    <>
                      <CheckCircle2 className="w-4 h-4" />
                      Reactivate User Account
                    </>
                  )}
                </button>

                {/* Role Switch */}
                <button
                  onClick={handleToggleRole}
                  className="w-full py-2 px-3 rounded-lg text-xs font-medium bg-slate-800 hover:bg-slate-750 text-slate-200 border border-slate-700 flex items-center justify-center gap-2 transition"
                >
                  <ShieldCheck className="w-4 h-4 text-purple-400" />
                  Change Role to {selectedUserDetail.role === 'ADMIN' ? 'STUDENT' : 'ADMIN'}
                </button>

                {/* Password Reset Trigger */}
                <button
                  onClick={handleTriggerReset}
                  className="w-full py-2 px-3 rounded-lg text-xs font-medium bg-slate-800 hover:bg-slate-750 text-slate-200 border border-slate-700 flex items-center justify-center gap-2 transition"
                >
                  <Key className="w-4 h-4 text-amber-400" />
                  Initiate Secure Password Reset
                </button>
              </div>
            </div>
          </div>
        )}
      </div>

      {/* PASSWORD RESET RESULT MODAL */}
      {resetModalData && (
        <div className="fixed inset-0 z-50 bg-black/70 flex items-center justify-center p-4">
          <div className="bg-slate-900 border border-slate-800 rounded-xl w-full max-w-md p-5 shadow-2xl">
            <div className="flex items-center justify-between pb-3 border-b border-slate-800">
              <h3 className="font-bold text-white text-sm flex items-center gap-2">
                <Key className="w-4 h-4 text-amber-400" />
                Password Reset Initiated
              </h3>
              <button onClick={() => setResetModalData(null)} className="text-slate-400 hover:text-white">
                <X className="w-4 h-4" />
              </button>
            </div>

            <div className="mt-4 space-y-3 text-xs">
              <p className="text-slate-300">
                Password reset workflow initiated for account <strong className="text-white">{resetModalData.email}</strong>.
              </p>

              <div className="bg-emerald-950/50 p-3 rounded-lg border border-emerald-800/80 text-xs text-emerald-300 leading-relaxed">
                <p className="font-semibold">{resetModalData.message || 'Verification instructions dispatched to user inbox.'}</p>
                <p className="text-[11px] text-slate-400 mt-1">
                  In compliance with security standards, one-time codes and temporary recovery tokens are delivered strictly to the user's verified address and are never exposed in administrative views.
                </p>
              </div>

              <p className="text-[11px] text-slate-400 leading-relaxed">
                The user can use the link or code sent to their email to define a new password. Raw passwords and password hashes are never accessible to administrators.
              </p>

              <div className="pt-3 border-t border-slate-800 flex justify-end">
                <button
                  onClick={() => setResetModalData(null)}
                  className="px-4 py-1.5 text-xs font-semibold text-white bg-indigo-600 hover:bg-indigo-500 rounded-lg"
                >
                  Close & Acknowledge
                </button>
              </div>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
