# Workflow: Security / quality audit pass

Use this whenever asked to run a fresh audit, or when picking up findings
from a previous one.

1. Get a true baseline: run the full test suite (backend, frontend, and iOS
   if an XCTest target exists) fresh — don't trust a stale pass/fail count
   from before the current commit.
2. Run `ponytail-audit` for the whole-repo pass (bugs, security holes,
   untested risky code, load/perf risks, dead weight).
3. For anything the audit flags as security-specific, cross-check with the
   `security-audit` skill; for anything spanning app/infra/compliance
   layers, use `security-scanning-security-hardening` to coordinate.
4. Turn the findings into a phase-gated remediation prompt: group by the
   audit's own Must-fix / Should-fix / Nice-to-have tiers, order Must-fix by
   the audit's stated verdict priority (not just numeric order), and give
   each finding a test-first acceptance criterion.
5. Each phase ends with `pre-commit-gate.md` applied per finding, plus a
   human-approval checkpoint before the next phase starts.
6. Final report: diff stats against the audit's stated lean target
   (lines/dependencies removed), full test suite results, and a note on any
   finding where the real code didn't match the audit's assumption.
