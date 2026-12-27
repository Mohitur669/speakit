# SpeakIT API Latency Reduction — Step-by-Step Free Implementation Guide

**Related Baseline Report:** [api-performance.md](./api-performance.md) (`PERF-REP-2026-10-17-01`)  
**Deployment Topology Reference:** [coolify-deployment-guide.md](../architechture-and-guides/coolify-deployment-guide.md)  
**Cost Constraint:** **100% Free-Tier / Open-Source Tools Only** (No Cloudflare Argo, no paid APM, no paid proxies)

---

## 1. Baseline & What Is Already Done

### Current Deployed Topology
- **Frontend:** Angular on **Vercel** (`speakit.mohitur.com`, `speakit-dev.mohitur.com`), DNS managed in Cloudflare.
- **Backend & DB:** Spring Boot + PostgreSQL 18.4 inside **Coolify / Docker** on **OCI Always Free** (`VM.Standard.A1.Flex`, 2 OCPU ARM64, 12 GB RAM, Bangalore `blr`), routed via **Traefik** (`speakit-prod-api.mohitur.com`, `speakit-dev-api.mohitur.com`).

### Measured Numbers (from `api-performance.md`)
| Path | Median | Mean | p95 | Max |
|---|---|---|---|---|
| Public Cloudflare (Fresh TCP+TLS) | 664.8 ms | 724.6 ms | 1,123.9 ms | 1,502.6 ms |
| Public Cloudflare (Keep-Alive) | 339.5 ms | 363.0 ms | 415.2 ms | 732.6 ms |
| Direct Origin via Tailscale (Keep-Alive) | **66.9 ms** | **73.6 ms** | **71.1 ms** | 225.7 ms |

### Already Implemented in Codebase (Do Not Redo)
- `UserSessionCacheService` (60s Caffeine TTL in `JwtAuthenticationFilter`)
- Consolidated `AuthService.authenticate` usage queries
- iOS `URLSession` HTTP persistent connections
- `Server-Timing` header + Micrometer histograms + HikariCP `keepalive-time=30000`
- Spring Boot HTTP Gzip (`server.compression.enabled=true`, `min-response-size=2048`)

---

## 2. Step-by-Step Optimization Plan (Free Tools Only)

### Step 1 — Eliminate the Cloudflare Marseille (`MRS`) Routing Triangle (~200–270 ms saved)
**Why:** Cloudflare Free routes Indian eyeball traffic to **Marseille, France (`MRS`)**, then proxies ~10,000 km back to **OCI Bangalore (`blr`)**.  
**Free Fix (Choose 1A or 1B):**

#### Option 1A (Fastest, $0 — Recommended): Switch API DNS to `DNS Only` (Gray Cloud)
1. Open **Cloudflare Dashboard** → `mohitur.com` → **DNS → Records**.
2. Edit `A` record `speakit-prod-api` → toggle Proxy status from **Proxied (Orange)** to **DNS Only (Gray Cloud)**.
3. Edit `A` record `speakit-dev-api` → toggle to **DNS Only (Gray Cloud)**.
4. Verify Traefik on OCI already serves valid Let's Encrypt TLS (`Full (Strict)` ready).
5. Verify with `curl`:
   ```bash
   curl -s -o /dev/null -w "dns=%{time_namelookup} tcp=%{time_connect} tls=%{time_appconnect} ttfb=%{time_starttransfer} total=%{time_total}\n" \
     https://speakit-prod-api.mohitur.com/api/auth/ping
   ```
   - Expected: `total` drops from ~`340 ms` (keep-alive) / `724 ms` (fresh) down to ~`70–120 ms` (warm) from India.

#### Option 1B (If you must keep Orange Cloud for DDoS hiding): Enable Free TLS 1.3 + 0-RTT + HTTP/3
1. **Cloudflare Dashboard → SSL/TLS → Edge Certificates**:
   - **TLS 1.3:** `On`
   - **0-RTT Connection Resumption:** `On` (saves 1 RTT on repeat TLS handshakes)
2. **Cloudflare Dashboard → Speed → Optimization → Protocol Optimization**:
   - **HTTP/2:** `On`
   - **HTTP/3 (with QUIC):** `On`
3. Check PoP assignment anytime using:
   ```bash
   curl -s https://speakit-prod-api.mohitur.com/cdn-cgi/trace | grep -E "colo=|http=|tls="
   ```

---

### Step 2 — Eliminate Cross-Origin Handshake Delay on Vercel Frontend (~280–485 ms saved on first API call)
**Why:** `speakit.mohitur.com` (Vercel) and `speakit-prod-api.mohitur.com` (OCI) are separate origins, so the browser pays a full DNS + TCP + TLS handshake on the first API request.

#### Option 2A: Add `<link rel="preconnect">` in Angular `index.html` (Free, 1-line)
1. Add early connection hints in `frontend/src/index.html` inside `<head>`:
   - `<link rel="preconnect" href="https://speakit-prod-api.mohitur.com" crossorigin>`
   - `<link rel="dns-prefetch" href="https://speakit-prod-api.mohitur.com">`
2. Browser opens the TLS socket in parallel while downloading JS/CSS bundles, before Angular fires `/api/auth/me` or `/api/tts/voices`.

#### Option 2B: Same-Origin Proxy via Vercel `rewrites` (Free on Vercel Hobby)
- In `frontend/vercel.json`, you can proxy `/api/:path*` → `https://speakit-prod-api.mohitur.com/api/:path*` so all API calls share the browser's already-open TLS connection to Vercel (note: only use if Vercel edge PoP is domestic `bom1` and body size stays under Vercel's 4.5 MB Hobby request payload limit — keep `/api/tts/*` and `/api/stt/*` large file uploads on the direct OCI domain).

---

### Step 3 — Tune Spring Boot Gzip Threshold for Paginated Endpoints (No Code Rebuild)
**Why:** `application.properties` already enables gzip (`SERVER_COMPRESSION_ENABLED:true`) with `min-response-size=2048`. Paginated 5-item `/api/history` and `/api/v1/payments/history` payloads typically sit around `1.1–1.9 KB`.

1. Open **Coolify Dashboard** → Production & Dev Backend Service → **Environment Variables**.
2. Add/set:
   - `SERVER_COMPRESSION_ENABLED=true`
   - `SERVER_COMPRESSION_MIN_RESPONSE_SIZE=1024`
3. Redeploy/restart the container.
4. Verify gzip response header:
   ```bash
   curl -sI -H "Accept-Encoding: gzip" https://speakit-prod-api.mohitur.com/api/tts/voices | grep -i "content-encoding"
   ```
   - Expected: `content-encoding: gzip`.

---

### Step 4 — Verify Traefik HTTP/2 & Keep-Alive Settings in Coolify
1. Ensure Traefik exposes **HTTP/2** (`h2`) on `websecure` (port `443`) — enabled by default in Coolify's Traefik v2/v3 config.
2. Verify HTTP/2 negotiation:
   ```bash
   curl -sI --http2 https://speakit-prod-api.mohitur.com/api/auth/ping | head -n 1
   ```
   - Expected: `HTTP/2 200`.
3. Ensure Tomcat keep-alive (`server.tomcat.keep-alive-timeout=65000` if needed) exceeds client/proxy idle windows so pooled connections are not closed early.

---

### Step 5 — Add Browser/HTTP Caching Headers on Semi-Static Read APIs
Target endpoints that rarely change per request:
- `GET /api/system-parameters/cached/{name}` and `/bulk`
- `GET /api/tts/voices`

**Recommended Free Implementation:**
- Return `Cache-Control: public, max-age=300` on `/api/system-parameters/cached/*` and `Cache-Control: private, max-age=300` on `/api/tts/voices` (plus `ETag` or `ShallowEtagHeaderFilter`).
- Result: Repeat navigations and page reloads serve `0 ms` from browser disk/memory cache or `304 Not Modified` without hitting PostgreSQL.

---

### Step 6 — Keep OCI PostgreSQL Warm & Index-Verified (Free)
1. Verify composite index coverage on heavy read queries (`tts_history` and `stt_request` filtered by `user_id` + `created_at`) using `EXPLAIN (ANALYZE, BUFFERS)` in a non-prod/staging DB session:
   - Look for `Index Only Scan` or `Index Scan` instead of `Seq Scan`.
2. Keep `spring.datasource.hikari.keepalive-time=30000` (already set in `application.properties`) so Docker bridge TCP connections stay warm.

---

## 3. Latest Free Tools for Measuring & Verifying Improvements

| Purpose | Free Tool | What It Measures |
|---|---|---|
| **Single-call phase timing** | `curl` (built-in) | DNS, TCP, TLS, TTFB, Transfer (`time_namelookup`..`time_total`) |
| **Load & percentile benchmarking (p50/p95/p99)** | **Grafana `k6`** (OSS CLI: `brew install k6`) | Concurrent VUs, `http_req_waiting` (TTFB), `http_req_tls_handshaking`, p95/p99 |
| **HTTP/2 & `Server-Timing` breakdown** | **Chrome DevTools → Network → Timing** | Separates Queueing, DNS/SSL, Waiting (TTFB), and `Server-Timing` (`app`, `db`) |
| **Spring Boot JVM & Hikari metrics** | **Micrometer + Spring Boot Actuator** (already in `pom.xml` / `application.properties`) | `http.server.requests` p95/p99, `hikaricp.connections.acquire` |
| **Free External Uptime & Latency Monitor** | **UptimeRobot** / **Better Stack Free** / **Grafana Cloud Free** | 5-min synthetic checks from India/Asia PoPs |

### Quick Before/After Benchmark Command (Free `k6` or `curl`)
1. **Before/After Keep-Alive Check (`curl` 5 sequential requests on 1 connection):**
   ```bash
   curl -s -o /dev/null -w "req=%{num_connects} ttfb=%{time_starttransfer} total=%{time_total}\n" \
     https://speakit-prod-api.mohitur.com/api/system-parameters/cached/SYSTEM_STATUS \
     https://speakit-prod-api.mohitur.com/api/system-parameters/cached/SYSTEM_STATUS \
     https://speakit-prod-api.mohitur.com/api/system-parameters/cached/SYSTEM_STATUS
   ```
   - `num_connects=1` on request 1, `0` on requests 2–3 confirms HTTP/2 Keep-Alive reuse.

---

## 4. Target Latency SLOs After Applying Steps 1–5

| Endpoint Tier | Current Public Median | Target p50 | Target p95 |
|---|---|---|---|
| Public Cached (`/api/system-parameters/cached/*`, `/api/auth/ping`) | ~340–665 ms | **< 80 ms** | **< 150 ms** |
| Authenticated Read (`/api/auth/me`, `/api/tts/usage`, `/api/history`) | ~300–650 ms | **< 110 ms** | **< 220 ms** |
| Auth Login (`POST /api/auth/login`, BCrypt + DB) | ~700 ms | **< 220 ms** | **< 400 ms** |
