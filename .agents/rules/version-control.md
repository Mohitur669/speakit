# Rule: Version control

## Permission gates
- Never automatically perform `git commit` or `git push`. Always ask the user
  for explicit permission before staging (`git add`), committing
  (`git commit`), or pushing (`git push`) any code changes.
- Never create new branches out of the blue or without explicit user
  permission. Always work on the user's active/designated branch unless
  explicitly instructed to create a new one.

## Commit and PR detail standards
- All commits use detailed, multiline commit messages following Conventional
  Commits: a concise title, a blank line, and a comprehensive bulleted body
  explaining what changed, why, and any architectural/security impact. Never
  use brief, single-line commits.
- This applies even when a skill could produce a terser message — see the
  `caveman-commit` conflict note in `../skills/SKILL_INDEX.md`. Write commit
  messages by hand to this standard, not via a compression skill.
- All Pull Requests must be detailed and well-structured: an executive
  summary, a categorized changelog, testing/verification details, and issue
  references.

## GitHub operations
- For all GitHub operations (pull requests, issues, releases), use only the
  official GitHub CLI (`gh`). If `gh` is not installed or authenticated,
  prompt the user or provide the manual web link instead — never fall back
  to a credential-store workaround (see
  `credentials-and-server-access.md`).
- Before creating any new Pull Request, always check existing open and
  recently merged/closed PRs (e.g. `gh pr list --state all`, or checking
  commits against target branches) to verify the change isn't already
  covered. Never open a duplicate PR for changes already covered by an open
  or merged PR — link the user to the existing PR, or update it instead.
- The same duplicate-check discipline applies to Issues: before opening one,
  check via `gh issue list --state all --search "<title or keywords>"`.
  Never open a duplicate Issue for something already tracked — reference the
  existing one instead. See `../workflows/security-audit.md` for how this
  applies specifically to issues filed from a `ponytail-audit` pass.

## Staying in sync
- Whenever the user confirms or notifies that a PR has been merged into
  `master`, immediately run `git fetch origin master && git rebase
  origin/master` on the active working branch before making any new edits,
  commits, or branch operations. This keeps the branch synchronized with the
  latest squash-merged commit and prevents duplicate commit histories or
  merge conflicts.
