# Rule: scripts/ and reports/ directory mirroring

All subfolders inside `scripts/` (e.g. `scripts/sonarqube/`,
`scripts/speakit-application/`, `scripts/cloudflare-scan/`,
`scripts/dependabot-vapt/`) must contain only input data, scripts, and
requirements/documentation files.

Generated reports, spreadsheets, exports, summaries, and logs must be stored
exclusively inside the root `reports/` directory — never alongside the
scripts that produced them.

The subfolder structure inside `scripts/` must be mirrored identically
inside `reports/`:

- `scripts/sonarqube/` → `reports/sonarqube/`
- `scripts/speakit-application/` → `reports/speakit-application/`
- `scripts/cloudflare-scan/` → `reports/cloudflare-scan/`
- `scripts/dependabot-vapt/` → `reports/dependabot-vapt/`

Where a module contains multiple export-generating scripts, each script gets
its own dedicated subfolder named directly after the script, e.g.:

- `reports/cloudflare-scan/bucket-protection/`
- `reports/cloudflare-scan/ip-header-spoof-protection/`
- `reports/speakit-application/voice-module-tester/`

containing that script's exported files and auxiliary logs. Single-purpose
modules output directly to their mirrored root, e.g. `reports/sonarqube/`.
