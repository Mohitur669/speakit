# Workflow: Pre-commit gate

Run this before every single commit, regardless of size.

1. Confirm the change has a test that was red before the fix and is green
   after it (TDD discipline) — don't gate work that skipped this step.
2. If any JS/TS file changed: run `fallow` and resolve its findings on the
   touched code. (Pre-existing findings elsewhere in the repo are out of
   scope unless you're specifically fixing them.)
3. Run `ponytail-review` (or plain `ponytail`) on the diff. Resolve anything
   it flags on touched code before proceeding. Don't reinstall or
   reconfigure ponytail — it's already set up in this repo.
4. If the change touches frontend/iOS UI, run `unslop-anything` to catch
   AI-generated or template-looking output before calling the UI work done.
5. Only after 1–4 are clean: per `../rules/version-control.md`, ask the user
   for explicit permission to `git add` / `git commit` (and separately for
   `git push`). Write the commit message yourself, by hand, in full
   conventional-commit detail — never via `caveman-commit`.
6. Before opening a PR: check existing open/merged PRs via
   `gh pr list --state all` for duplicates
   (`../rules/version-control.md`). If none exist, open a detailed PR via
   `gh` only — never via a Keychain-based credential path
   (`../rules/credentials-and-server-access.md`).
