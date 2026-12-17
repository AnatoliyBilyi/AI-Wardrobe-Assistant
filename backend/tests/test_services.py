import json
import unittest
from concurrent.futures import Future, ThreadPoolExecutor
from datetime import UTC, datetime, timedelta
from email.utils import format_datetime
from http.client import IncompleteRead
from io import BytesIO
from socket import EAI_NONAME, gaierror
from ssl import SSLCertVerificationError
from threading import Event
from urllib.parse import parse_qs, urlsplit
from urllib.error import HTTPError, URLError
from unittest.mock import MagicMock, patch

import requests
from pydantic import ValidationError

from backend import services
from backend.schemas import Location, RecommendationRequest, Weather


LOCATION = Location(name="Львів", latitude=49.84, longitude=24.03)
WEATHER = Weather(place="Львів", local_time="2026-12-15T13:00", temperature_c=2, weather_code=3)
ITEMS = [
    {"id": "sweater", "category": "top", "color": "синій", "warmth": "warm"},
    {"id": "jeans", "category": "bottom", "color": "чорний", "warmth": "medium"},
    {"id": "boots", "category": "shoes", "color": "чорний", "warmth": "warm"},
    {"id": "coat", "category": "outerwear", "color": "сірий", "warmth": "warm"},
]
INPUT = RecommendationRequest(location=LOCATION, purpose="Робота", wardrobe=ITEMS)


def ai_response(content: str) -> dict:
    return {"choices": [{"finish_reason": "stop", "message": {"content": content}}]}


def outfit_json(*ids: str) -> str:
    return json.dumps({"status": "success", "item_ids": ids, "reason_codes": ["weather", "purpose"]})


class ProviderTests(unittest.TestCase):
    def test_weather_transport_retries_temporary_gateway_failure(self):
        url = "https://example.invalid/v1/forecast"
        first = HTTPError(url, 503, "Temporary", {}, BytesIO())
        with patch("backend.services.build_opener") as create, patch("backend.services.sleep"), \
                self.assertLogs("backend.services") as log:
            create.return_value.open.side_effect = [first, BytesIO(b'{"current": {}}')]
            self.assertEqual(services.request_json("weather", url, operation="forecast"), {"current": {}})
        self.assertEqual(create.return_value.open.call_count, 2)
        self.assertIn("operation=forecast status=503", log.output[0])

    def test_weather_transport_does_not_retry_http_403_or_log_the_url(self):
        url = "https://example.invalid/v1/forecast?marker=redacted"
        with patch("backend.services.build_opener") as create, self.assertLogs("backend.services") as log:
            create.return_value.open.side_effect = HTTPError(url, 403, "Forbidden", {}, BytesIO())
            with self.assertRaises(services.ServiceError) as failure:
                services.request_json("weather", url, operation="forecast")
        self.assertEqual((503, "weather_unavailable"), (failure.exception.status, failure.exception.code))
        self.assertEqual(create.return_value.open.call_count, 1)
        self.assertIn("operation=forecast status=403", log.output[0])
        self.assertNotIn("marker", log.output[0])

    def test_weather_transport_limits_connection_retries(self):
        url = "https://example.invalid/v1/search"
        with patch("backend.services.build_opener") as create, patch("backend.services.sleep"), \
                self.assertLogs("backend.services") as log:
            create.return_value.open.side_effect = URLError(ConnectionResetError())
            with self.assertRaises(services.ServiceError):
                services.request_json("weather", url, operation="geocoding")
        self.assertEqual(create.return_value.open.call_count, 2)
        self.assertIn("operation=geocoding stage=connect_or_headers kind=ConnectionResetError", log.output[-1])

    def test_weather_transport_records_dns_and_tls_codes_without_error_text(self):
        tls_error = SSLCertVerificationError(1, "private certificate details")
        tls_error.verify_code = 20
        for reason, diagnostic in (
            (gaierror(EAI_NONAME, "private DNS name"), f"kind=gaierror errno={EAI_NONAME}"),
            (tls_error, "kind=SSLCertVerificationError errno=1 tls_verify_code=20"),
        ):
            with self.subTest(diagnostic=diagnostic), patch("backend.services.build_opener") as create, \
                    self.assertLogs("backend.services") as log:
                create.return_value.open.side_effect = URLError(reason)
                with self.assertRaises(services.ServiceError) as failure:
                    services.request_json("weather", "https://example.invalid/v1/forecast", operation="forecast")
            self.assertEqual(failure.exception.code, "weather_unavailable")
            self.assertEqual(create.return_value.open.call_count, 1)
            self.assertIn(diagnostic, log.output[0])
            self.assertNotIn("private", log.output[0])

    def test_invalid_forecast_json_is_502_and_only_the_category_is_logged(self):
        with patch.dict("os.environ", {"WEATHER_API_KEY": "fixture"}), \
                patch("backend.services.build_opener") as create, self.assertLogs("backend.services") as log:
            create.return_value.open.return_value = BytesIO(b"<html>private upstream body</html>")
            with self.assertRaises(services.ServiceError) as failure:
                services.fetch_current_weather(LOCATION)
        self.assertEqual((502, "weather_invalid_response"), (failure.exception.status, failure.exception.code))
        self.assertIn("operation=forecast kind=invalid_json_or_size", log.output[0])
        self.assertNotIn("private", log.output[0])

    def test_weather_does_not_retry_after_the_timeout_budget_is_used(self):
        with patch("backend.services.build_opener") as create, \
                patch("backend.services.monotonic", side_effect=[0, 0, 6, 6]), \
                self.assertLogs("backend.services") as log:
            create.return_value.open.side_effect = TimeoutError()
            with self.assertRaises(services.ServiceError) as failure:
                services.request_json("weather", "https://example.invalid/v1/forecast", operation="forecast")
        self.assertEqual(failure.exception.code, "weather_unavailable")
        self.assertEqual(create.return_value.open.call_count, 1)
        self.assertEqual(create.return_value.open.call_args.kwargs["timeout"], 6)
        self.assertIn("kind=TimeoutError", log.output[0])
        self.assertIn("elapsed_ms=6000", log.output[0])

    def test_incomplete_forecast_body_is_classified_without_logging_its_content(self):
        with patch.dict("os.environ", {"WEATHER_API_KEY": "fixture"}), \
                patch("backend.services.build_opener") as create, self.assertLogs("backend.services") as log:
            stream = create.return_value.open.return_value.__enter__.return_value
            stream.read.side_effect = IncompleteRead(b"private partial body", 20)
            with self.assertRaises(services.ServiceError) as failure:
                services.fetch_current_weather(LOCATION)
        self.assertEqual((502, "weather_invalid_response"), (failure.exception.status, failure.exception.code))
        self.assertIn("kind=incomplete_read", log.output[0])
        self.assertNotIn("private", log.output[0])

    def test_validates_required_data_and_duplicates(self):
        for purpose, wardrobe in (("", ITEMS), ("Робота", []), ("Робота", ITEMS * 2)):
            with self.subTest(purpose=purpose, count=len(wardrobe)), self.assertRaises(ValidationError):
                RecommendationRequest(location=LOCATION, purpose=purpose, wardrobe=wardrobe)

    def test_weather_uses_selected_coordinates(self):
        raw = {"current": {"last_updated": "2026-12-15 13:00", "temp_c": 2, "condition": {"code": 1183}}}
        with patch.dict("os.environ", {"WEATHER_API_KEY": "fixture"}), patch("backend.services.build_opener") as create:
            create.return_value.open.return_value = BytesIO(json.dumps(raw).encode())
            result = services.fetch_current_weather(LOCATION)
        url = urlsplit(create.return_value.open.call_args.args[0].full_url)
        self.assertEqual((url.scheme, url.hostname, url.path), ("https", "api.weatherapi.com", "/v1/current.json"))
        self.assertEqual(parse_qs(url.query), {"key": ["fixture"], "q": ["49.84,24.03"]})
        self.assertEqual((result.source, result.local_time, result.temperature_c, result.weather_code),
                         ("WeatherAPI.com", WEATHER.local_time, 2, 61))

    def test_weather_rejects_missing_or_out_of_range_data(self):
        for temp, code in ((100, 1000), (2, 9999), (2, "1000")):
            raw = {"current": {"last_updated": "2026-12-15 13:00", "temp_c": temp, "condition": {"code": code}}}
            with self.subTest(code=code), patch.dict("os.environ", {"WEATHER_API_KEY": "fixture"}), \
                    patch("backend.services.request_json", return_value=raw):
                with self.assertRaisesRegex(services.ServiceError, "weather_invalid_response"):
                    services.fetch_current_weather(LOCATION)

    def test_weather_missing_key_never_calls_provider(self):
        with patch.dict("os.environ", {"WEATHER_API_KEY": ""}), patch("backend.services.request_json") as request:
            with self.assertRaisesRegex(services.ServiceError, "weather_unavailable"):
                services.fetch_current_weather(LOCATION)
        request.assert_not_called()

    def test_weather_rate_limit_uses_retry_after_without_retry_or_secret_logs(self):
        url = "https://api.weatherapi.com/v1/current.json"
        error = HTTPError(url, 429, "Too Many Requests", {"Retry-After": "90"}, BytesIO())
        with patch("backend.services.build_opener") as create, self.assertLogs("backend.services") as log:
            create.return_value.open.side_effect = error
            with self.assertRaises(services.WeatherRateLimited) as failure:
                services.request_json("weather", url, params={"key": "fixture-key"}, operation="forecast")
        self.assertEqual(failure.exception.delay, 90)
        self.assertEqual(create.return_value.open.call_count, 1)
        self.assertNotIn("fixture-key", " ".join(log.output))
        self.assertEqual(services.retry_after_seconds(None), 300)
        now = datetime(2026, 12, 17, tzinfo=UTC)
        with patch("backend.services.datetime") as clock:
            clock.now.return_value = now
            self.assertEqual(services.retry_after_seconds(format_datetime(now + timedelta(seconds=120), usegmt=True)), 120)

    def test_weather_cache_reuses_coordinates_and_honors_global_cooldown(self):
        cache = services.WeatherCache()
        other = Location(name="Київ", latitude=50.45, longitude=30.52)
        with patch("backend.services.monotonic") as clock, \
                patch("backend.services.fetch_current_weather", side_effect=[WEATHER, services.WeatherRateLimited(1200), WEATHER]) as fetch:
            clock.return_value = 0
            self.assertFalse(cache.get(LOCATION).stale)
            clock.return_value = 899
            self.assertEqual(cache.get(LOCATION.model_copy(update={"name": "Lviv"})).place, "Lviv")
            fetch.assert_called_once()
            clock.return_value = 900
            self.assertTrue(cache.get(LOCATION).stale)
            with self.assertRaisesRegex(services.ServiceError, "weather_unavailable"):
                cache.get(other)
            clock.return_value = 1800
            with self.assertRaisesRegex(services.ServiceError, "weather_unavailable"):
                cache.get(LOCATION)
            self.assertEqual(fetch.call_count, 2)
            clock.return_value = 2100
            self.assertFalse(cache.get(other).stale)
            self.assertEqual(fetch.call_count, 3)

    def test_weather_cache_coalesces_concurrent_requests_for_the_same_coordinates(self):
        cache = services.WeatherCache()
        started, joined, release = Event(), Event(), Event()

        class ObservedFuture(Future):
            def result(self, timeout=None):
                if not self.done():
                    joined.set()
                return super().result(timeout)

        def load_weather(_):
            started.set()
            if not release.wait(3):
                raise AssertionError("Provider call did not complete")
            return WEATHER

        with patch("backend.services.Future", ObservedFuture), \
                patch("backend.services.fetch_current_weather", side_effect=load_weather) as fetch, \
                ThreadPoolExecutor(max_workers=2) as pool:
            first = pool.submit(cache.get, LOCATION)
            self.assertTrue(started.wait(2))
            second = pool.submit(cache.get, LOCATION)
            try:
                self.assertTrue(joined.wait(2))
            finally:
                release.set()
            self.assertEqual(first.result(3), second.result(3))
            fetch.assert_called_once()

    def test_geocoding_preserves_regions_and_empty_results(self):
        rows = [{"name": "Львів", "latitude": 49.84, "longitude": 24.03, "admin1": "Львівська область"}]
        with patch("backend.services.request_json", side_effect=[{"results": rows}, {}]):
            self.assertEqual(services.find_locations("Львів")[0].region, "Львівська область")
            self.assertEqual(services.find_locations("невідоме"), [])

    def test_real_prompt_shape_with_controlled_valid_response(self):
        raw = ai_response(outfit_json("sweater", "jeans", "boots", "coat"))
        with patch("backend.services.get_groq_api_key", return_value="fixture"), \
                patch("backend.services.request_groq", return_value=raw) as request:
            result = services.get_outfit(INPUT, WEATHER)
        self.assertEqual(result.item_ids, ["sweater", "jeans", "boots", "coat"])
        payload = request.call_args.kwargs["payload"]
        context = json.loads(payload["messages"][1]["content"])
        self.assertEqual(context["purpose"], "Робота")
        self.assertEqual(context["weather"]["temperature_c"], 2)
        self.assertEqual(context["wardrobe"][0]["id"], "sweater")
        self.assertNotIn("fixture", str(payload))
        self.assertNotIn("Львів", str(payload))

    def test_bad_ai_json_unknown_ids_and_incomplete_combinations(self):
        contents = ("not JSON", outfit_json("sweater", "jeans", "unknown"), outfit_json("sweater", "boots"),
                    outfit_json("sweater", "jeans", "boots", "boots"))
        for content in contents:
            with self.subTest(content=content), patch("backend.services.get_groq_api_key", return_value="fixture"), \
                    patch("backend.services.request_groq", return_value=ai_response(content)):
                with self.assertRaisesRegex(services.ServiceError, "ai_invalid_response"):
                    services.get_outfit(INPUT, WEATHER)

    def test_empty_outfit_and_no_key(self):
        empty = ai_response('{"status":"no_suitable_outfit","item_ids":[],"reason_codes":[]}')
        with patch("backend.services.get_groq_api_key", return_value="fixture"), \
                patch("backend.services.request_groq", return_value=empty):
            self.assertEqual(services.get_outfit(INPUT, WEATHER).status, "no_suitable_outfit")
        with patch("backend.services.get_groq_api_key", return_value=None):
            with self.assertRaisesRegex(services.ServiceError, "ai_unavailable"):
                services.get_outfit(INPUT, WEATHER)

    def test_key_is_not_sent_to_cleartext_provider(self):
        with patch("backend.services.requests.post") as post:
            with self.assertRaisesRegex(services.ServiceError, "ai_unavailable"):
                services.request_groq("http://localhost/", payload={}, key="fixture")
            post.assert_not_called()

    def test_groq_requests_sends_json_with_explicit_auth_and_no_redirects(self):
        url = "https://api.groq.com/openai/v1/chat/completions"
        payload = {"model": "qwen/qwen3.8-27b"}
        response = MagicMock()
        response.__enter__.return_value = response
        response.status_code = 200
        response.iter_content.return_value = [b"{}"]
        with patch("backend.services.requests.post", return_value=response) as post:
            self.assertEqual(services.request_groq(url, payload=payload, key="fixture"), {})
        self.assertEqual(post.call_args.args, (url,))
        options = post.call_args.kwargs
        self.assertEqual(options["json"], payload)
        self.assertEqual(options["timeout"], (6, 20))
        self.assertFalse(options["allow_redirects"])
        prepared = requests.Request("POST", url, json=payload, auth=options["auth"]).prepare()
        self.assertEqual(prepared.headers["Authorization"], "Bearer fixture")
        self.assertEqual(prepared.headers["Content-Type"], "application/json")

    def test_groq_http_error_keeps_public_error_and_does_not_read_body(self):
        response = MagicMock()
        response.__enter__.return_value = response
        response.status_code = 401
        response.headers = {"CF-Ray": "0123456789abcdef-WAW"}
        with patch("backend.services.requests.post", return_value=response), self.assertLogs("backend.services") as log:
            with self.assertRaises(services.ServiceError) as failure:
                services.request_groq("https://api.groq.com/", payload={}, key="fixture")
        self.assertEqual((failure.exception.status, failure.exception.code), (503, "ai_unavailable"))
        self.assertIn("status=401", log.output[0])
        self.assertNotIn("fixture", log.output[0])
        response.iter_content.assert_not_called()
