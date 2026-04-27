# 🛡️ SentryAI — Full-Stack AI Chat Platform

> A production-grade, Claude-like AI chat application built on **Spring Boot 3.3 + Spring AI 1.0** with RAG, MCP connectors, agent skills, streaming SSE, JWT security, and a beautiful React frontend.

---

## ✨ Features

| Layer | Capabilities |
|---|---|
| **LLM Strategy** | OpenAI, Azure OpenAI, Ollama — switchable at runtime |
| **RAG** | PDF/DOCX/TXT upload → PGVector similarity search → prompt injection |
| **MCP Connectors** | Splunk logs, Database queries, Generic REST APIs |
| **Agent/Skills** | ReAct-loop orchestrator, LogAnalyzer skill, IssueDiagnosis skill |
| **Memory** | Sliding-window conversation history (PostgreSQL-persisted) |
| **Streaming** | Server-Sent Events (SSE) token streaming |
| **Security** | JWT (access + refresh), RBAC (ADMIN/USER), BCrypt |
| **Rate Limiting** | Bucket4j token-bucket per IP |
| **Observability** | Micrometer + Prometheus + OpenTelemetry tracing |
| **Frontend** | React 18 + Vite, markdown, syntax highlighting, dark theme |

---

## 🏗️ Architecture

```
Browser (React + Vite)
    │
    │  HTTPS / SSE
    ▼
Spring Boot API Gateway  (Port 8080)
 ├── AuthController      POST /api/auth/{login,register,refresh}
 ├── ChatController      POST /api/chat,  POST /api/chat/stream (SSE)
 ├── RagController       POST /api/rag/upload
 └── ConfigController    /api/admin/**  (ADMIN only)
         │
         ▼
Prompt Orchestration Service
 ├── RAG  → SemanticSearchService → PGVector (finds top-K chunks)
 ├── MCP  → McpConnectorRegistry  → Splunk / DB / REST API
 ├── Memory → ConversationMemoryService → PostgreSQL (sliding window)
 └── → Agent Orchestrator (ReAct loop)
         ├── LogAnalyzerSkill
         ├── IssueDiagnosisSkill
         └── → LlmProviderFactory
                 ├── OpenAiProvider
                 ├── AzureOpenAiProvider
                 └── OllamaProvider
```

---

## 🚀 Quick Start

### Prerequisites
- Docker + Docker Compose
- Java 17+ (for local dev)
- Node.js 20+ (for frontend dev)

### 1. Clone and configure

```bash
git clone https://github.com/your-org/sentryai.git
cd SentryAI
cp .env.example .env
# Edit .env: set OPENAI_API_KEY, JWT_SECRET
```

### 2. Start with Docker Compose

```bash
# Core services (Postgres + Backend + Frontend)
docker-compose up -d

# With local Ollama LLM:
docker-compose --profile local-llm up -d

# With observability (Prometheus + Grafana):
docker-compose --profile observability up -d
```

### 3. Access the app

| Service    | URL |
|---|---|
| Frontend   | http://localhost |
| Backend API | http://localhost:8080 |
| Swagger UI  | http://localhost:8080/swagger-ui.html |
| Prometheus  | http://localhost:9090 |
| Grafana     | http://localhost:3001 (admin/admin) |

**Default admin credentials:**
- Email: `admin@sentryai.com`
- Password: `Admin@1234` ⚠️ *Change immediately!*

---

## 💻 Local Development

### Backend

```bash
cd backend

# Start only Postgres dependency
docker-compose up postgres -d

# Run Spring Boot with hot reload
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev

# Run tests
./mvnw test
```

### Frontend

```bash
cd frontend
npm install
npm run dev
# Opens at http://localhost:5173 — proxies /api to localhost:8080
```

---

## 🔌 API Reference

### Authentication
```http
POST /api/auth/register
{"email":"user@example.com","password":"Password1!","displayName":"Alice"}

POST /api/auth/login
{"email":"user@example.com","password":"Password1!"}
→ {"accessToken":"eyJ...","refreshToken":"eyJ...","userId":"..."}

POST /api/auth/refresh
{"refreshToken":"eyJ..."}
```

### Chat (sync)
```http
POST /api/chat
Authorization: Bearer <token>
{"message":"Explain the recent spike in errors","sessionId":"<uuid>","provider":"OPENAI"}

→ {"answer":"...","toolCalls":[...],"ragSources":[...],"provider":"OPENAI"}
```

### Chat (streaming SSE)
```http
POST /api/chat/stream
Authorization: Bearer <token>
Accept: text/event-stream
{"message":"Summarize the uploaded PDF","sessionId":"<uuid>"}

→ data: Hello
→ data:  there
→ data: , how can I help?
```

### Session Management
```http
GET    /api/chat/sessions
POST   /api/chat/sessions                   {"title":"My Chat"}
GET    /api/chat/sessions/{id}/messages
DELETE /api/chat/sessions/{id}
PATCH  /api/chat/sessions/{id}/title        {"title":"New Title"}
```

### RAG Document Upload
```http
POST /api/rag/upload
Authorization: Bearer <token>
Content-Type: multipart/form-data
file=@document.pdf&sessionId=<uuid>

→ {"documentId":"...","fileName":"document.pdf","chunkCount":42}
```

### Admin — LLM Providers (ADMIN only)
```http
GET  /api/admin/providers
POST /api/admin/providers
{"providerName":"OPENAI","displayName":"GPT-4o","apiKey":"sk-...","modelName":"gpt-4o"}

PUT  /api/admin/providers/{id}/active
GET  /api/admin/providers/health
GET  /api/admin/connectors
```

---

## 🧠 Adding a New LLM Provider

1. Implement `LlmProvider` interface
2. Register in `LlmProviderFactory.initProviders()`
3. Add YAML config under `spring.ai.<provider>`

```java
@Slf4j
public class CustomProvider implements LlmProvider {
    @Override public String getProviderName() { return "CUSTOM"; }
    @Override public String chat(List<LlmMessage> msgs, LlmOptions opts) { ... }
    @Override public Flux<String> stream(List<LlmMessage> msgs, LlmOptions opts) { ... }
    @Override public int getTokenLimit() { return 32_000; }
    @Override public boolean isHealthy() { return true; }
}
```

---

## 🔧 Adding a New MCP Connector

```java
@Component
public class JiraConnector implements McpConnector {
    @Override public String getName() { return "jira"; }
    @Override public String getDescription() { return "Fetches JIRA issues and sprint data."; }
    @Override public boolean isEnabled() { return true; }

    @Override
    public McpContext fetchContext(String query, Map<String, String> params) {
        // Call JIRA REST API...
        return McpContext.builder()
            .source("jira").success(true)
            .summary("Found 5 open bugs").rawData(json)
            .build();
    }
    @Override public boolean validateConfig() { return true; }
}
```
Spring auto-discovers and registers it via `McpConnectorRegistry`.

---

## 🎯 Adding a New Agent Skill

```java
@Component
public class MetricsSkill implements AgentSkill {
    @Override public String getName() { return "metrics_analyzer"; }
    @Override public String getDescription() { return "Analyzes Prometheus metrics for anomalies."; }
    @Override public String getParameterSchema() { return "{...}"; }

    @Override
    public SkillResult execute(Map<String, Object> ctx) {
        String metric = (String) ctx.get("metric_name");
        // fetch from Prometheus, analyze...
        return SkillResult.success(getName(), "CPU spiked at 2:45 AM — correlates with deployment");
    }
}
```

---

## 📊 Observability

| Signal | Implementation |
|---|---|
| **Structured Logs** | Logback JSON with traceId/spanId via MDC |
| **Metrics** | Micrometer → Prometheus: `sentryai.chat.latency`, `sentryai.stream.completions` |
| **Tracing** | OpenTelemetry → OTLP exporter (Jaeger/Tempo) |
| **Health** | `/actuator/health` — DB, vector store, custom LLM checks |

---

## 🔐 Security Notes

- JWT secret must be ≥256 bits — set `JWT_SECRET` env variable
- API keys are stored masked in DB — implement AES-256 encryption in `ConfigController.maskKey()` for production
- Admin endpoints require `ROLE_ADMIN` — assign carefully
- Rate limiting: 60 req/min per IP on `/api/chat` (configurable)
- CORS: configured for localhost in dev — update `SecurityConfig` for production domains

---

## 📁 Project Structure

```
SentryAI/
├── backend/                          # Spring Boot 3.3 + Spring AI
│   ├── src/main/java/com/sentryai/
│   │   ├── agent/          # ReAct orchestrator + skills
│   │   ├── config/         # Security, CORS, rate limiting, observability
│   │   ├── controller/     # Auth, Chat, RAG, Config REST APIs
│   │   ├── llm/            # LLM strategy: OpenAI, Azure, Ollama
│   │   ├── mcp/            # MCP connectors: Splunk, DB, REST
│   │   ├── model/          # JPA entities
│   │   ├── rag/            # Document ingestion + semantic search
│   │   ├── repository/     # Spring Data JPA repos
│   │   ├── security/       # JWT filter + UserDetailsService
│   │   └── service/        # Orchestration + memory
│   └── src/main/resources/
│       ├── application.yml
│       └── db/migration/V1__init_schema.sql
├── frontend/                         # React 18 + Vite
│   ├── src/
│   │   ├── components/     # Sidebar, ChatWindow, MessageBubble, InputBar, ConfigPanel
│   │   ├── hooks/          # Zustand stores
│   │   ├── pages/          # ChatPage, LoginPage, RegisterPage
│   │   ├── services/       # Axios API client with SSE streaming
│   │   └── styles/         # Global CSS (dark theme, animations)
│   └── nginx.conf
└── docker-compose.yml
```

---

## 🗺️ End-to-End Flow

```
1. User types message → InputBar
2. POST /api/chat/stream (SSE) → Spring Boot
3. JwtAuthFilter validates Bearer token
4. RateLimitFilter checks token bucket
5. ChatController → PromptOrchestrationService
6. RAG: SemanticSearchService searches PGVector for relevant chunks
7. MCP: Auto-inject Splunk context if query mentions logs
8. Memory: Load last N messages from PostgreSQL
9. Build final prompt: System + RAG + MCP + History + User message
10. AgentOrchestrator:
    a. LLM decides → TOOL_CALL? → dispatch LogAnalyzerSkill
    b. Skill fetches Splunk → inject result → re-prompt LLM
    c. LLM gives final answer
11. Stream tokens → SSE → ChatWindow (React)
12. Save user + assistant messages → PostgreSQL
13. RAG sources + tool calls shown as badges in UI
```
