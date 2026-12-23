import {
  Clock,
  Code2,
  FolderPlus,
  Globe,
  Lock,
  Pencil,
  Plus,
  Search,
  Trash2,
  Users,
} from 'lucide-react';
import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { extractApiError } from '../api/client';
import { projectsApi } from '../api/services';
import { AlertBanner, LoadingSpinner, Modal } from '../components/Ui';
import type { ProjectSummary } from '../types/api';

export function DashboardPage() {
  const [projects, setProjects] = useState<ProjectSummary[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [query, setQuery] = useState('');

  const [createOpen, setCreateOpen] = useState(false);
  const [newName, setNewName] = useState('');
  const [newPublic, setNewPublic] = useState(false);
  const [saving, setSaving] = useState(false);

  const [editing, setEditing] = useState<ProjectSummary | null>(null);
  const [editName, setEditName] = useState('');
  const [editPublic, setEditPublic] = useState(false);

  const loadProjects = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await projectsApi.list();
      setProjects(data);
    } catch (err) {
      setError(extractApiError(err, 'Failed to load projects.'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadProjects();
  }, [loadProjects]);

  const handleCreate = async (e: FormEvent) => {
    e.preventDefault();
    if (!newName.trim()) return;
    setSaving(true);
    setError(null);
    try {
      await projectsApi.create({ name: newName.trim(), isPublic: newPublic });
      setCreateOpen(false);
      setNewName('');
      setNewPublic(false);
      await loadProjects();
    } catch (err) {
      setError(extractApiError(err, 'Failed to create project.'));
    } finally {
      setSaving(false);
    }
  };

  const handleUpdate = async (e: FormEvent) => {
    e.preventDefault();
    if (!editing || !editName.trim()) return;
    setSaving(true);
    setError(null);
    try {
      await projectsApi.update(editing.id, { name: editName.trim(), isPublic: editPublic });
      setEditing(null);
      await loadProjects();
    } catch (err) {
      setError(extractApiError(err, 'Failed to update project.'));
    } finally {
      setSaving(false);
    }
  };

  const handleDelete = async (project: ProjectSummary) => {
    if (!window.confirm(`Soft-delete project "${project.name}"?`)) return;
    setError(null);
    try {
      await projectsApi.remove(project.id);
      await loadProjects();
    } catch (err) {
      setError(extractApiError(err, 'Only the project owner can delete this project.'));
    }
  };

  const filtered = projects.filter((p) => p.name.toLowerCase().includes(query.trim().toLowerCase()));

  return (
    <div className="mx-auto max-w-6xl space-y-6">
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-white">Your Projects</h1>
          <p className="mt-1 text-sm text-slate-400">
            Create a workspace, generate code with AI, and collaborate with your team.
          </p>
        </div>
        <button
          type="button"
          onClick={() => setCreateOpen(true)}
          className="inline-flex items-center justify-center gap-2 rounded-lg bg-indigo-600 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-indigo-500"
        >
          <Plus className="h-4 w-4" />
          New Project
        </button>
      </div>

      {error && <AlertBanner message={error} onDismiss={() => setError(null)} />}

      <div className="relative">
        <Search className="pointer-events-none absolute top-1/2 left-3.5 h-4 w-4 -translate-y-1/2 text-slate-500" />
        <input
          type="text"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          placeholder="Search projects..."
          className="w-full rounded-xl border border-slate-800 bg-slate-900 py-2.5 pr-4 pl-10 text-sm text-white placeholder-slate-500 outline-none transition focus:border-indigo-500"
        />
      </div>

      {loading ? (
        <LoadingSpinner label="Loading projects..." />
      ) : filtered.length === 0 ? (
        <div className="flex flex-col items-center justify-center rounded-2xl border border-dashed border-slate-800 bg-slate-900/40 px-6 py-16 text-center">
          <FolderPlus className="mb-3 h-10 w-10 text-slate-600" />
          <h2 className="text-base font-semibold text-white">
            {projects.length === 0 ? 'No projects yet' : 'No matching projects'}
          </h2>
          <p className="mt-1 max-w-sm text-sm text-slate-400">
            {projects.length === 0
              ? 'Launch your first AI website project to start generating HTML, CSS, and JavaScript.'
              : 'Try a different search term.'}
          </p>
          {projects.length === 0 && (
            <button
              type="button"
              onClick={() => setCreateOpen(true)}
              className="mt-5 inline-flex items-center gap-2 rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-500"
            >
              <Plus className="h-4 w-4" />
              Create first project
            </button>
          )}
        </div>
      ) : (
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {filtered.map((project) => (
            <div
              key={project.id}
              className="group flex flex-col justify-between rounded-2xl border border-slate-800/90 bg-slate-900/70 p-5 transition hover:border-indigo-500/50 hover:bg-slate-900"
            >
              <div>
                <div className="mb-3 flex items-start justify-between gap-2">
                  <Link
                    to={`/projects/${project.id}`}
                    className="truncate text-base font-semibold text-white transition group-hover:text-indigo-300"
                  >
                    {project.name}
                  </Link>
                  <span
                    className={`inline-flex shrink-0 items-center gap-1 rounded-full border px-2 py-0.5 text-[11px] font-medium ${
                      project.isPublic
                        ? 'border-emerald-500/30 bg-emerald-500/10 text-emerald-300'
                        : 'border-slate-700 bg-slate-800 text-slate-400'
                    }`}
                  >
                    {project.isPublic ? <Globe className="h-3 w-3" /> : <Lock className="h-3 w-3" />}
                    {project.isPublic ? 'Public' : 'Private'}
                  </span>
                </div>
                <p className="flex items-center gap-1.5 text-xs text-slate-500">
                  <Clock className="h-3.5 w-3.5" />
                  Updated {new Date(project.updatedAt).toLocaleString()}
                </p>
              </div>

              <div className="mt-5 flex items-center justify-between border-t border-slate-800/80 pt-3.5">
                <div className="flex items-center gap-2">
                  <Link
                    to={`/projects/${project.id}`}
                    className="inline-flex items-center gap-1.5 rounded-lg bg-indigo-500/15 px-3 py-1.5 text-xs font-medium text-indigo-300 transition hover:bg-indigo-500/25"
                  >
                    <Code2 className="h-3.5 w-3.5" />
                    Open Editor
                  </Link>
                  <Link
                    to={`/projects/${project.id}/members`}
                    className="inline-flex items-center gap-1.5 rounded-lg border border-slate-700 px-2.5 py-1.5 text-xs font-medium text-slate-300 transition hover:bg-slate-800"
                    title="Manage team members"
                  >
                    <Users className="h-3.5 w-3.5" />
                  </Link>
                </div>
                <div className="flex items-center gap-1">
                  <button
                    type="button"
                    onClick={() => {
                      setEditing(project);
                      setEditName(project.name);
                      setEditPublic(project.isPublic);
                    }}
                    className="rounded-lg p-1.5 text-slate-400 transition hover:bg-slate-800 hover:text-white"
                    title="Rename project"
                  >
                    <Pencil className="h-3.5 w-3.5" />
                  </button>
                  <button
                    type="button"
                    onClick={() => void handleDelete(project)}
                    className="rounded-lg p-1.5 text-slate-400 transition hover:bg-rose-500/15 hover:text-rose-300"
                    title="Delete project"
                  >
                    <Trash2 className="h-3.5 w-3.5" />
                  </button>
                </div>
              </div>
            </div>
          ))}
        </div>
      )}

      {/* Create Modal */}
      <Modal open={createOpen} title="Create New Project" onClose={() => setCreateOpen(false)}>
        <form onSubmit={handleCreate} className="space-y-4">
          <div>
            <label className="mb-1.5 block text-xs font-medium text-slate-300">Project name</label>
            <input
              type="text"
              required
              maxLength={120}
              value={newName}
              onChange={(e) => setNewName(e.target.value)}
              placeholder="SaaS Landing Page"
              className="w-full rounded-lg border border-slate-700 bg-slate-950 px-3.5 py-2 text-sm text-white outline-none focus:border-indigo-500"
            />
          </div>
          <label className="flex cursor-pointer items-center gap-2.5 text-sm text-slate-300">
            <input
              type="checkbox"
              checked={newPublic}
              onChange={(e) => setNewPublic(e.target.checked)}
              className="h-4 w-4 rounded border-slate-600 bg-slate-950 accent-indigo-600"
            />
            Allow public read access to project files
          </label>
          <div className="flex justify-end gap-2 pt-2">
            <button
              type="button"
              onClick={() => setCreateOpen(false)}
              className="rounded-lg border border-slate-700 px-4 py-2 text-sm text-slate-300 hover:bg-slate-800"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={saving}
              className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-500 disabled:opacity-60"
            >
              {saving ? 'Creating...' : 'Create'}
            </button>
          </div>
        </form>
      </Modal>

      {/* Edit Modal */}
      <Modal open={Boolean(editing)} title="Update Project" onClose={() => setEditing(null)}>
        <form onSubmit={handleUpdate} className="space-y-4">
          <div>
            <label className="mb-1.5 block text-xs font-medium text-slate-300">Project name</label>
            <input
              type="text"
              required
              maxLength={120}
              value={editName}
              onChange={(e) => setEditName(e.target.value)}
              className="w-full rounded-lg border border-slate-700 bg-slate-950 px-3.5 py-2 text-sm text-white outline-none focus:border-indigo-500"
            />
          </div>
          <label className="flex cursor-pointer items-center gap-2.5 text-sm text-slate-300">
            <input
              type="checkbox"
              checked={editPublic}
              onChange={(e) => setEditPublic(e.target.checked)}
              className="h-4 w-4 rounded border-slate-600 bg-slate-950 accent-indigo-600"
            />
            Public read access
          </label>
          <div className="flex justify-end gap-2 pt-2">
            <button
              type="button"
              onClick={() => setEditing(null)}
              className="rounded-lg border border-slate-700 px-4 py-2 text-sm text-slate-300 hover:bg-slate-800"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={saving}
              className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-500 disabled:opacity-60"
            >
              {saving ? 'Saving...' : 'Save changes'}
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
