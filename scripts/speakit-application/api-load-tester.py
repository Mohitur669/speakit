#!/usr/bin/env python3
"""
SpeakIT: Multithreaded Full-Surface API Load Tester (Postman-Driven)
====================================================================
Runs a realistic, multithreaded load test across all REST endpoints defined in
speakit-postman-collection.json, excluding only TTS/STT/voice-synthesis POST
endpoints while keeping every GET endpoint.

Features:
- Accepts one or multiple target URLs via CLI (--urls / --url) or interactive prompt
- Parses speakit-postman-collection.json as authoritative endpoint inventory
- Simulates real concurrent virtual users via ThreadPoolExecutor (per-thread httpx.Client)
- Handles random user registration, discovery, OTP/password flows, profile/avatar ops,
  history/audio GETs, billing/receipts, system parameters, contact, webhooks, and admin ops
- Exports detailed CSV (requests + summary) and styled multi-sheet Excel (.xlsx) reports
  to reports/speakit-application/api-load-tester/
"""

import argparse
import base64
import csv
import json
import logging
import math
import os
import re
import secrets
import sys
import threading
import time
import uuid
from collections import defaultdict
from concurrent.futures import ThreadPoolExecutor, as_completed
from datetime import datetime, timezone
from pathlib import Path
from typing import Any, Dict, List, Optional, Tuple

import httpx
from faker import Faker
from openpyxl import Workbook
from openpyxl.styles import Alignment, Border, Font, PatternFill, Side
from openpyxl.utils import get_column_letter
from rich import box
from rich.console import Console
from rich.panel import Panel
from rich.progress import BarColumn, Progress, SpinnerColumn, TextColumn, TimeElapsedColumn
from rich.prompt import Confirm, IntPrompt, Prompt
from rich.table import Table

# ── Paths & Logging ──────────────────────────────────────────────────────────
SCRIPT_DIR = Path(__file__).resolve().parent
PROJECT_ROOT = SCRIPT_DIR.parent.parent
DEFAULT_COLLECTION_PATH = PROJECT_ROOT / "speakit-postman-collection.json"
DEFAULT_ITERATION_DATA_PATH = SCRIPT_DIR / "postman-runner-iteration-data.json"
DEFAULT_REPORTS_DIR = PROJECT_ROOT / "reports" / "speakit-application" / "api-load-tester"
BACKEND_ENV_PATH = PROJECT_ROOT / "backend" / ".env"
LOG_DIR = DEFAULT_REPORTS_DIR / "logs"
LOG_DIR.mkdir(parents=True, exist_ok=True)

APP_LOG = LOG_DIR / "api-load-tester.log"
logging.basicConfig(
    filename=APP_LOG,
    level=logging.INFO,
    format="%(asctime)s  %(levelname)-8s  [%(threadName)s]  %(message)s",
    datefmt="%Y-%m-%d %H:%M:%S",
    encoding="utf-8",
)
log = logging.getLogger("speakit.loadtest")

console = Console()
_faker = Faker()
_results_lock = threading.Lock()

# Minimal valid 1x1 transparent PNG (67 bytes) for avatar upload tests
PNG_1X1_BYTES = base64.b64decode(
    "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNkYAAAAAYAAjCB0C8AAAAASUVORK5CYII="
)

# Only exclude TTS/STT/voice-synthesis POST endpoints; NEVER exclude any GET endpoint.
EXCLUDED_SYNTHESIS_ENDPOINTS = {
    ("POST", "/api/tts/synthesize"),
    ("POST", "/api/tts/synthesize-stream"),
    ("POST", "/api/stt/transcribe"),
    ("POST", "/api/stt/transcribe-live"),
    ("POST", "/api/stt/translate"),
}


def load_env_file(filepath: Path) -> Dict[str, str]:
    env_vars: Dict[str, str] = {}
    if not filepath.exists():
        return env_vars
    with open(filepath, "r", encoding="utf-8") as f:
        for line in f:
            clean = line.strip()
            if clean and not clean.startswith("#") and "=" in clean:
                k, v = clean.split("=", 1)
                env_vars[k.strip()] = v.strip().strip('"').strip("'")
    return env_vars


def parse_urls(raw_urls: List[str]) -> List[str]:
    urls: List[str] = []
    for item in raw_urls:
        for part in item.split(","):
            u = part.strip().rstrip("/")
            if u and u not in urls:
                if not u.startswith(("http://", "https://")):
                    u = "https://" + u
                urls.append(u)
    return urls


def normalize_postman_path(raw_url: str) -> str:
    """Convert {{baseUrl}}/api/... or {{wsUrl}}/ws/... into a clean path + query."""
    path = raw_url.replace("{{baseUrl}}", "").replace("{{wsUrl}}", "").strip()
    if not path.startswith("/"):
        # Handle full URL if present
        if "://" in path:
            idx = path.find("/", path.find("://") + 3)
            path = path[idx:] if idx != -1 else "/"
        else:
            path = "/" + path
    return path


def strip_query(path: str) -> str:
    return path.split("?", 1)[0]


def redact_query_values(path: str) -> str:
    """Redact query parameter values so PII/emails/phones are not persisted in reports."""
    return re.sub(r"([?&][^=]+=)[^&]+", r"\1***", path)


def _safe_project_path(raw_path: Path | str) -> Path:
    """Canonicalize path and verify it resides inside PROJECT_ROOT (prevents path traversal)."""
    root = Path(os.path.realpath(PROJECT_ROOT))
    p = Path(raw_path)
    candidate = Path(os.path.realpath(p if p.is_absolute() else (root / p)))
    if candidate != root and not str(candidate).startswith(str(root) + os.sep):
        raise ValueError(f"Blocked path outside project root: {candidate}")
    return candidate


def is_excluded_endpoint(method: str, path: str, raw_url: str) -> Tuple[bool, str]:
    m = method.upper()
    clean_path = strip_query(path)
    # Never exclude any GET HTTP endpoint
    if m == "GET":
        if "{{wsUrl}}" in raw_url or raw_url.startswith("ws"):
            return True, "WebSocket URL (non-HTTP)"
        return False, ""
    if (m, clean_path) in EXCLUDED_SYNTHESIS_ENDPOINTS:
        return True, "Excluded TTS/STT/Voice synthesis endpoint"
    return False, ""


def load_postman_endpoints(collection_path: Path) -> Tuple[List[Dict[str, Any]], List[Dict[str, Any]]]:
    """Parse speakit-postman-collection.json into included and excluded endpoint lists."""
    safe_path = _safe_project_path(collection_path)
    if not safe_path.exists():
        raise FileNotFoundError(f"Postman collection not found: {safe_path}")

    with open(safe_path, "r", encoding="utf-8") as f:
        col = json.load(f)

    included: List[Dict[str, Any]] = []
    excluded: List[Dict[str, Any]] = []

    def walk(items: List[Dict[str, Any]], folder: str = ""):
        for it in items:
            if "item" in it:
                sub_folder = f"{folder} / {it['name']}" if folder else it["name"]
                walk(it["item"], sub_folder)
            elif "request" in it:
                req = it["request"]
                method = req.get("method", "GET").upper()
                url_obj = req.get("url", {})
                raw_url = url_obj.get("raw", "") if isinstance(url_obj, dict) else str(url_obj)
                path = normalize_postman_path(raw_url)
                body = req.get("body", {})
                body_raw = body.get("raw", "") if isinstance(body, dict) else ""

                entry = {
                    "folder": folder or "Root",
                    "name": it.get("name", path),
                    "method": method,
                    "path": path,
                    "clean_path": strip_query(path),
                    "raw_url": raw_url,
                    "body_raw": body_raw,
                }
                skip, reason = is_excluded_endpoint(method, path, raw_url)
                if skip:
                    entry["reason"] = reason
                    excluded.append(entry)
                else:
                    included.append(entry)

    walk(col.get("item", []))
    return included, excluded


def load_iteration_data(data_path: Path) -> List[Dict[str, Any]]:
    """Load Postman Runner iteration data JSON."""
    safe_path = _safe_project_path(data_path)
    if not safe_path.exists():
        raise FileNotFoundError(f"Iteration data file not found: {safe_path}")
    with open(safe_path, "r", encoding="utf-8") as f:
        data = json.load(f)
    if not isinstance(data, list) or not data:
        raise ValueError(f"Iteration data must be a non-empty JSON array: {safe_path}")
    return data


def percentile(sorted_vals: List[float], p: float) -> float:
    if not sorted_vals:
        return 0.0
    k = (len(sorted_vals) - 1) * (p / 100.0)
    f = math.floor(k)
    c = math.ceil(k)
    if f == c:
        return sorted_vals[int(k)]
    return sorted_vals[f] * (c - k) + sorted_vals[c] * (k - f)


class LoadTestRunner:
    def __init__(
        self,
        target_urls: List[str],
        endpoints: List[Dict[str, Any]],
        iteration_data: List[Dict[str, Any]],
        num_users: int,
        threads: int,
        iterations: int,
        verified_username: str = "",
        verified_password: str = "",
        verified_token: str = "",
        allow_destructive: bool = False,
        timeout_sec: float = 30.0,
    ):
        self.target_urls = target_urls
        self.endpoints = endpoints
        self.iteration_data = iteration_data
        self.num_users = max(1, num_users)
        self.threads = max(1, threads)
        self.iterations = max(1, iterations)
        self.verified_username = verified_username
        self.verified_password = verified_password
        self.verified_token = verified_token
        self.allow_destructive = allow_destructive
        self.timeout = httpx.Timeout(timeout_sec, connect=20.0)
        self.verified_tokens: Dict[str, str] = {}
        self.results: List[Dict[str, Any]] = []
        self.covered_keys: set = set()

    def _record(
        self,
        base_url: str,
        thread_name: str,
        virtual_user: str,
        folder: str,
        endpoint_name: str,
        method: str,
        path: str,
        status_code: int,
        latency_ms: float,
        resp_bytes: int,
        outcome: str,
        note: str = "",
    ):
        row = {
            "timestamp_utc": datetime.now(timezone.utc).strftime("%Y-%m-%d %H:%M:%S.%f")[:-3],
            "target_url": base_url,
            "thread": thread_name,
            "virtual_user": virtual_user,
            "folder": folder,
            "endpoint_name": endpoint_name,
            "method": method,
            "endpoint": strip_query(path),
            "full_path": redact_query_values(path),
            "status_code": status_code,
            "latency_ms": round(latency_ms, 2),
            "bytes": resp_bytes,
            "outcome": outcome,
            "note": note[:200],
        }
        with _results_lock:
            self.results.append(row)
            self.covered_keys.add((method.upper(), strip_query(path)))
        log.info(
            "%s [%s] -> %s (%.1fms) [%s]",
            method,
            endpoint_name,
            status_code,
            latency_ms,
            outcome,
        )

    def _call(
        self,
        client: httpx.Client,
        base_url: str,
        thread_name: str,
        virtual_user: str,
        folder: str,
        endpoint_name: str,
        method: str,
        path: str,
        token: Optional[str] = None,
        json_body: Any = None,
        files: Any = None,
        headers: Optional[Dict[str, str]] = None,
        expected_codes: Optional[set] = None,
    ) -> Optional[httpx.Response]:
        url = base_url + path
        req_headers: Dict[str, str] = {}
        if token:
            req_headers["Authorization"] = f"Bearer {token}"
        if headers:
            req_headers.update(headers)

        t0 = time.perf_counter()
        try:
            resp = client.request(
                method=method,
                url=url,
                json=json_body,
                files=files,
                headers=req_headers,
                timeout=self.timeout,
            )
            ms = (time.perf_counter() - t0) * 1000.0
            code = resp.status_code
            size = len(resp.content) if resp.content else 0

            if 200 <= code < 300:
                outcome = "PASS"
            elif code == 429:
                outcome = "RATELIMIT"
            elif expected_codes and code in expected_codes:
                outcome = "EXPECTED_4XX"
            elif 400 <= code < 500:
                outcome = "CLIENT_ERR"
            else:
                outcome = "SERVER_ERR"

            note = f"{size} B" if 200 <= code < 300 else (resp.text or "").replace("\n", " ")[:150]
            self._record(
                base_url, thread_name, virtual_user, folder, endpoint_name,
                method, path, code, ms, size, outcome, note,
            )
            return resp
        except Exception as exc:
            ms = (time.perf_counter() - t0) * 1000.0
            self._record(
                base_url, thread_name, virtual_user, folder, endpoint_name,
                method, path, 0, ms, 0, "NETWORK_FAIL", str(exc),
            )
            return None

    def _run_virtual_user_iteration(self, base_url: str, user_idx: int, iter_idx: int):
        thread_name = threading.current_thread().name
        entry = self.iteration_data[user_idx % len(self.iteration_data)]
        cycle_tag = "" if (user_idx < len(self.iteration_data) and iter_idx == 0) else f"_{user_idx}_{iter_idx}"

        base_uname = str(entry.get("username", f"runner_user_{user_idx + 1:03d}"))
        rand_username = f"{base_uname}{cycle_tag}"
        rand_fullname = str(entry.get("fullName", _faker.name()))
        base_email = str(entry.get("email", f"{base_uname}@example.com"))
        if cycle_tag and "@" in base_email:
            local, dom = base_email.split("@", 1)
            rand_email = f"{local}{cycle_tag}@{dom}"
        else:
            rand_email = base_email
        rand_phone = str(entry.get("phoneNumber", f"+9198765{user_idx:05d}"))
        if cycle_tag:
            rand_phone = f"+919{secrets.randbelow(900000000) + 100000000}"
        rand_password = str(entry.get("password", f"RunnerPass#{user_idx + 1:03d}!"))
        new_password = str(entry.get("newPassword", f"RunnerNewPass#{user_idx + 1:03d}!"))
        first_name = str(entry.get("firstName", "Load"))
        last_name = str(entry.get("lastName", "Tester"))
        contact_topic = str(entry.get("topic", "enterprise"))
        contact_message = str(entry.get("message", f"Automated multithreaded load test inquiry {rand_username}."))
        plan_type = str(entry.get("planType", "PRO"))
        plan_amount = int(entry.get("amount", 499))
        plan_currency = str(entry.get("currency", "INR"))
        sys_param_name = str(entry.get("systemParamName", "PRO_PLAN_PRICE_INR"))

        with httpx.Client(timeout=self.timeout, follow_redirects=True) as client:
            # ── 1. Public Health & Discovery ─────────────────────────────────
            self._call(client, base_url, thread_name, rand_username, "1. Authentication & Security",
                       "Ping (Health Check)", "GET", "/api/auth/ping")
            self._call(client, base_url, thread_name, rand_username, "1. Authentication & Security",
                       "Check Username Availability", "GET", f"/api/auth/check-username?username={rand_username}")
            self._call(client, base_url, thread_name, rand_username, "1. Authentication & Security",
                       "Check Email Availability", "GET", f"/api/auth/check-email?email={rand_email}")
            self._call(client, base_url, thread_name, rand_username, "1. Authentication & Security",
                       "Check Phone Availability", "GET", f"/api/auth/check-phone?phone={rand_phone.replace('+', '%2B')}")

            # ── 2. Random User Registration & Auth Flows ─────────────────────
            reg_resp = self._call(
                client, base_url, thread_name, rand_username, "1. Authentication & Security",
                "Register User", "POST", "/api/auth/register",
                json_body={
                    "username": rand_username,
                    "fullName": rand_fullname,
                    "email": rand_email,
                    "password": rand_password,
                    "phoneNumber": rand_phone,
                },
                expected_codes={400, 409},
            )
            reg_token = None
            if reg_resp and reg_resp.status_code == 200:
                try:
                    reg_token = reg_resp.json().get("token")
                except Exception:
                    reg_token = None

            self._call(
                client, base_url, thread_name, rand_username, "1. Authentication & Security",
                "Resend Registration OTP", "POST", "/api/auth/resend-otp",
                json_body={"email": rand_email},
                expected_codes={400, 404, 429},
            )
            self._call(
                client, base_url, thread_name, rand_username, "1. Authentication & Security",
                "Verify Email", "POST", "/api/auth/verify-email",
                json_body={"email": rand_email, "otp": "000000"},
                expected_codes={400, 404, 429},
            )
            self._call(
                client, base_url, thread_name, rand_username, "1. Authentication & Security",
                "Forgot Password", "POST", "/api/auth/forgot-password",
                json_body={"email": rand_email},
                expected_codes={400, 404, 429},
            )
            self._call(
                client, base_url, thread_name, rand_username, "1. Authentication & Security",
                "Reset Password", "POST", "/api/auth/reset-password",
                json_body={"email": rand_email, "otp": "000000", "newPassword": f"New{rand_password}"},
                expected_codes={400, 404, 429},
            )

            # ── 3. Login & Active Session Resolution ─────────────────────────
            user_token = reg_token
            if not user_token:
                login_resp = self._call(
                    client, base_url, thread_name, rand_username, "1. Authentication & Security",
                    "Login", "POST", "/api/auth/login",
                    json_body={"username": rand_username, "password": rand_password},
                    expected_codes={400, 401, 403, 429},
                )
                if login_resp and login_resp.status_code == 200:
                    try:
                        user_token = login_resp.json().get("token")
                    except Exception:
                        user_token = None

            # Use virtual user's own token first; fall back to pre-authenticated verified token if configured.
            # Never call authenticated endpoints without a valid JWT token.
            active_token = user_token or self.verified_token or self.verified_tokens.get(base_url)
            session_user = (
                self.verified_username
                if (active_token and not user_token and self.verified_username)
                else rand_username
            )

            if active_token:
                # ── 4. Authenticated Auth & Profile Operations ───────────────
                self._call(client, base_url, thread_name, session_user, "1. Authentication & Security",
                           "Get Current Profile (Me)", "GET", "/api/auth/me", token=active_token, expected_codes={401, 403})
                self._call(client, base_url, thread_name, session_user, "1. Authentication & Security",
                           "Issue WebSocket Ticket", "POST", "/api/auth/ws-ticket", token=active_token, expected_codes={401, 403})

                self._call(client, base_url, thread_name, session_user, "2. User Profile Management",
                           "Get User Profile", "GET", "/api/v1/users/me", token=active_token, expected_codes={401, 403})
                self._call(client, base_url, thread_name, session_user, "2. User Profile Management",
                           "Get My Avatar (Private Stream)", "GET", "/api/v1/users/me/avatar", token=active_token, expected_codes={401, 403, 404})

                self._call(
                    client, base_url, thread_name, session_user, "2. User Profile Management",
                    "Request Profile Update OTP", "POST", "/api/v1/users/profile/request-update",
                    token=active_token, json_body={}, expected_codes={400, 401, 403},
                )
                self._call(
                    client, base_url, thread_name, session_user, "2. User Profile Management",
                    "Resend Profile OTP", "POST", "/api/v1/users/me/resend-profile-otp",
                    token=active_token, json_body={}, expected_codes={400, 401, 403},
                )
                self._call(
                    client, base_url, thread_name, session_user, "2. User Profile Management",
                    "Verify Email Change", "POST", "/api/v1/users/me/verify-email-change",
                    token=active_token, json_body={"otp": "000000"}, expected_codes={400, 401, 403},
                )
                self._call(
                    client, base_url, thread_name, session_user, "2. User Profile Management",
                    "Update Profile", "PUT", "/api/v1/users/profile",
                    token=active_token,
                    json_body={"fullName": rand_fullname},
                    expected_codes={400, 401, 403},
                )
                self._call(
                    client, base_url, thread_name, session_user, "2. User Profile Management",
                    "Cancel Profile Changes", "POST", "/api/v1/users/me/cancel-profile-changes",
                    token=active_token, json_body={}, expected_codes={400, 401, 403},
                )
                self._call(
                    client, base_url, thread_name, session_user, "2. User Profile Management",
                    "Change Password", "POST", "/api/v1/users/password",
                    token=active_token,
                    json_body={"currentPassword": "WrongCurrentPassword123!", "newPassword": "NewSecurePassword123!"},
                    expected_codes={400, 401, 403},
                )
                self._call(
                    client, base_url, thread_name, session_user, "2. User Profile Management",
                    "Upload Avatar", "POST", "/api/v1/users/avatar",
                    token=active_token,
                    files={"file": ("loadtest_avatar.png", PNG_1X1_BYTES, "image/png")},
                    expected_codes={400, 401, 403, 429},
                )
                if self.allow_destructive or active_token == user_token:
                    self._call(
                        client, base_url, thread_name, session_user, "2. User Profile Management",
                        "Delete Avatar", "DELETE", "/api/v1/users/avatar",
                        token=active_token, expected_codes={400, 401, 403, 404},
                    )

                # ── 5. TTS Read-Only / Analytics (All GETs Included) ─────────
                self._call(client, base_url, thread_name, session_user, "3. Text-to-Speech (TTS)",
                           "Get Available Voices", "GET", "/api/tts/voices", token=active_token, expected_codes={401, 403})
                self._call(client, base_url, thread_name, session_user, "3. Text-to-Speech (TTS)",
                           "Get Daily Usage Stats", "GET", "/api/tts/usage", token=active_token, expected_codes={401, 403})
                self._call(client, base_url, thread_name, session_user, "3. Text-to-Speech (TTS)",
                           "Get Usage Analytics (Observability & Burn-Rate)", "GET", "/api/tts/usage/analytics",
                           token=active_token, expected_codes={401, 403})

                # ── 6. History & Audio Streaming (All GETs Included) ─────────
                hist_resp = self._call(
                    client, base_url, thread_name, session_user, "5. Analytics & History",
                    "Get Paginated History", "GET", "/api/history?page=0&size=20",
                    token=active_token, expected_codes={401, 403},
                )
                history_id = 1
                if hist_resp and hist_resp.status_code == 200:
                    try:
                        items = hist_resp.json().get("content", [])
                        if items:
                            history_id = items[0].get("id", 1)
                    except Exception:
                        pass

                self._call(
                    client, base_url, thread_name, session_user, "5. Analytics & History",
                    "Stream History Audio (Private)", "GET", f"/api/history/{history_id}/audio",
                    token=active_token, expected_codes={401, 403, 404},
                )
                self._call(
                    client, base_url, thread_name, session_user, "5. Analytics & History",
                    "Delete Selected History Items", "DELETE", "/api/history/delete",
                    token=active_token, json_body=[999999999], expected_codes={400, 401, 403, 404},
                )
                if self.allow_destructive:
                    self._call(
                        client, base_url, thread_name, session_user, "5. Analytics & History",
                        "Clear All History", "DELETE", "/api/history/clear-all",
                        token=active_token, expected_codes={401, 403},
                    )

                # ── 7. Billing & Subscriptions ───────────────────────────────
                pay_hist_resp = self._call(
                    client, base_url, thread_name, session_user, "6. Billing & Subscriptions",
                    "Get Payment History", "GET", "/api/v1/payments/history?page=0&size=20",
                    token=active_token, expected_codes={401, 403},
                )
                payment_id = 1
                if pay_hist_resp and pay_hist_resp.status_code == 200:
                    try:
                        p_items = pay_hist_resp.json().get("content", [])
                        if p_items:
                            payment_id = p_items[0].get("id", 1)
                    except Exception:
                        pass

                self._call(
                    client, base_url, thread_name, session_user, "6. Billing & Subscriptions",
                    "Download Payment Receipt PDF", "GET", f"/api/v1/payments/{payment_id}/receipt-pdf?inline=false",
                    token=active_token, expected_codes={401, 403, 404},
                )
                self._call(
                    client, base_url, thread_name, session_user, "6. Billing & Subscriptions",
                    "Email Payment Receipt", "POST", f"/api/v1/payments/{payment_id}/email-receipt",
                    token=active_token, expected_codes={400, 401, 403, 404},
                )
                self._call(
                    client, base_url, thread_name, session_user, "6. Billing & Subscriptions",
                    "Create Razorpay Order", "POST", "/api/v1/payments/create-order",
                    token=active_token, json_body={"planType": plan_type, "amount": plan_amount, "currency": plan_currency},
                    expected_codes={400, 401, 403, 502},
                )
                self._call(
                    client, base_url, thread_name, session_user, "6. Billing & Subscriptions",
                    "Verify Payment Signature", "POST", "/api/v1/payments/verify",
                    token=active_token,
                    json_body={
                        "razorpayOrderId": "sub_loadtest_invalid",
                        "razorpaySubscriptionId": "sub_loadtest_invalid",
                        "razorpayPaymentId": "pay_loadtest_invalid",
                        "razorpaySignature": "0" * 48,
                    },
                    expected_codes={400, 401, 403},
                )
            self._call(
                client, base_url, thread_name, rand_username, "7. Webhooks",
                "Razorpay Webhook Handler", "POST", "/api/v1/webhooks/razorpay",
                json_body={"entity": "event", "event": "payment.captured", "payload": {}},
                expected_codes={400, 401, 403},
            )

            # ── 8. Contact & System Parameters ───────────────────────────────
            self._call(
                client, base_url, thread_name, rand_username, "8. Contact & Inquiries",
                "Submit Contact Form", "POST", "/api/contact",
                headers={"X-Request-ID": str(uuid.uuid4())},
                json_body={
                    "firstName": first_name,
                    "lastName": last_name,
                    "email": rand_email,
                    "topic": contact_topic,
                    "message": contact_message,
                    "website": "",
                },
            )
            self._call(
                client, base_url, thread_name, rand_username, "9. System Parameters",
                "Get Bulk Parameters", "GET",
                "/api/system-parameters/bulk?names=SYSTEM_STATUS,FREE_PLAN_FEATURES,PRO_PLAN_PRICE_INR",
            )
            self._call(
                client, base_url, thread_name, rand_username, "9. System Parameters",
                "Get Live Parameter", "GET", f"/api/system-parameters/live/{sys_param_name}?defaultValue=",
            )
            self._call(
                client, base_url, thread_name, rand_username, "9. System Parameters",
                "Get Cached Parameter", "GET", "/api/system-parameters/cached/SYSTEM_STATUS?defaultValue=",
            )

            if active_token:
                # ── 9. Administration & Operations ───────────────────────────
                self._call(
                    client, base_url, thread_name, session_user, "11. Administration & Operations",
                    "Trigger Manual Log Backup to R2", "POST", "/api/admin/logs/backup",
                    token=active_token, expected_codes={401, 403},
                )
                self._call(
                    client, base_url, thread_name, session_user, "11. Administration & Operations",
                    "Download Logs Archive (.zip)", "GET",
                    "/api/admin/logs/download?startDate=24-10-2026&endDate=31-10-2026",
                    token=active_token, expected_codes={400, 401, 403, 404},
                )

                # ── 10. Cleanup / Destructive Account Actions ────────────────
                if self.allow_destructive:
                    self._call(
                        client, base_url, thread_name, session_user, "2. User Profile Management",
                        "Delete Account Permanently", "DELETE", "/api/v1/users/me",
                        token=active_token,
                        json_body={"password": rand_password, "reason": "Load test cleanup"},
                        expected_codes={400, 401, 403},
                    )
                elif user_token:
                    # Safe to logout ephemeral newly registered/logged-in virtual user
                    self._call(
                        client, base_url, thread_name, rand_username, "1. Authentication & Security",
                        "Logout", "POST", "/api/auth/logout", token=user_token,
                    )

    def _preflight_verified_login(self):
        """Log in once per target URL if verified credentials were provided, avoiding 500x duplicate /login calls."""
        if self.verified_token or not (self.verified_username and self.verified_password):
            return
        with httpx.Client(timeout=self.timeout, follow_redirects=True) as client:
            for url in self.target_urls:
                resp = self._call(
                    client, url, "Preflight", self.verified_username, "1. Authentication & Security",
                    "Login (Verified Fallback)", "POST", "/api/auth/login",
                    json_body={"username": self.verified_username, "password": self.verified_password},
                    expected_codes={400, 401, 403},
                )
                if resp and resp.status_code == 200:
                    try:
                        tok = resp.json().get("token")
                        if tok:
                            self.verified_tokens[url] = tok
                    except Exception:
                        pass

    def run(self) -> Dict[str, Any]:
        overall_t0 = time.perf_counter()
        self._preflight_verified_login()
        tasks: List[Tuple[str, int, int]] = []
        for url in self.target_urls:
            for u in range(self.num_users):
                for it in range(self.iterations):
                    tasks.append((url, u, it))

        total_tasks = len(tasks)
        with Progress(
            SpinnerColumn(),
            TextColumn("[progress.description]{task.description}"),
            BarColumn(),
            TextColumn("{task.completed}/{task.total} user cycles"),
            TimeElapsedColumn(),
            console=console,
        ) as progress:
            p_task = progress.add_task("[cyan]Running multithreaded API load test...", total=total_tasks)
            with ThreadPoolExecutor(max_workers=self.threads, thread_name_prefix="VU") as executor:
                futures = [
                    executor.submit(self._run_virtual_user_iteration, url, u, it)
                    for (url, u, it) in tasks
                ]
                for fut in as_completed(futures):
                    try:
                        fut.result()
                    except Exception as exc:
                        log.error("Worker exception: %s", type(exc).__name__)
                    progress.advance(p_task)

        total_elapsed = time.perf_counter() - overall_t0
        return self.summarize(total_elapsed)

    def summarize(self, total_elapsed: float) -> Dict[str, Any]:
        grouped: Dict[Tuple[str, str, str], List[Dict[str, Any]]] = defaultdict(list)
        for r in self.results:
            grouped[(r["target_url"], r["method"], r["endpoint"])].append(r)

        endpoint_rows: List[Dict[str, Any]] = []
        for (target_url, method, endpoint), items in sorted(grouped.items()):
            latencies = sorted(x["latency_ms"] for x in items)
            count = len(items)
            c_2xx = sum(1 for x in items if 200 <= x["status_code"] < 300)
            c_4xx = sum(1 for x in items if 400 <= x["status_code"] < 500 and x["status_code"] != 429)
            c_429 = sum(1 for x in items if x["status_code"] == 429)
            c_5xx_fail = sum(1 for x in items if x["status_code"] >= 500 or x["status_code"] == 0)
            avg_ms = sum(latencies) / count if count else 0.0

            endpoint_rows.append({
                "target_url": target_url,
                "method": method,
                "endpoint": endpoint,
                "folder": items[0]["folder"],
                "endpoint_name": items[0]["endpoint_name"],
                "requests": count,
                "2xx": c_2xx,
                "4xx": c_4xx,
                "429": c_429,
                "5xx_fail": c_5xx_fail,
                "error_rate_pct": round((c_5xx_fail / count) * 100.0, 2) if count else 0.0,
                "min_ms": round(min(latencies), 2) if latencies else 0.0,
                "avg_ms": round(avg_ms, 2),
                "p50_ms": round(percentile(latencies, 50), 2),
                "p95_ms": round(percentile(latencies, 95), 2),
                "p99_ms": round(percentile(latencies, 99), 2),
                "max_ms": round(max(latencies), 2) if latencies else 0.0,
                "rps": round(count / total_elapsed, 2) if total_elapsed > 0 else 0.0,
            })

        all_lat = sorted(r["latency_ms"] for r in self.results)
        total_req = len(self.results)
        summary = {
            "total_requests": total_req,
            "total_elapsed_sec": round(total_elapsed, 2),
            "overall_rps": round(total_req / total_elapsed, 2) if total_elapsed > 0 else 0.0,
            "threads": self.threads,
            "iterations": self.iterations,
            "target_urls": self.target_urls,
            "pass_2xx": sum(1 for r in self.results if 200 <= r["status_code"] < 300),
            "client_4xx": sum(1 for r in self.results if 400 <= r["status_code"] < 500 and r["status_code"] != 429),
            "ratelimit_429": sum(1 for r in self.results if r["status_code"] == 429),
            "server_fail": sum(1 for r in self.results if r["status_code"] >= 500 or r["status_code"] == 0),
            "avg_ms": round(sum(all_lat) / total_req, 2) if total_req else 0.0,
            "p50_ms": round(percentile(all_lat, 50), 2),
            "p95_ms": round(percentile(all_lat, 95), 2),
            "p99_ms": round(percentile(all_lat, 99), 2),
            "max_ms": round(max(all_lat), 2) if all_lat else 0.0,
            "endpoint_rows": endpoint_rows,
        }
        return summary


def export_csv_reports(summary: Dict[str, Any], raw_results: List[Dict[str, Any]], output_dir: Path, stamp: str) -> Tuple[Path, Path]:
    safe_dir = _safe_project_path(output_dir)
    safe_dir.mkdir(parents=True, exist_ok=True)
    summary_csv = _safe_project_path(safe_dir / f"api-load-test-summary_{stamp}.csv")
    raw_csv = _safe_project_path(safe_dir / f"api-load-test-requests_{stamp}.csv")

    summary_fields = [
        "target_url", "folder", "endpoint_name", "method", "endpoint",
        "requests", "2xx", "4xx", "429", "5xx_fail", "error_rate_pct",
        "min_ms", "avg_ms", "p50_ms", "p95_ms", "p99_ms", "max_ms", "rps",
    ]
    with open(summary_csv, "w", newline="", encoding="utf-8") as f:
        writer = csv.DictWriter(f, fieldnames=summary_fields)
        writer.writeheader()
        writer.writerows(summary["endpoint_rows"])

    raw_fields = [
        "timestamp_utc", "target_url", "thread", "virtual_user", "folder",
        "endpoint_name", "method", "endpoint", "full_path", "status_code",
        "latency_ms", "bytes", "outcome", "note",
    ]
    with open(raw_csv, "w", newline="", encoding="utf-8") as f:
        writer = csv.DictWriter(f, fieldnames=raw_fields)
        writer.writeheader()
        writer.writerows(raw_results)

    return summary_csv, raw_csv


def export_excel_report(
    summary: Dict[str, Any],
    raw_results: List[Dict[str, Any]],
    excluded_endpoints: List[Dict[str, Any]],
    output_dir: Path,
    stamp: str,
) -> Path:
    safe_dir = _safe_project_path(output_dir)
    safe_dir.mkdir(parents=True, exist_ok=True)
    xlsx_path = _safe_project_path(safe_dir / f"api-load-test-report_{stamp}.xlsx")

    wb = Workbook()
    header_fill = PatternFill(start_color="0F172A", end_color="0F172A", fill_type="solid")
    header_font = Font(color="FFFFFF", bold=True, size=10)
    thin_border = Border(
        left=Side(style="thin", color="CBD5E1"),
        right=Side(style="thin", color="CBD5E1"),
        top=Side(style="thin", color="CBD5E1"),
        bottom=Side(style="thin", color="CBD5E1"),
    )

    # Sheet 1: Executive Summary
    ws_exec = wb.active
    ws_exec.title = "Executive Summary"
    exec_rows = [
        ("SpeakIT Multithreaded API Load Test Report", ""),
        ("Generated (UTC)", datetime.now(timezone.utc).strftime("%Y-%m-%d %H:%M:%S UTC")),
        ("Target URL(s)", ", ".join(summary["target_urls"])),
        ("Concurrent Threads", summary["threads"]),
        ("Iterations per Thread", summary["iterations"]),
        ("Total Requests", summary["total_requests"]),
        ("Total Duration (s)", summary["total_elapsed_sec"]),
        ("Throughput (RPS)", summary["overall_rps"]),
        ("2xx Responses", summary["pass_2xx"]),
        ("4xx Responses (excl. 429)", summary["client_4xx"]),
        ("429 Rate Limited", summary["ratelimit_429"]),
        ("5xx / Network Failures", summary["server_fail"]),
        ("Avg Latency (ms)", summary["avg_ms"]),
        ("P50 Latency (ms)", summary["p50_ms"]),
        ("P95 Latency (ms)", summary["p95_ms"]),
        ("P99 Latency (ms)", summary["p99_ms"]),
        ("Max Latency (ms)", summary["max_ms"]),
        ("Excluded Synthesis Endpoints", len(excluded_endpoints)),
    ]
    for idx, (k, v) in enumerate(exec_rows, start=1):
        c1 = ws_exec.cell(row=idx, column=1, value=k)
        c2 = ws_exec.cell(row=idx, column=2, value=v)
        c1.border = thin_border
        c2.border = thin_border
        if idx == 1:
            c1.fill = header_fill
            c1.font = Font(color="FFFFFF", bold=True, size=12)
            c2.fill = header_fill
        else:
            c1.font = Font(bold=True, size=10)
    ws_exec.column_dimensions["A"].width = 32
    ws_exec.column_dimensions["B"].width = 60

    # Sheet 2: Endpoint Metrics
    ws_ep = wb.create_sheet("Endpoint Metrics")
    ep_headers = [
        "Target URL", "Folder", "Endpoint Name", "Method", "Endpoint",
        "Requests", "2xx", "4xx", "429", "5xx/Fail", "Error %",
        "Min (ms)", "Avg (ms)", "P50 (ms)", "P95 (ms)", "P99 (ms)", "Max (ms)", "RPS",
    ]
    ws_ep.append(ep_headers)
    for col_idx in range(1, len(ep_headers) + 1):
        cell = ws_ep.cell(row=1, column=col_idx)
        cell.fill = header_fill
        cell.font = header_font
        cell.alignment = Alignment(horizontal="center")

    for r in summary["endpoint_rows"]:
        ws_ep.append([
            r["target_url"], r["folder"], r["endpoint_name"], r["method"], r["endpoint"],
            r["requests"], r["2xx"], r["4xx"], r["429"], r["5xx_fail"], r["error_rate_pct"],
            r["min_ms"], r["avg_ms"], r["p50_ms"], r["p95_ms"], r["p99_ms"], r["max_ms"], r["rps"],
        ])
    ws_ep.freeze_panes = "A2"
    ws_ep.auto_filter.ref = f"A1:{get_column_letter(len(ep_headers))}{ws_ep.max_row}"
    for col_idx in range(1, len(ep_headers) + 1):
        max_len = max((len(str(ws_ep.cell(row=row, column=col_idx).value or "")) for row in range(1, ws_ep.max_row + 1)), default=10)
        ws_ep.column_dimensions[get_column_letter(col_idx)].width = min(max_len + 4, 48)

    # Sheet 3: Request Telemetry
    ws_raw = wb.create_sheet("Request Telemetry")
    raw_headers = [
        "Timestamp (UTC)", "Target URL", "Thread", "Virtual User", "Folder",
        "Endpoint Name", "Method", "Endpoint", "Full Path", "Status",
        "Latency (ms)", "Bytes", "Outcome", "Note",
    ]
    ws_raw.append(raw_headers)
    for col_idx in range(1, len(raw_headers) + 1):
        cell = ws_raw.cell(row=1, column=col_idx)
        cell.fill = header_fill
        cell.font = header_font
        cell.alignment = Alignment(horizontal="center")

    for r in raw_results:
        ws_raw.append([
            r["timestamp_utc"], r["target_url"], r["thread"], r["virtual_user"], r["folder"],
            r["endpoint_name"], r["method"], r["endpoint"], r["full_path"], r["status_code"],
            r["latency_ms"], r["bytes"], r["outcome"], r["note"],
        ])
    ws_raw.freeze_panes = "A2"
    ws_raw.auto_filter.ref = f"A1:{get_column_letter(len(raw_headers))}{ws_raw.max_row}"
    for col_idx in range(1, len(raw_headers) + 1):
        ws_raw.column_dimensions[get_column_letter(col_idx)].width = 24 if col_idx not in (9, 14) else 42

    wb.save(xlsx_path)
    return xlsx_path


def print_postman_inventory(included: List[Dict[str, Any]], excluded: List[Dict[str, Any]]):
    tbl = Table(title="Postman Collection Endpoint Scope", box=box.ROUNDED, show_header=True, header_style="bold cyan")
    tbl.add_column("Status", width=10)
    tbl.add_column("Method", width=8)
    tbl.add_column("Path")
    tbl.add_column("Postman Name / Reason", style="dim")

    for ep in included:
        tbl.add_row("[green]INCLUDE[/green]", ep["method"], ep["path"], ep["name"])
    for ep in excluded:
        tbl.add_row("[yellow]EXCLUDE[/yellow]", ep["method"], ep["path"], ep.get("reason", "Excluded"))

    console.print(tbl)


def print_summary_table(summary: Dict[str, Any]):
    tbl = Table(title="Multithreaded Load Test — Endpoint Summary", box=box.ROUNDED, show_header=True, header_style="bold magenta")
    tbl.add_column("Target")
    tbl.add_column("Method", width=7)
    tbl.add_column("Endpoint")
    tbl.add_column("Reqs", justify="right")
    tbl.add_column("2xx", justify="right", style="green")
    tbl.add_column("4xx", justify="right", style="cyan")
    tbl.add_column("429", justify="right", style="yellow")
    tbl.add_column("5xx/Fail", justify="right", style="red")
    tbl.add_column("Avg(ms)", justify="right")
    tbl.add_column("P95(ms)", justify="right")
    tbl.add_column("RPS", justify="right")

    for r in summary["endpoint_rows"]:
        tbl.add_row(
            r["target_url"].replace("https://", "").replace("http://", ""),
            r["method"],
            r["endpoint"],
            str(r["requests"]),
            str(r["2xx"]),
            str(r["4xx"]),
            str(r["429"]),
            str(r["5xx_fail"]),
            f"{r['avg_ms']:.1f}",
            f"{r['p95_ms']:.1f}",
            f"{r['rps']:.2f}",
        )
    console.print(tbl)

    console.print(
        Panel(
            f"[bold]Total Requests:[/bold] {summary['total_requests']}  |  "
            f"[bold]Duration:[/bold] {summary['total_elapsed_sec']}s  |  "
            f"[bold]Throughput:[/bold] {summary['overall_rps']} RPS\n"
            f"[green]2xx:[/green] {summary['pass_2xx']}  |  "
            f"[cyan]4xx:[/cyan] {summary['client_4xx']}  |  "
            f"[yellow]429:[/yellow] {summary['ratelimit_429']}  |  "
            f"[red]5xx/Fail:[/red] {summary['server_fail']}\n"
            f"[bold]Latency:[/bold] Avg {summary['avg_ms']}ms | P50 {summary['p50_ms']}ms | "
            f"P95 {summary['p95_ms']}ms | P99 {summary['p99_ms']}ms | Max {summary['max_ms']}ms",
            title="Executive Load Test Summary",
            border_style="cyan",
        )
    )


def prompt_menu_config(
    env_vars: Dict[str, str],
    default_url: str,
    max_data_users: int,
    args: argparse.Namespace,
) -> Tuple[List[str], int, int, int, str, str, bool]:
    """Interactive menu to configure URL, number of users, threads, and iterations."""
    console.print(
        Panel(
            "[bold cyan]SpeakIT Multithreaded API Load Tester — Menu[/bold cyan]\n"
            f"Iteration Data Loaded: [green]{max_data_users}[/green] users from [dim]{args.data_file}[/dim]",
            border_style="cyan",
        )
    )

    dev_url = (os.getenv("API_LOAD_SCRIPT_DEV_URL") or env_vars.get("API_LOAD_SCRIPT_DEV_URL") or "").strip()
    prod_url = (os.getenv("API_LOAD_SCRIPT_PROD_URL") or env_vars.get("API_LOAD_SCRIPT_PROD_URL") or env_vars.get("PROD_API_URL") or "").strip()
    local_url = (os.getenv("API_LOAD_SCRIPT_LOCAL_URL") or env_vars.get("API_LOAD_SCRIPT_LOCAL_URL") or "http://localhost:8080").strip()

    menu_options: List[Tuple[str, str]] = []
    if dev_url:
        menu_options.append(("Dev (API_LOAD_SCRIPT_DEV_URL)", dev_url))
    if prod_url:
        menu_options.append(("Prod (API_LOAD_SCRIPT_PROD_URL)", prod_url))
    if local_url:
        menu_options.append(("Local (API_LOAD_SCRIPT_LOCAL_URL)", local_url))

    console.print("[bold]Select Target URL:[/bold]")
    for idx, (label, val) in enumerate(menu_options, start=1):
        console.print(f"  [cyan]{idx})[/cyan] {label}: {val}")
    custom_idx = len(menu_options) + 1
    console.print(f"  [cyan]{custom_idx})[/cyan] Custom URL(s) (comma-separated)")

    choices = [str(i) for i in range(1, custom_idx + 1)]
    url_choice = Prompt.ask("Choose URL option", choices=choices, default="1")
    choice_num = int(url_choice)
    if choice_num <= len(menu_options):
        target_urls = parse_urls([menu_options[choice_num - 1][1]])
    else:
        raw_input_urls = Prompt.ask("Enter target API URL(s) (comma-separated)", default=default_url)
        target_urls = parse_urls([raw_input_urls])

    num_users = IntPrompt.ask(f"Number of users (from iteration data, available: {max_data_users})", default=min(10, max_data_users))
    threads = IntPrompt.ask("Number of concurrent threads", default=min(args.threads, max(1, num_users)))
    iterations = IntPrompt.ask("Iterations per user", default=args.iterations)

    username = args.username
    password = args.password
    if not username and not args.token:
        username = Prompt.ask("Optional verified username for auth endpoints (Enter to skip)", default="")
        if username:
            password = Prompt.ask("Verified user password", password=True, default="")

    allow_destructive = args.allow_destructive or Confirm.ask("Allow destructive endpoints (delete account / clear-all history)?", default=False)
    return target_urls, max(1, num_users), max(1, threads), max(1, iterations), username, password, allow_destructive


def main():
    env_vars = load_env_file(BACKEND_ENV_PATH)
    default_url = (
        os.getenv("TEST_BASE_URL")
        or os.getenv("API_LOAD_SCRIPT_DEV_URL")
        or env_vars.get("API_LOAD_SCRIPT_DEV_URL")
        or env_vars.get("PROD_API_URL")
        or "http://localhost:8080"
    )

    parser = argparse.ArgumentParser(description="SpeakIT Multithreaded Postman-Driven API Load Tester")
    parser.add_argument("--urls", "--url", nargs="+", help="Target base URL(s), space or comma-separated")
    parser.add_argument("--collection", default=str(DEFAULT_COLLECTION_PATH), help="Path to Postman collection JSON")
    parser.add_argument("--data-file", default=str(DEFAULT_ITERATION_DATA_PATH), help="Path to Postman Runner iteration data JSON")
    parser.add_argument("--users", type=int, default=10, help="Number of virtual users from iteration data (default: 10)")
    parser.add_argument("--threads", type=int, default=10, help="Concurrent worker threads (default: 10)")
    parser.add_argument("--iterations", type=int, default=1, help="Lifecycle iterations per user per URL (default: 1)")
    parser.add_argument("--username", default=os.getenv("TEST_AUTH_USERNAME", ""), help="Optional verified username for authenticated endpoints")
    parser.add_argument("--password", default=os.getenv("TEST_AUTH_PASSWORD", ""), help="Optional verified password")
    parser.add_argument("--token", default=os.getenv("TEST_AUTH_TOKEN", ""), help="Optional pre-issued Bearer JWT")
    parser.add_argument("--allow-destructive", action="store_true", help="Allow destructive endpoints (clear-all history, delete account)")
    parser.add_argument("--output-dir", default=str(DEFAULT_REPORTS_DIR), help="Directory for CSV & Excel reports")
    parser.add_argument("--non-interactive", action="store_true", help="Skip interactive menu")
    args = parser.parse_args()

    iteration_data = load_iteration_data(Path(args.data_file))
    included, excluded = load_postman_endpoints(Path(args.collection))

    if args.urls or args.non_interactive or not sys.stdin.isatty():
        target_urls = parse_urls(args.urls) if args.urls else parse_urls([default_url])
        num_users = max(1, args.users)
        threads = max(1, args.threads)
        iterations = max(1, args.iterations)
        username = args.username
        password = args.password
        allow_destructive = args.allow_destructive
    else:
        while True:
            target_urls, num_users, threads, iterations, username, password, allow_destructive = prompt_menu_config(
                env_vars, default_url, len(iteration_data), args
            )
            console.print(
                Panel(
                    f"[bold]Load Test Configuration[/bold]\n"
                    f"Target URL(s)  : {', '.join(target_urls)}\n"
                    f"Users          : {num_users} (from {Path(args.data_file).name})\n"
                    f"Threads        : {threads}\n"
                    f"Iterations     : {iterations} per user ({num_users * iterations * len(target_urls)} total user cycles)\n"
                    f"Postman Scope  : {len(included)} included | {len(excluded)} excluded (TTS/STT synthesis only)",
                    border_style="cyan",
                )
            )
            console.print("  [cyan]1)[/cyan] Start Load Test")
            console.print("  [cyan]2)[/cyan] View Postman Endpoint Scope")
            console.print("  [cyan]3)[/cyan] Reconfigure")
            console.print("  [cyan]4)[/cyan] Exit")
            action = Prompt.ask("Select action", choices=["1", "2", "3", "4"], default="1")
            if action == "1":
                break
            elif action == "2":
                print_postman_inventory(included, excluded)
                if Confirm.ask("Start Load Test now?", default=True):
                    break
            elif action == "3":
                continue
            else:
                sys.exit(0)

    if not target_urls:
        console.print("[red]No valid target URL provided.[/red]")
        sys.exit(1)

    if args.urls or args.non_interactive or not sys.stdin.isatty():
        console.print(
            Panel(
                f"[bold]SpeakIT Multithreaded API Load Tester[/bold]\n"
                f"Target URL(s): {', '.join(target_urls)}\n"
                f"Data File    : {args.data_file} ({len(iteration_data)} entries)\n"
                f"Users        : {num_users} | Threads: {threads} | Iterations/user: {iterations}\n"
                f"Scope        : {len(included)} included endpoints | {len(excluded)} excluded (TTS/STT synthesis only)",
                border_style="cyan",
            )
        )
        print_postman_inventory(included, excluded)

    runner = LoadTestRunner(
        target_urls=target_urls,
        endpoints=included,
        iteration_data=iteration_data,
        num_users=num_users,
        threads=threads,
        iterations=iterations,
        verified_username=username,
        verified_password=password,
        verified_token=args.token,
        allow_destructive=allow_destructive,
    )

    summary = runner.run()
    print_summary_table(summary)

    stamp = datetime.now(timezone.utc).strftime("%Y%m%d_%H%M%S")
    out_dir = Path(args.output_dir)
    summary_csv, raw_csv = export_csv_reports(summary, runner.results, out_dir, stamp)
    xlsx_path = export_excel_report(summary, runner.results, excluded, out_dir, stamp)

    console.print(f"\n[green][✓] Summary CSV :[/green] {summary_csv}")
    console.print(f"[green][✓] Requests CSV:[/green] {raw_csv}")
    console.print(f"[green][✓] Excel Report:[/green] {xlsx_path}")
    console.print(f"[dim]Log file        : {APP_LOG}[/dim]")


if __name__ == "__main__":
    main()
