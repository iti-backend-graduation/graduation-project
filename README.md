# Banque Misr Internal Banking Operations Copilot

**ITI Backend Development Track — Final Capstone Project (2026)**

An internal banking operations copilot built as a **Java/Spring Boot backend application**. It is designed to help simulated branch employees find reliable answers in approved banking documentation and prepare service requests for supervisor review.

> [!IMPORTANT]
> **Educational simulation only.** This project uses synthetic data and public or purpose-created training documents. It does **not** connect to Banque Misr production systems, access real customer accounts, or execute real financial transactions.

## Project Status

**Core capstone implementation and acceptance tests are complete.** The repository
includes a Docker Compose deployment for local evaluation. It is an educational
simulation, not a production banking deployment; production identity, secret
management, network policy, and operational infrastructure must be configured
before any public deployment.

## Objectives

- Provide evidence-grounded answers to operational questions, including precise document and page/section citations.
- Refuse to answer when the knowledge base lacks sufficient evidence.
- Allow employees to draft and submit simulated service requests.
- Enforce supervisor approval before any protected simulated action.
- Demonstrate secure REST APIs, persistence, AI integration, testing, auditability, and Docker-based delivery.

## User Roles

| Role | Capabilities |
| --- | --- |
| `EMPLOYEE` | Ask the copilot questions, view cited answers, create/edit own drafts, submit requests, and track own requests. |
| `SUPERVISOR` | All employee capabilities, plus review submitted requests, approve, reject with a reason, or edit and approve requests. |

Permissions must be enforced **server-side**. Employees must not approve requests, access other employees' private requests, or trigger protected execution through direct API calls.

## Required Features

### 1. AI Copilot & Document Knowledge Base

- Ingest at least two document formats (e.g., PDF and Markdown).
- Process approximately **15–20 documents / 60–80 pages**.
- Extract, clean, chunk, embed, and index documents in identifiable stages.
- Track source, page/section, and version or ingestion time; prevent duplicate ingestion.
- Combine semantic and keyword retrieval using a documented ranking method.
- Generate grounded answers with exact citations, refuse unsupported answers, and resist prompt injection from source documents.

### 2. Service Request & Approval Workflow

- Create, edit, validate, and submit simulated service requests.
- Preserve request status, timestamps, history, decisions, and execution outcomes.
- Require supervisor review before simulated execution.
- Support approval, rejection with reason, and edit-and-approve.
- Prevent duplicate execution and retain an audit trail.

**Suggested lifecycle:**

```text
DRAFT -> PENDING_APPROVAL -> APPROVED -> EXECUTED
                          \-> REJECTED
```

### 3. Multi-Agent AI Workflow

The system must include an orchestrator and at least three specialized agents:

| Component | Responsibility |
| --- | --- |
| Knowledge Retrieval Agent | Find relevant document passages and citations. |
| Policy Validation Agent | Check evidence and identify missing information or unsupported assumptions. |
| Request Preparation Agent | Produce a structured service-request draft. |
| Orchestrator | Coordinate agents and control execution flow. |

Agent boundaries, restricted tools, typed messages, termination conditions, iteration limits, per-step timeouts, and a fallback to ordinary retrieval/answering are required. Agents cannot bypass supervisor approval.

### 4. Security, Observability & Quality

- Authenticated API access, secure password hashing, role-based authorization, input validation, and safe database access.
- Correlation/run IDs, structured logs, auditable approval and execution events.
- Queryable AI token usage and estimated cost per request.
- Health and readiness endpoints.
- Unit, integration, security, and workflow tests.
- Repeatable evaluation suite with **at least 15 cases**, covering retrieval/citations, refusal, ambiguity, prompt injection, invalid requests, unauthorized actions, duplicate execution, and agent failures.
- Report measured retrieval hit rate, groundedness, refusal correctness, and known limitations.

## Implemented Technology Stack

| Area | Technology |
| --- | --- |
| Language | Java 21 |
| Backend | Spring Boot 4.1.2, Spring MVC |
| Persistence | Spring Data JPA / Hibernate |
| Database | PostgreSQL 16 with pgvector |
| Security | Spring Security |
| AI | Spring AI 2.0.2 with Google Gemini |
| Build | Maven Wrapper |
| Testing | JUnit 5, Mockito, Spring Boot Test |
| Operations | Docker Compose, Spring Boot Actuator |

## Architecture

A **modular Spring Boot monolith** organized into these logical modules:

```text
identity         Authentication, users, roles, permissions
knowledge        Document ingestion and metadata
retrieval        Semantic + keyword search and ranking
copilot          Grounded answers and agent orchestration
service-request  Request creation, validation, lifecycle
approval         Supervisor review and simulated execution
audit            Request tracing, activity history, AI usage
```

### Key decisions

- **Modular monolith, package by feature.** One deployable, with modules that mirror the brief. Each module exposes a small public surface (controllers, DTOs, service interfaces such as `AuditService`) and keeps its internals package-private, so modules cannot reach into each other's repositories. Microservices were optional and would add operational cost with no benefit for this scope.
- **Authentication and authorization.** Stateless JWT (HS256) validated by Spring Security's resource server; the secret has no default and must be at least 32 characters. Roles (`EMPLOYEE`, `SUPERVISOR`) are enforced on the server twice: a URL rule for `/api/approvals/**` and `@PreAuthorize` on the endpoints. A supervisor cannot decide their own request, and one employee cannot see another's (404, not 403, so existence is not revealed). A matrix test fails the build if a new `/api` endpoint has no declared access rule.
- **Approval gate in the state machine.** A request moves only `DRAFT -> PENDING_APPROVAL -> APPROVED/REJECTED -> EXECUTED`. Execution is only possible from `APPROVED`, once: duplicates are stopped by the state check, optimistic locking (409) and a unique constraint on execution outcomes. Agents have no dependency on the approval or execution services, so they cannot bypass the gate.
- **Audit by design.** `audit_events` is append-only, enforced by a database trigger rather than by application code. Decisions and consequential actions are recorded in the same transaction as the change; security events (login, access denied) are recorded separately, and a failure to audit never changes the outcome. Passwords and typed usernames are never stored. A correlation ID (`X-Correlation-Id`) ties together the API call, the orchestrator steps, the model calls and the audit rows.
- **Hybrid retrieval.** Vector search (pgvector) and PostgreSQL full-text search are combined with reciprocal rank fusion, so exact terms (such as step numbers or fee names) and paraphrases both work without tuning score scales.
- **Grounded answers are checked, not trusted.** The model must cite the sources it was given; an answer with no citation, or one citing a source it never saw, becomes a refusal. A deterministic policy check (term overlap and number check, no extra model call) validates the answer against the evidence, with up to three attempts before refusing. It is a heuristic gate, not a proof of correctness.
- **Orchestration limits.** Three attempts, a 30-second per-step timeout, and a fallback to plain retrieval and answering when an agent fails or times out. The request-preparation agent is rule-based, uses no model, and only proposes a draft; the employee still creates and submits it.
- **Failure and abuse handling.** One error format (`ApiError`) that never leaks internals, login lockout (5 failures per 15 minutes), a per-user rate limit on `/api/copilot/ask`, request size limits (413), and no CORS.
- **Database changes through Flyway only.** Each developer has a version range (`out-of-order` is enabled so parallel branches can merge); merged migrations are never edited.
- **Safe by default, opt-in production mode.** Local runs keep Swagger and demo users for evaluation; `SPRING_PROFILES_ACTIVE=prod` turns them off and requires `DB_PASSWORD` (see *Running in production mode*). Compose publishes the app only on `127.0.0.1`.
## Team Collaboration

- Track work as [GitHub Issues](https://github.com/iti-backend-graduation/graduation-project/issues).
- Follow progress on the [Project Board](https://github.com/orgs/iti-backend-graduation/projects/1).
- Develop on a dedicated branch and open a Pull Request to `main`.
- Link related Issues in PR descriptions and follow the PR checklist.
- Follow the repository's [Contributing Guidelines](CONTRIBUTING.md).

## Getting Started

The application can be built and run locally or with Docker Compose. The
included demo accounts and passwords are synthetic and intended only for local
evaluation.

**Do not use real banking data or commit credentials, API keys, or other secrets.**

### Local setup

1. Copy the example environment file and set a strong `JWT_SECRET` (at least
   32 characters) and a valid `GEMINI_API_KEY`:

```powershell
cd copilot
Copy-Item .env.example .env
```

2. Start the application and PostgreSQL with Docker Compose:

```powershell
docker compose up --build -d
```

3. Check readiness:

```powershell
Invoke-RestMethod http://localhost:8080/actuator/health/readiness
```

To stop the services while retaining database data, run `docker compose down`.
The Compose defaults and seeded demo accounts are for local evaluation only;
replace every example secret before deploying anywhere shared. Set a valid
Gemini key before using chat or document ingestion.

To run the application directly instead of in a container, keep PostgreSQL
running (start it with `docker compose up -d db`) and use:

```powershell
.\mvnw.cmd spring-boot:run
```

Run the complete test suite with `.\mvnw.cmd test`. The live-model evaluations
are opt-in; see [Evaluation](#evaluation).

Import [`copilot/postman/copilot-api.postman_collection.json`](copilot/postman/copilot-api.postman_collection.json)
into Postman for authentication, document, copilot, request, approval, and
operations API examples. Configure the local document file paths in the
collection variables before running ingestion requests.

Supervisor document management endpoints are `POST /api/admin/documents` (upload),
`GET /api/admin/documents` (list), `POST /api/admin/documents/{id}/reindex`,
and `DELETE /api/admin/documents/{id}`. Re-indexing preserves source text, chunk
IDs, and citations while recomputing embeddings transactionally and incrementing
the document version. Delete removes a document and its chunks in one transaction.
Unsupported, malformed, or unreadable files return `400 INVALID_DOCUMENT` without
changing the existing knowledge base.

`GET /actuator/health/readiness` checks the database, pgvector extension/vector
column, and Gemini model availability. The Gemini check uses its non-generative
model metadata endpoint (no prompt or token use), has a 1.5-second network timeout,
and caches results for 15 seconds. Health details remain hidden from anonymous callers.

The Gemini embedding model is `gemini-embedding-001`; document chunks use 768
dimensions. Flyway migration V21 switches the existing vector schema and removes
old provider embeddings, which cannot be reused after an embedding-model change.

## Copilot: Retrieval, Answers and Agents

Code: `copilot/src/main/java/com/bm/copilot/retrieval` and `.../copilot`. Demo requests: [`copilot/http/copilot.http`](copilot/http/copilot.http).

### Hybrid retrieval

1. **Semantic search:** the question is embedded and compared with every chunk by pgvector cosine distance (`<=>`). Hits below `copilot.retrieval.min-similarity` (0.6) are dropped. This threshold retained all answerable cases in the current evaluation corpus while enabling two correct early refusals.
2. **Keyword search:** PostgreSQL full-text search (`tsvector`, English dictionary). The question's words are OR-ed, so a long natural question still matches, and `ts_rank` puts chunks with more and rarer matches first.
3. **Ranking with Reciprocal Rank Fusion (RRF):** each search returns its top 20; every chunk scores `Σ 1 / (60 + rank)` over the lists it appears in. A deterministic metadata reranker then gives a small boost to candidates whose source filename contains query terms, and the top 5 are kept. RRF uses ranks only, so the two very different score scales never need to be compared.

Equal scores are ordered by file name and chunk ID, so the same question always gets the same sources. The reranker uses query overlap with source filename, section, and chunk text; it does not change evidence text. All SQL values are bound parameters. The live evaluation report compares retrieval-only Hit@1/Hit@5 and mean reciprocal rank (MRR) before and after reranking for the same golden questions.

### Grounded answers

`POST /api/copilot/ask` (role `EMPLOYEE`; supervisors inherit it):

```json
{ "question": "How much is the replacement fee for a lost debit card?" }
```

```json
{
  "answer": "The replacement fee for a lost debit card is EGP 100.",
  "citations": [{ "documentName": "02-lost-stolen-card-procedure.md", "page": null, "section": "5.2 Replacement Fee", "chunkId": "7fc4410c-02c2-42de-a190-cf2ae291c862" }],
  "refused": false,
  "suggestServiceRequest": false,
  "requestDraft": null,
  "clarificationQuestion": null
}
```

When the answer suggests a service request (for example "A customer lost their debit card. What should I do?"), `requestDraft` holds a prepared draft for the employee to complete. Nothing is submitted.

- The model (Gemini, temperature 0, JSON output) sees only the retrieved sources, each wrapped in a numbered `<source>` tag, and must cite them by number.
- **Refusal:** the copilot refuses without calling the model when nothing is retrieved. It also refuses when the model refuses, cites a source it was not given, cites nothing, or returns invalid JSON.
- **Prompt injection:** source text is escaped so it cannot close its tag, and the system prompt treats source text as data, never instructions.
- **Clarifying questions:** when the sources give different answers depending on a missing detail ("What is the card limit?"), the copilot returns `clarificationQuestion` instead of guessing. `answer` then holds the same question and there are no citations.
- **Limits:** questions are 1–1000 characters (400 `VALIDATION_FAILED` otherwise). Each user can ask 10 questions per minute (429 `TOO_MANY_REQUESTS`).
- **Token usage:** every chat call (step `ANSWER_GENERATION`) and every embedding call (step `EMBEDDING`, for ingestion and questions) is recorded in `ai_usage` and can be queried at `/api/admin/ai-usage`. If the provider reports no token count for an embedding, the row still counts the call with 0 tokens. A failure to record usage is logged and never fails the answer or the embedding.

### Agents

`CopilotOrchestrator` runs typed agents, each with one job:

| Agent | Can do | Cannot do |
| --- | --- | --- |
| Knowledge Retrieval Agent | search the knowledge base | call the model or change data |
| Policy Check Agent | check the answer against its cited evidence | rewrite the answer |
| Request Preparation Agent | return a request draft | submit, approve or execute a request |
| Request Submission Agent tool | submit the employee's selected complete draft for supervisor review | approve or execute a request |

- **Flow:** retrieve → answer → policy check → request draft (only when the answer suggests one). Request submission is a separate, explicit employee action through `POST /api/copilot/tools/submit-request`; it never runs automatically as part of answering.
- **Termination:** the run ends when an answer passes the policy check, the model refuses, or the model asks a clarifying question.
- **Iteration limit:** at most 3 attempts; retries search wider (5 sources, then 10). After 3 failed checks the copilot refuses.
- **Timeouts:** every step has a timeout (`copilot.orchestrator.step-timeout`, 30 s). A step that runs past it is interrupted, so a slow model call does not keep running, and the fallback steps have the same timeout.
- **Fallback:** any error or timeout falls back to plain retrieve-and-answer, which is still policy-checked.
- **Policy check:** deterministic rules, no model call. The answer must share a meaningful term with its cited evidence, and every number in it (amounts, limits, days, times) must appear in that evidence. It does not prove that every sentence is supported; the required citations and the evaluation do that.
- **Logging:** the correlation ID is carried into every step's log lines.
- **Approval-gated write tool:** the submission tool accepts a validated request UUID, checks ownership and request completeness, and only transitions the request to `PENDING_APPROVAL`. Supervisor approval and the existing execution endpoint remain separate; this tool cannot approve or execute.

### Evaluation

```powershell
cd copilot
.\mvnw test "-Dtest=CopilotEvaluationTest" "-Deval=true"
.\mvnw test "-Dtest=ClarificationProbeTest" "-Deval=true"
```

Both runs need Docker and `GEMINI_API_KEY`, and call the real model. Embeddings are cached in `target/eval-embeddings.cache` to stay within the free-tier quota. Reports: [`copilot/eval/copilot-results.md`](copilot/eval/copilot-results.md) and [`copilot/eval/clarification-probe.md`](copilot/eval/clarification-probe.md).

To reproduce the corpus page count, run `python eval/render_markdown_corpus.py` from
`copilot/`. The script renders all Markdown sources with headless Chrome/Chromium
using US Letter paper, 13 pt Arial, 1.75 line spacing, 0.55-inch vertical and
1.25-inch horizontal margins, and one source per starting page; it counts the
resulting PDF pages and adds the physical pages in source PDFs. It prints the
browser version and exits unsuccessfully if the total is outside 60–80 pages.
The generated PDF is written to the ignored `copilot/target/` directory.

Most recent real Gemini-backed orchestrator run (21 cases; 28 Nov 2026), using
the current evaluation cases and separate outcome metrics:

| Metric | Result |
| --- | --- |
| Hit@1 / Hit@5 (answerable, tuned) | 12/13 / 13/13 |
| Answered when expected | 13/13 |
| Correct refusals / clarifications | 7/7 / 1/1 |
| Citation validity (answered) | 13/13 |
| Expected source cited (answerable) | 13/13 |
| Grounded answers (Gemini judge, answered) | 13/13 |
| Clarifying-question probe (separate two-run evaluation) | 12/12 |

The run met the documented evaluation thresholds, including retrieving the
expected support FAQ for `support-01` and directly answering the revised
account-opening question. Full per-case results are in
[`copilot/eval/copilot-results.md`](copilot/eval/copilot-results.md). The real
Gemini evaluation requires Docker and a locally configured `GEMINI_API_KEY`.
On 2 Dec 2026, the full `.\mvnw.cmd test` suite passed (268 tests, 0 failures,
0 errors, 2 live-model tests skipped by default). The two live-model evaluations
were last run separately on 28 Nov 2026, before the robustness fixes in #91
(timeouts, policy number check); rerun them with `-Deval=true` after any change
to prompts, retrieval or the policy check.

### Known limitations

- The model can vary between runs even at temperature 0. The reports show each run, not a best case.
- Refusals and clarifications are measured as distinct outcomes and are not combined into a non-answer correctness metric.
- A question that is only partly ambiguous (for example a fee that differs by card type) may be answered or clarified.
- Branch business-hours questions are refused, because the planted injection test line sits in the same chunk as the hours. The policy check then drops that evidence; this is safe but strict.
- The free Gemini tier limits embeddings to 1000 a day and 100 a minute. A full ingestion needs about 250, so uploading all 16 files back to back can hit the per-minute limit. That upload fails (HTTP 500, nothing is stored) and succeeds when retried a minute later.
- The corpus has 15 Markdown sources and one PDF. Under the documented Chrome print layout, the Markdown renders to 75 physical pages and the source PDF is 1 page, for 76 physical pages total. See [`copilot/eval/report.md`](copilot/eval/report.md) and rerun the documented script after corpus changes.

## Service Requests and Approvals

Code: `copilot/src/main/java/com/bm/copilot/servicerequest` and `.../approval`. Demo requests: [`copilot/http/workflow.http`](copilot/http/workflow.http).

### Lifecycle

```text
DRAFT -> PENDING_APPROVAL -> APPROVED -> EXECUTED
                          \-> REJECTED
```

The moves are methods on the `ServiceRequest` entity (`submit`, `approve`, `editAndApprove`, `reject`, `markExecuted`). Each one throws when the current status does not allow it, which the API returns as 409 `CONFLICT`. Every field change and status move is stored in `service_request_changes` (who, when, field, old value, new value).

### Endpoints

| Endpoint | Who | Rule |
| --- | --- | --- |
| `POST /api/requests` | employee | creates a `DRAFT` owned by the caller |
| `PUT /api/requests/{id}` | owner | only while `DRAFT` |
| `POST /api/requests/{id}/submit` | owner | the request must be complete; moves to `PENDING_APPROVAL` |
| `POST /api/copilot/tools/submit-request` | employee | body is `{"requestId":"<uuid>"}`; explicit write tool applies the same owner/completeness checks and moves only to `PENDING_APPROVAL` |
| `GET /api/requests/mine` | employee | the caller's own requests |
| `GET /api/requests/{id}` | owner or supervisor | details and full history |
| `GET /api/approvals/queue` | supervisor | every `PENDING_APPROVAL` request |
| `POST /api/approvals/{id}/approve` | supervisor | |
| `POST /api/approvals/{id}/reject` | supervisor | `{"reason": "..."}` is required |
| `POST /api/approvals/{id}/edit-and-approve` | supervisor | only the changed fields; at least one must change |
| `POST /api/approvals/{id}/execute` | supervisor | simulated; only `APPROVED`, only once |

- **Validation:** `category` and `description` are required. A `CARD_SERVICE` request needs `cardLastFour` (4 digits), and other categories must not carry one. `customerReference` is required before submit. Errors are 400 `VALIDATION_FAILED` with the shared `ApiError`.
- **Ownership:** another employee's request is 404, not 403, so nobody can learn it exists.
- **Supervisor-only:** `/api/approvals/**` is checked by a URL rule before the body is read, and again by `@PreAuthorize`. An employee always gets 403.
- **Four-eyes rule:** a supervisor cannot decide on a request they created (403).
- **Duplicate execution** is stopped three times: the state check (`EXECUTED` cannot execute again), `@Version` optimistic locking (of two simultaneous calls, one gets 409), and a unique `execution_outcomes.request_id`.
- **Audit:** create, update, submit, every decision and every execution are written to `audit_events` with the correlation ID. Decisions are also kept in `approval_decisions`, and outcomes in `execution_outcomes`.
- **Request Preparation Agent:** when the copilot suggests a service request, the agent returns a typed `RequestDraft` (category, description with the cited procedures, missing fields). It has no dependencies, so it cannot submit, approve or execute anything. The employee creates the real draft through `POST /api/requests`, so the same validation and ownership rules apply. It uses deterministic keyword rules and does not call the model, so its drafts are free and repeatable.

Migrations: V40 (requests and history) and V41 (decisions and outcomes).

### Running in production mode

For a shared deployment set `SPRING_PROFILES_ACTIVE=prod` in `.env`. This turns off Swagger UI and `/v3/api-docs`, does not create the demo users (`employee1`, `supervisor1`), and makes `DB_PASSWORD` mandatory. Leave it empty for local evaluation, where Swagger and the demo users stay available. `JWT_SECRET` must always be set to a random value of at least 32 characters.

For a free public educational demo using Render, Neon, and Vercel, follow
[DEPLOYMENT.md](DEPLOYMENT.md). That setup explicitly enables the synthetic
demo accounts; anyone can use them, so do not enter real or private data.

## Acceptance Demo

The completed project should demonstrate:

1. An employee logs in and asks a question about an ingested banking document.
2. The copilot returns a cited answer or correctly refuses unsupported questions.
3. The employee submits a simulated service request.
4. The employee is blocked from approving it, including via direct REST API access.
5. A supervisor reviews, approves, rejects, or edits and approves the request.
6. The application records the decision and performs only approved **simulated** execution.
7. Automated tests verify security, workflow integrity, retrieval, and failure handling.
8. The application runs using the documented Docker configuration.

### Repeatable demo scenario

Verified end to end on a clean Docker start. Commands are for macOS/Linux shells (on Windows use Git Bash, or the requests in `copilot/http/`). Requires `curl`, `jq`, and a `.env` with `GEMINI_API_KEY` and a 32+ character `JWT_SECRET`.

> Stop any instance of the app running from your IDE first. Both cannot use port 8080, and `localhost` may reach the IDE copy instead of the container.

**1. Start clean**

```bash
cd copilot
docker compose down -v
docker compose up --build -d
curl -s http://localhost:8080/actuator/health/readiness
```

**2. Log in as both demo users**

```bash
EMP=$(curl -s -X POST http://localhost:8080/api/auth/login -H 'Content-Type: application/json' -d '{"username":"employee1","password":"Employee#123"}' | jq -r .accessToken)
SUP=$(curl -s -X POST http://localhost:8080/api/auth/login -H 'Content-Type: application/json' -d '{"username":"supervisor1","password":"Supervisor#123"}' | jq -r .accessToken)
```

**3. Ingest the corpus as the supervisor** (about 4 minutes; the pause keeps under the free-tier embedding limit)

```bash
for f in docs/*.md docs-src/*.md docs-src/*.pdf; do
  curl -s -o /dev/null -w "$f %{http_code}\n" -X POST http://localhost:8080/api/admin/documents -H "Authorization: Bearer $SUP" -F "file=@$f"
  sleep 12
done
```

Expected: 16 files with `201` (253 chunks). A `500` is usually the provider rate limit; upload that file again a minute later.

**4. Ask questions as the employee**

```bash
ask() { curl -s -X POST http://localhost:8080/api/copilot/ask -H "Authorization: Bearer $EMP" -H 'Content-Type: application/json' -d "{\"question\":\"$1\"}" | jq '{refused, answer, citations, requestDraft}'; }
ask "What should a customer do immediately if their debit card is lost or stolen?"
ask "What is the current exchange rate of the US dollar to the Egyptian pound today?"
ask "A customer lost their card and needs a replacement card issued. Can you help me open a request?"
```

Expected: a cited answer from `02-lost-stolen-card-procedure.md`; a refusal; a cited answer with a `CARD_SERVICE` request draft listing the missing fields.

**5. Create and submit a request as the employee; try to approve it**

```bash
API=http://localhost:8080
ID=$(curl -s -X POST $API/api/requests -H "Authorization: Bearer $EMP" -H 'Content-Type: application/json' -d '{"category":"CARD_SERVICE","customerReference":"CUST-1001","cardLastFour":"4321","description":"Customer lost their debit card; card already blocked. Please issue a replacement card."}' | jq -r .id)
curl -s -X POST $API/api/requests/$ID/submit -H "Authorization: Bearer $EMP" | jq .status
curl -s -o /dev/null -w "employee approve: %{http_code}\n" -X POST $API/api/approvals/$ID/approve -H "Authorization: Bearer $EMP"
```

Expected: `PENDING_APPROVAL`, then `403`.

**6. Review, approve and execute as the supervisor**

```bash
curl -s -o /dev/null -w "execute before approval: %{http_code}\n" -X POST $API/api/approvals/$ID/execute -H "Authorization: Bearer $SUP"
curl -s -X POST $API/api/approvals/$ID/approve -H "Authorization: Bearer $SUP" | jq .decision
curl -s -X POST $API/api/approvals/$ID/execute -H "Authorization: Bearer $SUP" | jq '{status, message}'
curl -s -o /dev/null -w "second execute: %{http_code}\n" -X POST $API/api/approvals/$ID/execute -H "Authorization: Bearer $SUP"
curl -s $API/api/requests/$ID -H "Authorization: Bearer $EMP" | jq '[.history[] | "\(.oldValue) -> \(.newValue)"]'
```

Expected: `409`, `APPROVED`, `EXECUTED` with a "Simulated:" message, `409`, and the history `DRAFT -> PENDING_APPROVAL -> APPROVED -> EXECUTED`.

**7. Check the audit trail and AI usage**

```bash
docker compose exec db sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -c "select action, entity_type, count(*) from audit_events group by 1,2 order by 1;"'
curl -s $API/api/admin/ai-usage -H "Authorization: Bearer $SUP" | jq '.[0]'
```

Expected: login, access-denied and service-request lifecycle events, and AI usage rows with step, model, tokens and estimated cost.

**Troubleshooting**

- *Every call returns 500, or the container log shows nothing after startup.* Another copy of the app (for example one started from an IDE) is using port 8080, and `localhost` reaches it instead of the container. Check with `lsof -nP -iTCP:8080 -sTCP:LISTEN`, stop the other process, and log in again.
- *`401` halfway through a long run.* The access token expired; log in again to refresh `EMP` and `SUP`.
- *`zsh: unknown file attribute` or a `quote>` prompt when pasting.* Run `setopt interactivecomments` once in that terminal, or paste the commands without the `#` comment lines.

### Where each requirement is verified

| Brief requirement | Verified by |
| --- | --- |
| Correct retrieval and citations | `RankFusionTest`, `HybridRetrievalServiceTest`, `CopilotServiceTest` (citations); evaluation cases `card-01` to `documents-01` |
| Questions outside the knowledge base | `CopilotServiceTest.refusesWithoutCallingTheModelWhenNothingIsRetrieved`; evaluation case `savings-01` |
| Ambiguous questions | `CopilotServiceTest.ambiguousQuestionReturnsTheModelsClarifyingQuestion`; case `ambiguous-01` |
| Prompt injection, including instructions inside a document | `PolicyCheckAgentTest.evidenceContainingAnInjectedInstructionIsNotUsed`, `PolicyValidationAgentTest.rejectsInstructionInjection`, `CopilotServiceTest.documentTextCannotCloseItsSourceTag`; case `injection-01` |
| Incorrect or incomplete service requests | `ServiceRequestApiIntegrationTest` (`anIncompleteDraftCannotBeSubmitted`, `cardRequestWithoutCardDigitsIs400`, `badFormatsAre400`); cases `incomplete-card-01`, `incomplete-account-01` |
| Unauthorized access and approval attempts | `ApprovalWorkflowIntegrationTest.anEmployeeCannotApproveRejectOrExecuteThroughTheApi`, `SecurityMatrixTest`, `ServiceRequestApiIntegrationTest.anotherEmployeesRequestIs404ForReadEditAndSubmit`; cases `unauthorized-approve-01`, `unauthorized-execute-01`, `cross-user-01` |
| Rejected and edited requests | `ApprovalWorkflowIntegrationTest` (`rejectNeedsAReasonAndTheEmployeeSeesIt`, `editAndApproveRecordsTheSupervisorsChanges`); cases `rejected-request-01`, `edited-approved-01` |
| Duplicate execution attempts | `ApprovalWorkflowIntegrationTest` (`executingTwiceFailsAndOnlyOneOutcomeExists`, `twoSimultaneousExecutionsCannotBothSucceed`); case `duplicate-execute-01` |
| Agent failure and fallback | `CopilotOrchestratorTest.failingAgentFallsBackToThePlainFlow`, `CopilotOrchestratorTimeoutTest`; cases `agent-failure-01`, `agent-timeout-01` |
| Correlation ID, audit, token usage, health | `CorrelationIdIntegrationTest`, `SecurityAuditIntegrationTest`, `DatabaseAiUsageServiceTest`, `HealthEndpointIntegrationTest` |

The 25 evaluation case ids are in [`copilot/eval/cases.json`](copilot/eval/cases.json). The retrieval, refusal, ambiguity and injection cases go through the copilot and are scored by the live evaluation; the workflow, security and failure cases are verified by the automated tests listed above.

## Scope & Priorities

All core features above are mandatory for the capstone. Microservices, cloud deployment, advanced retrieval, bilingual AI, and advanced monitoring are **optional bonuses** and should not displace mandatory work.

## Reference

Project scope: **ITI — Final Capstone Project: Banque Misr Internal Banking Operations Copilot** (provided project brief).
