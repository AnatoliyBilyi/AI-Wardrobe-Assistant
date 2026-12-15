"""Reproducible LR2 probes. No credential or upstream error body is printed."""
import argparse
import json
from time import perf_counter
from urllib.error import HTTPError, URLError
from urllib.request import Request, urlopen

from backend import services
from backend.config import DEFAULT_GROQ_MODEL, get_setting
from backend.schemas import Location, RecommendationRequest, Weather


def item(item_id, category, color, warmth, use=None):
    return {"id": item_id, "category": category, "color": color, "warmth": warmth, "use": use}


OFFICE = [
    item("shirt", "top", "білий", "medium", "робота"),
    item("trousers", "bottom", "темно-синій", "medium", "робота"),
    item("office-boots", "shoes", "чорний", "warm", "робота"),
    item("coat", "outerwear", "сірий", "warm"),
]
ACTIVE = [
    item("thermal-top", "top", "синій", "warm", "пробіжка"),
    item("running-tights", "bottom", "чорний", "warm", "пробіжка"),
    item("running-shoes", "shoes", "сірий", "medium", "пробіжка"),
    item("shell", "outerwear", "чорний", "warm", "пробіжка"),
]
MEETING = [
    item("dress", "one_piece", "нейтральний сірий", "medium", "зустріч"),
    item("ankle-boots", "shoes", "чорний", "warm", "зустріч"),
    item("coat", "outerwear", "темно-синій", "warm"),
    item("scarf", "accessory", "королівський фіолетовий", "warm"),
]
WALK = [
    item("sweater", "top", "білий", "warm", "прогулянка"),
    item("jeans", "bottom", "синій", "medium"),
    item("walking-boots", "shoes", "чорний", "warm"),
    item("rain-jacket", "outerwear", "оливковий", "warm"),
]
CASES = [
    ("office", "Робота", OFFICE, {"shirt", "trousers", "office-boots", "coat"}, 3),
    ("run", "Пробіжка", ACTIVE, {"thermal-top", "running-tights", "running-shoes", "shell"}, 2),
    ("meeting", "Зустріч", MEETING, {"dress", "ankle-boots", "coat"}, 3),
    ("walk", "Прогулянка", WALK, {"sweater", "jeans", "walking-boots", "rain-jacket"}, 61),
    ("incomplete", "Зустріч", MEETING[:1], set(), 3),
]
CITY = Location(name="Львів", latitude=49.842, longitude=24.032)


def fetch_backend(base_url, data):
    request = Request(
        base_url.rstrip("/") + "/recommendations",
        data=data.model_dump_json().encode("utf-8"),
        headers={"Content-Type": "application/json", "Accept": "application/json"},
    )
    try:
        with urlopen(request, timeout=36) as response:
            return json.load(response)
    except HTTPError as error:
        try:
            code = json.load(error).get("code", "unknown")
        except (ValueError, AttributeError):
            code = "invalid_response"
        raise services.ServiceError(error.code, code) from None
    except (URLError, TimeoutError):
        raise services.ServiceError(0, "backend_unavailable") from None


def probe_case(case, backend_url=None):
    name, purpose, wardrobe, expected_ids, weather_code = case
    data = RecommendationRequest(location=CITY, purpose=purpose, wardrobe=wardrobe)
    start = perf_counter()
    status = "success" if expected_ids else "no_suitable_outfit"
    result = {
        "case": name, "input": data.model_dump(mode="json"),
        "expected": {"status": status, "required_ids": sorted(expected_ids)},
    }
    try:
        if backend_url:
            actual = fetch_backend(backend_url, data)
        else:
            fixed_weather = Weather(place=CITY.name, local_time="2026-12-15T13:00",
                                    temperature_c=2, weather_code=weather_code)
            result["fixed_weather"] = fixed_weather.model_dump()
            actual = services.get_outfit(data, fixed_weather).model_dump()
        unknown = set(actual["item_ids"]) - {entry["id"] for entry in wardrobe}
        passed = actual["status"] == status and expected_ids.issubset(actual["item_ids"]) and not unknown
        result.update(actual=actual, conclusion="pass" if passed else "review")
    except services.ServiceError as error:
        result.update(actual={"status": error.status, "code": error.code}, conclusion="blocked")
    result["elapsed_ms"] = round((perf_counter() - start) * 1000)
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--backend-url", help="Run all cases through a live FastAPI server and Open-Meteo")
    args = parser.parse_args()
    evidence = {"model": get_setting("GROQ_MODEL", DEFAULT_GROQ_MODEL),
                "mode": "backend_with_live_weather" if args.backend_url else "groq_with_fixed_weather"}
    try:
        weather = services.get_weather(CITY)
        evidence["weather_probe"] = weather.model_dump()
    except services.ServiceError as error:
        evidence["weather_probe"] = {"status": error.status, "code": error.code}
    evidence["cases"] = [probe_case(case, args.backend_url) for case in CASES]
    print(json.dumps(evidence, ensure_ascii=False, indent=2))
    return int(any(case["conclusion"] != "pass" for case in evidence["cases"]))


if __name__ == "__main__":
    raise SystemExit(main())
