import {
  ArrowLeft,
  Bot,
  Code2,
  Eye,
  FileCode2,
  FilePlus2,
  Loader2,
  MessageSquarePlus,
  Play,
  RefreshCw,
  Save,
  Send,
  Square,
  Trash2,
  Users,
  Wrench,
} from 'lucide-react';
import { useCallback, useEffect, useMemo, useState, type FormEvent } from 'react';
import { Link, useParams } from 'react-router-dom';
import { extractApiError } from '../api/client';
import { chatApi, filesApi, membersApi, previewApi, projectsApi } from '../api/services';
import { useAuth } from '../auth/AuthContext';
import { AlertBanner, LoadingSpinner, Modal, RoleBadge } from '../components/Ui';
import type {
  ChatMessage,
  ChatSession,
  FileNode,
  Preview,
  Project,
  ProjectRole,
} from '../types/api';

function buildPreviewSrcDoc(fileContents: Record<string, string>): string {
  const indexHtml = fileContents['index.html'];
  if (!indexHtml) {
    return `<!doctype html><html><body style="font-family:system-ui;background:#0f172a;color:#94a3b8;display:grid;place-items:center;height:100vh;margin:0;text-align:center"><div><h2 style="color:#f8fafc;margin-bottom:8px">No index.html yet</h2><p>Send an AI prompt or create <code>index.html</code> to preview your site.</p></div></body></html>`;
  }

  let doc = indexHtml;
  const cssEntries = Object.entries(fileContents).filter(([path]) => path.toLowerCase().endsWith('.css'));
  for (const [path, css] of cssEntries) {
    const escaped = path.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
    const linkPattern = new RegExp(`<link[^>]+href=["'](?:\\.?\\/)?${escaped}["'][^>]*>`, 'i');
    const styleTag = `<style data-file="${path}">\n${css}\n</style>`;
    if (linkPattern.test(doc)) {
      doc = doc.replace(linkPattern, styleTag);
    } else if (path === 'styles.css' && doc.includes('</head>')) {
      doc = doc.replace('</head>', `${styleTag}\n</head>`);
    }
  }
  const jsEntries = Object.entries(fileContents).filter(([path]) => path.toLowerCase().endsWith('.js'));
  for (const [path, js] of jsEntries) {
    const escaped = path.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
    const scriptPattern = new RegExp(`<script[^>]+src=["'](?:\\.?\\/)?${escaped}["'][^>]*>\\s*<\\/script>`, 'i');
    const scriptTag = `<script data-file="${path}">\n${js}\n</script>`;
    if (scriptPattern.test(doc)) {
      doc = doc.replace(scriptPattern, scriptTag);
    } else if (path === 'app.js' && doc.includes('</body>')) {
      doc = doc.replace('</body>', `${scriptTag}\n</body>`);
    }
  }
  return doc;
}

export function ProjectEditorPage() {
  const { projectId } = useParams();
  const numericProjectId = Number(projectId);
  const { user } = useAuth();

  const [project, setProject] = useState<Project | null>(null);
  const [myRole, setMyRole] = useState<ProjectRole>('VIEWER');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const [files, setFiles] = useState<FileNode[]>([]);
  const [selectedPath, setSelectedPath] = useState<string | null>(null);
  const [fileContents, setFileContents] = useState<Record<string, string>>({});
  const [editorText, setEditorText] = useState('');
  const [savingFile, setSavingFile] = useState(false);

  const [sessions, setSessions] = useState<ChatSession[]>([]);
  const [activeSessionId, setActiveSessionId] = useState<number | null>(null);
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [prompt, setPrompt] = useState('');
  const [sendingPrompt, setSendingPrompt] = useState(false);

  const [previews, setPreviews] = useState<Preview[]>([]);
  const [previewBusy, setPreviewBusy] = useState(false);
  const [activePane, setActivePane] = useState<'code' | 'preview'>('code');

  const [newFileOpen, setNewFileOpen] = useState(false);
  const [newFilePath, setNewFilePath] = useState('');
  const [newSessionOpen, setNewSessionOpen] = useState(false);
  const [newSessionTitle, setNewSessionTitle] = useState('');

  const canEdit = myRole === 'OWNER' || myRole === 'EDITOR';
  const isDirty = selectedPath !== null && editorText !== (fileContents[selectedPath] ?? '');
  const runningPreview = previews.find((p) => p.status === 'RUNNING');

  const loadWorkspaceFiles = useCallback(
    async (preferredPath?: string) => {
      const list = await filesApi.list(numericProjectId);
      setFiles(list);

      const contentsMap: Record<string, string> = {};
      await Promise.all(
        list.map(async (node) => {
          try {
            const loaded = await filesApi.read(numericProjectId, node.path);
            contentsMap[node.path] = loaded.content;
          } catch {
            // Skip unreadable file entry
          }
        })
      );
      setFileContents(contentsMap);

      const target =
        preferredPath && list.some((f) => f.path === preferredPath)
          ? preferredPath
          : list.find((f) => f.path === 'index.html')?.path ?? list[0]?.path ?? null;

      setSelectedPath(target);
      setEditorText(target ? contentsMap[target] ?? '' : '');
    },
    [numericProjectId]
  );

  const loadMessages = useCallback(
    async (sessionId: number) => {
      const list = await chatApi.listMessages(numericProjectId, sessionId);
      setMessages(list);
    },
    [numericProjectId]
  );

  const loadAll = useCallback(async () => {
    if (!Number.isFinite(numericProjectId)) {
      setError('Invalid project ID.');
      setLoading(false);
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const proj = await projectsApi.getById(numericProjectId);
      setProject(proj);

      if (proj.owner.id === user?.id) {
        setMyRole('OWNER');
      } else {
        try {
          const members = await membersApi.list(numericProjectId);
          const self = members.find((m) => m.userId === user?.id);
          setMyRole(self?.projectRole ?? 'VIEWER');
        } catch {
          setMyRole('VIEWER');
        }
      }

      await loadWorkspaceFiles();

      try {
        const [sessionList, previewList] = await Promise.all([
          chatApi.listSessions(numericProjectId),
          previewApi.list(numericProjectId),
        ]);
        setSessions(sessionList);
        setPreviews(previewList);
        if (sessionList.length > 0) {
          setActiveSessionId(sessionList[0].id);
          await loadMessages(sessionList[0].id);
        } else {
          setActiveSessionId(null);
          setMessages([]);
        }
      } catch {
        // Non-member reading a public project will only have read access to files
        setSessions([]);
        setPreviews([]);
      }
    } catch (err) {
      setError(extractApiError(err, 'Failed to load project workspace.'));
    } finally {
      setLoading(false);
    }
  }, [loadMessages, loadWorkspaceFiles, numericProjectId, user?.id]);

  useEffect(() => {
    void loadAll();
  }, [loadAll]);

  const selectFile = async (path: string) => {
    setSelectedPath(path);
    if (fileContents[path] !== undefined) {
      setEditorText(fileContents[path]);
      return;
    }
    try {
      const res = await filesApi.read(numericProjectId, path);
      setFileContents((prev) => ({ ...prev, [path]: res.content }));
      setEditorText(res.content);
    } catch (err) {
      setError(extractApiError(err, 'Unable to read file.'));
    }
  };

  const handleSaveFile = useCallback(async () => {
    if (!selectedPath || !canEdit) return;
    setSavingFile(true);
    setError(null);
    setNotice(null);
    try {
      const saved = await filesApi.write(numericProjectId, selectedPath, editorText);
      setFileContents((prev) => ({ ...prev, [saved.path]: saved.content }));
      setNotice(`Saved ${saved.path}`);
      const list = await filesApi.list(numericProjectId);
      setFiles(list);
    } catch (err) {
      setError(extractApiError(err, 'Failed to save file.'));
    } finally {
      setSavingFile(false);
    }
  }, [canEdit, editorText, numericProjectId, selectedPath]);

  const handleCreateFile = async (e: FormEvent) => {
    e.preventDefault();
    const cleaned = newFilePath.trim().replace(/^\/+/, '');
    if (!cleaned) return;
    setError(null);
    try {
      await filesApi.write(numericProjectId, cleaned, '');
      setNewFileOpen(false);
      setNewFilePath('');
      await loadWorkspaceFiles(cleaned);
    } catch (err) {
      setError(extractApiError(err, 'Failed to create file.'));
    }
  };

  const handleDeleteFile = async (path: string) => {
    if (!window.confirm(`Delete "${path}"?`)) return;
    setError(null);
    try {
      await filesApi.remove(numericProjectId, path);
      await loadWorkspaceFiles();
      setNotice(`Deleted ${path}`);
    } catch (err) {
      setError(extractApiError(err, 'Failed to delete file.'));
    }
  };

  const handleCreateSession = async (e: FormEvent) => {
    e.preventDefault();
    if (!newSessionTitle.trim()) return;
    setError(null);
    try {
      const created = await chatApi.createSession(numericProjectId, newSessionTitle.trim());
      setSessions((prev) => [created, ...prev]);
      setActiveSessionId(created.id);
      setMessages([]);
      setNewSessionOpen(false);
      setNewSessionTitle('');
    } catch (err) {
      setError(extractApiError(err, 'Failed to create chat session.'));
    }
  };

  const handleSendPrompt = async (e: FormEvent) => {
    e.preventDefault();
    const text = prompt.trim();
    if (!text || !canEdit) return;
    setSendingPrompt(true);
    setError(null);
    setNotice(null);
    try {
      let sessionId = activeSessionId;
      if (!sessionId) {
        const autoTitle = text.length > 48 ? `${text.slice(0, 48)}...` : text;
        const created = await chatApi.createSession(numericProjectId, autoTitle);
        setSessions((prev) => [created, ...prev]);
        setActiveSessionId(created.id);
        sessionId = created.id;
      }

      const turn = await chatApi.sendMessage(numericProjectId, sessionId, text);
      setMessages((prev) => [...prev, turn.userMessage, turn.assistantMessage]);
      setPrompt('');
      await loadWorkspaceFiles(turn.updatedFiles[0]);
      setActivePane('preview');
      setNotice(`Updated ${turn.updatedFiles.join(', ')}`);
    } catch (err) {
      setError(extractApiError(err, 'AI generation failed.'));
    } finally {
      setSendingPrompt(false);
    }
  };

  const handleStartPreview = async () => {
    setPreviewBusy(true);
    setError(null);
    try {
      const started = await previewApi.start(numericProjectId);
      setPreviews((prev) => [started, ...prev]);
      setActivePane('preview');
      setNotice('Preview instance started.');
    } catch (err) {
      setError(extractApiError(err, 'Unable to start preview.'));
    } finally {
      setPreviewBusy(false);
    }
  };

  const handleStopPreview = async () => {
    if (!runningPreview) return;
    setPreviewBusy(true);
    setError(null);
    try {
      await previewApi.stop(numericProjectId, runningPreview.id);
      const list = await previewApi.list(numericProjectId);
      setPreviews(list);
      setNotice('Preview terminated.');
    } catch (err) {
      setError(extractApiError(err, 'Unable to stop preview.'));
    } finally {
      setPreviewBusy(false);
    }
  };

  const previewSrcDoc = useMemo(() => buildPreviewSrcDoc(fileContents), [fileContents]);

  if (loading) {
    return (
      <div className="flex min-h-screen items-center justify-center bg-slate-950">
        <LoadingSpinner label="Loading workspace..." />
      </div>
    );
  }

  return (
    <div className="flex h-screen flex-col overflow-hidden bg-slate-950 text-slate-100">
      {/* Top IDE Bar */}
      <header className="flex h-14 shrink-0 items-center justify-between gap-3 border-b border-slate-800 bg-slate-900 px-3 sm:px-4">
        <div className="flex min-w-0 items-center gap-3">
          <Link
            to="/dashboard"
            className="inline-flex items-center gap-1.5 rounded-lg border border-slate-700/80 px-2.5 py-1.5 text-xs font-medium text-slate-300 hover:bg-slate-800"
          >
            <ArrowLeft className="h-3.5 w-3.5" />
            <span className="hidden sm:inline">Projects</span>
          </Link>
          <div className="min-w-0">
            <div className="flex items-center gap-2">
              <h1 className="truncate text-sm font-semibold text-white">{project?.name ?? 'Project'}</h1>
              <RoleBadge role={myRole} />
            </div>
          </div>
        </div>

        <div className="flex items-center gap-2">
          <div className="flex rounded-lg border border-slate-700 bg-slate-950 p-0.5">
            <button
              type="button"
              onClick={() => setActivePane('code')}
              className={`inline-flex items-center gap-1.5 rounded-md px-2.5 py-1 text-xs font-medium transition ${
                activePane === 'code' ? 'bg-indigo-600 text-white' : 'text-slate-400 hover:text-white'
              }`}
            >
              <Code2 className="h-3.5 w-3.5" />
              Code
            </button>
            <button
              type="button"
              onClick={() => setActivePane('preview')}
              className={`inline-flex items-center gap-1.5 rounded-md px-2.5 py-1 text-xs font-medium transition ${
                activePane === 'preview' ? 'bg-indigo-600 text-white' : 'text-slate-400 hover:text-white'
              }`}
            >
              <Eye className="h-3.5 w-3.5" />
              Preview
            </button>
          </div>

          {canEdit && (
            runningPreview ? (
              <button
                type="button"
                disabled={previewBusy}
                onClick={handleStopPreview}
                className="inline-flex items-center gap-1.5 rounded-lg border border-rose-500/40 bg-rose-500/15 px-2.5 py-1.5 text-xs font-medium text-rose-200 hover:bg-rose-500/25 disabled:opacity-50"
              >
                <Square className="h-3 w-3 fill-current" />
                Stop Preview
              </button>
            ) : (
              <button
                type="button"
                disabled={previewBusy}
                onClick={handleStartPreview}
                className="inline-flex items-center gap-1.5 rounded-lg border border-emerald-500/40 bg-emerald-500/15 px-2.5 py-1.5 text-xs font-medium text-emerald-200 hover:bg-emerald-500/25 disabled:opacity-50"
              >
                <Play className="h-3 w-3 fill-current" />
                <span className="hidden md:inline">Start Preview</span>
              </button>
            )
          )}

          <Link
            to={`/projects/${numericProjectId}/members`}
            className="inline-flex items-center gap-1.5 rounded-lg border border-slate-700 px-2.5 py-1.5 text-xs font-medium text-slate-300 hover:bg-slate-800"
          >
            <Users className="h-3.5 w-3.5" />
            <span className="hidden md:inline">Team</span>
          </Link>
        </div>
      </header>

      {(error || notice) && (
        <div className="shrink-0 space-y-2 border-b border-slate-800 bg-slate-950 px-4 py-2">
          {error && <AlertBanner message={error} onDismiss={() => setError(null)} />}
          {notice && <AlertBanner variant="success" message={notice} onDismiss={() => setNotice(null)} />}
        </div>
      )}

      {/* Split Workspace */}
      <div className="grid min-h-0 flex-1 grid-cols-1 lg:grid-cols-[360px_1fr]">
        {/* Left: AI Chat Panel */}
        <section className="flex min-h-[260px] flex-col border-b border-slate-800 bg-slate-900/60 lg:min-h-0 lg:border-r lg:border-b-0">
          <div className="flex items-center justify-between border-b border-slate-800 px-3 py-2.5">
            <div className="flex min-w-0 items-center gap-2">
              <Bot className="h-4 w-4 shrink-0 text-indigo-400" />
              <select
                value={activeSessionId ?? ''}
                onChange={async (e) => {
                  const id = Number(e.target.value);
                  setActiveSessionId(id);
                  await loadMessages(id);
                }}
                className="max-w-[200px] truncate rounded-md border border-slate-700 bg-slate-950 px-2 py-1 text-xs text-slate-200 outline-none"
                disabled={sessions.length === 0}
              >
                {sessions.length === 0 ? (
                  <option value="">No chat sessions</option>
                ) : (
                  sessions.map((s) => (
                    <option key={s.id} value={s.id}>
                      {s.title}
                    </option>
                  ))
                )}
              </select>
            </div>
            {canEdit && (
              <button
                type="button"
                onClick={() => setNewSessionOpen(true)}
                className="rounded-md p-1.5 text-slate-400 hover:bg-slate-800 hover:text-white"
                title="New chat session"
              >
                <MessageSquarePlus className="h-4 w-4" />
              </button>
            )}
          </div>

          <div className="flex-1 space-y-3 overflow-y-auto p-3">
            {messages.length === 0 ? (
              <div className="rounded-xl border border-dashed border-slate-700 bg-slate-950/60 p-4 text-center text-xs text-slate-400">
                <p className="font-medium text-slate-200">Describe the website you want to build</p>
                <p className="mt-1">
                  Your prompt calls the backend AI pipeline, updates real project files, and logs token usage.
                </p>
              </div>
            ) : (
              messages.map((msg) => (
                <div
                  key={msg.id}
                  className={`rounded-xl border p-3 text-xs leading-relaxed ${
                    msg.role === 'USER'
                      ? 'ml-6 border-indigo-500/30 bg-indigo-500/15 text-indigo-100'
                      : 'mr-4 border-slate-800 bg-slate-950 text-slate-200'
                  }`}
                >
                  <p className="mb-1 text-[10px] font-semibold tracking-wider uppercase opacity-60">
                    {msg.role}
                  </p>
                  <p className="whitespace-pre-wrap">{msg.content}</p>
                  {msg.toolCalls && msg.toolCalls.length > 0 && (
                    <div className="mt-2 flex flex-wrap gap-1">
                      {msg.toolCalls.map((tc, i) => (
                        <span
                          key={i}
                          className="inline-flex items-center gap-1 rounded bg-slate-800 px-1.5 py-0.5 font-mono text-[10px] text-emerald-300"
                        >
                          <Wrench className="h-2.5 w-2.5" />
                          {String(tc.path ?? tc.tool)}
                        </span>
                      ))}
                    </div>
                  )}
                  {msg.tokensUsed > 0 && (
                    <p className="mt-1.5 text-[10px] text-slate-500">{msg.tokensUsed} tokens</p>
                  )}
                </div>
              ))
            )}
          </div>

          <form onSubmit={handleSendPrompt} className="border-t border-slate-800 p-3">
            <div className="flex gap-2">
              <textarea
                rows={2}
                value={prompt}
                onChange={(e) => setPrompt(e.target.value)}
                disabled={!canEdit || sendingPrompt}
                placeholder={canEdit ? 'Build a modern portfolio landing page...' : 'Read-only access (VIEWER)'}
                className="flex-1 resize-none rounded-lg border border-slate-700 bg-slate-950 px-3 py-2 text-xs text-white placeholder-slate-500 outline-none focus:border-indigo-500 disabled:opacity-50"
              />
              <button
                type="submit"
                disabled={!canEdit || sendingPrompt || !prompt.trim()}
                className="flex h-auto items-center justify-center rounded-lg bg-indigo-600 px-3 text-white transition hover:bg-indigo-500 disabled:opacity-50"
                title="Send prompt"
              >
                {sendingPrompt ? <Loader2 className="h-4 w-4 animate-spin" /> : <Send className="h-4 w-4" />}
              </button>
            </div>
          </form>
        </section>

        {/* Right: Code Explorer/Editor OR Live Preview */}
        {activePane === 'code' ? (
          <section className="grid min-h-0 flex-1 grid-cols-1 md:grid-cols-[230px_1fr]">
            {/* File Explorer */}
            <aside className="flex min-h-0 flex-col border-b border-slate-800 bg-slate-950/80 md:border-r md:border-b-0">
              <div className="flex items-center justify-between border-b border-slate-800 px-3 py-2.5">
                <span className="text-xs font-semibold tracking-wider text-slate-400 uppercase">Files</span>
                <div className="flex items-center gap-1">
                  <button
                    type="button"
                    onClick={() => void loadWorkspaceFiles(selectedPath ?? undefined)}
                    className="rounded p-1 text-slate-400 hover:bg-slate-800 hover:text-white"
                    title="Refresh files"
                  >
                    <RefreshCw className="h-3.5 w-3.5" />
                  </button>
                  {canEdit && (
                    <button
                      type="button"
                      onClick={() => setNewFileOpen(true)}
                      className="rounded p-1 text-slate-400 hover:bg-slate-800 hover:text-white"
                      title="New file"
                    >
                      <FilePlus2 className="h-3.5 w-3.5" />
                    </button>
                  )}
                </div>
              </div>

              <div className="flex-1 space-y-0.5 overflow-y-auto p-2">
                {files.length === 0 ? (
                  <p className="px-2 py-4 text-center text-xs text-slate-500">No files yet.</p>
                ) : (
                  files.map((node) => (
                    <div
                      key={node.path}
                      className={`group flex items-center justify-between rounded-lg px-2 py-1.5 text-xs ${
                        selectedPath === node.path
                          ? 'bg-indigo-500/20 text-indigo-200'
                          : 'text-slate-300 hover:bg-slate-800/70'
                      }`}
                    >
                      <button
                        type="button"
                        onClick={() => void selectFile(node.path)}
                        className="flex min-w-0 flex-1 items-center gap-2 text-left"
                      >
                        <FileCode2 className="h-3.5 w-3.5 shrink-0 opacity-75" />
                        <span className="truncate font-mono">{node.path}</span>
                      </button>
                      {canEdit && (
                        <button
                          type="button"
                          onClick={() => void handleDeleteFile(node.path)}
                          className="ml-1 hidden rounded p-0.5 text-slate-500 hover:text-rose-400 group-hover:block"
                          title="Delete file"
                        >
                          <Trash2 className="h-3 w-3" />
                        </button>
                      )}
                    </div>
                  ))
                )}
              </div>
            </aside>

            {/* Code Editor */}
            <div className="flex min-h-0 flex-col bg-slate-950">
              <div className="flex h-10 shrink-0 items-center justify-between border-b border-slate-800 px-3">
                <span className="truncate font-mono text-xs text-slate-300">
                  {selectedPath ? `${selectedPath}${isDirty ? ' •' : ''}` : 'Select or create a file'}
                </span>
                {selectedPath && canEdit && (
                  <button
                    type="button"
                    disabled={savingFile || !isDirty}
                    onClick={() => void handleSaveFile()}
                    className="inline-flex items-center gap-1.5 rounded-md bg-indigo-600 px-2.5 py-1 text-xs font-medium text-white hover:bg-indigo-500 disabled:opacity-50"
                  >
                    {savingFile ? <Loader2 className="h-3 w-3 animate-spin" /> : <Save className="h-3 w-3" />}
                    Save
                  </button>
                )}
              </div>
              <textarea
                value={editorText}
                onChange={(e) => setEditorText(e.target.value)}
                onKeyDown={(e) => {
                  if ((e.metaKey || e.ctrlKey) && e.key.toLowerCase() === 's') {
                    e.preventDefault();
                    void handleSaveFile();
                  }
                }}
                readOnly={!canEdit || !selectedPath}
                spellCheck={false}
                placeholder={selectedPath ? 'Empty file' : 'Create a file or send an AI prompt to get started.'}
                className="flex-1 resize-none bg-slate-950 p-4 font-mono text-xs leading-6 text-slate-100 outline-none"
              />
            </div>
          </section>
        ) : (
          <section className="flex min-h-0 flex-1 flex-col bg-slate-900">
            <div className="flex h-10 shrink-0 items-center justify-between border-b border-slate-800 bg-slate-950 px-3 text-xs text-slate-400">
              <span className="truncate font-mono">
                {runningPreview ? `LIVE • ${runningPreview.previewUrl}` : 'Sandboxed Live Preview (from project files)'}
              </span>
              <span
                className={`rounded-full px-2 py-0.5 text-[10px] font-semibold ${
                  runningPreview ? 'bg-emerald-500/20 text-emerald-300' : 'bg-slate-800 text-slate-400'
                }`}
              >
                {runningPreview ? 'RUNNING' : 'IDLE'}
              </span>
            </div>
            <iframe
              title="Project Live Preview"
              sandbox="allow-scripts"
              srcDoc={previewSrcDoc}
              className="flex-1 bg-white"
            />
          </section>
        )}
      </div>

      {/* New File Modal */}
      <Modal open={newFileOpen} title="Create File" onClose={() => setNewFileOpen(false)}>
        <form onSubmit={handleCreateFile} className="space-y-4">
          <div>
            <label className="mb-1.5 block text-xs font-medium text-slate-300">Relative file path</label>
            <input
              type="text"
              required
              value={newFilePath}
              onChange={(e) => setNewFilePath(e.target.value)}
              placeholder="src/components/Hero.html"
              className="w-full rounded-lg border border-slate-700 bg-slate-950 px-3.5 py-2 font-mono text-sm text-white outline-none focus:border-indigo-500"
            />
          </div>
          <div className="flex justify-end gap-2">
            <button
              type="button"
              onClick={() => setNewFileOpen(false)}
              className="rounded-lg border border-slate-700 px-4 py-2 text-sm text-slate-300"
            >
              Cancel
            </button>
            <button type="submit" className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white">
              Create
            </button>
          </div>
        </form>
      </Modal>

      {/* New Chat Session Modal */}
      <Modal open={newSessionOpen} title="New Chat Session" onClose={() => setNewSessionOpen(false)}>
        <form onSubmit={handleCreateSession} className="space-y-4">
          <div>
            <label className="mb-1.5 block text-xs font-medium text-slate-300">Session title</label>
            <input
              type="text"
              required
              maxLength={200}
              value={newSessionTitle}
              onChange={(e) => setNewSessionTitle(e.target.value)}
              placeholder="Pricing section redesign"
              className="w-full rounded-lg border border-slate-700 bg-slate-950 px-3.5 py-2 text-sm text-white outline-none focus:border-indigo-500"
            />
          </div>
          <div className="flex justify-end gap-2">
            <button
              type="button"
              onClick={() => setNewSessionOpen(false)}
              className="rounded-lg border border-slate-700 px-4 py-2 text-sm text-slate-300"
            >
              Cancel
            </button>
            <button type="submit" className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white">
              Create
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
