# Enterprise CRM Platform — Security Architecture & Hardening Standard


**ENTERPRISE CRM PLATFORM**
**Security Architecture & Hardening Standard**

| Defence in Depth Across All Layers Database  ·  Backend  ·  Frontend  ·  Cloud & Infrastructure Aligned to OWASP Top 10:2025  ·  CIS Benchmarks  ·  NIST CSF 2.0  ·  ISO 27001:2022 |
| --- |

| Classification | CONFIDENTIAL — Internal Use Only |
| --- | --- |
| Document ID | CRM-SEC-001 |
| Version | 1.0 |
| Status | Active — Mandatory Compliance |
| Authors | Security Architecture Team |
| Reviewers | CISO, Lead Architect, DevOps Lead, Compliance Officer |
| Effective Date | June 2026 |
| Next Review | December 2026 (or on major architecture change) |
| Compliance | OWASP Top 10:2025 · CIS Benchmarks · NIST CSF 2.0 · ISO/IEC 27001:2022 · GDPR · SOC 2 Type II |

*This document supplements the Enterprise CRM Business Requirements Document (CRM-BRD-001)*

# 1. BRD Security Gap Analysis
The Enterprise CRM BRD (v2.0) documents high-level security intentions but lacks prescriptive, implementation-level controls. This section identifies gaps layer by layer and provides the remediation each subsequent section addresses.

## 1.1 What the BRD Covers
- **Authentication: **SAML 2.0, OIDC, MFA mandate for admins, JWT with 15-min expiry (SEC-001 to SEC-006)
- **Data encryption: **AES-256 at rest, TLS 1.3 in transit, CMK/HSM reference (SEC-010 to SEC-013)
- **Zero-trust intent: **mTLS between services, Istio/Linkerd service mesh mentioned
- **Compliance targets: **GDPR, HIPAA, SOC 2 Type II, ISO 27001 listed
- **Tooling mentions: **Trivy, OWASP ZAP, Semgrep, HashiCorp Vault, Harbor registry
- **Tenant isolation: **Schema-per-tenant, RLS policies, per-tenant CMK referenced in DDL

## 1.2 Critical Gaps Identified

| Layer | Gap | Risk | Section |
| --- | --- | --- | --- |
| Database | No pg_hba.conf hardening spec; SCRAM-SHA-256 not mandated; superuser access controls unspecified | CRITICAL | Section 2 |
| Database | pgAudit configuration not specified; no log retention or SIEM forwarding rules | HIGH | Section 2 |
| Database | FORCE ROW LEVEL SECURITY missing from DDL; table owner bypass not blocked | CRITICAL | Section 2 |
| Database | Column-level encryption for PII fields (email, phone, SSN) not specified | HIGH | Section 2 |
| Database | Connection pool poisoning mitigation (PgBouncer TLS, max_connections) unaddressed | HIGH | Section 2 |
| Backend | No OWASP API Security Top 10:2023 mapping for REST endpoints | HIGH | Section 3 |
| Backend | Mass assignment vulnerability prevention not specified (DTO allow-listing) | HIGH | Section 3 |
| Backend | Secrets rotation policy and Spring Cloud Vault config not detailed | HIGH | Section 3 |
| Backend | Distributed rate limiting spec absent (per-tenant, per-IP, per-endpoint) | HIGH | Section 3 |
| Backend | Dependency supply-chain control (SBOM, Dependabot, artifact signing) unspecified | MEDIUM | Section 3 |
| Backend | Actuator endpoints not locked down in hardening spec | CRITICAL | Section 3 |
| Backend | No PII field redaction policy in structured logs (MDC) | HIGH | Section 3 |
| Frontend | Content Security Policy (CSP) header specification absent | HIGH | Section 4 |
| Frontend | No XSS and DOM-based injection prevention standard for React SPA | HIGH | Section 4 |
| Frontend | Subresource Integrity (SRI) for CDN assets not required | MEDIUM | Section 4 |
| Frontend | Token storage policy (memory vs. httpOnly cookie) not decided | CRITICAL | Section 4 |
| Frontend | Clickjacking, MIME sniffing, referrer leakage headers unspecified | MEDIUM | Section 4 |
| Frontend | OWASP Top 10:2025 A07 Identification Failures not mapped to UI flows | HIGH | Section 4 |
| Cloud/Infra | Pod Security Admission (enforce restricted) not mandated | HIGH | Section 5 |
| Cloud/Infra | Default-deny NetworkPolicy not specified; microsegmentation absent | CRITICAL | Section 5 |
| Cloud/Infra | etcd encryption at rest for Kubernetes Secrets not enabled by default | CRITICAL | Section 5 |
| Cloud/Infra | Image signing (Cosign/Sigstore) and provenance verification absent | HIGH | Section 5 |
| Cloud/Infra | WAF ruleset, DDoS protection tiers, and rate-limit thresholds not defined | HIGH | Section 5 |
| Cloud/Infra | Falco/Tetragon runtime threat detection rules not specified | HIGH | Section 5 |
| Cloud/Infra | CIS Kubernetes Benchmark v1.9 compliance score not established | MEDIUM | Section 5 |
| DevSecOps | SAST gate thresholds (severity, pass/fail) undefined | MEDIUM | Section 6 |
| DevSecOps | Threat modelling cadence (STRIDE/LINDDUN) not formalised | MEDIUM | Section 6 |
| DevSecOps | Incident response runbooks absent | HIGH | Section 6 |
| DevSecOps | Security training requirements for developers not specified | LOW | Section 6 |

| ! | BRD Compliance Status The BRD's security section provides intent but does NOT meet the implementation-level detail required for engineering teams to build securely without ambiguity. This document is mandatory alongside the BRD and Backend Design Document. |
| --- | --- |

| LAYER 1: DATABASE SECURITY — PostgreSQL 15 Hardening |
| --- |

All controls apply to every PostgreSQL 15 instance (primary, replicas, development, staging, and production). Deviations require written CISO approval and a compensating control.

## 2.1 Authentication Hardening
### 2.1.1 pg_hba.conf — Mandatory Configuration
The default PostgreSQL authentication settings are permissive and must be replaced. The following is the required production pg_hba.conf:

```ini
# TYPE  DATABASE        USER            ADDRESS                 METHOD
# Reject "trust" for everything — no password = no access
local   all             postgres                                peer
local   all             all                                     scram-sha-256
host    all             all             127.0.0.1/32            scram-sha-256
host    all             all             ::1/128                 scram-sha-256
# Application service accounts — IP-restricted
host    crm_db          crm_app         10.0.1.0/24             scram-sha-256
host    crm_db          crm_readonly    10.0.2.0/24             scram-sha-256
# Reject all other connections
host    all             all             0.0.0.0/0               reject
```


| ! | Never use "trust" or "md5" authentication "trust" grants passwordless access. "md5" is vulnerable to offline dictionary attacks. SCRAM-SHA-256 is the only accepted method for all non-local connections. |
| --- | --- |

### 2.1.2 Role Hierarchy and Least Privilege
Follow the principle of least privilege rigorously. No application role should ever have superuser, CREATEDB, or CREATEROLE privileges.

| Role | Purpose | Privileges | Restrictions |
| --- | --- | --- | --- |
| crm_app | Application service | SELECT, INSERT, UPDATE, DELETE on application tables only | CONNECT on crm_db only |
| crm_readonly | Reporting/analytics | SELECT on designated views and materialized views | No DML; no schema access |
| crm_migrator | Flyway / Liquibase | DDL on target schema; no data access to other tenants | CI/CD pipeline only; revoke after migration |
| crm_audit | Audit log reader | SELECT on audit_log tables only | Separate DB access credentials |
| crm_backup | pg_dump / pgBackRest | pg_read_all_data; no write; no schema modification | Backup host only |
| postgres | Superuser | Emergency access only via break-glass procedure | Requires dual approval + session recording |

```sql
-- Create application role (never use superuser for application connections)
CREATE ROLE crm_app WITH LOGIN PASSWORD '${vault:crm_app_password}' CONNECTION LIMIT 50;

-- Grant only what is needed, on only the objects that are needed
GRANT CONNECT ON DATABASE crm_db TO crm_app;
GRANT USAGE ON SCHEMA tenant_acme TO crm_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA tenant_acme TO crm_app;
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA tenant_acme TO crm_app;

-- Revoke public schema access (deny access by default)
REVOKE ALL ON SCHEMA public FROM PUBLIC;
REVOKE ALL ON DATABASE crm_db FROM PUBLIC;
```


## 2.2 Row-Level Security (RLS) — Mandatory Multi-Tenant Enforcement
Every table in a tenant schema must have RLS enabled AND forced. "Forced" ensures even table owners are subject to the policy — without FORCE ROW LEVEL SECURITY, the owner role bypasses RLS and can expose all tenant data.

```sql
-- Step 1: Enable RLS on every application table
ALTER TABLE tenant_acme.leads ENABLE ROW LEVEL SECURITY;

-- Step 2: FORCE it — this is the critical step the BRD DDL missed
ALTER TABLE tenant_acme.leads FORCE ROW LEVEL SECURITY;

-- Step 3: Create an isolation policy using a JWT claim stored in session variable
CREATE POLICY tenant_isolation ON tenant_acme.leads
USING (tenant_id = current_setting('app.current_tenant_id')::UUID);

-- Step 4: Set session variable in connection pool before each query
-- (done in TenantContextFilter in Spring Boot)
SET LOCAL app.current_tenant_id = '<tenant-uuid-from-jwt>';

-- Step 5: Verify bypass is impossible
-- Even with SET ROLE crm_app, tenant data from other tenants must not be visible
SET ROLE crm_app;
SELECT COUNT(*) FROM tenant_acme.leads; -- Must return only rows for current_tenant_id
```


## 2.3 Encryption at Rest — Column-Level PII Encryption
Database volume encryption (AES-256 via cloud KMS) protects against physical media theft but not against a compromised database connection. High-sensitivity PII fields require application-layer column encryption using pgcrypto.

| Field | Tables | Protection Method | Notes |
| --- | --- | --- | --- |
| email | leads, contacts | AES-256-GCM via pgcrypto | Deterministic for exact-match queries |
| mobile_phone | leads, contacts | AES-256-GCM via pgcrypto | Index on hash(phone) for lookup |
| national_id / SSN | contacts | AES-256-GCM via pgcrypto | Access requires explicit permission claim in JWT |
| credit_card_token | payments | Tokenised — stored as vault token, not raw | PCI DSS scope reduction |
| api_key_hash | integrations | HMAC-SHA-256 with pepper | One-way hash; original never stored |
| password_hash | auth.users | Argon2id (memory=64MB, iter=3, threads=4) | bcrypt also acceptable if Argon2 unavailable |
| refresh_token | auth.refresh_tokens | SHA-256 hash of token | Only hash stored; raw token transmitted once |

```sql
-- Example: Encrypt email on insert (done at application layer via JPA converter)
-- Application encrypts with tenant-specific DEK before calling INSERT
CREATE TABLE tenant_acme.contacts (
id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
email_encrypted BYTEA NOT NULL,   -- AES-256-GCM ciphertext
email_hash      TEXT NOT NULL,    -- HMAC-SHA-256 for equality search
...
);

-- The email_hash index allows WHERE email_hash = hmac(?, tenant_key) lookups
-- without decrypting every row
CREATE INDEX idx_contacts_email_hash ON tenant_acme.contacts(email_hash);
```


## 2.4 Audit Logging with pgAudit
The BRD mentions audit logging but does not specify the pgAudit configuration. The following is mandatory for all production instances.

```ini
# postgresql.conf additions
shared_preload_libraries = 'pgaudit,pg_stat_statements'

# pgAudit settings
pgaudit.log = 'write, ddl, role, misc_set'
pgaudit.log_catalog = off          # Reduce noise from pg catalog queries
pgaudit.log_client = on            # Log client connection info
pgaudit.log_level = log
pgaudit.log_parameter = on         # Log query parameters (anonymise PII at SIEM layer)
pgaudit.log_relation = on          # Log table/relation name per statement

# Connection logging
log_connections = on
log_disconnections = on
log_duration = on
log_line_prefix = '%t [%p]: [%l-1] user=%u,db=%d,app=%a,client=%h '

# Performance logging
log_min_duration_statement = 1000  # Log queries slower than 1s
log_checkpoints = on
log_lock_waits = on
log_temp_files = 0
```


### 2.4.1 Log Retention and SIEM Forwarding

| Log Type | Hot Retention | Cold Retention | Alert Rule |
| --- | --- | --- | --- |
| Application queries | 90 days hot (Elasticsearch) | 7 years cold (S3 Glacier) | Forward to SIEM within 5 minutes |
| DDL changes | 1 year hot | 7 years cold | Alert on any production DDL |
| Auth failures | 1 year hot | 7 years cold | Alert on >5 failures in 60s for same IP |
| Role changes | Permanent (append-only) | Permanent | Dual approval required; auto-alert to CISO |
| RLS policy changes | Permanent |  | Change management ticket required |

## 2.5 Connection Security
### 2.5.1 TLS Enforcement

```ini
# postgresql.conf — TLS settings
ssl = on
ssl_min_protocol_version = 'TLSv1.3'
ssl_cert_file = '/etc/postgresql/ssl/server.crt'
ssl_key_file = '/etc/postgresql/ssl/server.key'
ssl_ca_file = '/etc/postgresql/ssl/ca.crt'

# Require client certificate for superuser connections (optional, recommended)
# In pg_hba.conf:
hostssl  all  postgres  10.0.0.0/8  cert clientcert=verify-full
```


### 2.5.2 Connection Pooling Security (PgBouncer)

```ini
# pgbouncer.ini — Security-critical settings
[pgbouncer]
pool_mode = transaction       # Transaction-level pooling; do NOT use session mode
server_tls_sslmode = verify-full
server_tls_ca_file = /etc/pgbouncer/ca.crt
client_tls_sslmode = require
auth_type = scram-sha-256
ignore_startup_parameters = extra_float_digits,options

# Prevent connection pool poisoning via SET commands
# Never allow clients to set session-level variables that affect other sessions
server_reset_query = DISCARD ALL  # Run after each client disconnects

# Limits
max_client_conn = 1000
default_pool_size = 20
reserve_pool_size = 5
reserve_pool_timeout = 3
```


## 2.6 Database Security Checklist

| Control | Type | Risk | Verification |
| --- | --- | --- | --- |
| pg_hba.conf uses scram-sha-256 exclusively | Config | CRITICAL | Pre-deploy gate |
| No superuser credentials in application configs or .env | Config | CRITICAL | Secret scan in CI |
| RLS enabled AND forced on all tenant tables | Schema | CRITICAL | Automated test in pipeline |
| PII columns encrypted at application layer | Schema | HIGH | Schema review |
| pgAudit loaded and configured per Section 2.4 | Config | HIGH | Pre-deploy gate |
| TLS 1.3 minimum enforced for all connections | Config | HIGH | SSL scan post-deploy |
| REVOKE ALL on public schema from PUBLIC | Schema | HIGH | Flyway migration |
| All roles follow least privilege (verified quarterly) | Ops | HIGH | Quarterly audit report |
| Connection pool (PgBouncer) resets session on disconnect | Config | HIGH | Integration test |
| Log forwarding to SIEM active and tested | Ops | MEDIUM | Monthly SIEM alert test |
| pg_stat_statements enabled for query visibility | Config | MEDIUM | Post-deploy check |
| Backup encryption and restore tested monthly | Ops | HIGH | Monthly backup runbook |

| LAYER 2: BACKEND SECURITY — Spring Boot 3.3 / Java 21 |
| --- |

## 3.1 OWASP API Security Top 10:2023 Control Mapping
Every API endpoint in the CRM must address the OWASP API Security Top 10. The following table maps each risk to the required Spring Boot control.

| Risk ID | Name | Severity | Required Control |
| --- | --- | --- | --- |
| API1:2023 | Broken Object Level Authorization | CRITICAL | Verify ownership in @PreAuthorize: resource.tenantId == principal.tenantId. Never trust client-supplied IDs without DB validation. |
| API2:2023 | Broken Authentication | CRITICAL | JWT validation with RS256 asymmetric keys. Verify iss, aud, exp, jti (nonce). Revocation via Redis blocklist. |
| API3:2023 | Broken Object Property Level Auth | HIGH | Use DTO allow-listing with @JsonIgnoreProperties. Never expose JPA entities directly. Separate read/write DTOs. |
| API4:2023 | Unrestricted Resource Consumption | HIGH | Bucket4j rate limiting per tenant + per IP. Max payload size: 10MB. Pagination enforced (max page size 100). |
| API5:2023 | Broken Function Level Authorization | HIGH | @PreAuthorize on every endpoint. Method security enabled globally. Deny-by-default policy. |
| API6:2023 | Unrestricted Access to Sensitive Business Flows | MEDIUM | Lead conversion, bulk delete, export: require elevated scope in JWT. Rate-limit sensitive flows separately. |
| API7:2023 | Server Side Request Forgery (SSRF) | HIGH | Allowlist external URL patterns. Block RFC-1918 addresses. Use URL validation before any HTTP client call. |
| API8:2023 | Security Misconfiguration | HIGH | Disable all Spring Actuator endpoints in prod except /health (no auth) and /metrics (internal only). Disable debug mode. |
| API9:2023 | Improper Inventory Management | MEDIUM | OpenAPI spec generated at build time. All endpoints documented. Undocumented endpoints blocked by policy. |
| API10:2023 | Unsafe Consumption of APIs | HIGH | Validate all third-party API responses. Never deserialise untrusted JSON into JPA entities. Timeout all outbound calls. |

## 3.2 Authentication and Token Security
### 3.2.1 JWT Configuration

```yaml
# application-security.yaml
security:
jwt:
algorithm: RS256                    # Asymmetric — private key signs, public key verifies
access-token-expiry-seconds: 900    # 15 minutes
refresh-token-expiry-seconds: 86400 # 24 hours
issuer: https://auth.crm.internal
audience: crm-api
jti-blocklist-ttl-seconds: 900      # Must match access token expiry
key-rotation-days: 90               # Automatic key rotation via Vault

# NEVER use HS256 in production — symmetric key leakage compromises all tokens
# RS256: Spring Boot holds private key; all services can verify with public key
```


### 3.2.2 Token Revocation via Redis

```java
// JwtRevocationService.java
@Service
public class JwtRevocationService {
private final RedisTemplate<String, String> redis;

// On logout or password change — revoke current token
public void revokeToken(String jti, long remainingTtlSeconds) {
redis.opsForValue().set("blocklist:" + jti, "revoked",
Duration.ofSeconds(remainingTtlSeconds));
}

// In JwtAuthFilter — check before processing each request
public boolean isRevoked(String jti) {
return Boolean.TRUE.equals(redis.hasKey("blocklist:" + jti));
}
}

// On security anomaly (impossible travel, concurrent sessions from different IPs)
// Revoke ALL tokens for a user:
public void revokeAllUserTokens(UUID userId) {
redis.opsForValue().set("revoke-all:" + userId, Instant.now().toString());
// JwtAuthFilter checks this timestamp against token issuedAt
}
```


## 3.3 Authorization — Multi-Layer Defence
### 3.3.1 Method-Level Security Configuration

```java
// SecurityConfig.java
@Configuration
@EnableMethodSecurity(prePostEnabled = true, securedEnabled = true)
public class SecurityConfig {
@Bean
public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
return http
.csrf(csrf -> csrf.disable())        // Stateless JWT API — CSRF not applicable
.sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
.authorizeHttpRequests(auth -> auth
.requestMatchers("/api/v1/auth/**").permitAll()
.requestMatchers("/actuator/health").permitAll()
.requestMatchers("/actuator/**").hasRole("INTERNAL_SERVICE")
.anyRequest().authenticated()    // DENY BY DEFAULT
)
.addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)
.build();
}
}

// On every service method — BOLA prevention
@PreAuthorize("@securityService.hasLeadAccess(authentication, #leadId)")
public LeadDto getLead(UUID leadId) { ... }

// Custom SpEL evaluator checks: (1) tenant match, (2) role, (3) record ownership
public boolean hasLeadAccess(Authentication auth, UUID leadId) {
CrmPrincipal p = (CrmPrincipal) auth.getPrincipal();
Lead lead = leadRepo.findById(leadId).orElseThrow();
return lead.getTenantId().equals(p.getTenantId())  // Cross-tenant check
```

| && (p.hasRole("ADMIN") \|\| lead.getOwnerId().equals(p.getUserId())); |
| } |

## 3.4 Input Validation and Injection Prevention
### 3.4.1 DTO Allow-Listing (Mass Assignment Prevention)

```
// WRONG — never pass request body to JPA entity directly
// public Lead createLead(@RequestBody Lead entity) { return repo.save(entity); }

// CORRECT — strict DTO with explicit field allow-list
public record CreateLeadRequest(
@NotBlank @Size(max=100) String firstName,
@NotBlank @Size(max=100) String lastName,
@Email @Size(max=255) String email,
@Pattern(regexp="^\\+?[1-9]\\d{1,14}$") String mobilePhone,
@NotNull LeadSource source,
@Valid BantQualification bant     // nested validation
) {}

// Fields like tenantId, createdAt, score, status — set ONLY by server, never from request
// MapStruct mapper copies only safe fields to entity
```


### 3.4.2 SQL Injection Prevention

```sql
// Always use Spring Data JPA Specifications — never string concatenation

// WRONG
// @Query("SELECT l FROM Lead l WHERE l.company = '" + company + "'")

// CORRECT — parameterised query
@Query("SELECT l FROM Lead l WHERE l.tenantId = :tenantId AND l.company = :company")
List<Lead> findByCompany(@Param("tenantId") UUID tenantId, @Param("company") String company);

// CORRECT — Specification pattern for dynamic queries
Specification<Lead> spec = (root, query, cb) ->
cb.and(
cb.equal(root.get("tenantId"), tenantId),   // Always included
cb.like(cb.lower(root.get("company")),      // Safe parameterised LIKE
"%" + escapeLikePattern(company.toLowerCase()) + "%")
);

// For search: use PostgreSQL full-text search with parameterised tsquery
// Never build ts_query from user input without escaping
```


## 3.5 Secrets Management
### 3.5.1 HashiCorp Vault Integration

```yaml
# bootstrap.yaml — Spring Cloud Vault
spring:
cloud:
vault:
host: vault.crm.internal
port: 8200
scheme: https
authentication: KUBERNETES        # Pod identity — no static credentials
kubernetes:
role: crm-backend
kubernetes-path: kubernetes/
kv:
enabled: true
backend: secret
default-context: crm/backend

# Secrets accessed as @Value("${db.password}") — Vault injects at startup
# Vault lease renewal: Spring Cloud Vault renews automatically
# Rotation: Vault dynamic secrets generate new credentials; old ones expire
```


### 3.5.2 What Must NEVER Appear in Code or Config Files

| Secret Type | Risk | Required Storage Method |
| --- | --- | --- |
| Database credentials | CRITICAL | Vault dynamic secrets; K8s Secret via External Secrets Operator |
| JWT signing keys (private) | CRITICAL | Vault PKI secrets engine; auto-rotation every 90 days |
| API keys (third-party) | HIGH | Vault KV v2; environment-scoped; rotated quarterly |
| Encryption keys (DEK/KEK) | CRITICAL | Cloud KMS or Vault Transit engine; never stored in app config |
| OAuth client secrets | CRITICAL | Vault KV v2; separate per environment |
| SMTP / email credentials | HIGH | Vault KV v2 |
| AWS/GCP/Azure credentials | CRITICAL | Workload Identity (IRSA/WIF); never static IAM keys |

## 3.6 Rate Limiting
Rate limiting is applied at three layers: WAF (Layer 7), API Gateway, and within the Spring Boot application (Bucket4j). All three must be configured.

| Endpoint Group | Default Limit | Pro Tier Limit | Behaviour on Exceed |
| --- | --- | --- | --- |
| Authentication: /auth/login | 10 req/min per IP | 5 req/min per IP | Lockout 15 min after 10 failures |
| Authentication: /auth/refresh | 30 req/min per user | 10 req/min per user | Revoke refresh token on excessive attempts |
| Lead APIs: read | 200 req/min per tenant | 500 req/min per tenant | Warn at 80% capacity |
| Lead APIs: write (create/update) | 60 req/min per tenant | 200 req/min per tenant | 429 with Retry-After header |
| Bulk operations (import, export) | 5 req/hour per tenant | 20 req/hour per tenant | Async job queued; synchronous call returns 202 |
| AI enrichment endpoints | 10 req/min per tenant | 30 req/min per tenant | Token bucket; burst up to 2x for 30s |
| Webhook delivery | 100 deliveries/min per tenant | 500 deliveries/min per tenant | Exponential backoff on failure |
| Admin APIs | 20 req/min per admin user | 60 req/min per admin | Audit log every call |

## 3.7 Security Headers

```
// SecurityConfig.java — HTTP response security headers
http.headers(headers -> headers
.contentSecurityPolicy(csp -> csp.policyDirectives(
"default-src 'self'; " +
"script-src 'self' 'nonce-{nonce}'; " +
"style-src 'self' 'unsafe-inline'; " +
"img-src 'self' data: https:; " +
"connect-src 'self' https://api.crm.internal; " +
"frame-ancestors 'none'; " +
"form-action 'self'; " +
"base-uri 'self'"
))
.frameOptions(fo -> fo.deny())
.httpStrictTransportSecurity(hsts -> hsts
.includeSubDomains(true)
.maxAgeInSeconds(31536000)       // 1 year
.preload(true)
)
.contentTypeOptions(Customizer.withDefaults())      // X-Content-Type-Options: nosniff
.referrerPolicy(rp -> rp.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN))
.permissionsPolicy(pp -> pp.policy(
"geolocation=(), microphone=(), camera=(), payment=()"
))
);
```


## 3.8 Structured Logging — PII Redaction

```java
// MDC fields that are always safe to log:
//   traceId, spanId, tenantId, userId, requestId, httpMethod, httpPath, statusCode

// Fields that must NEVER appear in logs:
//   email, phone, firstName, lastName, nationalId, ipAddress, userAgent (unless truncated)

// Custom Logback filter — strip PII from structured log events
@Component
public class PiiRedactionFilter extends Filter<ILoggingEvent> {
private static final Pattern EMAIL = Pattern.compile(
"[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}", Pattern.CASE_INSENSITIVE);

@Override
public FilterReply decide(ILoggingEvent event) {
// Redact PII in message and structured arguments before log write
String msg = EMAIL.matcher(event.getFormattedMessage()).replaceAll("[EMAIL REDACTED]");
// ... additional patterns for phone, name, card numbers
return FilterReply.NEUTRAL;  // Modified event proceeds
}
}
```


## 3.9 Dependency Supply Chain Security

| Control | Implementation | Gate Condition | Risk |
| --- | --- | --- | --- |
| SBOM generation | cyclonedx-maven-plugin generates SBOM on every build | Stored in artifact registry alongside JAR | HIGH |
| Dependency CVE scanning | OWASP Dependency-Check in CI pipeline | CRITICAL/HIGH block merge; MEDIUM fail-after 30d | HIGH |
| Transitive dependency pinning | Gradle/Maven dependency locking file committed | Lock file diff reviewed on every update PR | MEDIUM |
| Artifact signing | Maven artifacts signed with GPG; checksums verified | CI validates signature before deploy | HIGH |
| Container image scanning | Trivy in CI; Grype at runtime in Harbor | Image not deployed if CRITICAL CVE unpatched | CRITICAL |
| Java version | Java 21 LTS (supported through Sept 2031) | Automatic patch via Renovate bot; weekly | HIGH |
| Allowlist-only dependencies | CycloneDX BOM diff checked against allowlist | New dependencies require security review | MEDIUM |

| LAYER 3: FRONTEND SECURITY — React SPA |
| --- |

## 4.1 Token Storage Policy — Critical Decision

| ! | Token Storage Anti-Pattern NEVER store JWTs in localStorage or sessionStorage. Both are accessible via JavaScript, making them vulnerable to XSS attacks. A single successful XSS exploit can steal all tokens from localStorage. |
| --- | --- |

The CRM frontend must use the following token storage strategy:

| Data | Storage Location | Rationale | Prohibited Locations |
| --- | --- | --- | --- |
| Access token (JWT, 15 min) | JavaScript memory (React state/context) | XSS steals session only; token expires in 15 min | NOT in localStorage |
| Refresh token (24 hr) | httpOnly, Secure, SameSite=Strict cookie | JavaScript cannot read httpOnly cookies; CSRF not possible with SameSite=Strict | NOT in localStorage |
| CSRF token (if needed) | HTML meta tag + X-CSRF-Token header | Double-Submit Cookie pattern; verifiable by backend | Stateless API — CSRF disabled via SameSite=Strict |
| User preferences (non-sensitive) | localStorage | Contains no secrets; low-risk | Never store tokens here |

| // AuthContext.tsx — Access token ONLY in memory |
| --- |
| const [accessToken, setAccessToken] = useState<string \| null>(null); |
```

// On login: store token in memory, refresh token auto-set in httpOnly cookie by backend
const login = async (credentials: Credentials) => {
const { accessToken } = await authApi.login(credentials);
setAccessToken(accessToken);  // Memory only — cleared on page refresh
scheduleTokenRefresh(accessToken);  // Silent refresh via cookie before expiry
};

// Axios interceptor adds token to every request
api.interceptors.request.use(config => {
if (accessToken) config.headers.Authorization = `Bearer ${accessToken}`;
return config;
});

// Silent refresh: hit /auth/refresh before access token expires
// Backend reads httpOnly cookie automatically; no token passed in body
const scheduleTokenRefresh = (token: string) => {
const expiry = parseJwt(token).exp * 1000;
const refreshAt = expiry - 60000;  // 60s before expiry
setTimeout(silentRefresh, Math.max(0, refreshAt - Date.now()));
};
```


## 4.2 Content Security Policy (CSP)
The CSP header prevents XSS by defining which sources of scripts, styles, and assets are trusted. The following policy applies to the CRM SPA.

```
# Nginx / Ingress — CSP header for CRM SPA
Content-Security-Policy:
default-src 'self';
script-src 'self' 'nonce-{request-nonce}';
style-src 'self' https://fonts.googleapis.com 'unsafe-inline';
font-src 'self' https://fonts.gstatic.com https://cdn.jsdelivr.net;
img-src 'self' data: https://avatars.githubusercontent.com;
connect-src 'self' https://api.crm.internal wss://realtime.crm.internal;
frame-ancestors 'none';
base-uri 'self';
form-action 'self';
upgrade-insecure-requests;
block-all-mixed-content;
```


| ! | CSP and eval() Never use eval(), new Function(), or innerHTML with untrusted content in the CRM frontend. These patterns require 'unsafe-eval' in CSP which negates most XSS protections. Use React's JSX for all dynamic rendering. |
| --- | --- |

## 4.3 XSS Prevention in React

```
// React escapes all JSX content by default — DO use JSX for rendering user data
<div>{lead.companyName}</div>         // SAFE — React escapes HTML entities

// NEVER use dangerouslySetInnerHTML with untrusted content
// WRONG:
// <div dangerouslySetInnerHTML={{ __html: userInput }} />

// If rich text is required (e.g., notes field), sanitise with DOMPurify first
import DOMPurify from 'dompurify';
const safeHtml = DOMPurify.sanitize(userInput, {
ALLOWED_TAGS: ['b', 'i', 'em', 'strong', 'p', 'br'],
ALLOWED_ATTR: [],    // No attributes — prevents href="javascript:" etc.
});
<div dangerouslySetInnerHTML={{ __html: safeHtml }} />  // Only after sanitising

// URL validation before use in href/src — prevent javascript: protocol injection
const isSafeUrl = (url: string) => /^https?:\/\//i.test(url);
<a href={isSafeUrl(lead.website) ? lead.website : '#'}>
```


## 4.4 Subresource Integrity (SRI)

```sql
<!-- Any third-party resource loaded from CDN must have SRI hash -->
<script
src="https://cdn.jsdelivr.net/npm/@tabler/icons-webfont@3.10.0/dist/tabler-icons.min.js"
integrity="sha384-{computed-hash}"
crossorigin="anonymous"
></script>

```

| <!-- Generate hash: cat file.js \| openssl dgst -sha384 -binary \| openssl base64 -A --> |
```sql
<!-- Or use: https://www.srihash.org -->

<!-- For self-hosted assets (bundled by Webpack/Vite), integrity is implicit -->
<!-- For any dynamically loaded script (e.g., analytics), SRI is mandatory -->
```


## 4.5 Security Headers — Full Suite

| Header | Required Value | Threat Mitigated | Risk | Verification |
| --- | --- | --- | --- | --- |
| Content-Security-Policy | See Section 4.2 | XSS | CRITICAL | Test with CSP Evaluator |
| Strict-Transport-Security | max-age=31536000; includeSubDomains; preload | MITM/SSL stripping | HIGH | hstspreload.org submission |
| X-Content-Type-Options | nosniff | MIME sniffing | MEDIUM | Response header scan |
| X-Frame-Options | DENY | Clickjacking | HIGH | iFrame embedding test |
| Referrer-Policy | strict-origin-when-cross-origin | URL leakage | MEDIUM | Referer header inspection |
| Permissions-Policy | geolocation=(), microphone=(), camera=() | Feature abuse | LOW | Browser DevTools |
| Cross-Origin-Opener-Policy | same-origin | Cross-origin data leaks | MEDIUM | COOP header test |
| Cross-Origin-Resource-Policy | same-site | Cross-site resource leaks | MEDIUM | CORP header test |
| Cache-Control (API) | no-store, no-cache, must-revalidate | Sensitive data in cache | HIGH | Response header scan |

## 4.6 Client-Side Input Validation
Client-side validation improves UX but MUST NOT be the only validation layer. All input is re-validated server-side regardless.

```
// Zod schema for CreateLead form — matches backend DTO constraints exactly
const createLeadSchema = z.object({
firstName: z.string().min(1).max(100).regex(/^[\\p{L}\\s\\'-]+$/u),
lastName:  z.string().min(1).max(100).regex(/^[\\p{L}\\s\\'-]+$/u),
email:     z.string().email().max(255).toLowerCase(),
mobilePhone: z.string().regex(/^\+?[1-9]\d{1,14}$/).optional(),
website:   z.string().url().startsWith('https://').optional(),
notes:     z.string().max(5000).optional(),
});

// Sanitise before display — strip control characters from API responses
const sanitiseForDisplay = (value: string) =>
value.replace(/[\x00-\x08\x0B\x0C\x0E-\x1F\x7F]/g, '');
```


| LAYER 4: CLOUD & INFRASTRUCTURE SECURITY — Kubernetes / AWS / GCP |
| --- |

## 5.1 Kubernetes Cluster Hardening
### 5.1.1 Pod Security Admission (PSA)
Pod Security Policies (PSP) are deprecated. The CRM cluster uses Pod Security Admission with the "restricted" profile, enforced at the namespace level.

```yaml
# Namespace labels — enforce restricted PSA for all CRM workloads
apiVersion: v1
kind: Namespace
metadata:
name: crm-production
labels:
pod-security.kubernetes.io/enforce: restricted
pod-security.kubernetes.io/enforce-version: v1.30
pod-security.kubernetes.io/audit:  restricted
pod-security.kubernetes.io/warn:   restricted
```


```yaml
# Compliant Deployment spec — all security constraints explicit
spec:
containers:
- name: crm-backend
image: harbor.crm.internal/crm/backend:sha256-{digest}  # Pin by digest, not tag
securityContext:
runAsNonRoot: true
runAsUser: 10001           # Non-privileged UID
runAsGroup: 10001
allowPrivilegeEscalation: false
readOnlyRootFilesystem: true
capabilities:
drop: [ALL]              # Drop ALL Linux capabilities
resources:
requests: { cpu: 250m, memory: 512Mi }
limits:   { cpu: 1000m, memory: 1Gi }  # Always set limits
volumeMounts:
- name: tmp
mountPath: /tmp            # Writeable temp volume (read-only root requires this)
volumes:
- name: tmp
emptyDir: {}
```


### 5.1.2 Default-Deny Network Policies
Kubernetes allows all pod-to-pod communication by default. This must be replaced with default-deny policies and explicit allowances.

```yaml
# 1. Default deny ALL ingress and egress for the CRM namespace
apiVersion: networking.k8s.io/v1
kind: NetworkPolicy
metadata:
name: default-deny-all
namespace: crm-production
spec:
podSelector: {}   # Applies to ALL pods
policyTypes: [Ingress, Egress]

# 2. Explicit allow: frontend -> backend API only
apiVersion: networking.k8s.io/v1
kind: NetworkPolicy
metadata:
name: allow-frontend-to-api
namespace: crm-production
spec:
podSelector:
matchLabels: { app: crm-backend }
ingress:
- from:
- podSelector:
matchLabels: { app: crm-frontend }
ports: [{ port: 8080, protocol: TCP }]

# 3. Explicit allow: backend -> PostgreSQL only
spec:
podSelector: { matchLabels: { app: postgresql } }
ingress:
- from:
- podSelector: { matchLabels: { app: crm-backend } }
ports: [{ port: 5432, protocol: TCP }]
```


### 5.1.3 etcd Encryption at Rest

```yaml
# kube-apiserver configuration — encrypt Secrets in etcd
# /etc/kubernetes/encryption-config.yaml
apiVersion: apiserver.config.k8s.io/v1
kind: EncryptionConfiguration
resources:
- resources:
- secrets
- configmaps     # Encrypt ConfigMaps too if they contain sensitive data
providers:
- aescbc:
keys:
- name: key1
secret: ${base64-encoded-32-byte-key-from-kms}
- identity: {}   # Fallback for unencrypted read during migration

# Rotate encryption key: add new key as key1, old as key2
```

| # Run: kubectl get secrets --all-namespaces -o json \| kubectl replace -f - |
```
# This re-encrypts all secrets with the new key
# Then remove the old key from the config
```


## 5.2 Secrets Management — No Secrets in Kubernetes Secrets
Kubernetes Secrets are only base64-encoded, not encrypted by default (unless etcd encryption above is enabled). Use External Secrets Operator to sync secrets from Vault/KMS into Kubernetes.

```yaml
# ExternalSecret — pulls from HashiCorp Vault, creates K8s Secret
apiVersion: external-secrets.io/v1beta1
kind: ExternalSecret
metadata:
name: crm-backend-secrets
namespace: crm-production
spec:
refreshInterval: 1h
secretStoreRef:
name: vault-backend
kind: ClusterSecretStore
target:
name: crm-backend-secrets
creationPolicy: Owner
data:
- secretKey: db-password
remoteRef:
key: secret/crm/backend
property: db_password
- secretKey: jwt-private-key
remoteRef:
key: secret/crm/auth
property: jwt_private_key_pem
```


## 5.3 Container Image Security
### 5.3.1 Image Signing with Cosign

```sql
# CI/CD pipeline — sign image after build and scan

# Step 1: Build and push
docker build -t harbor.crm.internal/crm/backend:${GIT_SHA} .
docker push harbor.crm.internal/crm/backend:${GIT_SHA}

# Step 2: Scan with Trivy — fail if CRITICAL CVE found
trivy image --exit-code 1 --severity CRITICAL harbor.crm.internal/crm/backend:${GIT_SHA}

# Step 3: Sign with Cosign (keyless via OIDC/Sigstore)
cosign sign --yes harbor.crm.internal/crm/backend:${GIT_SHA}

# Step 4: Verify in deployment admission controller (Kyverno policy)
# ClusterPolicy rejects any image without a valid Cosign signature
```


```yaml
# Kyverno ClusterPolicy — reject unsigned images
apiVersion: kyverno.io/v1
kind: ClusterPolicy
metadata:
name: require-image-signature
spec:
validationFailureAction: Enforce
rules:
- name: check-image-signature
match:
any:
- resources: { kinds: [Pod] }
verifyImages:
- imageReferences: ["harbor.crm.internal/*"]
attestors:
- count: 1
entries:
- keyless:
subject: "https://github.com/crm-org/crm-platform/*"
issuer: "https://token.actions.githubusercontent.com"
```


## 5.5 Runtime Threat Detection with Falco

```
# Falco rules — detect container escape and privilege escalation

- rule: Detect Privilege Escalation
desc: Alert on setuid/setgid execution inside container
condition: spawned_process and proc.is_suid_exe
output: "Privilege escalation detected (user=%user.name cmd=%proc.cmdline)"
priority: CRITICAL
tags: [container, privilege-escalation]

- rule: Write Below /etc or /bin
desc: Detect writes to sensitive directories inside container
condition: open_write and (fd.name startswith /etc or fd.name startswith /bin)
output: "Unexpected write to system dir (user=%user.name file=%fd.name)"
priority: HIGH

- rule: Outbound Connection from Container
desc: Alert on unexpected outbound connection from CRM service
condition: outbound and not (fd.rip in (allowed_ips))
output: "Unexpected outbound connection from %container.name to %fd.rip"
priority: HIGH
```


## 5.6 mTLS with Istio Service Mesh

```yaml
# PeerAuthentication — enforce mTLS for all services in CRM namespace
apiVersion: security.istio.io/v1beta1
kind: PeerAuthentication
metadata:
name: default
namespace: crm-production
spec:
mtls:
mode: STRICT   # NEVER use PERMISSIVE in production

# AuthorizationPolicy — allow only crm-frontend to call crm-backend
apiVersion: security.istio.io/v1beta1
kind: AuthorizationPolicy
metadata:
name: crm-backend-policy
namespace: crm-production
spec:
selector:
matchLabels: { app: crm-backend }
action: ALLOW
rules:
- from:
- source:
principals: ["cluster.local/ns/crm-production/sa/crm-frontend"]
to:
- operation:
ports: ["8080"]
```


## 5.7 Cloud Infrastructure Checklist

| Control | Category | Risk | Verification |
| --- | --- | --- | --- |
| Pod Security Admission: "restricted" profile enforced | K8s Config | CRITICAL | kube-bench CIS check |
| Default-deny NetworkPolicy in all namespaces | K8s Config | CRITICAL | Policy scan in CI |
| etcd encryption at rest enabled | K8s Config | CRITICAL | apiserver config audit |
| All images pinned by SHA256 digest (not mutable tags) | Container | HIGH | Kyverno policy enforcement |
| All images signed with Cosign; unsigned images rejected | Container | HIGH | Admission controller |
| Trivy scan passes (0 CRITICAL CVEs) before deploy | CI/CD | CRITICAL | Pipeline gate |
| Falco rules active; alerts routed to PagerDuty | Runtime | HIGH | Monthly drill |
| mTLS STRICT mode on all Istio-enrolled services | Network | CRITICAL | Istio dashboard check |
| WAF CRS 3.3 enabled; block mode (not detection-only) | Edge | CRITICAL | WAF test after deploy |
| External Secrets Operator used; no hardcoded secrets | Secrets | CRITICAL | Secret scan (Gitleaks) |
| Kubernetes RBAC: no cluster-admin bound to service accounts | RBAC | HIGH | Quarterly RBAC review |
| Container resource limits set on all workloads | Runtime | MEDIUM | OPA/Kyverno policy |
| readOnlyRootFilesystem: true on all containers | Container | HIGH | PSA enforcement |
| All Linux capabilities dropped | Container | HIGH | PSA enforcement |
| Cloud provider DDoS protection active | Network | HIGH | Provider console check |

| LAYER 5: DEVSECOPS — Pipeline, Testing & Incident Response |
| --- |

## 6.1 Secure CI/CD Pipeline Gates
Security gates are mandatory and block merges and deployments. They cannot be bypassed without CISO approval and documented risk acceptance.

| Stage | Gate Type | Tool | Pass/Fail Criteria |
| --- | --- | --- | --- |
| PR merge gate | SAST | Semgrep with custom CRM ruleset | CRITICAL blocks merge; HIGH becomes tracking issue due within 5 days |
| PR merge gate | Secret detection | Gitleaks + truffleHog | ANY secret detected: auto-revoke PR, alert security team, rotate credential |
| PR merge gate | Dependency CVE | OWASP Dependency-Check | CRITICAL blocks; HIGH must be acknowledged with JIRA ticket |
| Build gate | Container scan | Trivy on built image | CRITICAL CVE blocks; image not published to registry |
| Build gate | SBOM generation | CycloneDX Maven plugin | SBOM must be attached to every release artifact |
| Build gate | License compliance | FOSSA or LicenseFinder | GPL/AGPL in dependencies blocks build (incompatible license) |
| Deploy gate | DAST (staging) | OWASP ZAP automated scan | HIGH/CRITICAL findings block promotion to production |
| Deploy gate | Image signature | Cosign verify | Unsigned image rejected by admission controller |
| Deploy gate | Smoke tests | Security-focused integration tests | Auth bypass, BOLA, mass assignment test cases must pass |
| Post-deploy | Infrastructure drift | Terraform plan diff | Unapproved infra changes trigger alert and rollback |

## 6.2 Threat Modelling Cadence
Threat modelling is conducted using the STRIDE methodology and is required for all major features and significant architecture changes.

| Trigger | Method | Participants | Timing |
| --- | --- | --- | --- |
| New feature design | STRIDE whiteboard session | Lead Engineer + Security Architect | Before implementation sprint begins |
| Quarterly review | Full STRIDE re-assessment | Security team + all leads | Q1/Q2/Q3/Q4 |
| Major architecture change | LINDDUN (privacy threats) | Privacy Officer + Security Architect | Before design is finalised |
| Post-incident | Attack tree analysis | Incident response team + CISO | Within 5 days of incident resolution |
| Annual | Full penetration test | Qualified third-party firm (CREST/OSCP) | Annual; report addressed within 30 days |

## 6.3 Incident Response Runbooks
### 6.3.1 Severity Classification

| Level | Criteria | Response Time | Escalation | Action |
| --- | --- | --- | --- | --- |
| SEV-1 | Active exploitation of production data; confirmed breach; data exfiltration | Immediate | CISO + CTO + CEO; 72-hr GDPR notification window starts | Full incident team on war room |
| SEV-2 | Successful auth bypass; privilege escalation in production; ransomware detected | < 15 min | CISO + Engineering Lead + Legal | Isolate affected systems; begin forensics |
| SEV-3 | Anomalous access patterns; suspected reconnaissance; high-rate auth failures | < 1 hour | Security Team + On-call Engineer | Increase monitoring; prepare isolation |
| SEV-4 | Security tool alert; low-confidence threat indicator; vulnerability discovered | < 4 hours | Security Engineer | Investigate; JIRA ticket; patch plan |

### 6.3.2 Containment Runbook — Suspected Data Breach
- Declare SEV-1. Notify CISO, CTO, and Legal immediately. Start 72-hour GDPR clock.
- Revoke all active sessions for affected tenants: redis.flushdb() on session store.
- Rotate all service account credentials via Vault: vault operator rotate-root.
- Snapshot affected database volumes (forensic evidence) before any remediation.
- Enable enhanced database logging: pgaudit.log = 'all' temporarily.
- Isolate affected K8s pods: kubectl cordon node; kubectl delete pod --force.
- Block affected IP ranges at WAF level immediately.
- Begin forensic log analysis: CloudTrail, K8s audit log, pgAudit, application logs.
- Notify affected tenants per contractual SLA (typically within 24 hours of confirmation).
- File GDPR Article 33 notification to supervisory authority within 72 hours if PII affected.

## 6.4 Security Testing Requirements

| Test Type | Scope | Frequency | Tooling |
| --- | --- | --- | --- |
| Unit tests — security | Auth bypass, BOLA, mass assignment, IDOR | Every PR | JUnit 5 + Spring Security Test |
| Integration tests | Cross-tenant data leakage, RLS bypass | Every PR | Testcontainers + PostgreSQL |
| DAST (automated) | OWASP Top 10 scan on staging | Every deploy to staging | OWASP ZAP + Nuclei |
| Contract tests | API security contract (Pact) | Every PR | Pact JVM |
| Load test with security | Rate limit behaviour, auth under load | Pre-release | Gatling + k6 |
| Penetration test | Manual OWASP WSTG checklist | Annual | CREST-certified third party |
| Red team exercise | Full adversary simulation | Every 18 months | External red team |
| Chaos engineering | Security control resilience (kill Vault, disable mTLS) | Quarterly | Chaos Mesh |

| SECTION 7: COMPLIANCE MAPPING |
| --- |

## 7.1 OWASP Top 10:2025 Coverage

| ID | Category | Controls in This Document | Coverage |
| --- | --- | --- | --- |
| A01:2025 | Broken Access Control | BOLA prevention (§3.3), RLS (§2.2), method security | FULL |
| A02:2025 | Security Misconfiguration | Hardened pg_hba.conf (§2.1), Actuator lockdown (§3.1), PSA (§5.1) | FULL |
| A03:2025 | Injection | Parameterised queries (§3.4.2), DTO allow-listing (§3.4.1) | FULL |
| A04:2025 | Insecure Design | Threat modelling cadence (§6.2), STRIDE methodology | FULL |
| A05:2025 | Security Misconfiguration (cont.) | CIS K8s Benchmark (§5.1), default-deny NetworkPolicy (§5.1.2) | FULL |
| A06:2025 | Vulnerable Components | Dependency scanning (§3.9), SBOM, Trivy (§5.3) | FULL |
| A07:2025 | Identification Failures | JWT RS256 (§3.2), MFA (BRD SEC-002), token revocation (§3.2.2) | FULL |
| A08:2025 | Software Integrity Failures | Cosign image signing (§5.3.1), SRI for CDN assets (§4.4) | FULL |
| A09:2025 | Logging & Monitoring Failures | pgAudit (§2.4), PII redaction (§3.8), Falco (§5.5), SIEM | FULL |
| A10:2025 | SSRF | URL allowlist validation (§3.1, API7:2023) | FULL |

## 7.2 Regulatory Compliance Controls

| Standard | Control | Implementation Reference | Status |
| --- | --- | --- | --- |
| GDPR Art. 25 | Privacy by Design | Column encryption (§2.3), RLS (§2.2), data minimisation in DTOs (§3.4.1) | Controls in place |
| GDPR Art. 32 | Security of Processing | AES-256 at rest, TLS 1.3 in transit, access controls across all 4 layers | Controls in place |
| GDPR Art. 33 | Breach Notification (72 hr) | Incident response runbook §6.3.2 step 10 | Process defined |
| SOC 2 CC6 | Logical Access Controls | JWT + MFA + RBAC + BOLA prevention (§3.2, §3.3) | Controls in place |
| SOC 2 CC7 | System Operations | Falco runtime detection (§5.5), pgAudit (§2.4), SIEM | Controls in place |
| ISO 27001 A.8 | Asset Management | SBOM (§3.9), image registry (§5.3) | Controls in place |
| ISO 27001 A.9 | Access Control | Least privilege roles (§2.1.2), method security (§3.3) | Controls in place |
| ISO 27001 A.12 | Operations Security | CI/CD security gates (§6.1), patch management (§3.9) | Controls in place |
| CIS K8s Benchmark v1.9 | Kubernetes Hardening | PSA (§5.1.1), Network Policies (§5.1.2), etcd encryption (§5.1.3) | Controls in place |
| NIST CSF 2.0 - Protect | Protective Technology | WAF (§5.4), mTLS (§5.6), rate limiting (§3.6) | Controls in place |

| SECTION 8: MASTER SECURITY CONTROL REGISTER |
| --- |

All controls in this document are tracked here with owner and verification cadence. CISO reviews this register quarterly.

# 9. References & Standards

| Standard / Resource | Description | Reference |
| --- | --- | --- |
| OWASP Top 10:2025 | Application security risk categories |  |
| OWASP API Security Top 10:2023 | API-specific security risks |  |
| OWASP ASVS v4.0.3 | Application Security Verification Standard |  |
| CIS Kubernetes Benchmark v1.9 | K8s hardening standard |  |
| NIST CSF 2.0 | Cybersecurity Framework |  |
| ISO/IEC 27001:2022 | Information Security Management |  |
| GDPR Official Text | EU General Data Protection Regulation |  |
| PostgreSQL Security | PostgreSQL hardening documentation |  |
| Spring Security Reference | Spring Boot security framework |  |
| Sigstore / Cosign | Container image signing |  |
| Falco Project | Cloud-native runtime security |  |
| Istio Security | Service mesh mTLS configuration |  |

*— End of Document —*