# Workflow: Security / quality audit pass

Use this whenever asked to run a fresh audit, or when picking up findings
from a previous one.

1. Get a true baseline: run the full test suite (backend, frontend, and iOS
   if an XCTest target exists) fresh — don't trust a stale pass/fail count
   from before the current commit.
2. Run `ponytail-audit` for the whole-repo pass (bugs, security holes,
   untested risky code, load/perf risks, dead weight).
3. File a GitHub issue for every finding `ponytail-audit` surfaces.
   - Check first: `gh issue list --state all --search "<short finding
     title or file path>"` before creating anything. If a matching issue
     already exists (open or closed), reference it in your report instead
     of opening a duplicate — this is the same duplicate-check discipline
     as PRs in `../rules/version-control.md`, which now also covers Issues.
   - Each new issue must be detailed, not a one-line restatement: what the
     finding is, the root cause, the fix, and the impact if skipped —
     mirroring the audit's own per-finding format. Use `gh issue create`
     with a real title and a full body, never a placeholder.
   - One issue per finding, not one per phase or per audit run.
4. For anything the audit flags as security-specific, cross-check with the
   `security-audit` skill; for anything spanning app/infra/compliance
   layers, use `security-scanning-security-hardening` to coordinate.
5. Turn the findings into a phase-gated remediation prompt: group by the
   audit's own Must-fix / Should-fix / Nice-to-have tiers, order Must-fix by
   the audit's stated verdict priority (not just numeric order), give each
   finding a test-first acceptance criterion, and reference that finding's
   issue number in its remediation step.
6. Each phase ends with `pre-commit-gate.md` applied per finding, plus a
   human-approval checkpoint before the next phase starts. Close (or
   comment the resolution on) each finding's issue once its commit lands.
7. Final report: diff stats against the audit's stated lean target
   (lines/dependencies removed), full test suite results, and a note on any
   finding where the real code didn't match the audit's assumption.
