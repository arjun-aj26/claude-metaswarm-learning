# Enterprise CRM — AI-Driven Development Showcase

A production-grade, multi-tenant **Enterprise CRM** built end-to-end using [metaswarm](https://github.com/dsifry/metaswarm) — a multi-agent AI orchestration framework for Claude Code. This repository demonstrates how an entire SaaS application can be designed, implemented, reviewed, and shipped autonomously by a swarm of specialized AI agents following a rigorous 9-phase software development lifecycle.

---

## The Application: Enterprise CRM

### What It Does

A full-featured Customer Relationship Management platform covering the complete B2B sales pipeline:

| Module | Features |
|--------|---------|
| **Leads** | Capture, score, and qualify inbound leads. Track status through NEW → CONTACTED → WORKING → QUALIFIED → CONVERTED. |
| **Accounts** | Manage company accounts with industry, revenue, employee count, and health scoring. Full account hierarchy support. |
| **Contacts** | Link contacts to accounts. Track email, phone, title, department, and communication preferences. |
| **Opportunities** | Pipeline-based deal tracking with customizable stages and probability. Kanban board view with drag-and-drop. |
| **Activities** | Log calls, emails, meetings, demos, and tasks. Attach files. Link to any CRM entity. |
| **Dashboard** | Real-time KPI cards: total leads, pipeline value, open opportunities, activity volume. |

### Who It's For

Built for **B2B sales teams** at small-to-medium enterprises who need:
- A self-hosted or private-cloud CRM (no vendor lock-in)
- Multi-tenant architecture (multiple companies on one installation)
- Full audit trail and data ownership
- API-first design for integration with existing tools

### Tech Stack

| Layer | Technology |
|-------|-----------|
| Frontend | Angular 17 (standalone components, Signals, Angular Material) |
| Backend | Spring Boot 3.2, Java 21 (virtual threads), multi-module Maven |
| Database | PostgreSQL 15 with per-tenant schema isolation (Flyway migrations) |
| Cache / Sessions | Redis 7 |
| Auth | JWT RS256 with access/refresh token flow, multi-tenant slug routing |
| Observability | Prometheus metrics + Grafana dashboards |
| Containerisation | Docker + Docker Compose |

### Running Locally

See [codebase/README.md](codebase/README.md) for the full local development guide including:
- One-command Docker Compose stack
- Hot-reload dev mode (backend + frontend separately)
- JWT key generation
- Test commands

Quick start:

```bash
cd codebase/crm-backend && bash scripts/generate-jwt-keys.sh
cd .. && docker compose up -d
# Frontend → http://localhost  |  API → http://localhost:8080  |  Swagger → http://localhost:8080/swagger-ui
```

---

## How It Was Built: metaswarm AI Orchestration

This entire application was built autonomously using the **metaswarm** framework — a self-improving multi-agent orchestration system for Claude Code.

## What Is This?

metaswarm is an extraction of a production-tested agentic orchestration system. It has been proven in the field writing production-level code with 100% test coverage, mandatory TDD, multi-reviewed spec-driven development, and SDLC best practices across hundreds of PRs. It provides:

- **18 specialized agent personas** (Researcher, Architect, Coder, Security Auditor, PR Shepherd, etc.)
- **A structured 9-phase workflow**: Research → Plan → Design Review Gate → Work Unit Decomposition → Orchestrated Execution → Final Review → PR Creation → PR Shepherd → Closure & Learning
- **4-Phase Orchestrated Execution Loop**: Each work unit runs through IMPLEMENT → VALIDATE → ADVERSARIAL REVIEW → COMMIT. The orchestrator validates independently (never trusts subagent self-reports), and adversarial reviewers check DoD compliance with file:line evidence
- **Parallel Design Review Gate**: 5 specialist agents (PM, Architect, Designer, Security, CTO) review in parallel with a 3-iteration cap before human escalation
- **Recursive orchestration**: Swarm Coordinators spawn Issue Orchestrators, which spawn sub-orchestrators for complex epics (swarm of swarms)
- **Git-native task tracking**: Uses [BEADS](https://github.com/steveyegge/beads) (`bd` CLI) for issue/task management, dependencies, and knowledge priming
- **Knowledge base**: JSONL-based fact store for patterns, gotchas, decisions, and anti-patterns — agents prime from this before every task
- **Quality rubrics**: Standardized review criteria for code, architecture, security, testing, planning, and adversarial spec compliance
- **External AI tool delegation**: Optionally delegate implementation and review tasks to OpenAI Codex CLI and Google Gemini CLI for cost savings and cross-model adversarial review
- **Visual review**: Playwright-based screenshot capture for reviewing web UIs, presentations, and rendered pages
- **PR lifecycle automation**: Autonomous CI monitoring, review comment handling, and thread resolution
- **Workflow enforcement**: Mandatory quality gate intercepts at every handoff point — agents cannot skip design review, plan review, or knowledge capture
- **Context recovery**: Approved plans and execution state persist to disk via BEADS, surviving context compaction and session interruption

## Architecture

```text
Your prompt (spec with DoD items) or GitHub Issue
        │
        ▼
┌─────────────────────────────────┐
│  Swarm Coordinator               │
│  - Assign to worktree            │
│  - Spawn Issue Orchestrator      │
└─────────────────────────────────┘
        │
        ▼
┌─────────────────────────────────┐
│  Issue Orchestrator              │
│  - Create BEADS epic             │
│  - Decompose into work units     │
└─────────────────────────────────┘
        │
        ▼
  Research → Plan → Design Review Gate (5 parallel reviewers)
        │
        ▼
  Work Unit Decomposition (DoD items, file scopes, dependency graph)
        │
        ▼
  Orchestrated Execution Loop (per work unit):
    IMPLEMENT → VALIDATE → ADVERSARIAL REVIEW → COMMIT
    (Optionally delegates IMPLEMENT to Codex/Gemini CLI)
    (Cross-model REVIEW: writer always reviewed by different model)
        │
        ▼
  Final Comprehensive Review (cross-unit integration)
        │
        ▼
  PR Creation → PR Shepherd (auto-monitors to merge)
        │
        ▼
  Closure → Knowledge Extraction (feedback loop)
```

## Repository Structure

```text
metaswarm/
├── .claude-plugin/
│   └── plugin.json           # Claude Code plugin manifest
├── gemini-extension.json      # Gemini CLI extension manifest
├── .codex/
│   ├── install.sh            # Codex CLI install script
│   └── README.md             # Codex CLI usage guide
├── hooks/
│   ├── hooks.json            # SessionStart + PreCompact hook definitions
│   └── session-start.sh      # Context priming (platform-aware)
├── skills/                   # Orchestration skills (Agent Skills standard — portable)
│   ├── start/                # Main entry point — workflow guide + 18 agent personas
│   ├── orchestrated-execution/ # 4-phase execution loop (IMPLEMENT→VALIDATE→REVIEW→COMMIT)
│   ├── design-review-gate/   # Parallel 5-agent review
│   ├── plan-review-gate/     # 3-reviewer adversarial plan review
│   ├── setup/                # Interactive project setup
│   ├── migrate/              # Migration from npm to plugin installation
│   ├── status/               # Diagnostic checks
│   ├── pr-shepherd/          # PR lifecycle automation
│   ├── handling-pr-comments/ # Review comment workflow
│   ├── brainstorming-extension/
│   ├── create-issue/
│   ├── external-tools/       # Cross-model AI delegation (Codex, Gemini CLI)
│   └── visual-review/        # Playwright-based screenshot review
├── commands/                  # Slash commands
│   ├── *.md                  # Claude Code commands (15 files)
│   └── metaswarm/*.toml      # Gemini CLI commands (12 files)
├── agents/                    # 18 agent persona definitions
├── rubrics/                   # Quality review standards
├── guides/                    # Development patterns
├── knowledge/                 # Knowledge base schema + templates
├── templates/                 # Setup templates (CLAUDE.md, AGENTS.md, GEMINI.md + append variants)
├── lib/                       # Platform detection, sync, setup scripts
├── cli/                       # Cross-platform installer (npx metaswarm)
├── CLAUDE.md                  # Claude Code project instructions
├── AGENTS.md                  # Codex CLI project instructions
├── GEMINI.md                  # Gemini CLI extension context
├── INSTALL.md
├── GETTING_STARTED.md
├── USAGE.md
└── CONTRIBUTING.md
```

## Install

### Claude Code (recommended)

```bash
claude plugin marketplace add dsifry/metaswarm-marketplace
claude plugin install metaswarm
```

Then run `/setup` in Claude Code.

### Gemini CLI

```bash
gemini extensions install https://github.com/dsifry/metaswarm.git
```

Then run `/metaswarm:setup` in your project.

### Codex CLI

```bash
codex plugin marketplace add dsifry/metaswarm-marketplace
codex
# Open /plugins, select the metaswarm marketplace, and install metaswarm.
```

Then run `$setup` in your project.

### Cross-platform installer

Detect installed CLIs and install metaswarm for all of them:

```bash
npx metaswarm init
```

### Start building

Run `/start-task` (Claude/Gemini) or `$start` (Codex) and describe what you want in plain English. No issue required.

```text
/start-task Add a webhook system with retry logic, signature verification,
and a delivery log UI.
```

See [INSTALL.md](INSTALL.md) for prerequisites, platform-specific details, and migration from older versions.

## Self-Learning System

metaswarm doesn't just execute — it learns from every session and gets smarter over time.

### Automatic Reflection

After every PR merge, the self-reflect workflow (`/self-reflect`) analyzes what happened:

- **Code review feedback** — Extracts patterns, gotchas, and anti-patterns from reviewer comments (both human and automated) and writes them back to the knowledge base as structured JSONL entries
- **Build and test failures** — Captures what broke and why, so agents avoid the same mistakes in future tasks
- **Architectural decisions** — Records the rationale behind choices so future agents understand the "why", not just the "what"

### Conversation Introspection

The reflection system also introspects into the Claude Code session itself, looking for:

- **User repetition** — When a user corrects the same behavior multiple times or repeats instructions, this signals an opportunity for a new skill or command. The system flags these as candidates for automation.
- **User disagreements** — When a user rejects or overrides Claude's recommendation, the system captures the user's preferred approach as a knowledge base entry, so agents align with the user's intent in future sessions.
- **Friction points** — Repeated manual steps that could be codified into reusable workflows.

These signals feed back into the knowledge base and can generate proposals for new skills, updated rubrics, or revised agent behaviors.

### Selective Knowledge Priming

The knowledge base grows continuously, but agents don't load all of it. The `bd prime` command uses **selective retrieval** — filtering by affected files, keywords, and work type to load only the relevant subset:

```bash
# Only loads knowledge relevant to auth files and implementation work
bd prime --files "src/api/auth/**" --keywords "authentication" --work-type implementation
```

This means the knowledge base can grow to hundreds or thousands of entries without consuming context window. Agents get precisely the facts they need — the 5 critical gotchas for the files they're about to touch, not the entire institutional memory.

## Design Principles

1. **Knowledge-Driven Development** — Agents prime from the knowledge base before every task, reducing repeated mistakes
2. **Trust Nothing, Verify Everything** — Orchestrators validate independently (run tests themselves, never trust subagent self-reports), review adversarially against written spec contracts, and optionally use cross-model review via external AI tools
3. **Parallel Review Gates** — Independent specialist reviewers run concurrently, not sequentially
4. **Recursive Orchestration** — Orchestrators spawn sub-orchestrators for any level of complexity
5. **Agent Ownership** — Each agent owns its lifecycle; the orchestrator delegates, not micromanages
6. **BEADS as Source of Truth** — All task state lives in BEADS; agents coordinate via database, not messages
7. **Test-First Always** — TDD is mandatory, not optional. Coverage thresholds are enforced as a blocking gate before PR creation via `.coverage-thresholds.json`
8. **Git-Native Everything** — Issues, knowledge, specs all in version control
9. **Human-in-the-Loop** — Proactive checkpoints at planned review points, plus automatic escalation after 3 failed iterations or ambiguous decisions

## Supported Platforms

| Platform | Install Method | Commands |
|---|---|---|
| [Claude Code](https://docs.anthropic.com/en/docs/claude-code) | Plugin marketplace | `/start-task`, `/setup`, etc. |
| [Gemini CLI](https://github.com/google-gemini/gemini-cli) | Extension (`gemini extensions install`) | `/metaswarm:start-task`, etc. |
| [Codex CLI](https://github.com/openai/codex) | Plugin marketplace | `$start`, `$setup`, etc. |

## Requirements

- One of: Claude Code, Gemini CLI, or Codex CLI
- Node.js 18+ (for automation scripts)
- [BEADS](https://github.com/steveyegge/beads) CLI (`bd`) v0.40+ — for task tracking (recommended)
- GitHub CLI (`gh`) — for PR automation (recommended)
- Playwright — for visual review skill (optional, `npx playwright install chromium`)

## License

MIT

## Acknowledgments

metaswarm stands on the shoulders of two key projects:

- **[BEADS](https://github.com/steveyegge/beads)** by [Steve Yegge](https://github.com/steveyegge) — The git-native, AI-first issue tracking system that serves as the coordination backbone for all agent task management, dependency tracking, and knowledge priming in metaswarm. BEADS made it possible to treat issue tracking as a first-class part of the codebase rather than an external service.

- **[Superpowers](https://github.com/obra/superpowers)** by [Jesse Vincent](https://github.com/obra) and contributors — The agentic skills framework and software development methodology that provides foundational skills metaswarm builds on, including brainstorming, test-driven development, systematic debugging, and plan writing. Superpowers demonstrated that disciplined agent workflows aren't overhead — they're what make autonomous development reliable.

metaswarm was created by [Dave Sifry](https://linkedin.com/in/dsifry), founder of Technorati, Linuxcare, and Warmstart, and former tech executive at Lyft and Reddit. Extracted from a production multi-tenant SaaS codebase where it has been writing production-level code with 100% test coverage, TDD, and spec-driven development across hundreds of autonomous PRs.

---

## About This Project — Built with metaswarm at ideas2it

This CRM application was built as part of an **AI-Driven Development** learning initiative at [ideas2it](https://www.ideas2it.com), exploring how metaswarm's multi-agent orchestration can accelerate enterprise software delivery.

### What Was Demonstrated

- **9 Work Units** decomposed from a full BRD + backend design spec, each with its own Definition of Done, file scope, and adversarial review
- **Zero hand-written boilerplate** — all Spring Boot modules, Angular components, interceptors, guards, and unit tests were produced by AI agents following TDD
- **18 facts captured** in `.beads/knowledge/` after the session — field names, enum values, API shapes, architectural decisions — available for every future agent to prime from
- **Adversarial code review** caught 5 real bugs before commit: missing form guards, duplicate object keys, pagination count truncation, and unsafe string replacement
- **Full observability stack** (Prometheus + Grafana) included from the start, not bolted on later

### Development Stats

| Metric | Value |
|--------|-------|
| Work units completed | 9 (WU-01 → WU-09) |
| Files created | 60+ |
| Test spec files | 12 |
| Knowledge base facts | 18 |
| Bugs caught by adversarial review | 5 |
| Human interventions needed | ~3 (direction/scope decisions) |

### Learn More

- **metaswarm framework**: [github.com/dsifry/metaswarm](https://github.com/dsifry/metaswarm)
- **ideas2it**: [ideas2it.com](https://www.ideas2it.com)
- **Running the CRM locally**: [codebase/README.md](codebase/README.md)
