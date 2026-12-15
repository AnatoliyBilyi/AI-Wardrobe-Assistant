import unittest
from unittest.mock import MagicMock, patch

from fastapi.testclient import TestClient

from backend.main import app
from backend.schemas import Outfit
from backend.services import ServiceError
from backend.tests.test_services import INPUT, WEATHER


class ApiTests(unittest.TestCase):
    def setUp(self):
        self.client = TestClient(app)

    def tearDown(self):
        self.client.close()

    def test_health_and_openapi(self):
        self.assertEqual(self.client.get("/health").json(), {"status": "ok"})
        self.assertEqual(self.client.get("/docs").status_code, 200)
        self.assertIn("/recommendations", self.client.get("/openapi.json").json()["paths"])

    def test_empty_and_malformed_requests(self):
        for response in (self.client.post("/recommendations", json={}),
                         self.client.post("/recommendations", content="{", headers={"Content-Type": "application/json"}),
                         self.client.get("/locations", params={"query": "  "}),
                         self.client.get("/weather", params={"name": " ", "latitude": 1, "longitude": 2})):
            self.assertEqual(response.status_code, 422)
            self.assertEqual(response.json(), {"code": "invalid_input"})

    def test_success_and_retry_after_controlled_ai_error(self):
        model_response = Outfit(status="success", item_ids=["sweater", "jeans", "boots"], reason_codes=["weather"])
        with patch("backend.services.get_weather", return_value=WEATHER), \
                patch("backend.services.get_outfit", side_effect=[ServiceError(503, "ai_unavailable"), model_response]):
            failure = self.client.post("/recommendations", json=INPUT.model_dump())
            recovered = self.client.post("/recommendations", json=INPUT.model_dump())
        self.assertEqual(failure.status_code, 503)
        self.assertEqual(failure.json(), {"code": "ai_unavailable"})
        self.assertEqual(recovered.status_code, 200)
        self.assertEqual(recovered.json()["item_ids"], model_response.item_ids)
        self.assertEqual(recovered.json()["weather"]["source"], "Open-Meteo")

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
