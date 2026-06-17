# Enterprise CRM — Project Handoff

**Last updated**: 2026-06-17
**Status**: Frontend + Backend compilable. All 9 work units complete. Ready for integration testing and Phase 2 features.

---

## What Is Done

### Backend (Spring Boot 3, Java 21)

All modules are complete and compile. The multi-module Maven structure is:

| Module | What's Inside | Status |
|--------|--------------|--------|
| `crm-common` | Exceptions, DTOs, multitenancy (per-tenant schema), JWT security, rate limiting, observability, custom validators (@E164Phone, @IsoCountryCode) | ✅ Complete |
| `crm-account` | Account entity + Contact entity, repositories, service, controller, MapStruct mapper, unit tests | ✅ Complete |
| `crm-lead` | Lead entity, scoring service, lead conversion, repositories, mapper, controller, unit tests | ✅ Complete |
| `crm-opportunity` | Pipeline + Stage + Opportunity + LineItem entities, repositories, mapper, controller, unit tests | ✅ Complete |
| `crm-activity` | Activity + Task + ActivityAttachment entities, repositories, mapper, controller | ✅ Complete |
| `crm-bootstrap` | CrmApplication (main entry), SecurityConfig, CacheConfig, JwtKeyConfig, application.yml | ✅ Complete |

**Backend capabilities:**
- Multi-tenant: each tenant gets its own DB schema, resolved via `TenantContext` (InheritableThreadLocal)
- JWT RS256 auth with access token (15 min TTL) + refresh token (24 hr TTL)
- Redis-backed JWT revocation (logout, token blacklisting)
- Rate limiting via AOP + Redis
- Prometheus metrics via `CrmMetrics.recordEntityCreated(String)`
- Soft deletes on all entities (`deleted = false` filter)
- Optimistic locking (`@Version` on all entities)
- Flyway migrations (schema in `crm-bootstrap/src/main/resources/db/migration`)
- Swagger UI at `/swagger-ui`
- Health check at `/actuator/health`

**One bug fixed during this session:**
- `OpportunityService.createPipeline()` was calling `new CrmDuplicateException(ErrorCodes.COMMON_DUPLICATE, "Pipeline", name)` — fixed to `new CrmDuplicateException("Pipeline", "name", request.getName())` to match the actual 3-arg constructor.

---

### Frontend (Angular 17 Standalone)

All routes and components are implemented and compile.

| Feature Area | Components | Status |
|-------------|-----------|--------|
| **Auth** | `LoginComponent` (email + password + tenantSlug) | ✅ Complete |
| **Layout** | `ShellComponent`, `TopbarComponent`, `SidebarComponent` | ✅ Complete |
| **Dashboard** | `DashboardComponent` — KPI cards, recent leads table, activity timeline | ✅ Complete |
| **Leads** | `LeadListComponent`, `LeadDetailComponent`, `LeadFormDialogComponent` | ✅ Complete |
| **Accounts** | `AccountListComponent`, `AccountDetailComponent`, `AccountFormDialogComponent` | ✅ Complete |
| **Contacts** | `ContactListComponent` — empty state with "Browse Accounts" CTA | ✅ Complete (see Known Gaps) |
| **Opportunities** | `OpportunityBoardComponent` (kanban, HTML5 drag-drop), `OpportunityFormDialogComponent` | ✅ Complete |
| **Activities** | `ActivityFeedComponent`, `ActivityFormDialogComponent`, `TaskFormDialogComponent` | ✅ Complete |
| **Shared** | `StatusBadgeComponent`, `ConfirmDialogComponent`, `RelativeTimePipe` | ✅ Complete |

**Angular patterns used throughout:**
- Standalone components (no NgModules)
- `signal()` + `computed()` for all reactive state
- `inject()` function (no constructor injection)
- New control flow: `@if`, `@for`, `@else` (no `*ngIf`, `*ngFor`)
- `MatDialog` provided via `importProvidersFrom(MatDialogModule)` in `app.config.ts`
- Functional HTTP interceptors: `authInterceptor` (Bearer + 401 refresh) + `tenantInterceptor` (X-Tenant-Slug header)
- Auth guard (`canActivate`) using signal-based `AuthService.isLoggedIn()`

**Compilation fixes applied during this session:**
- Field name mismatches corrected: `companyName`, `score`, `description`, `employeeCount`, `industryId`, `stageProbability`, `stageName`, `hasNext`, `totalElements`
- `LeadStatus` enum aligned: `WORKING`/`RECYCLED` instead of `NURTURING`
- Optional `activityDate?.slice()` with fallback
- `DatePipe` added to `DashboardComponent` imports array
- `probability` removed from `OpportunityRequest` (it's on `PipelineStage`, not the request)
- Login submit guard updated to include `tenantSlug`
- Dashboard `openOpportunities` uses `totalElements` not `opps.length`

---

### Tests (12 Spec Files)

| Test File | Covers |
|-----------|--------|
| `relative-time.pipe.spec.ts` | RelativeTimePipe: Xm/Xh/Xd/Xmo ago |
| `status-badge.component.spec.ts` | StatusBadgeComponent rendering |
| `auth.guard.spec.ts` | Redirect-when-not-logged-in, pass-when-logged-in |
| `auth.interceptor.spec.ts` | Bearer header injection, 401 refresh retry |
| `tenant.interceptor.spec.ts` | X-Tenant-Slug header, skip for /auth/ URLs |
| `lead.service.spec.ts` | All LeadService HTTP methods |
| `account.service.spec.ts` | All AccountService + ContactService HTTP methods |
| `opportunity.service.spec.ts` | All OpportunityService HTTP methods |
| `activity.service.spec.ts` | All ActivityService + TaskService HTTP methods |
| `login.component.spec.ts` | Submit guard, login payload, error handling |
| `lead-list.component.spec.ts` | Pagination, dialog open/close, score class |
| `dashboard.component.spec.ts` | All three data loads, KPI signals, status/score/icon helpers |

---

## Current State

```
git log --oneline
5971d27  docs: CRM local dev guide + root README business context
3d94932  feat: complete Enterprise CRM frontend + compilation fixes + knowledge capture
7cc9963  initial commit (backend done, frontend partial)
```

The codebase compiles. To verify:

```bash
# Backend
cd codebase/crm-backend && ./mvnw compile

# Frontend
cd codebase/crm-frontend && npm install && npx tsc --noEmit
```

To run locally: see [README.md](README.md).

---

## Known Gaps & Issues

These were identified during the adversarial code review. None block compilation; all are functional or UX issues.

### HIGH PRIORITY

| # | File | Issue | Impact |
|---|------|-------|--------|
| 1 | `opportunity-form-dialog` | Account ID field is a plain UUID text input — users cannot know the UUID without developer tools | Blocks opportunity creation for non-technical users |
| 2 | `contact-list` | No global contacts endpoint — contact list shows empty state, users must navigate through Accounts | Users expect a contacts list; current empty state may look broken |

### MEDIUM PRIORITY

| # | File | Issue | Impact |
|---|------|-------|--------|
| 3 | `dashboard.component.ts:180` | `openOpportunities` shows correct `totalElements` count but `pipelineValue` still sums only the first 100 records | Pipeline value understated for tenants with >100 opportunities |
| 4 | `dashboard.component.ts` | `activitiesThisWeek` is named misleadingly — it's the all-time total, not a week-filtered count | Dashboard KPI label says "This Week" but shows total |
| 5 | `account-detail`, `dashboard`, `lead-detail` | Subscriptions in `ngOnInit` have no `takeUntilDestroyed()` — memory leak if component destroyed mid-flight | Memory accumulates on repeated navigation |

### LOW PRIORITY / CLEANUP

| # | File | Issue | Impact |
|---|------|-------|--------|
| 6 | `dashboard`, `account-detail`, `lead-detail`, `activity-feed` | `activityIcon()` mapping duplicated 4× — `activity-feed` has the most complete version (8 types) | New activity types need 4 file edits to stay in sync |
| 7 | `dashboard`, `lead-list`, `lead-detail` | `scoreClass()` duplicated 3× — byte-for-byte identical | Threshold change needs 3 edits |
| 8 | `dashboard.component.ts` | Uses `StatusBadgeComponent` is NOT imported — inline `statusClass()` map instead | Inconsistent UX if badge styles change |
| 9 | `crm-frontend` | No `proxy.conf.json` for dev server — `ng serve` doesn't proxy `/api` to backend | Frontend dev server cannot reach backend without manual proxy setup |
| 10 | `lead-form-dialog` | `req: LeadRequest = { firstName: '', lastName: '' } as LeadRequest` — `as` cast hides future required-field errors | Silent TypeScript failures if LeadRequest gains required fields |

---

## Missing Infrastructure

These exist in config references but the files are not yet created:

| Missing File | Referenced In | What It Needs To Do |
|-------------|--------------|---------------------|
| `codebase/nginx.conf` | `docker-compose.yml` | Reverse proxy: `/api` → Spring Boot :8080, `/` → Angular static |
| `codebase/observability/prometheus.yml` | `docker-compose.yml` | Scrape Spring Boot `/actuator/prometheus` endpoint |
| `codebase/crm-backend/init-scripts/01-init-roles.sh` | `docker-compose.yml` | Create PostgreSQL roles + tenant schemas on first start |
| `codebase/crm-backend/src/main/resources/keys/` | `docker-compose.yml` volumes | JWT RSA key pair — must be generated with `generate-jwt-keys.sh` |
| `codebase/crm-frontend/proxy.conf.json` | Not yet referenced | Angular dev server proxy for `/api` → `:8080` |

> The Docker Compose full-stack setup **will not work** until `nginx.conf`, `prometheus.yml`, and the DB init script are created. The local dev setup (Option B in README) works without them.

---

## Future Development Roadmap

### Phase 2 — Core Functionality Gaps

- [ ] **Account autocomplete in Opportunity form** — replace raw UUID input with a search-as-you-type account selector
- [ ] **Global contact search** — add `GET /api/v1/contacts` backend endpoint + rewrite `ContactListComponent` to show results
- [ ] **Lead → Opportunity conversion UI** — trigger conversion from `LeadDetailComponent` (backend `LeadService.convertLead()` already exists)
- [ ] **True "this week" activity count** — add date-range filter params to activity service + dashboard
- [ ] **Tenant/user registration** — seed endpoint or admin UI for creating the first tenant + user
- [ ] **`takeUntilDestroyed()` cleanup** — add to all bare subscriptions in detail components

### Phase 3 — UX & Polish

- [ ] **Shared `activityIcon` utility** — extract to `src/app/shared/utils/activity-icon.ts`
- [ ] **Shared `scoreClass` utility** — extract to pipe or utility function
- [ ] **Use `StatusBadgeComponent` in Dashboard** — remove inline `statusClass()` map
- [ ] **Pipeline value pagination** — loop through all opportunity pages to compute accurate total
- [ ] **Mobile responsive layout** — sidebar collapses to hamburger on small screens
- [ ] **Empty states** — better empty state illustrations for all list views

### Phase 4 — Enterprise Features

- [ ] **Role-based access control** — ADMIN / MANAGER / SALES_REP roles with field-level visibility
- [ ] **Email integration** — outbound email via SendGrid/SES from Activity log
- [ ] **Reporting** — exportable sales pipeline reports, lead conversion funnel
- [ ] **Bulk operations** — bulk status update, bulk assignment on leads and contacts
- [ ] **Import/export** — CSV import for leads and contacts
- [ ] **Audit log** — per-entity change history viewer

### Phase 5 — Infrastructure & Delivery

- [ ] **Create missing Docker Compose files** (`nginx.conf`, `prometheus.yml`, `01-init-roles.sh`)
- [ ] **E2E tests** — Playwright tests for critical paths (login → create lead → convert)
- [ ] **CI/CD pipeline** — GitHub Actions: test + build + Docker push on PR merge
- [ ] **Kubernetes manifests** — Helm chart for production deployment
- [ ] **Staging environment** — deploy to a cloud provider for QA

---

## Key Decisions Made (Rationale)

| Decision | Rationale |
|----------|-----------|
| No global `/contacts` endpoint | Backend only exposes contacts at `/accounts/{id}/contacts`. Contact list shows empty state with CTA to accounts. Future work: add global search endpoint. |
| HTML5 native drag-drop for kanban | Avoids Angular CDK dependency; keeps the board lightweight. |
| `tenantSlug` in login payload | Multi-tenant routing — each tenant has its own DB schema; slug identifies which schema to use. |
| `importProvidersFrom(MatDialogModule)` in root | In Angular 17 standalone, `MatDialog` is a service resolved from root injector — not from component imports. |
| `as LeadRequest` cast in form init | Acceptable for now since `LeadRequest` only requires `firstName` + `lastName`. Future: remove cast, initialize all optional fields explicitly. |

---

## How to Pick Up This Work

1. Run the app locally (see [README.md](README.md))
2. Read `.beads/knowledge/` — 18 facts about field names, enums, API shapes, decisions
3. Start with the HIGH PRIORITY gaps above (account autocomplete, contact list)
4. Use `/start-task` in Claude Code to kick off the next feature via the metaswarm pipeline
