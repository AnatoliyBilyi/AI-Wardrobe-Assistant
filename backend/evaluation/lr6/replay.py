"""Approved Baseline replay for the published current-weather FastAPI handler."""
import argparse
from contextlib import ExitStack, redirect_stdout
from importlib import metadata
from io import StringIO
import hashlib
import json
from pathlib import Path
import re
import subprocess
import sys
from time import perf_counter
from unittest.mock import patch

ROOT = Path(__file__).resolve().parent
FIXTURE = ROOT / "cases.json"
PINNED_SHA = "b53fbd56da950b2d290ad559244dae78155b0fb8"


def source_revision(source, updated):
    git = ["git", "-c", f"safe.directory={source.as_posix()}", "-C", str(source)]
    sha = subprocess.check_output([*git, "rev-parse", "HEAD"], text=True).strip()
    dirty = subprocess.check_output([*git, "status", "--porcelain", "--", "backend"], text=True).strip()
    if dirty:
        raise SystemExit("Use a clean committed backend.")
    if updated:
        expected = json.loads((ROOT / "results/after/environment.json").read_text(encoding="utf-8"))["backend_source_sha256"]
        if any(hashlib.sha256((source / "backend" / name).read_bytes()).hexdigest() != digest
               for name, digest in expected.items()):
            raise SystemExit("Use the evaluated LR6 backend sources.")
    elif sha != PINNED_SHA:
        raise SystemExit("Use the pinned baseline commit.")
    return sha


def run_case(source, case, updated):
    sys.path.insert(0, str(source))
    from backend import config, main, schemas, services
    endpoint = config.get_setting("GROQ_API_URL", config.DEFAULT_GROQ_URL)
    key = config.get_groq_api_key()
    if not key or endpoint != config.DEFAULT_GROQ_URL:
        return {"outcome": "groq_configuration_unverified"}
    request = schemas.RecommendationRequest.model_validate(case["request"])
    weather = schemas.Weather.model_validate(case["weather_now"])
    provider = services.request_groq
    upstream = {}

    def capture(url, *, payload, key):
        upstream["parameters"] = {name: payload[name] for name in
                                  ("model", "temperature", "max_completion_tokens", "response_format",
                                   "reasoning_effort") if name in payload}
        upstream["message_sha256"] = hashlib.sha256(
            json.dumps(payload["messages"], ensure_ascii=False, sort_keys=True).encode()
        ).hexdigest()
        answer = provider(url, payload=payload, key=key)
        choice = answer.get("choices", [{}])[0] if isinstance(answer, dict) and answer.get("choices") else {}
        if isinstance(choice, dict):
            message = choice.get("message") or {}
            content = message.get("content") if isinstance(message, dict) else None
            upstream["content"] = content.replace(key, "[REDACTED]") if isinstance(content, str) else None
            upstream["finish_reason"] = choice.get("finish_reason")
        return answer

    start = perf_counter()
    with ExitStack() as stack:
        stack.enter_context(patch.object(services, "get_weather", return_value=weather))
        stack.enter_context(patch.object(services, "request_groq", capture))
        if updated:
            from backend.forecast import ForecastHour
            hours = tuple(ForecastHour.model_validate({k: v for k, v in row.items() if k != "local_time"})
                          for row in case["forecast_reference"])
            stack.enter_context(patch.object(services, "get_forecast", return_value=hours))
        try:
            result = main.recommendations(request)
            record = {"outcome": "response", "handler_status": 200, "response": result.model_dump(mode="json")}
        except services.ServiceError as exc:
            record = {"outcome": "service_error", "handler_status": exc.status, "code": exc.code}
        except Exception as exc:
            record = {"outcome": "unexpected_error", "error_type": type(exc).__name__}
    record["elapsed_ms"] = round((perf_counter() - start) * 1000, 3)
    record["groq"] = upstream or None
    return record


def write_new(path, data):
    with path.open("x", encoding="utf-8") as handle:
        json.dump(data, handle, ensure_ascii=False, indent=2)
        handle.write("\n")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--backend-root", type=Path, required=True)
    parser.add_argument("--user-approved", action="store_true", required=True)
    parser.add_argument("--run-id", required=True)
    parser.add_argument("--output-dir", type=Path, required=True)
    parser.add_argument("--updated", action="store_true")
    parser.add_argument("--case", choices=[f"B{i}" for i in range(1, 6)], help=argparse.SUPPRESS)
    args = parser.parse_args()
    if not re.fullmatch(r"[A-Za-z0-9_-]{1,50}", args.run_id):
        parser.error("Set a safe, unique run ID.")
    source = args.backend_root.resolve()
    sha = source_revision(source, args.updated)
    contents = FIXTURE.read_bytes()
    fixture = json.loads(contents)
    if args.case:
        case = next(item for item in fixture["cases"] if item["id"] == args.case)
        with redirect_stdout(StringIO()):
            result = run_case(source, case, args.updated)
        print(json.dumps(result, ensure_ascii=True))
        return

    output = args.output_dir.resolve() / args.run_id
    output.mkdir(exist_ok=False)
    write_new(output / "environment.json", {
        "sha": sha, "python": sys.version,
        "variant": "updated_worktree" if args.updated else "baseline",
        "backend_source_sha256": {f.name: hashlib.sha256(f.read_bytes()).hexdigest()
                                  for f in sorted((source / "backend").glob("*.py"))}, "fixture_sha256": hashlib.sha256(contents).hexdigest(),
        "dataset_decision": "User authorized new synthetic LR6 cases; no teacher approval.",
        "transport": "local FastAPI handler, no HTTP transport; fixed weather, real Groq",
        "deadline_s": fixture["deadline_seconds"],
        "versions": {n: metadata.version(n) for n in ("fastapi", "pydantic", "requests", "uvicorn")},
    })
    (output / "fixture.json").write_bytes(contents)
    for case in fixture["cases"]:
        cmd = [sys.executable, str(Path(__file__).resolve()), "--backend-root", str(source),
               "--user-approved", "--run-id", args.run_id,
               "--case", case["id"], "--output-dir", str(args.output_dir)]
        if args.updated:
            cmd.append("--updated")
        try:
            result = subprocess.run(cmd, capture_output=True, text=True, encoding="utf-8",
                                    timeout=fixture["deadline_seconds"], check=False)
            record = json.loads(result.stdout) if result.returncode == 0 else {"outcome": "worker_failed"}
        except subprocess.TimeoutExpired:
            record = {"outcome": "timeout", "elapsed_ms_lower_bound": fixture["deadline_seconds"] * 1000}
        except (UnicodeError, json.JSONDecodeError):
            record = {"outcome": "invalid_worker_record"}
        write_new(output / f'{case["id"]}-attempt-01.json', record)
        print(case["id"], record["outcome"])


if __name__ == "__main__":
    main()
