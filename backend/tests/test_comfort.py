import unittest

from backend.comfort import check_comfort
from backend.schemas import Location, Outfit, RecommendationRequest, WardrobeItem, Weather


def garment(item_id, category, warmth, description):
    return WardrobeItem(id=item_id, category=category, color="синій", warmth=warmth, use=description)


ITEMS = [
    garment("tee", "top", "light", "Футболка"),
    garment("sweater", "top", "warm", "Вовняний светр"),
    garment("shirt", "top", "medium", "Фланелева сорочка"),
    garment("shorts", "bottom", "light", "Шорти"),
    garment("jeans", "bottom", "medium", "Джинси"),
    garment("winter_pants", "bottom", "warm", "Утеплені штани"),
    garment("sandals", "shoes", "light", "Сандалі"),
    garment("sneakers", "shoes", "medium", "Кросівки"),
    garment("boots", "shoes", "warm", "Утеплені черевики"),
    garment("rain_boots", "shoes", "medium", "Водостійкі черевики"),
    garment("coat", "outerwear", "warm", "Пуховик"),
    garment("jacket", "outerwear", "medium", "Джинсова куртка"),
    garment("raincoat", "outerwear", "medium", "Мембранна куртка"),
    garment("scarf", "accessory", "warm", "Вовняний шарф"),
    garment("hat", "accessory", "warm", "В’язана шапка"),
]
LIGHT = ["tee", "shorts", "sandals"]
WARM = ["sweater", "winter_pants", "boots", "coat", "hat"]


def run(temperature, feels_like, ids, *, wind=0, rain=0, code=3, items=ITEMS, excluded=None,
        purpose="Прогулянка"):
    data = RecommendationRequest(
        location=Location(name="Львів", latitude=49.84, longitude=24.03),
        purpose=purpose, wardrobe=items, excluded_item_id=excluded,
    )
    weather = Weather(
        source="WeatherAPI.com", place="Львів", local_time="2026-12-18T12:00",
        temperature_c=temperature, feels_like_c=feels_like, wind_kph=wind,
        precip_mm=rain, weather_code=code,
    )
    return check_comfort(data, weather, Outfit(status="success", item_ids=ids, reason_codes=["weather", "purpose"]))


class ComfortTests(unittest.TestCase):
    def test_work_prefers_equally_protective_office_shoes(self):
        footwear = garment("running", "shoes", "warm", "Спортивні черевики")
        office = garment("office", "shoes", "warm", "Класичні утеплені черевики")
        base = [item for item in ITEMS if item.id in {"sweater", "winter_pants", "coat"}]
        initial = ["sweater", "winter_pants", "running", "coat"]
        result = run(2.5, 2.5, initial, code=45, items=[*base, footwear, office], purpose="Робота")
        self.assertIn("office", result.item_ids)
        self.assertNotIn("running", result.item_ids)
        self.assertFalse(result.comfort.style_tradeoff)

        result = run(2.5, 2.5, initial, code=45, items=[*base, footwear], purpose="Робота")
        self.assertIn("running", result.item_ids)
        self.assertTrue(result.comfort.style_tradeoff)

    def test_severe_frost_replaces_light_groq_outfit_and_selects_headwear(self):
        result = run(-12, -22, LIGHT)
        self.assertEqual(set(result.item_ids), set(WARM))
        self.assertEqual(result.comfort.issues, [])
        self.assertTrue(result.comfort.adjusted)

    def test_mild_frost_still_requires_coat_and_warm_shoes(self):
        result = run(-2, -3, ["sweater", "jeans", "sneakers", "scarf"])
        self.assertTrue({"coat", "boots"} <= set(result.item_ids))
        self.assertEqual(result.comfort.issues, [])

    def test_ten_above_keeps_a_suitable_groq_outfit(self):
        outfit = ["shirt", "jeans", "sneakers", "jacket"]
        result = run(10, 10, outfit)
        self.assertEqual(result.item_ids, outfit)
        self.assertFalse(result.comfort.adjusted)
        self.assertEqual(result.comfort.issues, [])

    def test_felt_heat_removes_warm_layers_or_warns_if_only_warm_ones_exist(self):
        result = run(25, 33, WARM)
        self.assertEqual(set(result.item_ids), set(LIGHT))
        self.assertEqual(result.comfort.issues, [])
        result = run(34, 35, WARM, items=[item for item in ITEMS if item.id in WARM])
        self.assertIn("hot_top", result.comfort.issues)
        self.assertIn("hot_shoes", result.comfort.issues)
        self.assertNotIn("coat", result.item_ids)

    def test_rain_and_wind_use_protection_even_with_mild_air_temperature(self):
        result = run(16, 11, ["shirt", "jeans", "sneakers", "jacket"], wind=44, rain=2, code=63)
        self.assertTrue({"raincoat", "rain_boots"} <= set(result.item_ids))
        self.assertEqual(result.comfort.issues, [])
        result = run(16, 11, ["shirt", "jeans", "sneakers", "jacket"], wind=44, rain=2, code=63,
                     items=[item for item in ITEMS if item.id in {"shirt", "jeans", "sneakers", "jacket"}])
        self.assertEqual(set(result.comfort.issues), {"rain_outerwear", "rain_shoes", "wind_outerwear"})

    def test_insufficient_wardrobe_returns_best_real_items_with_specific_cold_warnings(self):
        items = [item for item in ITEMS if item.id in {*LIGHT, "shirt", "jacket", "coat"}]
        result = run(-18, -25, LIGHT, items=items, excluded="coat")
        self.assertIn("shirt", result.item_ids)
        self.assertIn("jacket", result.item_ids)
        self.assertNotIn("coat", result.item_ids)
        self.assertEqual(set(result.item_ids) - {item.id for item in items}, set())
        self.assertTrue({"warm_shoes", "warm_outerwear", "warm_headwear", "whole_outfit_cold"} <= set(result.comfort.issues))
