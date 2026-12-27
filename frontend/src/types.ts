export interface AuthUser {
  token: string;
  username: string;
  displayName: string;
  tenantId: string;
  role: string;
}

export interface DocumentSummary {
  id: string;
  title: string;
  filename: string;
  tenantId: string;
  chunkCount: number;
  uploadedBy: string;
  createdAt: string;
}

export interface ChunkItem {
  id: string;
  chunkIndex: number;
  pageNumber: number;
  content: string;
  sha256Digest: string;
}

export interface Citation {
  index: number;
  documentId: string;
  documentTitle: string;
  pageNumber: number;
  chunkIndex: number;
  similarityScore: number;
  excerpt: string;
}

export interface ChatMessage {
  id: string;
  role: 'USER' | 'ASSISTANT';
  content: string;
  providerUsed?: string;
  citations?: Citation[];
}

export interface SessionSummary {
  id: string;
  title: string;
  updatedAt: string;
}

export interface ProviderStatus {
  geminiConfigured: boolean;
  claudeConfigured: boolean;
  activeFallbackMode: string;
}
