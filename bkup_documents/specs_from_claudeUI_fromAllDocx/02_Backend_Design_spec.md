# Enterprise CRM Platform — Backend Design Requirements


**BACKEND DESIGN REQUIREMENT DOCUMENT**
**Enterprise CRM Platform**
*Java 21 · Spring Boot 3.3 · Spring Data JPA · PostgreSQL 15*

| Document Version | v1.0.0 — FINAL DRAFT |
| --- | --- |
| Date | June 2026 |
| Scope | Lead, Opportunity, Account, Contact, Activity APIs |
| Tech Stack | Java 21 LTS, Spring Boot 3.3, Spring Data JPA, PostgreSQL 15 |
| Status | Approved for Engineering Implementation |

# 1. Overview & Purpose
This Backend Design Requirement Document (BDRD) defines the complete technical specification for building the REST API backend of the Enterprise CRM Platform using Java 21 LTS, Spring Boot 3.3, Spring Data JPA, and PostgreSQL 15. It covers three core modules: Lead & Opportunity Management, Account & Contact Management, and Activity & Communication Management.

The document provides architects, tech leads, and engineers with the authoritative reference for: API contract design, request/response DTOs, HTTP status codes, domain-specific error codes, service layer contracts, JPA entity design guidance, caching strategy, security enforcement, and observability instrumentation.

## 1.1 Technology Stack

| Component | Technology / Version |
| --- | --- |
| Runtime | Java 21 LTS (Virtual Threads via Project Loom for high-concurrency I/O) |
| Framework | Spring Boot 3.3.x, Spring MVC, Spring Security 6.x |
| Persistence | Spring Data JPA 3.x, Hibernate 6.4, HikariCP connection pool |
| Database | PostgreSQL 15+ (primary), Redis 7.x (cache + rate-limit store) |
| API Style | RESTful JSON over HTTPS; OpenAPI 3.1 spec auto-generated via springdoc-openapi |
| Auth | Spring Security + OAuth 2.0 Resource Server; JWT (RS256); Tenant resolution via JWT claim |
| Validation | Jakarta Bean Validation 3.0 (Hibernate Validator); custom constraint annotations |
| Mapping | MapStruct 1.6 for Entity ↔ DTO mapping (compile-time, zero-reflection) |
| Async / Events | Spring Events + ApplicationEventPublisher for domain events; Kafka for cross-service events |
| Observability | Micrometer + Prometheus; OpenTelemetry Java agent; Spring Boot Actuator |
| Testing | JUnit 5, Mockito 5, Testcontainers (PG + Redis), RestAssured, ArchUnit |
| Build | Maven 3.9 (multi-module), Spotify Fmt plugin, Checkstyle, SpotBugs |

## 1.2 Module Boundary Map
Each module maps to a bounded context with its own Spring Boot sub-module (Maven artifact), schema-qualified JPA repositories, and dedicated API prefix.

| Module | API Base Path | Core Domain Entities |
| --- | --- | --- |
| Account & Contact Management | /api/v1/accounts, /api/v1/contacts | Account, Contact, ContactRelationship, AccountTeamMember |
| Lead Management | /api/v1/leads | Lead, LeadSource, LeadScoringModel, LeadScoreLog, LeadAssignment |
| Opportunity Management | /api/v1/opportunities, /api/v1/pipelines | Opportunity, Pipeline, PipelineStage, OpportunityContact, LineItem |
| Activity & Communication | /api/v1/activities, /api/v1/tasks | Activity, Task, ActivityParticipant, Attachment, Sequence |

# 2. Cross-Cutting Concerns & Standards
## 2.1 Multi-Tenancy Architecture
Every HTTP request must resolve to a tenant context before any business logic executes. The system uses schema-per-tenant isolation at the database level. The Spring application resolves the tenant from the inbound JWT and routes all JPA operations to the correct PostgreSQL schema via a custom CurrentTenantIdentifierResolver.

### 2.1.1 Tenant Resolution Flow
- JWT Bearer token is validated by Spring Security OAuth2 Resource Server
- TenantContextFilter extracts claim tenant_id and slug from the validated JWT
- TenantContext (ThreadLocal + InheritableThreadLocal for virtual threads) is populated
- HibernateMultiTenantConnectionProvider switches connection to schema tenant_{slug}
- TenantContextFilter clears context in finally block after response is committed

### 2.1.2 Tenant Context Bean
`@Component public class TenantContext {`
`    private static final ThreadLocal<String> TENANT = new InheritableThreadLocal<>();`
`    public static void set(String tenantSlug) { TENANT.set(tenantSlug); }`
`    public static String get() { return TENANT.get(); }`
`    public static void clear() { TENANT.remove(); }`
`}`

## 2.2 Standard API Response Envelope
All API responses use a consistent JSON envelope. Successful responses wrap data in a 'data' key; error responses populate 'error'. The 'meta' block carries pagination, timing, and request tracing information.

### 2.2.1 Success Response Envelope
`{`
`  "status":  "success",`
`  "data":    { /* resource object or array */ },`
`  "meta": {`
`    "requestId":   "uuid-v4",`
`    "timestamp":   "2026-06-11T10:30:00.000Z",`
`    "apiVersion":  "v1",`
`    "tenantId":    "uuid",`
`    "processingMs": 42`
`  }`
`}`

### 2.2.2 Paginated List Response
`{`
`  "status": "success",`
`  "data":   [ /* array of resource objects */ ],`
`  "meta": {`
`    "requestId": "uuid",  "timestamp": "...",`
`    "pagination": {`
`      "page": 1,  "pageSize": 25,  "totalPages": 40,`
`      "totalElements": 1000,  "hasNext": true,  "hasPrevious": false`
`    }`
`  }`
`}`

### 2.2.3 Error Response Envelope
`{`
`  "status":  "error",`
`  "error": {`
`    "code":      "CRM-LEAD-001",`
`    "message":   "Lead not found",`
`    "details":   "No lead exists with id: 550e8400-e29b-41d4-a716-446655440000",`
`    "field":     null,`
`    "timestamp": "2026-06-11T10:30:00.000Z",`
`    "traceId":   "4bf92f3577b34da6a3ce929d0e0e4736"`
`  },`
`  "meta": { "requestId": "uuid", "apiVersion": "v1" }`
`}`

### 2.2.4 Validation Error Response (400)
`{`
`  "status": "error",`
`  "error": {`
`    "code":    "CRM-COMMON-003",`
`    "message": "Validation failed",`
`    "violations": [`
`      { "field": "email", "code": "EMAIL_INVALID", "message": "must be a valid email address" },`
`      { "field": "firstName", "code": "NOT_BLANK",   "message": "must not be blank" }`
`    ]`
`  }`
`}`

## 2.3 Global Error Code Registry
Error codes follow the pattern: CRM-{MODULE}-{NNN} where MODULE is the 3-6 letter module code and NNN is a 3-digit sequence. Error codes are stable identifiers used for client-side handling and support triage.

### 2.3.1 Common / Platform Errors (CRM-COMMON-*)

| HTTP | Error Code | Category | Description |
| --- | --- | --- | --- |
| 400 | CRM-COMMON-001 | Validation | Request body is missing or malformed JSON |
| 400 | CRM-COMMON-002 | Validation | Required request parameter is missing |
| 400 | CRM-COMMON-003 | Validation | Bean validation failed — see violations array |
| 400 | CRM-COMMON-004 | Validation | Invalid UUID format in path variable |
| 400 | CRM-COMMON-005 | Validation | Invalid enum value provided |
| 400 | CRM-COMMON-006 | Validation | Date/time format invalid (expected ISO-8601) |
| 401 | CRM-COMMON-010 | Auth | Missing or malformed Authorization header |
| 401 | CRM-COMMON-011 | Auth | JWT token expired |
| 401 | CRM-COMMON-012 | Auth | JWT signature verification failed |
| 401 | CRM-COMMON-013 | Auth | JWT claim tenant_id missing |
| 403 | CRM-COMMON-020 | Authorization | Insufficient privileges for this operation |
| 403 | CRM-COMMON-021 | Authorization | Cross-tenant data access attempt blocked |
| 403 | CRM-COMMON-022 | Authorization | Feature not available on current plan tier |
| 404 | CRM-COMMON-030 | NotFound | Requested resource not found |
| 409 | CRM-COMMON-040 | Conflict | Optimistic lock conflict — resource was modified concurrently |
| 409 | CRM-COMMON-041 | Conflict | Duplicate resource — unique constraint violated |
| 422 | CRM-COMMON-050 | Business | Business rule violation |
| 429 | CRM-COMMON-060 | RateLimit | API rate limit exceeded |
| 500 | CRM-COMMON-090 | Server | Unexpected internal server error |
| 502 | CRM-COMMON-091 | Server | Upstream service unavailable |
| 503 | CRM-COMMON-092 | Server | Service temporarily unavailable (circuit breaker open) |

## 2.4 Request Validation Standards
All request body fields are validated using Jakarta Bean Validation annotations on DTO classes. The GlobalExceptionHandler (@RestControllerAdvice) catches MethodArgumentNotValidException and ConstraintViolationException and returns CRM-COMMON-003 with a structured violations array.

### 2.4.1 Standard DTO Annotations
`@NotBlank, @NotNull  — required string / object fields`
`@Size(min, max)      — string length constraints`
`@Email               — email format validation`
`@Pattern(regexp)     — custom regex (phone, slug, etc.)`
`@Min / @Max          — numeric range`
`@DecimalMin / Max    — decimal range`
`@Valid               — cascade validation to nested objects`
`@Positive            — must be > 0`
`@FutureOrPresent     — date must not be in the past`

## 2.5 Security & Authorization
### 2.5.1 JWT Claims Structure
`{`
`  "sub":       "user-uuid",`
`  "tenant_id": "tenant-uuid",`
`  "tenant_slug": "acme-corp",`
`  "roles":     ["ROLE_SALES_REP", "ROLE_MANAGER"],`
`  "permissions": ["lead:write", "opportunity:read", "account:admin"],`
`  "plan_tier": "enterprise",`
`  "iss":       "https://auth.crm.example.com",`
`  "exp":       1749636000,`
`  "iat":       1749635100`
`}`

### 2.5.2 Permission Matrix

| Resource | READ | WRITE | DELETE | ADMIN | Minimum Role |
| --- | --- | --- | --- | --- | --- |
| Account | account:read | account:write | account:delete | account:admin | SALES_REP |
| Contact | contact:read | contact:write | contact:delete | contact:admin | SALES_REP |
| Lead | lead:read | lead:write | lead:delete | lead:admin | SDR / SALES_REP |
| Opportunity | opportunity:read | opportunity:write | opportunity:delete | opportunity:admin | SALES_REP |
| Activity | activity:read | activity:write | activity:delete | activity:admin | SALES_REP |
| Pipeline Config | pipeline:read | pipeline:write | — | pipeline:admin | MANAGER |
| Tenant Settings | — |  |  | tenant:admin | ADMIN |

## 2.6 Pagination, Filtering & Sorting
### 2.6.1 Standard Query Parameters

| Parameter | Type | Default | Description |
| --- | --- | --- | --- |
| page | integer | 1 | 1-based page number |
| pageSize | integer (1-200) | 25 | Records per page; max 200 |
| sortBy | string | createdAt | Field name to sort by; dot-notation for nested |
| sortDir | ASC \| DESC | DESC | Sort direction |
| search | string | — | Full-text search query across indexed fields (pg_trgm) |
| filter.* | field-specific | — | Dynamic filter: filter.status=active, filter.ownerId=uuid |
| fields | comma-separated | all | Sparse fieldset: fields=id,name,email (reduces payload) |
| include | comma-separated | — | Sideload relationships: include=account,contacts |

### 2.6.2 Spring Data JPA Specification Pattern
Dynamic filtering uses the Specification<T> pattern from Spring Data JPA. Each module has a dedicated XxxSpecification class with static factory methods that compose Predicate objects based on inbound filter parameters.
`// Example: LeadSpecification`
`public static Specification<Lead> withStatus(LeadStatus s) {`
`    return (root, q, cb) -> s == null ? null : cb.equal(root.get("status"), s);`
`}`
`public static Specification<Lead> withOwner(UUID ownerId) {`
`    return (root, q, cb) -> ownerId == null ? null : cb.equal(root.get("ownerUserId"), ownerId);`
`}`
`// Composed in service:`
`Specification.where(withStatus(filter.status())).and(withOwner(filter.ownerId()))`

## 2.7 Caching Strategy

| Cache Name | Key Pattern | TTL | Eviction Trigger |
| --- | --- | --- | --- |
| crm:accounts:single | tenantSlug:accountId | 30 min | Account update, delete, team change |
| crm:accounts:list | tenantSlug:filterHash | 5 min | Any account mutation in tenant |
| crm:contacts:single | tenantSlug:contactId | 30 min | Contact update, delete |
| crm:leads:single | tenantSlug:leadId | 15 min | Lead update, convert, delete |
| crm:pipelines | tenantSlug | 60 min | Pipeline or stage update |
| crm:lead-sources | tenantSlug | 120 min | Lead source add/update/delete |
| crm:account-stats | tenantSlug:accountId | 30 min | Any account-related mutation |

## 2.8 Observability Standards
All controllers must be instrumented with Micrometer @Timed annotations. All service methods that perform I/O must create OpenTelemetry child spans. Structured logging uses Logback with JSON encoder; all log statements carry traceId, spanId, tenantId, and userId MDC fields.

### 2.8.1 Required MDC Fields (every log statement)
- traceId — W3C trace context trace ID
- spanId — current span ID
- tenantId — resolved tenant UUID
- userId — authenticated user UUID
- requestId — UUID injected by RequestIdFilter
- module — module name (lead, account, opportunity, activity)

### 2.8.2 Standard Metrics
- crm.api.requests.total{module, method, status} — counter
- crm.api.request.duration{module, endpoint} — histogram (p50/p95/p99)
- crm.entity.created.total{entity_type, tenant_id} — counter
- crm.entity.converted.total{entity_type} — counter (leads, opportunities)
- crm.cache.hit.ratio{cache_name} — gauge
- crm.db.query.duration{repository, method} — histogram

# 3. Account & Contact Management Module
The Account & Contact module manages the master data for organizations (accounts) and individuals (contacts). It is the foundational module on which leads, opportunities, and activities are built. All other modules reference accounts and contacts via foreign keys.

## 3.1 Account APIs
### 3.1.1 Account API Endpoint Inventory

| Method | Endpoint | Description |
| --- | --- | --- |
| POST | /api/v1/accounts | Create a new account |
| GET | /api/v1/accounts | List accounts (paginated, filtered, sorted) |
| GET | /api/v1/accounts/{accountId} | Get account by ID |
| PUT | /api/v1/accounts/{accountId} | Full update of an account |
| PATCH | /api/v1/accounts/{accountId} | Partial update of an account |
| DELETE | /api/v1/accounts/{accountId} | Soft-delete an account |
| GET | /api/v1/accounts/{accountId}/hierarchy | Get account parent-child hierarchy tree |
| GET | /api/v1/accounts/{accountId}/contacts | List contacts linked to an account |
| GET | /api/v1/accounts/{accountId}/opportunities | List opportunities for an account |
| GET | /api/v1/accounts/{accountId}/activities | Activity timeline for an account |
| GET | /api/v1/accounts/{accountId}/stats | Aggregated stats (from materialized view) |
| GET | /api/v1/accounts/{accountId}/team | List account team members |
| POST | /api/v1/accounts/{accountId}/team | Add user to account team |
| DELETE | /api/v1/accounts/{accountId}/team/{userId} | Remove user from account team |
| POST | /api/v1/accounts/bulk | Bulk create accounts (max 500 per request) |
| POST | /api/v1/accounts/search | Advanced search with complex filter DSL |
| POST | /api/v1/accounts/merge | Merge duplicate accounts (master + merge-from) |
| POST | /api/v1/accounts/export | Async export to CSV/XLSX (returns job ID) |
| GET | /api/v1/accounts/{accountId}/history | Full change history for compliance |
| GET | /api/v1/accounts/{accountId}/audit | Field-level audit log |

### 3.1.2 POST /api/v1/accounts — Create Account
Creates a new account within the authenticated tenant's schema. Triggers deduplication check, enrichment event, and account-created domain event.

#### Request Body — CreateAccountRequest

| Field | Type | Required | Constraints | Description |
| --- | --- | --- | --- | --- |
| name | String | Yes | 1-500 chars; not blank | Legal or trading name of the organisation |
| type | Enum | Yes | PROSPECT\|CUSTOMER\|PARTNER\|COMPETITOR\|RESELLER\|VENDOR\|OTHER | Account classification |
| website | String | No | Valid URL, max 2048 | Company website; domain extracted automatically |
| phone | String | No | E.164 format | Primary contact phone |
| industryId | Integer | No | Valid industry ID from /api/v1/ref/industries | Industry classification |
| employeeCount | Integer | No | Positive integer | Number of employees |
| annualRevenue | Decimal | No | Positive decimal | Annual revenue in specified currency |
| annualRevenueCurrency | String | No | ISO 4217 3-char code | Currency for annual revenue (default: tenant default) |
| parentAccountId | UUID | No | Must exist in tenant | Links to parent in account hierarchy |
| ownerUserId | UUID | Yes | Must be active user in tenant | Account owner |
| billingAddress | Object | No | See AddressDto | Billing address block |
| shippingAddress | Object | No | See AddressDto | Shipping address block |
| description | String | No | Max 5000 chars | Free-text description |
| tags | String[] | No | Each tag max 50 chars; max 20 tags | Freeform tag list |
| customFields | Object | No | JSON object | Tenant-configured custom field values |

#### AddressDto (nested)

| Field | Type | Required | Constraints | Description |
| --- | --- | --- | --- | --- |
| street | String | No | Max 500 chars | Street address |
| city | String | No | Max 200 chars | City |
| state | String | No | Max 200 chars | State / province |
| postalCode | String | No | Max 30 chars | Postal / ZIP code |
| country | String | No | ISO 3166-1 alpha-2 | 2-letter country code |

#### Success Response — 201 Created
`{ "status":"success", "data": { /* AccountDto — see 3.1.5 */ }, "meta":{...} }`

#### Error Codes — POST /api/v1/accounts

| HTTP | Error Code | Category | Description |
| --- | --- | --- | --- |
| 400 | CRM-COMMON-001 | Validation | Malformed or missing request body |
| 400 | CRM-COMMON-003 | Validation | Bean validation failures (see violations array) |
| 400 | CRM-COMMON-006 | Validation | Invalid date format in contract fields |
| 401 | CRM-COMMON-010 | Auth | Missing/invalid JWT |
| 403 | CRM-ACCT-020 | Authorization | User lacks account:write permission |
| 404 | CRM-ACCT-031 | NotFound | parentAccountId not found in tenant |
| 404 | CRM-ACCT-032 | NotFound | ownerUserId not found or inactive in tenant |
| 409 | CRM-ACCT-041 | Conflict | Duplicate account detected (same domain + name) |
| 422 | CRM-ACCT-051 | Business | Account hierarchy depth exceeds maximum of 5 levels |
| 500 | CRM-COMMON-090 | Server | Unexpected error |

### 3.1.3 GET /api/v1/accounts — List Accounts
Returns a paginated, filterable, sortable list of accounts. Uses Specification<Account> for dynamic query building. Results are cached per tenant+filterHash for 5 minutes.

#### Query Parameters (in addition to standard pagination params)

| Parameter | Type | Description |
| --- | --- | --- |
| filter.type | Enum (multi) | Comma-separated account types: CUSTOMER,PROSPECT |
| filter.status | Enum (multi) | Comma-separated statuses: ACTIVE,INACTIVE |
| filter.ownerId | UUID | Filter by owning sales rep |
| filter.teamId | UUID | Filter by team assignment |
| filter.industryId | Integer | Filter by industry |
| filter.country | String (2) | ISO 3166-1 country code filter |
| filter.minArr | Decimal | Minimum ARR (USD-normalized) |
| filter.maxArr | Decimal | Maximum ARR (USD-normalized) |
| filter.minHealthScore | Integer 0-100 | Minimum health score |
| filter.maxChurnRisk | Integer 0-100 | Maximum churn risk score |
| filter.tags | String (multi) | Comma-separated tags; returns accounts with ALL specified tags |
| filter.hasParent | Boolean | true = child accounts only; false = root accounts only |
| filter.enriched | Boolean | Filter by enrichment status |
| filter.createdAfter | ISO-8601 DateTime | Created on or after this timestamp |
| filter.createdBefore | ISO-8601 DateTime | Created before this timestamp |

#### Error Codes — GET /api/v1/accounts

| HTTP | Error Code | Category | Description |
| --- | --- | --- | --- |
| 400 | CRM-COMMON-005 | Validation | Invalid enum value in filter.type or filter.status |
| 400 | CRM-COMMON-004 | Validation | Invalid UUID in filter.ownerId or filter.teamId |
| 401 | CRM-COMMON-010 | Auth | Missing/invalid JWT |
| 403 | CRM-ACCT-020 | Authorization | User lacks account:read permission |
| 429 | CRM-COMMON-060 | RateLimit | Rate limit exceeded (1000 req/min per tenant) |

### 3.1.4 PATCH /api/v1/accounts/{accountId} — Partial Update
Applies partial updates using JSON Merge Patch semantics. Only fields present in the request body are updated. Null values explicitly clear the field. Uses optimistic locking via @Version on the JPA entity.

#### Request Header
`If-Match: "<eTag>"   (optional but recommended; prevents mid-air collision)`

#### Error Codes — PATCH /api/v1/accounts/{accountId}

| HTTP | Error Code | Category | Description |
| --- | --- | --- | --- |
| 400 | CRM-COMMON-003 | Validation | Validation failure on patched fields |
| 401 | CRM-COMMON-010 | Auth | Missing/invalid JWT |
| 403 | CRM-ACCT-020 | Authorization | User lacks account:write permission |
| 403 | CRM-ACCT-021 | Authorization | User is not owner or team member of this account |
| 404 | CRM-ACCT-030 | NotFound | Account not found or soft-deleted |
| 409 | CRM-COMMON-040 | Conflict | Optimistic lock conflict — entity version mismatch |
| 422 | CRM-ACCT-052 | Business | Cannot change type from CUSTOMER to PROSPECT with open opportunities |
| 422 | CRM-ACCT-053 | Business | Cannot set parentAccountId to a descendant (circular hierarchy) |
| 500 | CRM-COMMON-090 | Server | Unexpected error |

### 3.1.5 AccountDto — Response Representation

| Field | Type | R | V | Description |
| --- | --- | --- | --- | --- |
| accountId | UUID | — |  | Unique identifier |
| name | String | — |  | Account name |
| accountNumber | String | — |  | System-generated account number |
| type | Enum | — |  | Account type |
| status | Enum | — |  | Account status |
| website | String | — |  | Company website |
| domain | String | — |  | Extracted domain (for deduplication display) |
| phone | String | — |  | Primary phone |
| industryId | Integer | — |  | Industry reference ID |
| industryName | String | — |  | Resolved industry name |
| employeeCount | Integer | — |  | Employee headcount |
| employeeBand | Enum | — |  | Employee size band |
| annualRevenue | Decimal | — |  | Annual revenue |
| annualRevenueCurrency | String | — |  | Revenue currency code |
| arr | Decimal | — |  | Annual Recurring Revenue |
| mrr | Decimal | — |  | Monthly Recurring Revenue |
| parentAccountId | UUID | — |  | Parent account ID (null if root) |
| ultimateParentId | UUID | — |  | Top-most parent in hierarchy |
| ownerUserId | UUID | — |  | Owning sales rep user ID |
| teamId | UUID | — |  | Assigned team ID |
| healthScore | Integer | — |  | 0-100 account health score |
| churnRiskScore | Integer | — |  | 0-100 churn risk score |
| npsScore | Integer | — |  | -100 to 100 NPS score |
| billingAddress | Object | — |  | AddressDto |
| shippingAddress | Object | — |  | AddressDto |
| enrichmentSource | String | — |  | Data enrichment provider |
| enrichmentAt | DateTime | — |  | Last enrichment timestamp |
| description | String | — |  | Free-text description |
| tags | String[] | — |  | Tag list |
| customFields | Object | — |  | Tenant custom fields |
| doNotContact | Boolean | — |  | DNC flag |
| createdAt | DateTime | — |  | Creation timestamp |
| updatedAt | DateTime | — |  | Last update timestamp |
| createdBy | UUID | — |  | Creator user ID |
| version | Integer | — |  | Optimistic lock version |

### 3.1.6 POST /api/v1/accounts/merge — Merge Duplicate Accounts
Merges a source account into a master account. All related records (contacts, leads, opportunities, activities) are reparented to the master. The source account is soft-deleted. This operation is transactional and publishes an AccountMergedEvent.

#### Request Body — MergeAccountsRequest

| Field | Type | Required | Constraints | Description |
| --- | --- | --- | --- | --- |
| masterAccountId | UUID | Yes | Must exist, not deleted | Account to merge INTO (survives) |
| mergeFromAccountId | UUID | Yes | Must exist, not deleted; different from master | Account to merge FROM (soft-deleted after merge) |
| fieldResolution | Object | No | Map of field→'master'\|'source' | Override which account's field value wins per field |
| reason | String | Yes | 1-500 chars | Audit reason for the merge |

| HTTP | Error Code | Category | Description |
| --- | --- | --- | --- |
| 400 | CRM-COMMON-003 | Validation | masterAccountId equals mergeFromAccountId |
| 403 | CRM-ACCT-022 | Authorization | User lacks account:admin permission for merge |
| 404 | CRM-ACCT-030 | NotFound | Master or source account not found |
| 409 | CRM-ACCT-042 | Conflict | Merge already in progress for one of the accounts |
| 422 | CRM-ACCT-054 | Business | Cannot merge accounts from different hierarchy trees when child accounts exist |

### 3.1.7 Service Layer Contract — AccountService
`public interface AccountService {`
`  AccountDto           create(CreateAccountRequest req, UserContext ctx);`
`  Page<AccountDto>     list(AccountFilterRequest filter, Pageable page, UserContext ctx);`
`  AccountDto           findById(UUID id, UserContext ctx);`
`  AccountDto           fullUpdate(UUID id, UpdateAccountRequest req, UserContext ctx);`
`  AccountDto           partialUpdate(UUID id, Map<String,Object> patch, UserContext ctx);`
`  void                 softDelete(UUID id, String reason, UserContext ctx);`
`  AccountHierarchyDto  getHierarchy(UUID id, UserContext ctx);`
`  AccountStatsDto      getStats(UUID id, UserContext ctx);`
`  List<AccountDto>     bulkCreate(List<CreateAccountRequest> reqs, UserContext ctx);`
`  AccountDto           merge(MergeAccountsRequest req, UserContext ctx);`
`  JobDto               exportAsync(AccountExportRequest req, UserContext ctx);`
`  Page<AccountHistoryDto> getHistory(UUID id, Pageable page, UserContext ctx);`
`}`

### 3.1.8 JPA Entity Notes — Account
- @Entity @Table(schema = resolved from TenantContext, name = "accounts")
- @Id UUID accountId annotated with @GeneratedValue(generator = "UUID") using UUIDv4
- @Version int version — enables optimistic locking; maps to DB column 'version'
- @CreationTimestamp / @UpdateTimestamp on createdAt / updatedAt
- @Filter(name = "deletedFilter", condition = "is_deleted = false") — applied at SessionFactory level to all queries; hard deletes use separate repository method
- Hierarchy: @ManyToOne(fetch=LAZY) on parentAccount, ultimateParent — never EAGER (N+1 prevention)
- @Embedded AddressEntity for billingAddress and shippingAddress
- customFields stored as @Type(JsonBinaryType) mapped to JSONB column
- tags stored as @ElementCollection with @CollectionTable

## 3.2 Contact APIs
### 3.2.1 Contact API Endpoint Inventory

| Method | Endpoint | Description |
| --- | --- | --- |
| POST | /api/v1/contacts | Create a new contact |
| GET | /api/v1/contacts | List contacts (paginated, filtered) |
| GET | /api/v1/contacts/{contactId} | Get contact by ID |
| PUT | /api/v1/contacts/{contactId} | Full update of a contact |
| PATCH | /api/v1/contacts/{contactId} | Partial update of a contact |
| DELETE | /api/v1/contacts/{contactId} | Soft-delete a contact |
| GET | /api/v1/contacts/{contactId}/activities | Activity timeline for a contact |
| GET | /api/v1/contacts/{contactId}/opportunities | Opportunities linked to a contact |
| GET | /api/v1/contacts/{contactId}/relationships | Org-chart relationships |
| POST | /api/v1/contacts/{contactId}/relationships | Add a contact relationship |
| DELETE | /api/v1/contacts/{contactId}/relationships/{relId} | Remove a relationship |
| POST | /api/v1/contacts/{contactId}/consent | Record GDPR/CCPA consent update |
| GET | /api/v1/contacts/{contactId}/history | Change history for compliance |
| GET | /api/v1/contacts/{contactId}/audit | Field-level audit log |
| POST | /api/v1/contacts/bulk | Bulk create contacts (max 500) |
| POST | /api/v1/contacts/merge | Merge duplicate contacts |
| POST | /api/v1/contacts/search | Advanced search with DSL |

### 3.2.2 POST /api/v1/contacts — Create Contact
#### Request Body — CreateContactRequest

| Field | Type | Required | Constraints | Description |
| --- | --- | --- | --- | --- |
| firstName | String | Yes | 1-200 chars | First name |
| lastName | String | Yes | 1-200 chars | Last name |
| salutation | String | No | Mr\|Mrs\|Ms\|Dr\|Prof\|Mx | Salutation/title |
| accountId | UUID | No | Must exist in tenant | Associated account |
| email | String | No | Valid email; unique per tenant | Primary email address |
| emailSecondary | String | No | Valid email | Secondary email |
| phoneMobile | String | No | E.164 format | Mobile phone |
| phoneWork | String | No | E.164 format | Work phone |
| jobTitle | String | No | Max 300 chars | Job title |
| department | String | No | Max 200 chars | Department |
| seniorityLevel | Enum | No | C_SUITE\|VP\|DIRECTOR\|MANAGER\|IC\|INTERN | Seniority |
| decisionMakerRole | Enum | No | ECONOMIC_BUYER\|TECHNICAL_BUYER\|CHAMPION\|INFLUENCER\|END_USER\|BLOCKER | Buying role |
| mailingAddress | Object | No | AddressDto | Mailing address |
| linkedinUrl | String | No | Valid LinkedIn URL | LinkedIn profile |
| ownerUserId | UUID | Yes | Active user in tenant | Contact owner |
| preferredContactMethod | Enum | No | EMAIL\|PHONE\|LINKEDIN\|SMS\|POSTAL | Preferred channel |
| gdprConsent | Boolean | No | — | Initial GDPR consent value |
| gdprConsentSource | String | No | Max 200 chars | Source of consent (form, phone, etc.) |
| description | String | No | Max 5000 chars | Notes |
| tags | String[] | No | Max 20 tags | Freeform tags |
| customFields | Object | No | JSON object | Custom field values |

#### Error Codes — POST /api/v1/contacts

| HTTP | Error Code | Category | Description |
| --- | --- | --- | --- |
| 400 | CRM-COMMON-003 | Validation | Bean validation failures |
| 401 | CRM-COMMON-010 | Auth | Missing/invalid JWT |
| 403 | CRM-CONT-020 | Authorization | User lacks contact:write permission |
| 404 | CRM-CONT-031 | NotFound | accountId not found in tenant |
| 404 | CRM-CONT-032 | NotFound | ownerUserId not found or inactive |
| 409 | CRM-CONT-041 | Conflict | Email already exists for active contact in this tenant |
| 422 | CRM-CONT-051 | Business | GDPR consent cannot be set to false without ccpaOptOut also being true in EU data residency |
| 500 | CRM-COMMON-090 | Server | Unexpected error |

### 3.2.3 POST /api/v1/contacts/{contactId}/consent — Record Consent
Records a GDPR/CCPA consent change with full audit trail. Immutable — once recorded, consent events cannot be modified, only superseded by newer events.
#### Request Body — ConsentUpdateRequest

| Field | Type | Required | Constraints | Description |
| --- | --- | --- | --- | --- |
| consentType | Enum | Yes | GDPR_MARKETING\|GDPR_PROCESSING\|CCPA_OPT_OUT | Type of consent action |
| consentValue | Boolean | Yes | true=granted, false=withdrawn | Consent decision |
| source | String | Yes | Max 200 chars | Source channel (web_form, phone, email) |
| sourceDetail | String | No | Max 500 chars | URL of consent form, script used, etc. |
| notes | String | No | Max 1000 chars | Additional compliance notes |

| HTTP | Error Code | Category | Description |
| --- | --- | --- | --- |
| 400 | CRM-COMMON-003 | Validation | Invalid consentType or missing required fields |
| 403 | CRM-CONT-022 | Authorization | User lacks contact:write permission |
| 404 | CRM-CONT-030 | NotFound | Contact not found |
| 422 | CRM-CONT-052 | Business | Cannot grant GDPR consent for contact marked DO_NOT_CONTACT |
| 422 | CRM-CONT-053 | Business | Contact is in EU residency — CCPA_OPT_OUT not applicable |

### 3.2.4 Contact Error Code Registry

| HTTP | Error Code | Category | Description |
| --- | --- | --- | --- |
| 400 | CRM-CONT-001 | Validation | Contact request body missing or malformed |
| 403 | CRM-CONT-020 | Authorization | Insufficient permission — contact:write required |
| 403 | CRM-CONT-021 | Authorization | User is not owner of this contact |
| 403 | CRM-CONT-022 | Authorization | Consent update requires contact:write permission |
| 404 | CRM-CONT-030 | NotFound | Contact not found |
| 404 | CRM-CONT-031 | NotFound | accountId not found in tenant |
| 404 | CRM-CONT-032 | NotFound | ownerUserId not found or inactive |
| 409 | CRM-CONT-041 | Conflict | Email already exists for another active contact |
| 409 | CRM-CONT-042 | Conflict | Relationship of this type already exists between these contacts |
| 422 | CRM-CONT-051 | Business | GDPR constraint violation |
| 422 | CRM-CONT-052 | Business | Cannot modify consent for DO_NOT_CONTACT contact |
| 422 | CRM-CONT-053 | Business | Data residency rule violation for consent type |
| 422 | CRM-CONT-054 | Business | Cannot merge contact linked to open opportunities without reassignment |
| 422 | CRM-CONT-055 | Business | Relationship would create a circular reference in org chart |

# 4. Lead Management Module
The Lead module manages the pre-qualification lifecycle from initial capture to conversion into Account + Contact + Opportunity, or disqualification. It integrates with the scoring engine, assignment rules, and nurture sequences.

## 4.1 Lead API Endpoint Inventory

| Method | Endpoint | Description |
| --- | --- | --- |
| POST | /api/v1/leads | Capture a new lead |
| GET | /api/v1/leads | List leads (paginated, filtered) |
| GET | /api/v1/leads/{leadId} | Get lead by ID |
| PUT | /api/v1/leads/{leadId} | Full update of a lead |
| PATCH | /api/v1/leads/{leadId} | Partial update of a lead |
| DELETE | /api/v1/leads/{leadId} | Soft-delete a lead |
| POST | /api/v1/leads/{leadId}/convert | Convert lead to Account + Contact + Opportunity |
| POST | /api/v1/leads/{leadId}/disqualify | Mark lead as disqualified with reason |
| POST | /api/v1/leads/{leadId}/recycle | Recycle disqualified lead back to open |
| POST | /api/v1/leads/{leadId}/reassign | Reassign lead to a different owner |
| POST | /api/v1/leads/{leadId}/score | Trigger manual lead score recalculation |
| GET | /api/v1/leads/{leadId}/score-history | Lead score change log |
| GET | /api/v1/leads/{leadId}/activities | Activity timeline for a lead |
| GET | /api/v1/leads/{leadId}/history | Full change history |
| GET | /api/v1/leads/{leadId}/audit | Field-level audit log |
| POST | /api/v1/leads/bulk | Bulk create leads (max 1000) |
| POST | /api/v1/leads/bulk-assign | Bulk reassign multiple leads |
| POST | /api/v1/leads/search | Advanced search with DSL |
| POST | /api/v1/leads/import | Async CSV import (returns job ID) |
| POST | /api/v1/leads/export | Async export to CSV/XLSX (returns job ID) |
| GET | /api/v1/leads/funnel | Lead funnel analytics (from materialized view) |
| GET | /api/v1/lead-sources | List lead sources |
| POST | /api/v1/lead-sources | Create lead source |
| PATCH | /api/v1/lead-sources/{sourceId} | Update lead source |
| DELETE | /api/v1/lead-sources/{sourceId} | Deactivate lead source |
| GET | /api/v1/lead-scoring-models | List scoring models |
| POST | /api/v1/lead-scoring-models | Create scoring model |
| GET | /api/v1/lead-scoring-models/{modelId} | Get scoring model detail |
| PUT | /api/v1/lead-scoring-models/{modelId} | Update scoring model config |

## 4.2 POST /api/v1/leads — Capture Lead
### Request Body — CreateLeadRequest

| Field | Type | Required | Constraints | Description |
| --- | --- | --- | --- | --- |
| firstName | String | Yes | 1-200 chars | Lead first name |
| lastName | String | Yes | 1-200 chars | Lead last name |
| salutation | String | No | Mr\|Mrs\|Ms\|Dr\|Prof\|Mx | Title |
| companyName | String | No | 1-500 chars | Company name |
| jobTitle | String | No | Max 300 chars | Job title |
| email | String | No | Valid email format | Primary email |
| phone | String | No | E.164 format | Phone number |
| phoneMobile | String | No | E.164 format | Mobile number |
| website | String | No | Valid URL | Company website |
| industryId | Integer | No | Valid industry ID | Industry classification |
| employeeCount | Integer | No | Positive integer | Number of employees |
| annualRevenue | Decimal | No | Positive decimal | Estimated annual revenue |
| annualRevenueCurrency | String | No | ISO 4217 | Revenue currency |
| street | String | No | Max 500 chars | Street address |
| city | String | No | Max 200 chars | City |
| state | String | No | Max 200 chars | State/province |
| postalCode | String | No | Max 30 chars | Postal code |
| country | String | No | ISO 3166-1 alpha-2 | Country |
| linkedinUrl | String | No | Valid LinkedIn URL | LinkedIn profile |
| sourceId | UUID | No | Valid source ID | Lead source reference |
| sourceDetail | String | No | Max 500 chars | Source sub-detail (campaign, keyword) |
| utmSource | String | No | Max 255 chars | UTM source |
| utmMedium | String | No | Max 255 chars | UTM medium |
| utmCampaign | String | No | Max 255 chars | UTM campaign |
| utmTerm | String | No | Max 255 chars | UTM term |
| utmContent | String | No | Max 255 chars | UTM content |
| ownerUserId | UUID | No | Active user; if null → assignment rule applied | Assigned owner |
| status | Enum | No | NEW (default)\|OPEN\|WORKING\|NURTURING | Initial status |
| rating | Enum | No | HOT\|WARM\|COLD\|UNRATED | Lead rating |
| priority | Enum | No | CRITICAL\|HIGH\|MEDIUM(default)\|LOW | Priority |
| description | String | No | Max 5000 chars | Notes |
| tags | String[] | No | Max 20 tags | Tags |
| customFields | Object | No | JSON object | Custom field values |
| gdprConsent | Boolean | No | — | GDPR consent at capture |
| gdprConsentSource | String | No | Max 200 chars | Source of consent |

#### Success Response — 201 Created
Returns the created LeadDto (see 4.7) including system-assigned leadId, leadScore (initial calculation), and assignedAt timestamp.

#### Error Codes — POST /api/v1/leads

| HTTP | Error Code | Category | Description |
| --- | --- | --- | --- |
| 400 | CRM-COMMON-001 | Validation | Missing or malformed request body |
| 400 | CRM-COMMON-003 | Validation | Validation failures (firstName, lastName required) |
| 400 | CRM-LEAD-001 | Validation | Either email or phone must be provided |
| 401 | CRM-COMMON-010 | Auth | Missing/invalid JWT |
| 403 | CRM-LEAD-020 | Authorization | User lacks lead:write permission |
| 404 | CRM-LEAD-031 | NotFound | sourceId not found or inactive |
| 404 | CRM-LEAD-032 | NotFound | ownerUserId not found or inactive |
| 409 | CRM-LEAD-041 | Conflict | Duplicate lead — same email exists as active lead (use merge or recycle) |
| 500 | CRM-COMMON-090 | Server | Unexpected error |

## 4.3 POST /api/v1/leads/{leadId}/convert — Convert Lead
The most complex operation in the Lead module. Converts a lead into a Contact (new or matched), Account (new or matched), and optionally an Opportunity. The entire operation runs in a single @Transactional boundary. Fires LeadConvertedEvent after commit.

### Request Body — ConvertLeadRequest

| Field | Type | Required | Constraints | Description |
| --- | --- | --- | --- | --- |
| createAccount | Boolean | Yes | — | true = create new Account from lead data |
| existingAccountId | UUID | No | Required if createAccount=false | Link to an existing account |
| accountName | String | ConditionallyRequired | Required if createAccount=true | Override account name (defaults to companyName) |
| createContact | Boolean | Yes | — | true = create new Contact from lead data |
| existingContactId | UUID | No | Required if createContact=false | Link to an existing contact |
| createOpportunity | Boolean | Yes | — | true = create an Opportunity on conversion |
| opportunityName | String | ConditionallyRequired | Required if createOpportunity=true, max 500 | Opportunity name |
| opportunityAmount | Decimal | No | Positive decimal | Estimated deal value |
| opportunityCurrency | String | No | ISO 4217 | Deal currency |
| pipelineId | UUID | ConditionallyRequired | Required if createOpportunity=true | Target pipeline |
| stageId | UUID | ConditionallyRequired | Required if createOpportunity=true | Initial stage |
| closeDate | Date | ConditionallyRequired | Required if createOpportunity=true; future date | Expected close date |
| opportunityOwnerId | UUID | No | Active user; defaults to lead owner | Opportunity owner |
| conversionNote | String | No | Max 2000 chars | Note recorded as activity on conversion |

### Success Response — 200 OK
`{`
`  "status": "success",`
`  "data": {`
`    "leadId":         "uuid",`
`    "convertedAt":    "2026-06-11T10:30:00Z",`
`    "accountId":      "uuid | null",`
`    "accountCreated": true,`
`    "contactId":      "uuid | null",`
`    "contactCreated": true,`
`    "opportunityId":  "uuid | null",`
`    "opportunityCreated": true`
`  }`
`}`

### Error Codes — POST /api/v1/leads/{leadId}/convert

| HTTP | Error Code | Category | Description |
| --- | --- | --- | --- |
| 400 | CRM-LEAD-002 | Validation | createAccount=false but existingAccountId not provided |
| 400 | CRM-LEAD-003 | Validation | createContact=false but existingContactId not provided |
| 400 | CRM-LEAD-004 | Validation | createOpportunity=true but pipelineId/stageId/closeDate missing |
| 400 | CRM-LEAD-005 | Validation | closeDate is in the past |
| 401 | CRM-COMMON-010 | Auth | Missing/invalid JWT |
| 403 | CRM-LEAD-020 | Authorization | User lacks lead:write permission |
| 403 | CRM-LEAD-021 | Authorization | User lacks account:write permission (needed for account creation) |
| 403 | CRM-LEAD-022 | Authorization | User lacks opportunity:write permission (needed for opportunity creation) |
| 404 | CRM-LEAD-030 | NotFound | Lead not found |
| 404 | CRM-LEAD-033 | NotFound | existingAccountId not found in tenant |
| 404 | CRM-LEAD-034 | NotFound | existingContactId not found in tenant |
| 404 | CRM-LEAD-035 | NotFound | pipelineId not found in tenant |
| 404 | CRM-LEAD-036 | NotFound | stageId not found in specified pipeline |
| 409 | CRM-LEAD-042 | Conflict | Lead is already converted |
| 409 | CRM-LEAD-043 | Conflict | Lead is disqualified — must recycle before converting |
| 422 | CRM-LEAD-051 | Business | existingContactId is already linked to a different account than existingAccountId |
| 422 | CRM-LEAD-052 | Business | Selected pipeline stage is a closed-won or closed-lost stage |
| 500 | CRM-COMMON-090 | Server | Unexpected error — full transaction rolled back |

## 4.4 POST /api/v1/leads/{leadId}/disqualify
### Request Body — DisqualifyLeadRequest

| Field | Type | Required | Constraints | Description |
| --- | --- | --- | --- | --- |
| reason | String | Yes | Max 200 chars; not blank | Disqualification reason category |
| detail | String | No | Max 2000 chars | Detailed explanation |
| doNotContact | Boolean | No | Default false | Set DNC flag on lead |

| HTTP | Error Code | Category | Description |
| --- | --- | --- | --- |
| 400 | CRM-COMMON-003 | Validation | reason is blank or missing |
| 403 | CRM-LEAD-020 | Authorization | User lacks lead:write permission |
| 404 | CRM-LEAD-030 | NotFound | Lead not found |
| 409 | CRM-LEAD-044 | Conflict | Lead is already disqualified |
| 409 | CRM-LEAD-045 | Conflict | Lead is already converted — cannot disqualify a converted lead |

## 4.5 POST /api/v1/leads/{leadId}/score — Trigger Score Recalculation
Triggers a synchronous lead score recalculation using the tenant's active scoring model. Returns the updated score along with signal breakdown. Also appends a record to the lead_score_log table.
### Request Body — ScoreLeadRequest

| Field | Type | Required | Constraints | Description |
| --- | --- | --- | --- | --- |
| scoringModelId | UUID | No | If omitted, uses tenant default scoring model | Override scoring model to use |
| includeBreakdown | Boolean | No | Default true | Include per-signal score breakdown in response |

### Success Response — 200 OK
`{`
`  "status": "success",`
`  "data": {`
`    "leadId": "uuid",`
`    "scoreBefore": 42,  "scoreAfter": 67,`
`    "demographicScore": 70,  "behavioralScore": 65,  "firmographicScore": 60,`
`    "conversionProbability": 0.3412,`
`    "breakdown": [`
`      { "signal": "job_title_match",    "weight": 0.2, "value": 1.0, "contribution": 14 },`
`      { "signal": "company_size_band",  "weight": 0.15,"value": 0.8, "contribution": 9  },`
`      { "signal": "email_engagement",   "weight": 0.3, "value": 0.5, "contribution": 15 }`
`    ],`
`    "calculatedAt": "2026-06-11T10:30:00Z",`
`    "scoringModelId": "uuid",  "scoringModelName": "Enterprise ICP v3"`
`  }`
`}`

| HTTP | Error Code | Category | Description |
| --- | --- | --- | --- |
| 403 | CRM-LEAD-020 | Authorization | User lacks lead:write permission |
| 404 | CRM-LEAD-030 | NotFound | Lead not found |
| 404 | CRM-LEAD-037 | NotFound | scoringModelId not found or inactive |
| 409 | CRM-LEAD-046 | Conflict | Lead is converted or deleted — scoring not applicable |
| 422 | CRM-LEAD-053 | Business | No active scoring model configured for tenant |
| 503 | CRM-LEAD-090 | Server | ML scoring service unavailable (circuit breaker open) |

## 4.6 Lead Module Error Code Registry

| HTTP | Error Code | Category | Description |
| --- | --- | --- | --- |
| 400 | CRM-LEAD-001 | Validation | email or phone required on lead creation |
| 400 | CRM-LEAD-002 | Validation | existingAccountId required when createAccount=false |
| 400 | CRM-LEAD-003 | Validation | existingContactId required when createContact=false |
| 400 | CRM-LEAD-004 | Validation | pipelineId/stageId/closeDate required when createOpportunity=true |
| 400 | CRM-LEAD-005 | Validation | closeDate must be a future date |
| 403 | CRM-LEAD-020 | Authorization | lead:write permission required |
| 403 | CRM-LEAD-021 | Authorization | account:write permission required for account creation on convert |
| 403 | CRM-LEAD-022 | Authorization | opportunity:write permission required for opp creation on convert |
| 404 | CRM-LEAD-030 | NotFound | Lead not found or soft-deleted |
| 404 | CRM-LEAD-031 | NotFound | Lead source ID not found |
| 404 | CRM-LEAD-032 | NotFound | Owner user not found |
| 404 | CRM-LEAD-033 | NotFound | existingAccountId not found |
| 404 | CRM-LEAD-034 | NotFound | existingContactId not found |
| 404 | CRM-LEAD-035 | NotFound | pipelineId not found |
| 404 | CRM-LEAD-036 | NotFound | stageId not found in pipeline |
| 404 | CRM-LEAD-037 | NotFound | Scoring model not found |
| 409 | CRM-LEAD-041 | Conflict | Duplicate lead (same email already active) |
| 409 | CRM-LEAD-042 | Conflict | Lead already converted |
| 409 | CRM-LEAD-043 | Conflict | Lead is disqualified — recycle first |
| 409 | CRM-LEAD-044 | Conflict | Lead already disqualified |
| 409 | CRM-LEAD-045 | Conflict | Cannot disqualify a converted lead |
| 409 | CRM-LEAD-046 | Conflict | Cannot score a converted or deleted lead |
| 422 | CRM-LEAD-051 | Business | Contact-account mismatch on convert |
| 422 | CRM-LEAD-052 | Business | Closed stage selected on convert |
| 422 | CRM-LEAD-053 | Business | No active scoring model configured |
| 503 | CRM-LEAD-090 | Server | ML scoring service unavailable |

## 4.7 LeadDto — Response Representation

| Field | Type | R | V | Description |
| --- | --- | --- | --- | --- |
| leadId | UUID | — |  | Unique identifier |
| firstName | String | — |  | First name |
| lastName | String | — |  | Last name |
| fullName | String | — |  | Computed full name |
| companyName | String | — |  | Company / organisation |
| jobTitle | String | — |  | Job title |
| email | String | — |  | Primary email |
| phone | String | — |  | Primary phone |
| phoneMobile | String | — |  | Mobile phone |
| website | String | — |  | Company website |
| industryId | Integer | — |  | Industry ID |
| industryName | String | — |  | Resolved industry name |
| status | Enum | — |  | Lead lifecycle status |
| rating | Enum | — |  | HOT\|WARM\|COLD\|UNRATED |
| priority | Enum | — |  | CRITICAL\|HIGH\|MEDIUM\|LOW |
| leadScore | Integer | — |  | 0-100 composite score |
| demographicScore | Integer | — |  | Demographic sub-score |
| behavioralScore | Integer | — |  | Behavioral sub-score |
| firmographicScore | Integer | — |  | Firmographic sub-score |
| conversionProbability | Decimal | — |  | 0-1 ML-predicted probability |
| sourceId | UUID | — |  | Lead source reference |
| sourceName | String | — |  | Resolved source name |
| utmSource | String | — |  | UTM source |
| utmCampaign | String | — |  | UTM campaign |
| ownerUserId | UUID | — |  | Owner user ID |
| teamId | UUID | — |  | Team ID |
| assignedAt | DateTime | — |  | When lead was assigned to current owner |
| isConverted | Boolean | — |  | Conversion flag |
| convertedAt | DateTime | — |  | Conversion timestamp (null if not converted) |
| convertedAccountId | UUID | — |  | Created/linked account on conversion |
| convertedContactId | UUID | — |  | Created/linked contact on conversion |
| convertedOpportunityId | UUID | — |  | Created opportunity on conversion |
| disqualifiedAt | DateTime | — |  | Disqualification timestamp |
| disqualificationReason | String | — |  | Reason for disqualification |
| address | Object | — |  | AddressDto (street, city, state, postalCode, country) |
| linkedinUrl | String | — |  | LinkedIn profile URL |
| tags | String[] | — |  | Tags |
| customFields | Object | — |  | Custom fields |
| gdprConsent | Boolean | — |  | GDPR consent flag |
| doNotContact | Boolean | — |  | DNC flag |
| createdAt | DateTime | — |  | Creation timestamp |
| updatedAt | DateTime | — |  | Last update timestamp |
| version | Integer | — |  | Optimistic lock version |

# 5. Opportunity & Pipeline Management Module
The Opportunity module manages the revenue pipeline from deal creation through close. It includes pipeline and stage configuration, opportunity lifecycle (stage progression, close, forecasting), team and contact associations, and product line items.

## 5.1 Pipeline Configuration APIs

| Method | Endpoint | Description |
| --- | --- | --- |
| GET | /api/v1/pipelines | List all pipelines for tenant |
| POST | /api/v1/pipelines | Create a new pipeline |
| GET | /api/v1/pipelines/{pipelineId} | Get pipeline with all stages |
| PUT | /api/v1/pipelines/{pipelineId} | Update pipeline settings |
| DELETE | /api/v1/pipelines/{pipelineId} | Deactivate pipeline (must be empty) |
| GET | /api/v1/pipelines/{pipelineId}/stages | List stages for a pipeline |
| POST | /api/v1/pipelines/{pipelineId}/stages | Add a stage to the pipeline |
| PUT | /api/v1/pipelines/{pipelineId}/stages/{stageId} | Update stage settings |
| DELETE | /api/v1/pipelines/{pipelineId}/stages/{stageId} | Delete stage (must be empty) |
| POST | /api/v1/pipelines/{pipelineId}/stages/reorder | Reorder stages |

### 5.1.1 POST /api/v1/pipelines — Create Pipeline
#### Request Body — CreatePipelineRequest

| Field | Type | Required | Constraints | Description |
| --- | --- | --- | --- | --- |
| name | String | Yes | 1-200 chars | Pipeline name |
| description | String | No | Max 500 chars | Pipeline description |
| currencyCode | String | No | ISO 4217; default USD | Default currency for deals |
| teamId | UUID | No | Valid team ID | Scope pipeline to a team (null=global) |
| isDefault | Boolean | No | Default false | Set as tenant default pipeline |
| stages | Array | Yes | Min 2 stages; at least 1 open + 1 terminal | Initial stage definitions |

#### StageDefinitionDto (nested in stages array)

| Field | Type | Required | Constraints | Description |
| --- | --- | --- | --- | --- |
| name | String | Yes | 1-200 chars | Stage name |
| stageOrder | Integer | Yes | Unique within pipeline; 1-based | Display order |
| probability | Integer | Yes | 0-100 | Default win probability % for this stage |
| stageType | Enum | Yes | OPEN\|WON\|LOST\|ABANDONED | Stage terminal type |
| daysInStageWarning | Integer | No | Positive integer | Alert if deal stuck longer than N days |
| requiredFields | String[] | No | Field names array | Fields required before advancing past this stage |

| HTTP | Error Code | Category | Description |
| --- | --- | --- | --- |
| 400 | CRM-COMMON-003 | Validation | Stage validation failures |
| 400 | CRM-PIPE-001 | Validation | Pipeline must have exactly one WON stage and one LOST stage |
| 400 | CRM-PIPE-002 | Validation | Stage stageOrder values must be unique within the pipeline |
| 403 | CRM-PIPE-020 | Authorization | pipeline:write permission required |
| 409 | CRM-PIPE-041 | Conflict | Pipeline with this name already exists for this team/global scope |
| 422 | CRM-PIPE-051 | Business | Cannot have more than 20 stages per pipeline |

## 5.2 Opportunity CRUD APIs

| Method | Endpoint | Description |
| --- | --- | --- |
| POST | /api/v1/opportunities | Create a new opportunity |
| GET | /api/v1/opportunities | List opportunities (paginated, filtered) |
| GET | /api/v1/opportunities/{opportunityId} | Get opportunity by ID |
| PUT | /api/v1/opportunities/{opportunityId} | Full update |
| PATCH | /api/v1/opportunities/{opportunityId} | Partial update |
| DELETE | /api/v1/opportunities/{opportunityId} | Soft-delete opportunity |
| POST | /api/v1/opportunities/{opportunityId}/stage | Advance/move to a different stage |
| POST | /api/v1/opportunities/{opportunityId}/close-won | Mark as Closed Won |
| POST | /api/v1/opportunities/{opportunityId}/close-lost | Mark as Closed Lost |
| POST | /api/v1/opportunities/{opportunityId}/reopen | Reopen a closed opportunity |
| GET | /api/v1/opportunities/{opportunityId}/stage-history | Stage transition history |
| GET | /api/v1/opportunities/{opportunityId}/contacts | List associated contacts |
| POST | /api/v1/opportunities/{opportunityId}/contacts | Add contact to opportunity |
| DELETE | /api/v1/opportunities/{opportunityId}/contacts/{contactId} | Remove contact |
| GET | /api/v1/opportunities/{opportunityId}/team | Opportunity team members |
| POST | /api/v1/opportunities/{opportunityId}/team | Add team member / set split |
| PUT | /api/v1/opportunities/{opportunityId}/team/{userId} | Update split/role |
| DELETE | /api/v1/opportunities/{opportunityId}/team/{userId} | Remove team member |
| GET | /api/v1/opportunities/{opportunityId}/line-items | List product line items |
| POST | /api/v1/opportunities/{opportunityId}/line-items | Add line item |
| PUT | /api/v1/opportunities/{opportunityId}/line-items/{itemId} | Update line item |
| DELETE | /api/v1/opportunities/{opportunityId}/line-items/{itemId} | Remove line item |
| GET | /api/v1/opportunities/{opportunityId}/activities | Activity timeline |
| GET | /api/v1/opportunities/{opportunityId}/history | Change history |
| GET | /api/v1/opportunities/{opportunityId}/audit | Field-level audit |
| GET | /api/v1/opportunities/forecast | Revenue forecast (rollup) |
| GET | /api/v1/opportunities/board | Pipeline Kanban board view |
| POST | /api/v1/opportunities/search | Advanced search with DSL |

## 5.3 POST /api/v1/opportunities — Create Opportunity
### Request Body — CreateOpportunityRequest

| Field | Type | Required | Constraints | Description |
| --- | --- | --- | --- | --- |
| name | String | Yes | 1-500 chars | Opportunity name / deal name |
| accountId | UUID | Yes | Must exist in tenant | Associated account |
| primaryContactId | UUID | No | Must exist in tenant | Primary deal contact |
| leadId | UUID | No | Lead that originated this deal | Source lead (if from conversion) |
| pipelineId | UUID | Yes | Active pipeline in tenant | Target pipeline |
| stageId | UUID | Yes | Stage in specified pipeline | Initial stage |
| amount | Decimal | No | Positive decimal | Deal value |
| amountCurrency | String | No | ISO 4217; default pipeline currency | Deal currency |
| probability | Integer | No | 0-100; default from stage | Win probability override |
| forecastCategory | Enum | No | PIPELINE(default)\|BEST_CASE\|COMMIT | Forecast category |
| closeDate | Date | Yes | Future date; ISO-8601 | Expected close date |
| ownerUserId | UUID | Yes | Active user | Deal owner |
| teamId | UUID | No | Valid team | Team assignment |
| dealType | Enum | No | NEW_BUSINESS\|UPSELL\|CROSS_SELL\|RENEWAL\|EXPANSION\|DOWNGRADE | Deal type |
| businessType | Enum | No | DIRECT\|CHANNEL\|PARTNER\|SELF_SERVE | Business type |
| nextStep | String | No | Max 2000 chars | Next action description |
| nextStepDate | Date | No | Future date | Date for next step |
| description | String | No | Max 5000 chars | Deal description |
| competitors | String[] | No | Max 10; each max 200 chars | Known competitors |
| tags | String[] | No | Max 20 tags | Tags |
| customFields | Object | No | JSON object | Custom field values |

#### Error Codes — POST /api/v1/opportunities

| HTTP | Error Code | Category | Description |
| --- | --- | --- | --- |
| 400 | CRM-COMMON-003 | Validation | Required field validation failures |
| 400 | CRM-OPP-001 | Validation | closeDate must be a future date |
| 400 | CRM-OPP-002 | Validation | probability override must be 0-100 |
| 401 | CRM-COMMON-010 | Auth | Missing/invalid JWT |
| 403 | CRM-OPP-020 | Authorization | opportunity:write permission required |
| 404 | CRM-OPP-031 | NotFound | accountId not found in tenant |
| 404 | CRM-OPP-032 | NotFound | pipelineId not found or inactive |
| 404 | CRM-OPP-033 | NotFound | stageId not found in specified pipeline |
| 404 | CRM-OPP-034 | NotFound | primaryContactId not found in tenant |
| 409 | CRM-OPP-041 | Conflict | Opportunity name already exists in this account (configurable uniqueness) |
| 422 | CRM-OPP-051 | Business | Selected stage is a closed-won or closed-lost terminal stage |
| 422 | CRM-OPP-052 | Business | primaryContactId is not linked to the specified accountId |
| 500 | CRM-COMMON-090 | Server | Unexpected error |

## 5.4 POST /api/v1/opportunities/{id}/stage — Stage Transition
Moves an opportunity to a new stage. Validates entry criteria for the target stage. Records stage transition in opportunity_stage_history. Publishes OpportunityStageChangedEvent. The previous stage's exited_at is set to NOW().

### Request Body — StageTransitionRequest

| Field | Type | Required | Constraints | Description |
| --- | --- | --- | --- | --- |
| targetStageId | UUID | Yes | Stage must be in same pipeline | Target pipeline stage |
| note | String | No | Max 2000 chars | Reason/note for stage change |
| nextStep | String | No | Max 2000 chars | Updated next step |
| nextStepDate | Date | No | Future date | Updated next step date |
| forecastCategory | Enum | No | PIPELINE\|BEST_CASE\|COMMIT | Override forecast category |

| HTTP | Error Code | Category | Description |
| --- | --- | --- | --- |
| 400 | CRM-OPP-003 | Validation | targetStageId is required |
| 403 | CRM-OPP-020 | Authorization | opportunity:write required |
| 404 | CRM-OPP-030 | NotFound | Opportunity not found |
| 404 | CRM-OPP-033 | NotFound | targetStageId not found in opportunity's pipeline |
| 409 | CRM-OPP-042 | Conflict | Opportunity is already in a closed stage — use /reopen first |
| 422 | CRM-OPP-053 | Business | Required fields for target stage not complete |
| 422 | CRM-OPP-054 | Business | Cannot skip stages when skipStages=false on pipeline config |

## 5.5 POST /api/v1/opportunities/{id}/close-won — Close Won
### Request Body — CloseWonRequest

| Field | Type | Required | Constraints | Description |
| --- | --- | --- | --- | --- |
| winReason | String | Yes | Max 300 chars | Primary win reason category |
| winDetail | String | No | Max 2000 chars | Detailed win description |
| actualCloseDate | Date | No | Default: today | Override close date if different from planned |
| finalAmount | Decimal | No | Positive decimal | Final contracted amount if different from opportunity amount |
| note | String | No | Max 2000 chars | Closing note (logged as activity) |

| HTTP | Error Code | Category | Description |
| --- | --- | --- | --- |
| 403 | CRM-OPP-020 | Authorization | opportunity:write required |
| 404 | CRM-OPP-030 | NotFound | Opportunity not found |
| 409 | CRM-OPP-043 | Conflict | Opportunity already closed |
| 422 | CRM-OPP-055 | Business | Required MEDDIC fields not complete for pipeline close gate |
| 422 | CRM-OPP-056 | Business | Split percentages do not sum to 100% — fix team splits first |
| 422 | CRM-OPP-057 | Business | No contacts marked as primary on this opportunity |

## 5.6 GET /api/v1/opportunities/forecast — Revenue Forecast
Returns a revenue forecast rollup grouped by pipeline, forecast category, and time period. Uses a combination of JPA aggregate queries and Redis caching (5-minute TTL). Supports multi-currency with USD normalization.

#### Query Parameters

| Parameter | Type | Description |
| --- | --- | --- |
| pipelineId | UUID (optional) | Filter to specific pipeline; omit for all pipelines |
| ownerId | UUID (optional) | Filter to specific owner |
| teamId | UUID (optional) | Filter to specific team |
| period | Enum | CURRENT_MONTH\|CURRENT_QUARTER\|CURRENT_YEAR\|NEXT_QUARTER\|CUSTOM |
| startDate | Date (conditional) | Required when period=CUSTOM |
| endDate | Date (conditional) | Required when period=CUSTOM |
| groupBy | Enum | OWNER\|TEAM\|PIPELINE\|STAGE\|DEAL_TYPE\|MONTH\|WEEK |
| currency | String | ISO 4217; default USD (all amounts normalized) |

#### Sample Response
`{`
`  "data": {`
`    "totalOpenPipeline": 4250000.00,`
`    "totalWeightedPipeline": 1987500.00,`
`    "totalCommit": 850000.00,`
`    "totalBestCase": 1200000.00,`
`    "currency": "USD",`
`    "period": { "start": "2026-06-01", "end": "2026-06-30" },`
`    "groups": [`
`      { "key": "COMMIT", "label": "Commit",`
`        "amount": 850000.00, "weighted": 722500.00, "count": 12 },`
`      { "key": "BEST_CASE", "label": "Best Case",`
`        "amount": 1200000.00, "weighted": 720000.00, "count": 18 }`
`    ]`
`  }`
`}`

| HTTP | Error Code | Category | Description |
| --- | --- | --- | --- |
| 400 | CRM-OPP-004 | Validation | period=CUSTOM but startDate or endDate missing |
| 400 | CRM-OPP-005 | Validation | startDate must be before endDate |
| 400 | CRM-OPP-006 | Validation | Date range cannot exceed 24 months |
| 403 | CRM-OPP-020 | Authorization | opportunity:read required |
| 404 | CRM-OPP-032 | NotFound | pipelineId not found |

## 5.7 Opportunity Error Code Registry

| HTTP | Error Code | Category | Description |
| --- | --- | --- | --- |
| 400 | CRM-OPP-001 | Validation | closeDate must be a future date |
| 400 | CRM-OPP-002 | Validation | probability must be 0-100 |
| 400 | CRM-OPP-003 | Validation | targetStageId required for stage transition |
| 400 | CRM-OPP-004 | Validation | startDate/endDate required for CUSTOM period forecast |
| 400 | CRM-OPP-005 | Validation | startDate must precede endDate |
| 400 | CRM-OPP-006 | Validation | Forecast date range exceeds 24-month maximum |
| 403 | CRM-OPP-020 | Authorization | opportunity:read or :write permission required |
| 403 | CRM-OPP-021 | Authorization | User is not owner or team member of opportunity |
| 404 | CRM-OPP-030 | NotFound | Opportunity not found |
| 404 | CRM-OPP-031 | NotFound | accountId not found |
| 404 | CRM-OPP-032 | NotFound | pipelineId not found |
| 404 | CRM-OPP-033 | NotFound | stageId not found in pipeline |
| 404 | CRM-OPP-034 | NotFound | primaryContactId not found |
| 404 | CRM-OPP-035 | NotFound | Line item not found |
| 409 | CRM-OPP-041 | Conflict | Duplicate opportunity name in account |
| 409 | CRM-OPP-042 | Conflict | Opportunity already closed — reopen before modifying stage |
| 409 | CRM-OPP-043 | Conflict | Opportunity already in a closed state |
| 422 | CRM-OPP-051 | Business | Terminal stage selected on creation |
| 422 | CRM-OPP-052 | Business | Contact not linked to opportunity's account |
| 422 | CRM-OPP-053 | Business | Stage entry criteria not met |
| 422 | CRM-OPP-054 | Business | Stage skipping not permitted on this pipeline |
| 422 | CRM-OPP-055 | Business | Close gate: required MEDDIC fields incomplete |
| 422 | CRM-OPP-056 | Business | Team splits do not sum to 100% |
| 422 | CRM-OPP-057 | Business | No primary contact assigned |
| 422 | CRM-OPP-058 | Business | Cannot delete pipeline with active opportunities |
| 422 | CRM-OPP-059 | Business | Cannot delete stage with active opportunities |

# 6. Activity & Communication Management Module
The Activity module is the central hub for all interactions logged against CRM records. It supports a polymorphic activity model covering emails, calls, meetings, tasks, notes, and automated communication events. Integration with email sync, VoIP, and calendar systems flows through this module.

## 6.1 Activity API Endpoint Inventory

| Method | Endpoint | Description |
| --- | --- | --- |
| POST | /api/v1/activities | Log a new activity |
| GET | /api/v1/activities | List activities (global, paginated) |
| GET | /api/v1/activities/{activityId} | Get activity by ID |
| PUT | /api/v1/activities/{activityId} | Full update of activity |
| PATCH | /api/v1/activities/{activityId} | Partial update of activity |
| DELETE | /api/v1/activities/{activityId} | Soft-delete activity |
| GET | /api/v1/activities/{activityId}/participants | List activity participants |
| POST | /api/v1/activities/{activityId}/participants | Add participant to activity |
| DELETE | /api/v1/activities/{activityId}/participants/{participantId} | Remove participant |
| GET | /api/v1/activities/{activityId}/attachments | List attachments |
| POST | /api/v1/activities/{activityId}/attachments | Upload attachment (multipart) |
| DELETE | /api/v1/activities/{activityId}/attachments/{attachmentId} | Delete attachment |
| GET | /api/v1/activities/{activityId}/history | Change history |
| POST | /api/v1/activities/{activityId}/ai-enrich | Trigger AI enrichment (summary, action items) |
| POST | /api/v1/activities/bulk | Bulk log activities (max 500) |
| POST | /api/v1/activities/search | Advanced search across activity types |

## 6.2 Task API Endpoint Inventory

| Method | Endpoint | Description |
| --- | --- | --- |
| POST | /api/v1/tasks | Create a task |
| GET | /api/v1/tasks | List tasks (my tasks, overdue, upcoming) |
| GET | /api/v1/tasks/{taskId} | Get task by ID |
| PUT | /api/v1/tasks/{taskId} | Full update of task |
| PATCH | /api/v1/tasks/{taskId} | Partial update of task |
| DELETE | /api/v1/tasks/{taskId} | Delete task |
| POST | /api/v1/tasks/{taskId}/complete | Mark task as completed |
| POST | /api/v1/tasks/{taskId}/defer | Defer task with new due date |
| POST | /api/v1/tasks/{taskId}/reassign | Reassign task to different user |
| GET | /api/v1/tasks/overdue | Overdue tasks for authenticated user |
| GET | /api/v1/tasks/upcoming | Tasks due in next N days |
| POST | /api/v1/tasks/bulk-complete | Bulk complete multiple tasks |

## 6.3 Email Sync API Endpoint Inventory

| Method | Endpoint | Description |
| --- | --- | --- |
| GET | /api/v1/email-sync | List email sync configurations for user |
| POST | /api/v1/email-sync | Connect an email account |
| GET | /api/v1/email-sync/{syncId} | Get sync state and statistics |
| POST | /api/v1/email-sync/{syncId}/sync | Trigger manual sync |
| POST | /api/v1/email-sync/{syncId}/pause | Pause email sync |
| POST | /api/v1/email-sync/{syncId}/resume | Resume email sync |
| DELETE | /api/v1/email-sync/{syncId} | Disconnect email account |

## 6.4 POST /api/v1/activities — Log Activity
Creates an activity record. The activityType determines which type-specific fields are applicable. The polymorphic parent link (leadId, contactId, accountId, opportunityId) must include at least one non-null value. Multiple parent links are permitted for broad association.

### Request Body — CreateActivityRequest

| Field | Type | Required | Constraints | Description |
| --- | --- | --- | --- | --- |
| activityType | Enum | Yes | EMAIL\|CALL\|MEETING\|TASK\|NOTE\|SMS\|LINKEDIN_MESSAGE\|VOICEMAIL\|CHAT\|VIDEO_CALL\|DEMO\|PROPOSAL_SENT\|CONTRACT_SENT\|SOCIAL_INTERACTION\|WEB_VISIT | Activity type |
| leadId | UUID | Conditional | At least one of lead/contact/account/opportunity required | Associated lead |
| contactId | UUID | Conditional | — | Associated contact |
| accountId | UUID | Conditional | — | Associated account |
| opportunityId | UUID | Conditional | — | Associated opportunity |
| subject | String | No | Max 500 chars | Activity subject line |
| description | String | No | Max 10000 chars | Activity body / description |
| status | Enum | No | PLANNED\|IN_PROGRESS\|COMPLETED(default)\|CANCELLED\|NO_SHOW | Status |
| priority | Enum | No | HIGH\|NORMAL(default)\|LOW | Priority |
| direction | Enum | No | INBOUND\|OUTBOUND\|INTERNAL | Communication direction |
| activityDate | DateTime | No | ISO-8601; default NOW() | When activity occurred |
| startDatetime | DateTime | No | ISO-8601 | Start time (for meetings) |
| endDatetime | DateTime | No | After startDatetime | End time (for meetings) |
| dueDate | DateTime | No | Future; required for TASK type | Due date |
| emailFrom | String | Conditional | Required for EMAIL type; valid email | From email address |
| emailTo | String[] | Conditional | Required for OUTBOUND EMAIL; valid emails | To recipients |
| emailCc | String[] | No | Valid email addresses | CC recipients |
| emailSubject | String | Conditional | Required for EMAIL type | Email subject |
| callDurationSeconds | Integer | Conditional | Required for CALL type; positive | Call duration |
| callDisposition | String | No | CONNECTED\|VOICEMAIL\|NO_ANSWER\|BUSY\|WRONG_NUMBER | Call outcome code |
| callRecordingUrl | String | No | Valid URL | Call recording storage URL |
| meetingType | Enum | Conditional | Required for MEETING; DISCOVERY\|DEMO\|PROPOSAL\|NEGOTIATION\|QBR\|KICKOFF\|CHECK_IN\|INTERNAL\|TRAINING\|OTHER | Meeting type |
| meetingUrl | String | No | Valid URL | Video conference link |
| meetingProvider | String | No | ZOOM\|TEAMS\|MEET\|WEBEX | Video provider |
| calendarEventId | String | No | Max 500 chars | External calendar event ID |
| agenda | String | No | Max 5000 chars | Meeting agenda |
| meetingNotes | String | No | Max 20000 chars | Meeting notes |
| isPrivate | Boolean | No | Default false | Hide from non-owner users |
| sourceSystem | String | No | Max 100 chars | Integration source (gmail, outlook, zoom) |
| externalId | String | No | Max 500 chars | ID in source system (for dedup) |
| customFields | Object | No | JSON object | Custom field values |

#### Error Codes — POST /api/v1/activities

| HTTP | Error Code | Category | Description |
| --- | --- | --- | --- |
| 400 | CRM-COMMON-003 | Validation | Bean validation failures |
| 400 | CRM-ACT-001 | Validation | At least one parent record link (lead/contact/account/opportunity) required |
| 400 | CRM-ACT-002 | Validation | EMAIL type requires emailFrom and emailSubject |
| 400 | CRM-ACT-003 | Validation | CALL type requires callDurationSeconds |
| 400 | CRM-ACT-004 | Validation | MEETING type requires startDatetime and meetingType |
| 400 | CRM-ACT-005 | Validation | TASK type requires dueDate |
| 400 | CRM-ACT-006 | Validation | endDatetime must be after startDatetime |
| 401 | CRM-COMMON-010 | Auth | Missing/invalid JWT |
| 403 | CRM-ACT-020 | Authorization | activity:write permission required |
| 404 | CRM-ACT-031 | NotFound | leadId not found |
| 404 | CRM-ACT-032 | NotFound | contactId not found |
| 404 | CRM-ACT-033 | NotFound | accountId not found |
| 404 | CRM-ACT-034 | NotFound | opportunityId not found |
| 409 | CRM-ACT-041 | Conflict | Duplicate: externalId already exists for source system (idempotency check) |
| 500 | CRM-COMMON-090 | Server | Unexpected error |

## 6.5 POST /api/v1/tasks/{taskId}/complete — Complete Task
### Request Body — CompleteTaskRequest

| Field | Type | Required | Constraints | Description |
| --- | --- | --- | --- | --- |
| completedAt | DateTime | No | ISO-8601; default NOW() | Actual completion time |
| actualMinutes | Integer | No | Positive integer | Actual time spent in minutes |
| completionNote | String | No | Max 2000 chars | Note on completion |
| createFollowUpTask | Boolean | No | Default false | Auto-create a follow-up task |
| followUpTaskDue | Date | Conditional | Required if createFollowUpTask=true; future date | Follow-up due date |
| followUpNote | String | No | Max 500 chars | Follow-up task title/note |

| HTTP | Error Code | Category | Description |
| --- | --- | --- | --- |
| 400 | CRM-TASK-001 | Validation | followUpTaskDue required when createFollowUpTask=true |
| 403 | CRM-TASK-020 | Authorization | activity:write required or user is not the task assignee |
| 404 | CRM-TASK-030 | NotFound | Task not found |
| 409 | CRM-TASK-041 | Conflict | Task is already completed |
| 409 | CRM-TASK-042 | Conflict | Task has been cancelled — cannot complete a cancelled task |

## 6.6 POST /api/v1/activities/{activityId}/ai-enrich — AI Enrichment
Triggers asynchronous AI enrichment of an activity. For call activities, generates a meeting summary and extracts action items from the transcript. For meeting activities, generates agenda-based summaries. Returns a job ID for polling.
### Request Body — AiEnrichRequest

| Field | Type | Required | Constraints | Description |
| --- | --- | --- | --- | --- |
| enrichmentTypes | Enum[] | Yes | SUMMARY\|ACTION_ITEMS\|SENTIMENT\|NEXT_STEP_SUGGESTIONS | Types of enrichment requested |
| language | String | No | ISO 639-1; default en | Language of transcript/notes for NLP |
| callbackUrl | String | No | Valid HTTPS URL | Webhook for async completion notification |

#### Success Response — 202 Accepted
`{`
`  "status": "success",`
`  "data": {`
`    "jobId": "uuid",`
`    "activityId": "uuid",`
`    "enrichmentTypes": ["SUMMARY", "ACTION_ITEMS"],`
`    "estimatedCompletionSeconds": 15,`
`    "statusUrl": "/api/v1/jobs/uuid"`
`  }`
`}`

| HTTP | Error Code | Category | Description |
| --- | --- | --- | --- |
| 400 | CRM-ACT-007 | Validation | enrichmentTypes cannot be empty |
| 400 | CRM-ACT-008 | Validation | SUMMARY enrichment requires transcript or meetingNotes to be present |
| 403 | CRM-ACT-020 | Authorization | activity:write required |
| 404 | CRM-ACT-030 | NotFound | Activity not found |
| 409 | CRM-ACT-042 | Conflict | AI enrichment already in progress for this activity |
| 422 | CRM-ACT-051 | Business | Activity type does not support AI enrichment (e.g. NOTE type) |
| 503 | CRM-ACT-090 | Server | AI enrichment service unavailable |

## 6.7 POST /api/v1/activities/{activityId}/attachments — Upload Attachment
Accepts multipart/form-data. Files are streamed to object storage (S3/GCS) via pre-signed URL — the API returns a pre-signed upload URL for large files (> 10MB) and handles direct upload for small files.
### Request (multipart/form-data)

| Field | Type | Required | Constraints | Description |
| --- | --- | --- | --- | --- |
| file | Binary | Yes | Max 50MB per file; allowed MIME types configurable | File content |
| fileName | String | No | Default: original filename | Override file name |
| isInline | Boolean | No | Default false | Inline attachment (embedded in email display) |

| HTTP | Error Code | Category | Description |
| --- | --- | --- | --- |
| 400 | CRM-ACT-009 | Validation | File is required |
| 400 | CRM-ACT-010 | Validation | File size exceeds 50MB limit |
| 400 | CRM-ACT-011 | Validation | File MIME type not allowed for tenant plan |
| 403 | CRM-ACT-020 | Authorization | activity:write required |
| 404 | CRM-ACT-030 | NotFound | Activity not found |
| 422 | CRM-ACT-052 | Business | Attachment count would exceed limit of 25 per activity |
| 422 | CRM-ACT-053 | Business | Total storage quota for tenant exceeded |
| 503 | CRM-ACT-091 | Server | Object storage service unavailable |

## 6.8 Activity & Task Error Code Registry

| HTTP | Error Code | Category | Description |
| --- | --- | --- | --- |
| 400 | CRM-ACT-001 | Validation | At least one parent record link required |
| 400 | CRM-ACT-002 | Validation | EMAIL fields missing |
| 400 | CRM-ACT-003 | Validation | CALL callDurationSeconds required |
| 400 | CRM-ACT-004 | Validation | MEETING startDatetime and meetingType required |
| 400 | CRM-ACT-005 | Validation | TASK dueDate required |
| 400 | CRM-ACT-006 | Validation | endDatetime before startDatetime |
| 400 | CRM-ACT-007 | Validation | enrichmentTypes is empty |
| 400 | CRM-ACT-008 | Validation | Enrichment requires transcript or notes |
| 400 | CRM-ACT-009 | Validation | File is required for upload |
| 400 | CRM-ACT-010 | Validation | File exceeds 50MB limit |
| 400 | CRM-ACT-011 | Validation | MIME type not allowed |
| 403 | CRM-ACT-020 | Authorization | activity:write required |
| 403 | CRM-ACT-021 | Authorization | Cannot view private activity — not owner |
| 404 | CRM-ACT-030 | NotFound | Activity not found |
| 404 | CRM-ACT-031 | NotFound | leadId not found |
| 404 | CRM-ACT-032 | NotFound | contactId not found |
| 404 | CRM-ACT-033 | NotFound | accountId not found |
| 404 | CRM-ACT-034 | NotFound | opportunityId not found |
| 404 | CRM-ACT-035 | NotFound | Attachment not found |
| 404 | CRM-ACT-036 | NotFound | Participant not found |
| 409 | CRM-ACT-041 | Conflict | Duplicate externalId for source system |
| 409 | CRM-ACT-042 | Conflict | AI enrichment already in progress |
| 422 | CRM-ACT-051 | Business | Activity type does not support AI enrichment |
| 422 | CRM-ACT-052 | Business | Attachment count limit reached |
| 422 | CRM-ACT-053 | Business | Tenant storage quota exceeded |
| 400 | CRM-TASK-001 | Validation | followUpTaskDue required when createFollowUpTask=true |
| 403 | CRM-TASK-020 | Authorization | activity:write or task assignee required |
| 404 | CRM-TASK-030 | NotFound | Task not found |
| 409 | CRM-TASK-041 | Conflict | Task already completed |
| 409 | CRM-TASK-042 | Conflict | Cannot complete cancelled task |
| 503 | CRM-ACT-090 | Server | AI enrichment service unavailable |
| 503 | CRM-ACT-091 | Server | Object storage unavailable |

# 7. Spring Boot Implementation Patterns
## 7.1 Project Structure (Multi-Module Maven)
`crm-backend/`
`├── crm-common/               # Shared: DTOs, exceptions, utils, base entities`
`│   ├── dto/                  # ApiResponse<T>, ErrorDto, PageDto, ViolationDto`
`│   ├── exception/            # CrmException hierarchy, GlobalExceptionHandler`
`│   ├── security/             # JwtAuthFilter, TenantContextFilter, UserContext`
`│   ├── persistence/          # TenantConnectionProvider, BaseAuditEntity`
`│   └── observability/        # TracingFilter, MetricsConfig, MDCFilter`
`├── crm-account/              # Account & Contact bounded context`
`│   ├── entity/               # Account, Contact, ContactRelationship, AccountTeamMember`
`│   ├── repository/           # AccountRepository, ContactRepository (JpaRepository + JpaSpecificationExecutor)`
`│   ├── service/              # AccountService, ContactService, ConsentService`
`│   ├── controller/           # AccountController, ContactController`
`│   ├── dto/                  # Create/Update/Response DTOs`
`│   ├── mapper/               # AccountMapper, ContactMapper (MapStruct)`
`│   └── specification/        # AccountSpecification, ContactSpecification`
`├── crm-lead/                 # Lead bounded context`
`│   ├── entity/               # Lead, LeadSource, LeadScoringModel, LeadScoreLog`
`│   ├── repository/           # LeadRepository, LeadScoreLogRepository`
`│   ├── service/              # LeadService, LeadConversionService, ScoringService`
`│   ├── controller/           # LeadController, LeadSourceController, ScoringModelController`
`│   ├── dto/                  # CreateLeadRequest, ConvertLeadRequest, LeadDto, etc.`
`│   ├── mapper/               # LeadMapper`
`│   └── specification/        # LeadSpecification`
`├── crm-opportunity/          # Opportunity bounded context`
`│   ├── entity/               # Opportunity, Pipeline, PipelineStage, OpportunityContact`
`│   ├── repository/           # OpportunityRepository, PipelineRepository`
`│   ├── service/              # OpportunityService, PipelineService, ForecastService`
`│   ├── controller/           # OpportunityController, PipelineController`
`│   ├── dto/                  # Request/response DTOs`
`│   ├── mapper/               # OpportunityMapper`
`│   └── specification/        # OpportunitySpecification`
`├── crm-activity/             # Activity & Communication bounded context`
`│   ├── entity/               # Activity, Task, ActivityParticipant, ActivityAttachment`
`│   ├── repository/           # ActivityRepository, TaskRepository`
`│   ├── service/              # ActivityService, TaskService, EmailSyncService, AiEnrichmentService`
`│   ├── controller/           # ActivityController, TaskController, EmailSyncController`
`│   ├── dto/                  # CreateActivityRequest, ActivityDto, etc.`
`│   ├── mapper/               # ActivityMapper`
`│   └── specification/        # ActivitySpecification`
`└── crm-bootstrap/            # Spring Boot application entry point, autoconfiguration`

## 7.2 Exception Hierarchy
`CrmException (extends RuntimeException)`
`├── CrmValidationException      → 400  CRM-COMMON-003`
`├── CrmAuthenticationException  → 401  CRM-COMMON-01x`
`├── CrmAuthorizationException   → 403  CRM-*.020-022`
`├── CrmNotFoundException        → 404  CRM-*.030-039`
`├── CrmConflictException        → 409  CRM-*.040-049`
`│   └── CrmDuplicateException   → 409  CRM-*.041`
`│   └── CrmOptimisticLockEx     → 409  CRM-COMMON-040`
`├── CrmBusinessException        → 422  CRM-*.050-059`
`└── CrmRateLimitException       → 429  CRM-COMMON-060`

All CrmException subclasses carry an errorCode (String), userMessage (String), and optional Map<String,Object> context for structured error details. GlobalExceptionHandler catches all CrmException subclasses and maps to the standard error envelope.

### 7.2.1 GlobalExceptionHandler
`@RestControllerAdvice`
`public class GlobalExceptionHandler {`
`  @ExceptionHandler(CrmNotFoundException.class)`
`  @ResponseStatus(NOT_FOUND)`
`  ErrorResponse handleNotFound(CrmNotFoundException ex) { ... }`

`  @ExceptionHandler(MethodArgumentNotValidException.class)`
`  @ResponseStatus(BAD_REQUEST)`
`  ErrorResponse handleValidation(MethodArgumentNotValidException ex) {`
`    List<ViolationDto> violations = ex.getBindingResult().getFieldErrors()`
`      .stream().map(fe -> new ViolationDto(fe.getField(),`
`          fe.getCode(), fe.getDefaultMessage())).toList();`
`    return ErrorResponse.of(CRM_COMMON_003, violations);`
`  }`

`  @ExceptionHandler(OptimisticLockingFailureException.class)`
`  @ResponseStatus(CONFLICT)`
`  ErrorResponse handleOptimisticLock(...) { ... }`
`}`

## 7.3 Base Audit Entity
`@MappedSuperclass`
`public abstract class BaseAuditEntity {`
`  @Id @GeneratedValue(generator="uuid2")`
`  @GenericGenerator(name="uuid2", strategy="uuid2")`
`  private UUID id;`

`  @Version private int version;`

`  @CreationTimestamp`
`  @Column(updatable=false)`
`  private Instant createdAt;`

`  @UpdateTimestamp`
`  private Instant updatedAt;`

`  @Column(updatable=false)`
`  private UUID createdBy;`
`  private UUID updatedBy;`

`  @Column(name="is_deleted")`
`  private boolean deleted = false;`
`  private Instant deletedAt;`
`}`

## 7.4 Tenant-Aware Repository Pattern
`// TenantAwareRepository base interface`
`@NoRepositoryBean`
`public interface TenantAwareRepository<T, ID>`
`    extends JpaRepository<T, ID>, JpaSpecificationExecutor<T> {`
`  // Hibernate multi-tenancy routes to correct schema automatically`
`  // All queries implicitly scoped to current tenant schema`
`}`

`// Example: LeadRepository`
`@Repository`
`public interface LeadRepository extends TenantAwareRepository<Lead, UUID> {`
`  @Query("SELECT l FROM Lead l WHERE l.email = :email AND l.deleted = false")`
`  Optional<Lead> findByEmailActive(@Param("email") String email);`

`  @Query("SELECT l FROM Lead l WHERE l.dedupFingerprint = :fp AND l.deleted = false")`
`  List<Lead> findDuplicates(@Param("fp") String fingerprint);`

`  @Query(value = "SELECT * FROM leads WHERE is_deleted=false " +`
`         "AND to_tsvector('english', first_name||' '||last_name||' '||coalesce(company_name,'')) " +`
`         "@@ plainto_tsquery('english', :query)", nativeQuery=true)`
`  Page<Lead> fullTextSearch(@Param("query") String query, Pageable pageable);`
`}`

## 7.5 Transactional Patterns
- All service write methods annotated with @Transactional(rollbackFor = Exception.class)
- All service read methods annotated with @Transactional(readOnly = true) for Hibernate query optimization
- Cross-module operations (e.g. lead conversion) use @Transactional with REQUIRES_NEW propagation for rollback isolation
- Long-running operations (bulk import, export) use @Async + @Transactional(propagation = REQUIRES_NEW) per batch chunk
- Optimistic lock conflicts caught at service layer, wrapped in CrmOptimisticLockException with retry guidance

### 7.5.1 Lead Conversion Transaction Boundary
`@Transactional(rollbackFor = Exception.class)`
`public ConvertLeadResponse convertLead(UUID leadId, ConvertLeadRequest req, UserContext ctx) {`
`  Lead lead = leadRepo.findByIdForUpdate(leadId)         // SELECT FOR UPDATE`
`      .orElseThrow(() -> new CrmNotFoundException(...));`
`  validateLeadNotConverted(lead);`
`  Account account = resolveOrCreateAccount(req, ctx);    // in same tx`
`  Contact contact = resolveOrCreateContact(req, account, ctx);`
`  Opportunity opp = req.createOpportunity()`
`      ? createOpportunity(req, account, contact, ctx) : null;`
`  lead.markConverted(account, contact, opp, ctx.userId());`
`  eventPublisher.publishEvent(new LeadConvertedEvent(lead, account, contact, opp));`
`  return ConvertLeadResponse.of(lead, account, contact, opp);`
`}  // commit — events fired post-commit via @TransactionalEventListener`

## 7.6 Caching Implementation
`@Configuration @EnableCaching`
`public class CacheConfig {`
`  @Bean RedisCacheManager cacheManager(RedisConnectionFactory cf) {`
`    return RedisCacheManager.builder(cf)`
`      .withCacheConfiguration("crm:accounts:single",`
`          defaultConfig().entryTtl(Duration.ofMinutes(30)))`
`      .withCacheConfiguration("crm:leads:single",`
`          defaultConfig().entryTtl(Duration.ofMinutes(15)))`
`      .withCacheConfiguration("crm:pipelines",`
`          defaultConfig().entryTtl(Duration.ofMinutes(60)))`
`      .build();`
`  }`
`}`

`// Usage in service:`
`@Cacheable(value="crm:accounts:single", key="#root.target.tenantSlug + ':' + #id")`
`public AccountDto findById(UUID id, UserContext ctx) { ... }`

`@CacheEvict(value={"crm:accounts:single","crm:accounts:list"},`
`    key="#root.target.tenantSlug + ':' + #id", allEntries=false)`
`public AccountDto update(UUID id, ...) { ... }`

## 7.7 API Rate Limiting
Rate limiting is enforced using a Bucket4j sliding window algorithm backed by Redis. Limits are applied per tenant (primary) and per user (secondary) to prevent a single user from exhausting the tenant's quota.

| Endpoint Group | Per Tenant/min | Per User/min | Burst Allowance |
| --- | --- | --- | --- |
| Standard read (GET list) | 5,000 | 500 | 2x for 10 seconds |
| Standard read (GET single) | 10,000 | 1,000 | 2x for 10 seconds |
| Standard write (POST/PATCH/PUT) | 2,000 | 200 | 1.5x for 5 seconds |
| Bulk operations | 100 | 10 | No burst — hard limit |
| Export/Import (async) | 50 | 5 | No burst — hard limit |
| Lead score trigger | 500 | 50 | 1.5x for 5 seconds |
| AI enrichment | 200 | 20 | No burst — ML backend protection |

When rate limit is exceeded: HTTP 429 with Retry-After header set to the number of seconds until the next token bucket refill. Error code CRM-COMMON-060.

## 7.8 OpenAPI Documentation
All controllers use springdoc-openapi annotations. The OpenAPI spec is auto-generated at /api/docs (JSON) and /api/swagger-ui.html. Required annotations on every endpoint:
- @Operation(summary, description) — operation-level documentation
- @ApiResponse(responseCode, description, content) — for 200/201/400/401/403/404/409/422/429/500
- @Parameter(name, description, required, example) — for all path/query params
- @Tag(name) at controller level — groups endpoints in Swagger UI
- @Schema(description, example) on all DTO fields
- Security scheme declared globally: bearerAuth (JWT Bearer token)

# 8. Testing Requirements
## 8.1 Unit Test Coverage Requirements
All service layer classes must achieve a minimum of 80% line coverage and 70% branch coverage. Controller tests use MockMvc with WebMvcTest slice. Repository tests use DataJpaTest with Testcontainers PostgreSQL.

| Layer | Min Coverage | Test Strategy |
| --- | --- | --- |
| Controllers (REST layer) | 70% line | @WebMvcTest + MockMvc; test HTTP status, response envelope, validation errors |
| Service layer (business logic) | 85% line, 75% branch | @ExtendWith(MockitoExtension); mock repositories; test all state transitions |
| Repository layer (JPA queries) | 80% line | @DataJpaTest + Testcontainers PG; test custom JPQL, native queries, specifications |
| Mapper layer (MapStruct) | 100% (generated) | Spot-check generated mapper correctness; test null handling |
| Exception handler | 90% line | MockMvc tests for each exception type mapping to correct error envelope |
| Specification classes | 85% line | Test each specification predicate with DataJpaTest |

## 8.2 Integration Test Requirements
- All API endpoints covered by at least one happy-path RestAssured integration test
- All error code paths covered: test that correct HTTP status and error code is returned
- Multi-tenancy: test that tenant A cannot access tenant B's data (403 + CRM-COMMON-021)
- Optimistic locking: test concurrent update scenario returns 409 + CRM-COMMON-040
- Lead conversion: full end-to-end test covering account + contact + opportunity creation rollback on failure
- Performance regression: p95 latency assertion on list endpoints (< 300ms with 10K records in test DB)

## 8.3 Contract Test Requirements (Pact)
- Consumer-driven contracts published for all service-to-service API calls
- Pact broker integrated into CI pipeline; provider verification runs on every PR
- Contracts cover: request schema, response schema, error response format for each HTTP status code

## 8.4 Architecture Tests (ArchUnit)
`// Example ArchUnit rule`
`@AnalyzeClasses(packages = "com.crm")`
`public class ArchitectureTest {`
`  @ArchTest`
`  ArchRule noDirectDbAccessFromControllers =`
`    noClasses().that().resideInAPackage("..controller..")`
`      .should().accessClassesThat()`
`      .resideInAPackage("..repository..");`

`  @ArchTest`
`  ArchRule servicesMustNotDependOnEachOther =`
`    noClasses().that().resideInAPackage("..lead..service..")`
`      .should().accessClassesThat()`
`      .resideInAPackage("..opportunity..service..");`
`}`

# 9. Appendix — Master Error Code Reference
Complete consolidated listing of all error codes across all modules. Use this as the single reference for client-side error handling, support triage, and monitoring alert definitions.

## 9.1 Common Platform Codes (CRM-COMMON-*)

| HTTP | Error Code | Category | Description |
| --- | --- | --- | --- |
| 400 | CRM-COMMON-001 | Validation | Request body missing or malformed JSON |
| 400 | CRM-COMMON-002 | Validation | Required request parameter missing |
| 400 | CRM-COMMON-003 | Validation | Jakarta Bean Validation failed (see violations array) |
| 400 | CRM-COMMON-004 | Validation | Invalid UUID format in path or query parameter |
| 400 | CRM-COMMON-005 | Validation | Invalid enum value provided in request |
| 400 | CRM-COMMON-006 | Validation | Date/time format invalid — expected ISO-8601 |
| 401 | CRM-COMMON-010 | Auth | Missing or malformed Authorization header |
| 401 | CRM-COMMON-011 | Auth | JWT token has expired |
| 401 | CRM-COMMON-012 | Auth | JWT signature verification failed |
| 401 | CRM-COMMON-013 | Auth | JWT claim tenant_id is missing |
| 403 | CRM-COMMON-020 | Authorization | Insufficient privileges for this operation |
| 403 | CRM-COMMON-021 | Authorization | Cross-tenant data access attempt blocked |
| 403 | CRM-COMMON-022 | Authorization | Feature unavailable on current plan tier |
| 404 | CRM-COMMON-030 | NotFound | Generic resource not found |
| 409 | CRM-COMMON-040 | Conflict | Optimistic lock conflict — entity modified concurrently |
| 409 | CRM-COMMON-041 | Conflict | Unique constraint violation — duplicate resource |
| 422 | CRM-COMMON-050 | Business | Generic business rule violation |
| 429 | CRM-COMMON-060 | RateLimit | API rate limit exceeded — see Retry-After header |
| 500 | CRM-COMMON-090 | Server | Unexpected internal server error |
| 502 | CRM-COMMON-091 | Server | Upstream service (enrichment, ML) unavailable |
| 503 | CRM-COMMON-092 | Server | Service temporarily unavailable — circuit breaker open |

## 9.2 Account Module Codes (CRM-ACCT-*)

| HTTP | Error Code | Category | Description |
| --- | --- | --- | --- |
| 403 | CRM-ACCT-020 | Authorization | account:write permission required |
| 403 | CRM-ACCT-021 | Authorization | User is not owner or team member of account |
| 403 | CRM-ACCT-022 | Authorization | account:admin required for merge operation |
| 404 | CRM-ACCT-030 | NotFound | Account not found or soft-deleted |
| 404 | CRM-ACCT-031 | NotFound | parentAccountId not found in tenant |
| 404 | CRM-ACCT-032 | NotFound | ownerUserId not found or inactive |
| 409 | CRM-ACCT-041 | Conflict | Duplicate account (same domain + name) |
| 409 | CRM-ACCT-042 | Conflict | Merge already in progress for one of the accounts |
| 422 | CRM-ACCT-051 | Business | Account hierarchy exceeds maximum depth of 5 levels |
| 422 | CRM-ACCT-052 | Business | Cannot change type to PROSPECT with open opportunities |
| 422 | CRM-ACCT-053 | Business | Circular hierarchy detected — parentAccountId is a descendant |
| 422 | CRM-ACCT-054 | Business | Cannot merge accounts with different hierarchy trees |

## 9.3 Contact Module Codes (CRM-CONT-*)

| HTTP | Error Code | Category | Description |
| --- | --- | --- | --- |
| 403 | CRM-CONT-020 | Authorization | contact:write permission required |
| 403 | CRM-CONT-021 | Authorization | User is not owner of this contact |
| 403 | CRM-CONT-022 | Authorization | Consent update requires contact:write permission |
| 404 | CRM-CONT-030 | NotFound | Contact not found or soft-deleted |
| 404 | CRM-CONT-031 | NotFound | accountId not found in tenant |
| 404 | CRM-CONT-032 | NotFound | ownerUserId not found or inactive |
| 409 | CRM-CONT-041 | Conflict | Email already exists for active contact in tenant |
| 409 | CRM-CONT-042 | Conflict | Relationship of this type already exists between contacts |
| 422 | CRM-CONT-051 | Business | GDPR consent constraint violation |
| 422 | CRM-CONT-052 | Business | Cannot modify consent for DO_NOT_CONTACT contact |
| 422 | CRM-CONT-053 | Business | Data residency rule violation for consent type |
| 422 | CRM-CONT-054 | Business | Cannot merge contact linked to open opportunities without reassignment |
| 422 | CRM-CONT-055 | Business | Circular reference in contact org-chart relationship |

## 9.4 Lead Module Codes (CRM-LEAD-*)

| HTTP | Error Code | Category | Description |
| --- | --- | --- | --- |
| 400 | CRM-LEAD-001 | Validation | email or phone required on lead creation |
| 400 | CRM-LEAD-002 | Validation | existingAccountId required when createAccount=false |
| 400 | CRM-LEAD-003 | Validation | existingContactId required when createContact=false |
| 400 | CRM-LEAD-004 | Validation | pipelineId/stageId/closeDate required when createOpportunity=true |
| 400 | CRM-LEAD-005 | Validation | closeDate must be a future date |
| 403 | CRM-LEAD-020 | Authorization | lead:write permission required |
| 403 | CRM-LEAD-021 | Authorization | account:write required for account creation on convert |
| 403 | CRM-LEAD-022 | Authorization | opportunity:write required for opportunity creation on convert |
| 404 | CRM-LEAD-030 | NotFound | Lead not found or soft-deleted |
| 404 | CRM-LEAD-031 | NotFound | Lead source not found or inactive |
| 404 | CRM-LEAD-032 | NotFound | Owner user not found or inactive |
| 404 | CRM-LEAD-033 | NotFound | existingAccountId not found |
| 404 | CRM-LEAD-034 | NotFound | existingContactId not found |
| 404 | CRM-LEAD-035 | NotFound | pipelineId not found |
| 404 | CRM-LEAD-036 | NotFound | stageId not found in specified pipeline |
| 404 | CRM-LEAD-037 | NotFound | Scoring model not found or inactive |
| 409 | CRM-LEAD-041 | Conflict | Duplicate lead — same email is already an active lead |
| 409 | CRM-LEAD-042 | Conflict | Lead is already converted |
| 409 | CRM-LEAD-043 | Conflict | Lead is disqualified — recycle before converting |
| 409 | CRM-LEAD-044 | Conflict | Lead is already disqualified |
| 409 | CRM-LEAD-045 | Conflict | Cannot disqualify a converted lead |
| 409 | CRM-LEAD-046 | Conflict | Cannot score a converted or deleted lead |
| 422 | CRM-LEAD-051 | Business | Contact-account mismatch on convert |
| 422 | CRM-LEAD-052 | Business | Terminal (closed) stage selected on convert |
| 422 | CRM-LEAD-053 | Business | No active scoring model configured for tenant |
| 503 | CRM-LEAD-090 | Server | ML scoring service unavailable — circuit breaker open |

## 9.5 Opportunity Module Codes (CRM-OPP-*)

| HTTP | Error Code | Category | Description |
| --- | --- | --- | --- |
| 400 | CRM-OPP-001 | Validation | closeDate must be a future date |
| 400 | CRM-OPP-002 | Validation | probability override must be 0-100 |
| 400 | CRM-OPP-003 | Validation | targetStageId required for stage transition |
| 400 | CRM-OPP-004 | Validation | startDate and endDate required for CUSTOM forecast period |
| 400 | CRM-OPP-005 | Validation | startDate must precede endDate |
| 400 | CRM-OPP-006 | Validation | Forecast date range exceeds 24-month maximum |
| 400 | CRM-PIPE-001 | Validation | Pipeline must have exactly one WON and one LOST stage |
| 400 | CRM-PIPE-002 | Validation | Stage stageOrder values must be unique within pipeline |
| 403 | CRM-OPP-020 | Authorization | opportunity:read or :write required |
| 403 | CRM-OPP-021 | Authorization | User is not owner or team member of this opportunity |
| 403 | CRM-PIPE-020 | Authorization | pipeline:write permission required |
| 404 | CRM-OPP-030 | NotFound | Opportunity not found or soft-deleted |
| 404 | CRM-OPP-031 | NotFound | accountId not found |
| 404 | CRM-OPP-032 | NotFound | pipelineId not found or inactive |
| 404 | CRM-OPP-033 | NotFound | stageId not found in pipeline |
| 404 | CRM-OPP-034 | NotFound | primaryContactId not found |
| 404 | CRM-OPP-035 | NotFound | Line item not found |
| 409 | CRM-OPP-041 | Conflict | Duplicate opportunity name in account |
| 409 | CRM-OPP-042 | Conflict | Opportunity already closed — reopen first |
| 409 | CRM-OPP-043 | Conflict | Opportunity already in closed state |
| 409 | CRM-PIPE-041 | Conflict | Pipeline name already exists for this team scope |
| 422 | CRM-OPP-051 | Business | Terminal stage selected on creation |
| 422 | CRM-OPP-052 | Business | Contact not linked to opportunity's account |
| 422 | CRM-OPP-053 | Business | Stage entry criteria not met |
| 422 | CRM-OPP-054 | Business | Stage skipping not permitted on pipeline |
| 422 | CRM-OPP-055 | Business | Close gate: required MEDDIC fields incomplete |
| 422 | CRM-OPP-056 | Business | Team splits do not sum to 100% |
| 422 | CRM-OPP-057 | Business | No primary contact assigned for close |
| 422 | CRM-OPP-058 | Business | Cannot delete pipeline with active opportunities |
| 422 | CRM-OPP-059 | Business | Cannot delete stage with active opportunities |
| 422 | CRM-PIPE-051 | Business | Pipeline exceeds maximum of 20 stages |

## 9.6 Activity & Task Module Codes (CRM-ACT-* / CRM-TASK-*)

| HTTP | Error Code | Category | Description |
| --- | --- | --- | --- |
| 400 | CRM-ACT-001 | Validation | At least one parent record link required |
| 400 | CRM-ACT-002 | Validation | EMAIL type: emailFrom and emailSubject required |
| 400 | CRM-ACT-003 | Validation | CALL type: callDurationSeconds required |
| 400 | CRM-ACT-004 | Validation | MEETING type: startDatetime and meetingType required |
| 400 | CRM-ACT-005 | Validation | TASK type: dueDate required |
| 400 | CRM-ACT-006 | Validation | endDatetime must be after startDatetime |
| 400 | CRM-ACT-007 | Validation | enrichmentTypes array cannot be empty |
| 400 | CRM-ACT-008 | Validation | AI enrichment requires transcript or meeting notes |
| 400 | CRM-ACT-009 | Validation | File is required for attachment upload |
| 400 | CRM-ACT-010 | Validation | File size exceeds 50MB limit |
| 400 | CRM-ACT-011 | Validation | File MIME type not permitted by tenant policy |
| 400 | CRM-TASK-001 | Validation | followUpTaskDue required when createFollowUpTask=true |
| 403 | CRM-ACT-020 | Authorization | activity:write permission required |
| 403 | CRM-ACT-021 | Authorization | Cannot view private activity — user is not owner |
| 403 | CRM-TASK-020 | Authorization | activity:write or task assignee required |
| 404 | CRM-ACT-030 | NotFound | Activity not found or soft-deleted |
| 404 | CRM-ACT-031 | NotFound | leadId not found |
| 404 | CRM-ACT-032 | NotFound | contactId not found |
| 404 | CRM-ACT-033 | NotFound | accountId not found |
| 404 | CRM-ACT-034 | NotFound | opportunityId not found |
| 404 | CRM-ACT-035 | NotFound | Attachment not found |
| 404 | CRM-ACT-036 | NotFound | Participant not found |
| 404 | CRM-TASK-030 | NotFound | Task not found |
| 409 | CRM-ACT-041 | Conflict | Duplicate externalId for source system (idempotency check) |
| 409 | CRM-ACT-042 | Conflict | AI enrichment already in progress for activity |
| 409 | CRM-TASK-041 | Conflict | Task is already completed |
| 409 | CRM-TASK-042 | Conflict | Cannot complete a cancelled task |
| 422 | CRM-ACT-051 | Business | Activity type does not support AI enrichment |
| 422 | CRM-ACT-052 | Business | Attachment count limit (25) reached for activity |
| 422 | CRM-ACT-053 | Business | Tenant storage quota exceeded |
| 503 | CRM-ACT-090 | Server | AI enrichment service unavailable |
| 503 | CRM-ACT-091 | Server | Object storage service unavailable |

## 9.7 Document Revision History

| Version | Date | Author | Summary of Changes |
| --- | --- | --- | --- |
| v0.1 | Apr 2026 | Backend Architecture | Initial skeleton — module structure and cross-cutting concerns |
| v0.5 | May 2026 | Tech Lead + API Design | Account, Contact, Lead module APIs complete |
| v0.8 | May 2026 | Tech Lead | Opportunity, Activity, Task APIs; error code registry |
| v1.0 | Jun 2026 | Engineering Team | Full review; error codes finalized; implementation patterns added |

**— END OF DOCUMENT —**
*Enterprise CRM Backend Design Requirement v1.0 | CONFIDENTIAL | June 2026*