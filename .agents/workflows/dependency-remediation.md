# Workflow: Dependabot / dependency remediation

1. Never touch `scripts/dependabot-vapt/fix-alerts.py` — per
   `../rules/dependabot.md`, this script is explicitly off-limits: don't
   run it, modify it, or otherwise interact with it.
2. Dependabot alerts are handled through the existing pipeline: export the
   full-detail alert report, feed it to the agent with whole-codebase
   context, and fix alerts one at a time — not in bulk.
3. For each alert fixed, treat it as its own finding: TDD red-green-refactor
   if the fix changes behavior, then the full `pre-commit-gate.md` sequence
   before committing.
4. Exported reports from this process go under `reports/dependabot-vapt/`,
   mirroring `scripts/dependabot-vapt/` per `../rules/repo-structure.md` —
   never inside the `scripts/` tree itself.
