import { ArrowLeft, Trash2, UserPlus } from 'lucide-react';
import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { extractApiError } from '../api/client';
import { membersApi, projectsApi } from '../api/services';
import { useAuth } from '../auth/AuthContext';
import { AlertBanner, LoadingSpinner, RoleBadge } from '../components/Ui';
import type { Project, ProjectMember } from '../types/api';

export function MembersPage() {
  const { projectId } = useParams();
  const numericProjectId = Number(projectId);
  const { user } = useAuth();
  const navigate = useNavigate();

  const [project, setProject] = useState<Project | null>(null);
  const [members, setMembers] = useState<ProjectMember[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const [inviteEmail, setInviteEmail] = useState('');
  const [inviteRole, setInviteRole] = useState<'EDITOR' | 'VIEWER'>('EDITOR');
  const [inviting, setInviting] = useState(false);

  const isOwner = project?.owner.id === user?.id;

  const loadData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [proj, memberList] = await Promise.all([
        projectsApi.getById(numericProjectId),
        membersApi.list(numericProjectId),
      ]);
      setProject(proj);
      setMembers(memberList);
    } catch (err) {
      setError(extractApiError(err, 'Unable to load project team.'));
    } finally {
      setLoading(false);
    }
  }, [numericProjectId]);

  useEffect(() => {
    void loadData();
  }, [loadData]);

  const handleInvite = async (e: FormEvent) => {
    e.preventDefault();
    if (!inviteEmail.trim()) return;
    setInviting(true);
    setError(null);
    setNotice(null);
    try {
      await membersApi.invite(numericProjectId, {
        username: inviteEmail.trim(),
        role: inviteRole,
      });
      setInviteEmail('');
      setNotice('Collaborator invited.');
      await loadData();
    } catch (err) {
      setError(extractApiError(err, 'Failed to invite member.'));
    } finally {
      setInviting(false);
    }
  };

  const handleRoleChange = async (memberId: number, role: 'EDITOR' | 'VIEWER') => {
    setError(null);
    setNotice(null);
    try {
      await membersApi.updateRole(numericProjectId, memberId, role);
      setNotice('Member role updated.');
      await loadData();
    } catch (err) {
      setError(extractApiError(err, 'Failed to update role.'));
    }
  };

  const handleRemove = async (member: ProjectMember) => {
    const isSelf = member.userId === user?.id;
    const msg = isSelf ? 'Leave this project?' : `Remove ${member.name} (${member.username})?`;
    if (!window.confirm(msg)) return;
    setError(null);
    setNotice(null);
    try {
      await membersApi.remove(numericProjectId, member.userId);
      if (isSelf) {
        navigate('/dashboard');
        return;
      }
      setNotice('Member removed.');
      await loadData();
    } catch (err) {
      setError(extractApiError(err, 'Failed to remove member.'));
    }
  };

  if (loading) {
    return <LoadingSpinner label="Loading team members..." />;
  }

  return (
    <div className="mx-auto max-w-4xl space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <Link
            to={`/projects/${numericProjectId}`}
            className="mb-2 inline-flex items-center gap-1.5 text-xs font-medium text-indigo-400 hover:text-indigo-300"
          >
            <ArrowLeft className="h-3.5 w-3.5" />
            Back to {project?.name ?? 'Editor'}
          </Link>
          <h1 className="text-2xl font-bold text-white">Team Collaboration</h1>
          <p className="mt-1 text-sm text-slate-400">
            Manage who can view, edit, and generate code in this project.
          </p>
        </div>
      </div>

      {error && <AlertBanner message={error} onDismiss={() => setError(null)} />}
      {notice && <AlertBanner variant="success" message={notice} onDismiss={() => setNotice(null)} />}

      {isOwner && (
        <form
          onSubmit={handleInvite}
          className="grid gap-3 rounded-2xl border border-slate-800 bg-slate-900/70 p-5 sm:grid-cols-[1fr_140px_auto]"
        >
          <input
            type="email"
            required
            value={inviteEmail}
            onChange={(e) => setInviteEmail(e.target.value)}
            placeholder="teammate@company.com"
            className="rounded-lg border border-slate-700 bg-slate-950 px-3.5 py-2 text-sm text-white placeholder-slate-500 outline-none focus:border-indigo-500"
          />
          <select
            value={inviteRole}
            onChange={(e) => setInviteRole(e.target.value as 'EDITOR' | 'VIEWER')}
            className="rounded-lg border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white outline-none focus:border-indigo-500"
          >
            <option value="EDITOR">EDITOR</option>
            <option value="VIEWER">VIEWER</option>
          </select>
          <button
            type="submit"
            disabled={inviting}
            className="inline-flex items-center justify-center gap-2 rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-500 disabled:opacity-60"
          >
            <UserPlus className="h-4 w-4" />
            {inviting ? 'Inviting...' : 'Invite'}
          </button>
        </form>
      )}

      <div className="overflow-hidden rounded-2xl border border-slate-800 bg-slate-900/60">
        <div className="overflow-x-auto">
          <table className="w-full text-left text-sm">
            <thead className="border-b border-slate-800 bg-slate-900 text-xs tracking-wider text-slate-400 uppercase">
              <tr>
                <th className="px-5 py-3">Member</th>
                <th className="px-5 py-3">Role</th>
                <th className="px-5 py-3">Joined</th>
                <th className="px-5 py-3 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-800/80">
              {members.map((member) => {
                const isSelf = member.userId === user?.id;
                const canRemove = (isOwner && member.projectRole !== 'OWNER') || (!isOwner && isSelf);
                return (
                  <tr key={member.userId} className="hover:bg-slate-800/30">
                    <td className="px-5 py-3.5">
                      <p className="font-medium text-white">
                        {member.name} {isSelf && <span className="text-xs text-slate-500">(you)</span>}
                      </p>
                      <p className="text-xs text-slate-400">{member.username}</p>
                    </td>
                    <td className="px-5 py-3.5">
                      {isOwner && member.projectRole !== 'OWNER' ? (
                        <select
                          value={member.projectRole}
                          onChange={(e) =>
                            void handleRoleChange(member.userId, e.target.value as 'EDITOR' | 'VIEWER')
                          }
                          className="rounded-md border border-slate-700 bg-slate-950 px-2 py-1 text-xs font-medium text-slate-200 outline-none"
                        >
                          <option value="EDITOR">EDITOR</option>
                          <option value="VIEWER">VIEWER</option>
                        </select>
                      ) : (
                        <RoleBadge role={member.projectRole} />
                      )}
                    </td>
                    <td className="px-5 py-3.5 text-xs text-slate-400">
                      {new Date(member.invitedAt).toLocaleDateString()}
                    </td>
                    <td className="px-5 py-3.5 text-right">
                      {canRemove ? (
                        <button
                          type="button"
                          onClick={() => void handleRemove(member)}
                          className="inline-flex items-center gap-1 rounded-md border border-rose-500/30 px-2.5 py-1 text-xs text-rose-300 hover:bg-rose-500/15"
                        >
                          <Trash2 className="h-3.5 w-3.5" />
                          {isSelf ? 'Leave' : 'Remove'}
                        </button>
                      ) : (
                        <span className="text-xs text-slate-600">—</span>
                      )}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
