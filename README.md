# ComplianceRAG-Java — Enterprise AI Knowledge & Compliance RAG Platform

Grounded Retrieval-Augmented Generation (RAG) platform built with **Java 17, Spring Boot 3, Spring Security (JWT), Apache PDFBox, PostgreSQL / pgvector, Google Gemini & Anthropic Claude APIs, and React + TypeScript**.

## Key Capabilities
- **PDF & Text Ingestion (`Apache PDFBox`):** Page-aware text extraction, overlapping chunking, and SHA-256 deduplication.
- **Tenant-Isolated Vector Retrieval:** Cosine similarity filtering scoped strictly by authenticated JWT `tenantId` before LLM context assembly.
- **Dual LLM Orchestration (`Gemini` / `Claude` + Safe Fallback):** Live REST orchestration when `GEMINI_API_KEY` or `ANTHROPIC_API_KEY` is provided, plus deterministic grounded synthesis and strict abstention when context is missing.
- **SSE Streaming & Clickable Citations:** Persists sessions/messages and returns page + chunk citations.

## Run Locally
```powershell
# 1. Start Spring Boot Backend (:8091)
cd backend
mvn spring-boot:run

# 2. Start React Frontend (:5173)
cd ../frontend
npm install
npm run dev
```

## Optional PostgreSQL + pgvector
```powershell
docker compose up -d
# Run backend with: mvn spring-boot:run -Dspring-boot.run.profiles=postgres
```

## Demo Accounts
- `analyst` / `analyst123` (`tenant-banking`)
- `engineer` / `engineer123` (`tenant-engineering`)
