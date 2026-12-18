import unittest
from unittest.mock import patch

from backend import services
from backend.comfort import Conditions, check_comfort
from backend.forecast import ForecastHour, changes, select_hours
from backend.schemas import ForecastSummary, Outfit
from backend.tests.test_comfort import ITEMS, LIGHT, WARM
from backend.tests.test_services import INPUT, WEATHER


def hour(epoch, temperature, *, rain=0, snow=0, wind=8, precip=0, code=3):
    return ForecastHour(time_epoch=epoch, temp_c=temperature, feelslike_c=temperature,
                        wind_kph=wind, precip_mm=precip, weather_code=code,
                        chance_of_rain=rain, chance_of_snow=snow)


class ForecastTests(unittest.TestCase):
    def test_two_hours_across_midnight_with_half_hour_offset(self):
        at = 86_200
        rows = [dict(h.model_dump(exclude={"weather_code"}), condition={"code": 1003})
                for h in [hour(88_200, 8), hour(91_800, 7), hour(95_400, 6)]]
        response = {"forecast": {"forecastday": [{"hour": rows[:1]}, {"hour": rows[1:]}]}}
        self.assertEqual([h.time_epoch for h in select_hours(response, at, services.WEATHER_API_TO_WMO)],
                         [88_200, 91_800])
        rows[0]["chance_of_snow"] = 105
        with self.assertRaises(ValueError):
            select_hours(response, at, services.WEATHER_API_TO_WMO)

    def test_cooling_replaces_light_outfit(self):
        weather = WEATHER.model_copy(update={"temperature_c": 14})
        data = INPUT.model_copy(update={"wardrobe": ITEMS})
        result = self.outfit(data, weather, LIGHT, (hour(100, 0), hour(3700, -17)))
        self.assertEqual(set(result.item_ids), set(WARM))
        self.assertEqual(result.forecast.signals, ["cooling"])

    def test_warming_replaces_winter_outfit(self):
        weather = WEATHER.model_copy(update={"temperature_c": 18})
        result = self.outfit(INPUT.model_copy(update={"wardrobe": ITEMS}), weather,
                             WARM, (hour(100, 23), hour(3700, 31)))
        self.assertEqual(set(result.item_ids), set(LIGHT))
        self.assertEqual(result.forecast.signals, ["warming"])

    def test_rain_snow_and_wind_are_distinct(self):
        weather = WEATHER.model_copy(update={"temperature_c": 15})
        hours = (hour(100, 13, rain=80, wind=30), hour(3700, 10, snow=60, wind=40))
        result = self.outfit(INPUT.model_copy(update={"wardrobe": ITEMS}), weather,
                             ["shirt", "jeans", "sneakers", "jacket"], hours)
        self.assertTrue({"raincoat", "rain_boots"} <= set(result.item_ids))
        self.assertEqual(result.forecast.signals, ["cooling", "rain", "snow", "wind"])

    def test_stable_and_unavailable_forecast(self):
        hours = (hour(100, 3), hour(3700, 2))
        self.assertEqual(changes(WEATHER, hours), [])
        self.assertEqual(Conditions.from_weather(WEATHER).with_forecast(hours).temperature, 2)
        with patch("backend.services.forecast_payload", side_effect=services.ServiceError(503, "weather_unavailable")):
            self.assertEqual(services.get_forecast(INPUT.location), ())
        result = self.outfit(INPUT, WEATHER, ["sweater", "jeans", "boots"])
        self.assertEqual(result.forecast, ForecastSummary(mode="current_only"))

    @staticmethod
    def outfit(data, weather, ids, hours=()):
        proposed = Outfit(status="success", item_ids=ids, reason_codes=["weather"])
        return check_comfort(data, weather, proposed, hours)
