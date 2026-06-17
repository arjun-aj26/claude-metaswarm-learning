# Knowledge Base

Facts extracted from development sessions, code reviews, and corrections.

## Schema

Each JSONL entry:
```json
{
  "id": "unique-id",
  "type": "pattern|gotcha|decision|api_behavior|code_quirk|correction|security|performance",
  "fact": "Actionable, imperative statement of the learning. Include WHY.",
  "applies_to": "file glob or component path",
  "confidence": "high|medium|low",
  "tags": ["tag1", "tag2"]
}
```

## Files

| File | Contents |
|------|----------|
| `angular-patterns.jsonl` | Angular 17 standalone patterns, gotchas, component conventions |
| `crm-models.jsonl` | CRM domain model field names, enum values, API shapes |
| `backend-patterns.jsonl` | Spring Boot patterns, exception constructors, service conventions |
| `decisions.jsonl` | Architectural and design decisions with rationale |

## Stats (as of 2026-06-17)

- Total facts: 18
- angular-patterns: 8 (5 gotcha, 2 pattern, 1 correction)
- crm-models: 6 (5 code_quirk, 1 api_behavior)
- backend-patterns: 4 (3 api_behavior, 1 decision)
- decisions: 3 (3 decision)
- Confidence: high (16), medium (2)
