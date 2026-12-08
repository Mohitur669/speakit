# Rule: Dependabot pipeline

`scripts/dependabot-vapt/fix-alerts.py` must be completely ignored by any
agent. Do not run it, modify it, or interact with it in any way during a
fix process — this script belongs to a separate, already-established
pipeline (Dependabot alert export → GitHub Actions → a dedicated local AI
agent with whole-codebase context, fixing alerts one at a time) and is not
something to be invoked, edited, or reasoned about as part of general
remediation work.

See `../workflows/dependency-remediation.md` for how Dependabot alerts are
actually meant to be handled.
