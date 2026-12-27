import { useEffect, useState, type FormEvent } from 'react';
import {
  BookOpen,
  FileText,
  Layers,
  MessageSquare,
  Plus,
  Send,
  ShieldCheck,
  Sparkles,
  Trash2,
  Upload,
} from 'lucide-react';
import { api } from './api';
import type {
  AuthUser,
  ChatMessage,
  ChunkItem,
  Citation,
  DocumentSummary,
  ProviderStatus,
  SessionSummary,
} from './types';

const DEMO_USERS = [
  { label: 'Banking Analyst (tenant-banking)', user: 'analyst', pass: 'analyst123' },
  { label: 'Platform Engineer (tenant-engineering)', user: 'engineer', pass: 'engineer123' },
];

export default function App() {
  const [auth, setAuth] = useState<AuthUser | null>(null);
  const [providers, setProviders] = useState<ProviderStatus | null>(null);
  const [docs, setDocs] = useState<DocumentSummary[]>([]);
  const [sessions, setSessions] = useState<SessionSummary[]>([]);
  const [activeSessionId, setActiveSessionId] = useState<string | undefined>();
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [question, setQuestion] = useState('');
  const [providerChoice, setProviderChoice] = useState<'AUTO' | 'GEMINI' | 'CLAUDE'>('AUTO');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const [selectedCitation, setSelectedCitation] = useState<Citation | null>(null);
  const [inspectedDoc, setInspectedDoc] = useState<{ doc: DocumentSummary; chunks: ChunkItem[] } | null>(null);
  const [showTextModal, setShowTextModal] = useState(false);
  const [newTitle, setNewTitle] = useState('');
  const [newContent, setNewContent] = useState('');

  useEffect(() => {
    api.providerStatus().then(setProviders).catch(() => {});
    signIn('analyst', 'analyst123');
  }, []);

  const signIn = async (username: string, password: string) => {
    try {
      setError(null);
      const user = await api.login(username, password);
      setAuth(user);
      setActiveSessionId(undefined);
      setMessages([]);
      setSelectedCitation(null);
      const [docList, sessList] = await Promise.all([
        api.listDocuments(user.token),
        api.listSessions(user.token),
      ]);
      setDocs(docList);
      setSessions(sessList);
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Login failed');
    }
  };

  const refreshWorkspace = async (token: string) => {
    const [docList, sessList] = await Promise.all([
      api.listDocuments(token),
      api.listSessions(token),
    ]);
    setDocs(docList);
    setSessions(sessList);
  };

  const handleAsk = async (e: FormEvent) => {
    e.preventDefault();
    if (!auth || !question.trim() || busy) return;
    const q = question.trim();
    setQuestion('');
    setBusy(true);
    setError(null);
    setMessages((prev) => [...prev, { id: `u-${Date.now()}`, role: 'USER', content: q }]);

    try {
      const res = await api.ask(auth.token, q, providerChoice, activeSessionId);
      setActiveSessionId(res.sessionId);
      setMessages((prev) => [
        ...prev,
        {
          id: `a-${Date.now()}`,
          role: 'ASSISTANT',
          content: res.answer,
          providerUsed: res.providerUsed,
          citations: res.citations ?? [],
        },
      ]);
      if (res.citations && res.citations.length > 0) {
        setSelectedCitation(res.citations[0]);
      }
      await refreshWorkspace(auth.token);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Query failed');
    } finally {
      setBusy(false);
    }
  };

  const handleUpload = async (file: File | undefined) => {
    if (!auth || !file) return;
    setBusy(true);
    setError(null);
    try {
      await api.uploadFile(auth.token, file);
      await refreshWorkspace(auth.token);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Upload failed');
    } finally {
      setBusy(false);
    }
  };

  const handleIngestText = async (e: FormEvent) => {
    e.preventDefault();
    if (!auth || !newTitle.trim() || !newContent.trim()) return;
    setBusy(true);
    setError(null);
    try {
      await api.ingestText(auth.token, newTitle, newContent);
      setNewTitle('');
      setNewContent('');
      setShowTextModal(false);
      await refreshWorkspace(auth.token);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Ingestion failed');
    } finally {
      setBusy(false);
    }
  };

  const openSession = async (sessionId: string) => {
    if (!auth) return;
    setActiveSessionId(sessionId);
    const msgs = await api.listMessages(auth.token, sessionId);
    setMessages(msgs);
  };

  const inspectDoc = async (doc: DocumentSummary) => {
    if (!auth) return;
    const chunks = await api.listChunks(auth.token, doc.id);
    setInspectedDoc({ doc, chunks });
  };

  const removeDoc = async (docId: string) => {
    if (!auth) return;
    await api.deleteDocument(auth.token, docId);
    await refreshWorkspace(auth.token);
  };

  return (
    <div className="min-h-screen bg-slate-950 text-slate-100 flex flex-col">
      {/* Header */}
      <header className="border-b border-slate-800 bg-slate-900/80 px-5 py-3 flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-3">
          <div className="h-9 w-9 rounded-xl bg-blue-600/20 border border-blue-500/40 flex items-center justify-center text-blue-400">
            <BookOpen className="h-5 w-5" />
          </div>
          <div>
            <h1 className="text-sm font-bold tracking-tight text-white">
              Enterprise AI Knowledge Assistant
            </h1>
            <p className="text-xs text-slate-400">
              Spring Boot 3 + PDFBox + Tenant-Isolated Vector Search + Gemini/Claude RAG
            </p>
          </div>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          {providers && (
            <span className="inline-flex items-center gap-1.5 rounded-full border border-slate-700 bg-slate-950 px-3 py-1 text-xs text-slate-300">
              <Sparkles className="h-3.5 w-3.5 text-violet-400" />
              {providers.activeFallbackMode}
            </span>
          )}
          <select
            aria-label="Switch demo tenant"
            value={auth?.username ?? 'analyst'}
            onChange={(e) => {
              const target = DEMO_USERS.find((u) => u.user === e.target.value);
              if (target) signIn(target.user, target.pass);
            }}
            className="rounded-lg border border-slate-700 bg-slate-950 px-3 py-1.5 text-xs text-slate-200"
          >
            {DEMO_USERS.map((u) => (
              <option key={u.user} value={u.user}>
                {u.label}
              </option>
            ))}
          </select>
        </div>
      </header>

      {error && (
        <div className="bg-rose-950/70 border-b border-rose-800 px-5 py-2 text-xs text-rose-200">
          {error}
        </div>
      )}

      {/* Main 3-Column Workspace */}
      <div className="flex-1 grid grid-cols-1 lg:grid-cols-12">
        {/* Left: Knowledge Base & Sessions */}
        <aside className="lg:col-span-3 border-r border-slate-800 bg-slate-900/40 p-4 flex flex-col gap-5">
          <div>
            <div className="flex items-center justify-between mb-2">
              <h2 className="text-xs font-semibold uppercase tracking-wider text-slate-400 flex items-center gap-1.5">
                <Layers className="h-3.5 w-3.5 text-blue-400" />
                Tenant Docs ({auth?.tenantId})
              </h2>
              <div className="flex gap-1">
                <label className="cursor-pointer rounded-md border border-slate-700 bg-slate-800 px-2 py-1 text-[11px] hover:border-blue-500 flex items-center gap-1">
                  <Upload className="h-3 w-3" /> PDF/TXT
                  <input
                    type="file"
                    accept=".pdf,.txt,.md"
                    className="hidden"
                    onChange={(e) => handleUpload(e.target.files?.[0])}
                  />
                </label>
                <button
                  type="button"
                  onClick={() => setShowTextModal(true)}
                  className="rounded-md border border-slate-700 bg-slate-800 px-2 py-1 text-[11px] hover:border-blue-500 flex items-center gap-1"
                >
                  <Plus className="h-3 w-3" /> SOP
                </button>
              </div>
            </div>

            <div className="space-y-2 max-h-64 overflow-y-auto">
              {docs.map((doc) => (
                <div
                  key={doc.id}
                  className="rounded-lg border border-slate-800 bg-slate-950/80 p-2.5 text-xs"
                >
                  <div className="flex items-start justify-between gap-2">
                    <button
                      type="button"
                      onClick={() => inspectDoc(doc)}
                      className="text-left font-medium text-slate-200 hover:text-blue-400 flex items-center gap-1.5"
                    >
                      <FileText className="h-3.5 w-3.5 shrink-0 text-blue-400" />
                      <span className="line-clamp-2">{doc.title}</span>
                    </button>
                    <button
                      type="button"
                      onClick={() => removeDoc(doc.id)}
                      className="text-slate-500 hover:text-rose-400"
                      title="Delete document"
                    >
                      <Trash2 className="h-3.5 w-3.5" />
                    </button>
                  </div>
                  <p className="mt-1 text-[11px] text-slate-500">
                    {doc.chunkCount} chunks · {doc.filename}
                  </p>
                </div>
              ))}
            </div>
          </div>

          <div>
            <div className="flex items-center justify-between mb-2">
              <h2 className="text-xs font-semibold uppercase tracking-wider text-slate-400 flex items-center gap-1.5">
                <MessageSquare className="h-3.5 w-3.5 text-violet-400" />
                Conversations
              </h2>
              <button
                type="button"
                onClick={() => {
                  setActiveSessionId(undefined);
                  setMessages([]);
                }}
                className="text-[11px] text-blue-400 hover:underline"
              >
                New Chat
              </button>
            </div>
            <div className="space-y-1.5 max-h-56 overflow-y-auto">
              {sessions.map((s) => (
                <button
                  key={s.id}
                  type="button"
                  onClick={() => openSession(s.id)}
                  className={`w-full text-left rounded-lg px-2.5 py-2 text-xs border transition ${
                    activeSessionId === s.id
                      ? 'border-blue-500/60 bg-blue-950/40 text-white'
                      : 'border-slate-800 bg-slate-950/60 text-slate-300 hover:border-slate-700'
                  }`}
                >
                  <div className="truncate font-medium">{s.title}</div>
                </button>
              ))}
            </div>
          </div>
        </aside>

        {/* Center: Grounded Q&A */}
        <main className="lg:col-span-6 flex flex-col justify-between p-5">
          <div className="space-y-4 overflow-y-auto max-h-[70vh] pr-1">
            {messages.length === 0 && (
              <div className="rounded-2xl border border-slate-800 bg-slate-900/50 p-6">
                <div className="flex items-center gap-2 text-sm font-semibold text-white">
                  <ShieldCheck className="h-4 w-4 text-emerald-400" />
                  Grounded RAG with Tenant Access Control
                </div>
                <p className="mt-2 text-xs leading-relaxed text-slate-300">
                  Ask questions against your active tenant&apos;s indexed PDFs and SOPs. Every answer links directly to page-level citations, or safely abstains when context is missing.
                </p>
                <div className="mt-4 flex flex-wrap gap-2">
                  {(auth?.tenantId === 'tenant-banking'
                    ? [
                        'What is the cooling period for new beneficiaries?',
                        'How do AANI QR and SADAD compliance checks work?',
                      ]
                    : [
                        'How does the Kafka Outbox pattern prevent dual writes?',
                        'What guards public gateway endpoints?',
                      ]
                  ).map((prompt) => (
                    <button
                      key={prompt}
                      type="button"
                      onClick={() => setQuestion(prompt)}
                      className="rounded-lg border border-slate-700 bg-slate-950 px-3 py-1.5 text-xs text-slate-300 hover:border-blue-500"
                    >
                      {prompt}
                    </button>
                  ))}
                </div>
              </div>
            )}

            {messages.map((m) => (
              <div
                key={m.id}
                className={`rounded-2xl p-4 text-sm ${
                  m.role === 'USER'
                    ? 'ml-8 bg-blue-600/20 border border-blue-500/30 text-slate-100'
                    : 'mr-4 bg-slate-900 border border-slate-800 text-slate-200'
                }`}
              >
                <div className="flex items-center justify-between text-[11px] text-slate-400 mb-1.5">
                  <span className="font-semibold">{m.role === 'USER' ? 'You' : 'Assistant'}</span>
                  {m.providerUsed && <span className="font-mono">{m.providerUsed}</span>}
                </div>
                <div className="whitespace-pre-wrap leading-relaxed text-xs sm:text-sm">
                  {m.content}
                </div>
                {m.citations && m.citations.length > 0 && (
                  <div className="mt-3 flex flex-wrap gap-1.5 border-t border-slate-800 pt-2.5">
                    {m.citations.map((c) => (
                      <button
                        key={`${c.documentId}-${c.chunkIndex}`}
                        type="button"
                        onClick={() => setSelectedCitation(c)}
                        className={`rounded-full px-2.5 py-1 text-[11px] font-mono border transition ${
                          selectedCitation?.chunkIndex === c.chunkIndex &&
                          selectedCitation?.documentId === c.documentId
                            ? 'border-blue-400 bg-blue-500/20 text-blue-200'
                            : 'border-slate-700 bg-slate-950 text-slate-300 hover:border-blue-500'
                        }`}
                      >
                        [{c.index}] {c.documentTitle} · p.{c.pageNumber} ({c.similarityScore})
                      </button>
                    ))}
                  </div>
                )}
              </div>
            ))}
          </div>

          <form onSubmit={handleAsk} className="mt-4 flex gap-2 border-t border-slate-800 pt-4">
            <select
              value={providerChoice}
              onChange={(e) => setProviderChoice(e.target.value as 'AUTO' | 'GEMINI' | 'CLAUDE')}
              className="rounded-xl border border-slate-700 bg-slate-900 px-3 py-2 text-xs text-slate-200"
            >
              <option value="AUTO">Auto Router</option>
              <option value="GEMINI">Gemini</option>
              <option value="CLAUDE">Claude</option>
            </select>
            <input
              value={question}
              onChange={(e) => setQuestion(e.target.value)}
              placeholder="Ask a grounded question across tenant documents..."
              className="flex-1 rounded-xl border border-slate-700 bg-slate-900 px-4 py-2 text-sm text-white placeholder-slate-500 focus:outline-none focus:border-blue-500"
            />
            <button
              type="submit"
              disabled={busy || !question.trim()}
              className="rounded-xl bg-blue-600 px-4 py-2 text-xs font-semibold text-white hover:bg-blue-500 disabled:opacity-50 flex items-center gap-1.5"
            >
              <Send className="h-3.5 w-3.5" /> Ask
            </button>
          </form>
        </main>

        {/* Right: Citation & Chunk Evidence Inspector */}
        <aside className="lg:col-span-3 border-l border-slate-800 bg-slate-900/40 p-4">
          <h2 className="text-xs font-semibold uppercase tracking-wider text-slate-400 mb-3">
            Source Citation Inspector
          </h2>
          {selectedCitation ? (
            <div className="rounded-xl border border-blue-500/30 bg-slate-950 p-4 text-xs space-y-2">
              <div className="font-semibold text-blue-300">
                [{selectedCitation.index}] {selectedCitation.documentTitle}
              </div>
              <div className="font-mono text-[11px] text-slate-400">
                Page {selectedCitation.pageNumber} · Chunk #{selectedCitation.chunkIndex} · Similarity {selectedCitation.similarityScore}
              </div>
              <p className="leading-relaxed text-slate-200 border-t border-slate-800 pt-2">
                {selectedCitation.excerpt}
              </p>
            </div>
          ) : (
            <p className="text-xs text-slate-500">
              Click any citation badge in an assistant response to inspect the exact retrieved source chunk and similarity score.
            </p>
          )}

          {inspectedDoc && (
            <div className="mt-5 border-t border-slate-800 pt-4">
              <div className="flex items-center justify-between mb-2">
                <span className="text-xs font-semibold text-slate-200 truncate">
                  Chunks: {inspectedDoc.doc.title}
                </span>
                <button
                  type="button"
                  onClick={() => setInspectedDoc(null)}
                  className="text-[11px] text-slate-400 hover:text-white"
                >
                  Close
                </button>
              </div>
              <div className="space-y-2 max-h-72 overflow-y-auto">
                {inspectedDoc.chunks.map((c) => (
                  <div key={c.id} className="rounded-lg border border-slate-800 bg-slate-950 p-2.5 text-[11px]">
                    <div className="font-mono text-slate-400 mb-1">
                      Page {c.pageNumber} · Chunk #{c.chunkIndex}
                    </div>
                    <p className="text-slate-300">{c.content}</p>
                  </div>
                ))}
              </div>
            </div>
          )}
        </aside>
      </div>

      {showTextModal && (
        <div className="fixed inset-0 bg-black/70 flex items-center justify-center p-4 z-50">
          <form
            onSubmit={handleIngestText}
            className="w-full max-w-lg rounded-2xl border border-slate-700 bg-slate-900 p-5 space-y-3"
          >
            <h3 className="text-sm font-semibold text-white">Ingest Enterprise SOP / Document</h3>
            <input
              value={newTitle}
              onChange={(e) => setNewTitle(e.target.value)}
              placeholder="Document Title"
              className="w-full rounded-lg border border-slate-700 bg-slate-950 px-3 py-2 text-xs text-white"
              required
            />
            <textarea
              rows={6}
              value={newContent}
              onChange={(e) => setNewContent(e.target.value)}
              placeholder="Paste regulatory mandate, runbook, or engineering guide..."
              className="w-full rounded-lg border border-slate-700 bg-slate-950 px-3 py-2 text-xs text-white"
              required
            />
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setShowTextModal(false)}
                className="rounded-lg border border-slate-700 px-3 py-1.5 text-xs text-slate-300"
              >
                Cancel
              </button>
              <button
                type="submit"
                disabled={busy}
                className="rounded-lg bg-blue-600 px-4 py-1.5 text-xs font-semibold text-white"
              >
                Chunk & Index
              </button>
            </div>
          </form>
        </div>
      )}
    </div>
  );
}
