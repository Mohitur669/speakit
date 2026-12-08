# Workflow: General feature or bug-fix cycle

1. Check `.agents/rules/` and `.agents/skills/SKILL_INDEX.md` first (see
   `.agents/AGENTS.md`'s order of operations) before writing any code.
2. For anything spanning multiple files or needing investigation first,
   delegate: `cavecrew-investigator` to locate the relevant code,
   `cavecrew-builder` for the contained edit, `cavecrew-reviewer` for that
   diff's review. For a small, already-located 1–2 file change, skip
   straight to the edit.
3. TDD discipline throughout: failing test first, minimal fix, passing
   test, refactor.
4. Apply the domain skill that fits — `java-pro` for backend,
   `typescript-pro` for frontend, `payment-integration` for billing/webhook
   work, the architecture skills for structural changes — rather than
   improvising idiom choices.
5. Finish with `pre-commit-gate.md` before any commit or PR.
