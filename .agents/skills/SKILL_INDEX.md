# Skill Index — what to use, and in what order

This repo has skills available through two surfaces: Claude's native skill
system (`architect-review`, `architecture-patterns`, `backend-architect`,
`fallow`, `java-pro`, `payment-integration`, `security-audit`,
`security-scanning-security-hardening`, `typesafe-ai`, `typescript-pro`,
`unslop-anything`) and the `agy` CLI's installed plugins (`ponytail`,
`caveman`, `postman`) plus `graphify`. Both count — check this file
regardless of which surface you're running in, before improvising a task
from scratch.

## Priority order (highest first)

1. **Rules in `.agents/rules/` always win.** A skill's default behavior
   never overrides a rule — e.g. ponytail's bias toward small, fast changes
   never skips the "ask before commit" rule, and `caveman-commit`'s terse
   style is never used for actual repo commits (see conflict note below).
2. **`fallow` gates every JS/TS change, no exceptions.** It's the existing
   anti-duplication enforcement layer for the Angular frontend — run it
   before considering any TS/JS change finished.
3. **`ponytail` gates every commit**, backend or frontend. Use
   `ponytail-review` (or plain `ponytail` for "smallest full fix") on the
   diff before staging anything, and `ponytail-audit` for a whole-repo pass
   at the start of any larger remediation effort. ponytail is already
   installed in this repo — never reinstall or reconfigure it.
4. **A domain-specific skill beats a generic pass.** If a task is
   specifically security, payments, or architecture work, use that named
   skill (`security-audit`, `payment-integration`,
   `architect-review`/`architecture-patterns`/`backend-architect`) instead
   of a generic review — they carry context a generic pass won't.
5. **Delegate, don't monolith, once a task spans several files or needs
   investigation first.** Use `caveman:cavecrew` to split the work:
   `cavecrew-investigator` to locate the relevant code, `cavecrew-builder`
   for a contained 1–2 file edit, `cavecrew-reviewer` for that diff's review.
   This is separate from — and doesn't replace — the ponytail commit gate.
6. **`graphify` for "how does this codebase work" questions** —
   architecture, file relationships, project content — especially once
   `graphify-out/` exists in the repo.

## Task → skill map

| Task | Skill(s) to use | Notes |
|---|---|---|
| Any JS/TS change | `fallow` | Mandatory gate, not optional. |
| Any change about to be committed | `ponytail-review` or `ponytail` | Mandatory gate, not optional. Run after `fallow` for JS/TS, standalone for backend-only changes. |
| Whole-repo quality/security pass | `ponytail-audit` | Use to generate the initial findings list before writing any remediation prompt. |
| Debt tracking across `shortcut:` (or older `ponytail:`) comments | `ponytail-debt` | One-shot report, read-only, changes nothing. |
| Checking ponytail's own measured savings | `ponytail-gain` | One-shot display, informational only. |
| Quick, one-line-per-finding review of someone else's change | `caveman-review` | Lighter-weight than `ponytail-review`; use for a fast look, not as the commit gate. |
| Writing a commit message | — **do not use `caveman-commit`** | Conflicts with `rules/version-control.md`'s mandatory detailed, multi-line, conventional-commit format. Write the commit message by hand per that rule instead. |
| Compressing a memory/CLAUDE.md/todo file | `caveman-compress` | Only for agent-internal memory files — never for commit messages or PR bodies. |
| Terse conversational replies (when explicitly asked, e.g. `/caveman`) | `caveman`, `megacave`, `ultracave` | User-facing conversational style only — never changes what goes into a commit or PR. |
| Session token/usage stats | `caveman-stats` | Informational only. |
| Locating code across the repo before editing | `cavecrew-investigator` | Pairs with `cavecrew-builder` below for delegated multi-step work. |
| A contained 1–2 file edit, once located | `cavecrew-builder` | |
| Reviewing a diff produced by `cavecrew-builder` | `cavecrew-reviewer` | Distinct from `ponytail-review` — this is the delegated sub-task's review; `ponytail-review` is still the final commit gate. |
| Security questions, vulnerability review on any endpoint/service/CLI | `security-audit` | Use per-finding during a remediation pass, not only at initial audit time. |
| Coordinating app/infra/compliance scanning across layers | `security-scanning-security-hardening` | For multi-layer efforts (e.g. the Cloudflare + SonarQube + Dependabot pipeline under `scripts/`). |
| Spring Boot / Java 21+ backend implementation | `java-pro` | Virtual threads, pattern matching, Spring Boot 3.x+ idioms. |
| Angular/TypeScript frontend implementation | `typescript-pro` | Advanced types, generics, strict mode. |
| Clean/Hexagonal architecture or DDD decisions | `architecture-patterns`, `architect-review` | Use `architect-review` for reviewing an existing design, `architecture-patterns` when implementing a new one. |
| API/microservice design (REST/GraphQL/distributed) | `backend-architect` | |
| Razorpay/StoreKit/payment webhook or billing work | `payment-integration` | Directly relevant to SpeakIt's billing surfaces (webhooks, subscriptions, PCI-adjacent concerns). |
| Checking frontend/iOS UI for AI-generated/template-looking output | `unslop-anything` | Run after any UI-generating pass, before calling UI work done. |
| AI-feature primitives (if/when added) | `typesafe-ai` | Not currently load-bearing for SpeakIt's core TTS/STT paths; evaluate only if adding new AI-feature surfaces. |
| Defining/testing/mocking/monitoring an HTTP API | `postman:api-engineer`, `postman:api-testing`, `postman:api-mocking`, `postman:api-monitoring` | Use `postman:bootstrap` first if the Postman CLI/workspace isn't already set up. |
| API documentation or contract generation | `postman:api-documentation` | |
| CI gates for API tests/lint/AI-readiness | `postman:ci-integration` | |
| Webhook capture/replay/validation (e.g. Razorpay webhooks) | `postman:webhook-testing` | Directly relevant to the webhook signature-verification class of findings. |
| "How does this codebase work" / architecture / file relationships | `graphify` | Especially useful once `graphify-out/` exists. |

## Known conflicts (resolved)

- **`caveman-commit` vs. `rules/version-control.md`**: `caveman-commit`
  compresses a commit message to intent-only; the workspace rule requires
  detailed, multi-line, conventional-commit messages with a bulleted body.
  The rule wins — never use `caveman-commit` for an actual repo commit.
- **`caveman-review` vs. `ponytail-review`**: both review diffs.
  `caveman-review` is a fast, one-line-per-finding pass; `ponytail-review`
  (or `ponytail-audit` for a whole repo) is the actual commit/merge gate per
  `../workflows/pre-commit-gate.md`. Use `caveman-review` for a quick look,
  but never skip `ponytail-review` before staging.
