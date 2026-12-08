# Rule: Credentials & server access

## Keychain
- Never read, query, extract, or interact with macOS Keychain or iCloud
  Keychain in any way — this includes `security`, `git
  credential-osxkeychain`, or any other credential helper.
- All GitHub operations (pull requests, issues, releases) go through the
  official GitHub CLI (`gh`) only. If `gh` isn't installed or authenticated,
  ask the user or hand them the manual web link — never reach for a
  Keychain-based credential path instead.

## Servers, remote databases, and background processes
- Never log in or connect directly to Oracle DB or any other remote
  database.
- Never open ports, establish SSH tunnels, or do port forwarding.
- Never run `spring-boot:run` (or any other server process) in the
  background — no background tasks, no daemons.
- Never attempt to SSH into any server, for any reason.
- In every one of the above cases, always ask the user first, or provide
  manual command instructions for the user to run themselves. Don't work
  around the restriction by finding an alternate path to the same outcome.
