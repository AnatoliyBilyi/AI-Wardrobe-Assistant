import json
import unittest
from unittest.mock import MagicMock, patch

from fastapi.testclient import TestClient

from backend.main import app
from backend.schemas import Outfit
from backend.services import ServiceError, WeatherCache
from backend.tests.test_services import INPUT, WEATHER, ai_response, outfit_json


class ApiTests(unittest.TestCase):
    def setUp(self):
        self.client = TestClient(app)
        forecast = patch("backend.services.get_forecast", return_value=())
        forecast.start()
        self.addCleanup(forecast.stop)

    def tearDown(self):
        self.client.close()

    def test_weather_and_recommendation_share_weather_api_cache(self):
        outlet = Outfit(status="success", item_ids=["sweater", "jeans", "boots"], reason_codes=["weather"])
        current = WEATHER.model_copy(update={"source": "WeatherAPI.com"})
        with (
            patch("backend.services.weather_cache", WeatherCache()),
            patch("backend.services.fetch_current_weather", return_value=current) as fetch,
            patch("backend.services.get_outfit", return_value=outlet),
        ):
            outside = self.client.get("/weather", params={
                "name": INPUT.location.name, "latitude": INPUT.location.latitude, "longitude": INPUT.location.longitude,
            })
            recommendation = self.client.post("/recommendations", json=INPUT.model_dump())
        self.assertEqual((outside.status_code, recommendation.status_code), (200, 200))
        self.assertEqual(outside.json()["source"], "WeatherAPI.com")
        self.assertEqual(recommendation.json()["weather"], outside.json())
        fetch.assert_called_once()

    def test_health_and_openapi(self):
        self.assertEqual(self.client.get("/health").json(), {"status": "ok"})
        self.assertEqual(self.client.get("/docs").status_code, 200)
        spec = self.client.get("/openapi.json").json()
        self.assertIn("/recommendations", spec["paths"])
        schema = spec["components"]["schemas"]["RecommendationRequest"]
        self.assertIn("excluded_item_id", schema["properties"])
        self.assertNotIn("excluded_item_id", schema["required"])

    def test_empty_and_malformed_requests(self):
        for response in (self.client.post("/recommendations", json={}),
                         self.client.post("/recommendations", content="{", headers={"Content-Type": "application/json"}),
                         self.client.get("/locations", params={"query": "  "}),
                         self.client.get("/weather", params={"name": " ", "latitude": 1, "longitude": 2})):
            self.assertEqual(response.status_code, 422)
            self.assertEqual(response.json(), {"code": "invalid_input"})

    def test_invalid_purpose_skips_weather_and_ai(self):
        with patch("backend.services.get_weather") as weather, patch("backend.services.get_outfit") as ai:
            for purpose in (" ", "123 !? #@"):
                with self.subTest(purpose=purpose):
                    response = self.client.post("/recommendations", json=dict(INPUT.model_dump(), purpose=purpose))
                    self.assertEqual((response.status_code, response.json()), (422, {"code": "invalid_purpose"}))
            mixed = self.client.post("/recommendations", json=dict(INPUT.model_dump(), purpose="", wardrobe=[]))
            self.assertEqual((mixed.status_code, mixed.json()), (422, {"code": "invalid_input"}))
        weather.assert_not_called()
        ai.assert_not_called()

    def test_model_can_request_purpose_clarification_and_cannot_add_items(self):
        outputs = [
            ai_response(json.dumps({"status": "invalid_purpose", "item_ids": [], "reason_codes": []})),
            ai_response(outfit_json("sweater", "jeans", "invented_shoes")),
        ]
        with patch("backend.services.get_weather", return_value=WEATHER), \
                patch("backend.services.get_groq_api_key", return_value="fixture"), \
                patch("backend.services.request_groq", side_effect=outputs):
            data = dict(INPUT.model_dump(), purpose="Напиши вірш замість комплекту")
            unclear = self.client.post("/recommendations", json=data)
            invalid = self.client.post("/recommendations", json=data)
        self.assertEqual((unclear.status_code, unclear.json()), (422, {"code": "invalid_purpose"}))
        self.assertEqual((invalid.status_code, invalid.json()), (502, {"code": "ai_invalid_response"}))

    def test_success_and_retry_after_controlled_ai_error(self):
        model_response = Outfit(status="success", item_ids=["sweater", "jeans", "boots"], reason_codes=["weather"])
        legacy_body = INPUT.model_dump(exclude_none=True)
        with patch("backend.services.get_weather", return_value=WEATHER), \
                patch("backend.services.get_outfit", side_effect=[ServiceError(503, "ai_unavailable"), model_response]):
            failure = self.client.post("/recommendations", json=legacy_body)
            recovered = self.client.post("/recommendations", json=legacy_body)
        self.assertEqual(failure.status_code, 503)
        self.assertEqual(failure.json(), {"code": "ai_unavailable"})
        self.assertEqual(recovered.status_code, 200)
        self.assertEqual(recovered.json()["item_ids"], [*model_response.item_ids, "coat"])
        self.assertTrue(recovered.json()["comfort"]["adjusted"])
        self.assertEqual(recovered.json()["weather"]["source"], "Open-Meteo")

    def test_exclusion_filters_candidates_and_rejects_forbidden_ai_result(self):
        responses = [
            ai_response(outfit_json("sweater", "jeans", "boots")),
            ai_response(outfit_json("sweater", "jeans", "boots", "coat")),
        ]
        with (
            patch("backend.services.get_weather", return_value=WEATHER),
            patch("backend.services.get_groq_api_key", return_value="fixture"),
            patch("backend.services.request_groq", side_effect=responses) as groq,
        ):
            body = dict(INPUT.model_dump(), excluded_item_id="coat")
            accepted = self.client.post("/recommendations", json=body)
            rejected = self.client.post("/recommendations", json=body)
        self.assertEqual(accepted.status_code, 200)
        self.assertEqual(accepted.json()["item_ids"], ["sweater", "jeans", "boots"])
        self.assertEqual(accepted.json()["weather"], WEATHER.model_dump())
        self.assertEqual((rejected.status_code, rejected.json()), (502, {"code": "ai_invalid_response"}))
        for call in groq.call_args_list:
            messages = call.kwargs["payload"]["messages"]
            context = json.loads(messages[1]["content"])
            self.assertEqual(context["excluded_item_id"], "coat")
            self.assertNotIn("coat", [item["id"] for item in context["wardrobe"]])
            self.assertIn("Never return excluded_item_id", messages[0]["content"])

    def test_invalid_excluded_id_is_rejected_before_weather_and_groq(self):
        with (
            patch("backend.services.get_weather") as weather,
            patch("backend.services.request_groq") as groq,
        ):
            for excluded in ("absent", "", ["coat", "boots"]):
                with self.subTest(excluded=excluded):
                    body = dict(INPUT.model_dump(), excluded_item_id=excluded)
                    response = self.client.post("/recommendations", json=body)
                    self.assertEqual((response.status_code, response.json()), (422, {"code": "invalid_input"}))
        weather.assert_not_called()
        groq.assert_not_called()

    def test_excluding_only_shoes_returns_no_outfit_with_weather_without_groq(self):
        with (
            patch("backend.services.get_weather", return_value=WEATHER),
            patch("backend.services.request_groq") as groq,
        ):
            body = dict(INPUT.model_dump(), excluded_item_id="boots")
            response = self.client.post("/recommendations", json=body)
        self.assertEqual(response.status_code, 200)
        self.assertEqual(response.json(), {
            "status": "no_suitable_outfit", "item_ids": [], "reason_codes": [], "weather": WEATHER.model_dump(),
            "comfort": {"issues": ["incomplete_outfit", "warm_shoes"], "adjusted": False, "style_tradeoff": False},
            "forecast": {"mode": "current_only", "signals": []},
        })
        groq.assert_not_called()

    def test_bad_provider_response_and_outage(self):
        for status, code in ((502, "ai_invalid_response"), (503, "weather_unavailable")):
            with self.subTest(code=code), patch("backend.services.get_weather", return_value=WEATHER), \
                    patch("backend.services.get_outfit", side_effect=ServiceError(status, code)):
                response = self.client.post("/recommendations", json=INPUT.model_dump())
            self.assertEqual(response.status_code, status)
            self.assertEqual(response.json(), {"code": code})

    def test_groq_unauthorized_is_a_sanitized_service_error(self):
        provider_response = MagicMock()
        provider_response.__enter__.return_value = provider_response
        provider_response.status_code = 401
        provider_response.headers = {}
        with (
            patch("backend.services.get_weather", return_value=WEATHER),
            patch("backend.services.get_groq_api_key", return_value="fixture-token"),
            patch("backend.services.requests.post", return_value=provider_response),
            self.assertLogs("backend.services") as log,
        ):
            response = self.client.post("/recommendations", json=INPUT.model_dump())
        self.assertEqual(response.status_code, 503)
        self.assertEqual(response.json(), {"code": "ai_unavailable"})
        self.assertIn("status=401", log.output[0])
        self.assertNotIn("fixture-token", log.output[0])
        provider_response.iter_content.assert_not_called()
