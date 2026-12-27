import type {
  AuthUser,
  ChatMessage,
  ChunkItem,
  DocumentSummary,
  ProviderStatus,
  SessionSummary,
} from './types';

async function request<T>(path: string, token?: string, init?: RequestInit): Promise<T> {
  const headers = new Headers(init?.headers);
  if (token) headers.set('Authorization', `Bearer ${token}`);
  const res = await fetch(path, { ...init, headers });
  if (!res.ok) {
    const text = await res.text();
    throw new Error(text || `HTTP ${res.status}`);
  }
  if (res.status === 204) return undefined as T;
  return res.json();
}

export const api = {
  login: (username: string, password: string) =>
    request<AuthUser>('/api/auth/login', undefined, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ username, password }),
    }),

  providerStatus: () => request<ProviderStatus>('/api/system/providers'),

  listDocuments: (token: string) => request<DocumentSummary[]>('/api/documents', token),

  listChunks: (token: string, docId: string) =>
    request<ChunkItem[]>(`/api/documents/${docId}/chunks`, token),

  uploadFile: (token: string, file: File, title?: string) => {
    const form = new FormData();
    form.append('file', file);
    if (title) form.append('title', title);
    return request<DocumentSummary>('/api/documents/upload', token, {
      method: 'POST',
      body: form,
    });
  },

  ingestText: (token: string, title: string, content: string) =>
    request<DocumentSummary>('/api/documents/text', token, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ title, content }),
    }),

  deleteDocument: (token: string, docId: string) =>
    request<void>(`/api/documents/${docId}`, token, { method: 'DELETE' }),

  listSessions: (token: string) => request<SessionSummary[]>('/api/chat/sessions', token),

  listMessages: (token: string, sessionId: string) =>
    request<ChatMessage[]>(`/api/chat/sessions/${sessionId}/messages`, token),

  ask: (token: string, question: string, provider: string, sessionId?: string) =>
    request<{
      sessionId: string;
      answer: string;
      providerUsed: string;
      grounded: boolean;
      citations: ChatMessage['citations'];
    }>('/api/chat/ask', token, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ question, provider, sessionId: sessionId ?? null }),
    }),
};
