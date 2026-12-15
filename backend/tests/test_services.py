import json
import unittest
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
    def test_validates_required_data_and_duplicates(self):
        for purpose, wardrobe in (("", ITEMS), ("Робота", []), ("Робота", ITEMS * 2)):
            with self.subTest(purpose=purpose, count=len(wardrobe)), self.assertRaises(ValidationError):
                RecommendationRequest(location=LOCATION, purpose=purpose, wardrobe=wardrobe)

    def test_weather_uses_selected_coordinates(self):
        raw = {"current": {"time": WEATHER.local_time, "temperature_2m": 2, "weather_code": 3}}
        with patch("backend.services.request_json", return_value=raw) as request:
            self.assertEqual(services.get_weather(LOCATION), WEATHER)
        self.assertIn("latitude=49.84&longitude=24.03", request.call_args.args[1])

    def test_weather_rejects_missing_or_out_of_range_data(self):
        for raw in ({}, {"current": {"time": WEATHER.local_time, "temperature_2m": 100, "weather_code": 3}}):
            with self.subTest(response=raw), patch("backend.services.request_json", return_value=raw):
                with self.assertRaisesRegex(services.ServiceError, "weather_invalid_response"):
                    services.get_weather(LOCATION)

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
