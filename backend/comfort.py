from dataclasses import dataclass

from .forecast import ForecastHour, changes
from .schemas import Comfort, ComfortIssue, ForecastSummary, Outfit, Recommendation, RecommendationRequest, WardrobeItem, Weather


WARMTH = {"light": 1, "medium": 2, "warm": 3}
RAIN_CODES = {51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 68, 69, 80, 81, 82, 95, 96, 99}
RAIN_PROTECTION = ("водостій", "водонепроник", "непромок", "мембран", "дощовик", "гумов")
WIND_PROTECTION = (*RAIN_PROTECTION, "вітрів", "вітрозахис", "парка", "пухов")
HEADWEAR = ("шапк", "балаклав", "берет", "вушанк")
SUMMER_CUT = ("футболк", "майка", "шорти", "бермуди", "сандал", "босоніж")
OFFICE_STYLE = ("офіс", "ділов", "класич", "smart casual")
SPORT_STYLE = ("бігов", "пробіжк", "спортив", "тренуван")


@dataclass(frozen=True)
class Conditions:
    temperature: float
    wet: bool
    windy: bool
    forecast_layer: bool = False
    removable_layer: bool = False

    @classmethod
    def from_weather(cls, weather: Weather) -> "Conditions":
        actual = weather.temperature_c
        feels = weather.feels_like_c if weather.feels_like_c is not None else actual
        windy = (weather.wind_kph or 0) >= 25
        wet = (weather.precip_mm or 0) >= 0.1 or weather.weather_code in RAIN_CODES
        # Prefer the colder reading in cool weather and the warmer reading in heat.
        temperature = max(actual, feels) if max(actual, feels) >= 27 else min(actual, feels)
        if windy and weather.feels_like_c is None and temperature < 13:
            temperature -= 3
        return cls(temperature, wet, windy)

    def with_forecast(self, hours: tuple[ForecastHour, ...]) -> "Conditions":
        coldest = min(self.temperature, *(min(h.temp_c, h.feelslike_c) for h in hours))
        hottest = max(self.temperature, *(max(h.temp_c, h.feelslike_c) for h in hours))
        wet = self.wet or any(
            h.precip_mm >= 0.1 or h.weather_code in RAIN_CODES or max(h.chance_of_rain, h.chance_of_snow) >= 50
            for h in hours
        )
        windy = self.windy or any(h.wind_kph >= 25 for h in hours)
        hot_outing = hottest >= 27 and coldest >= 13
        return Conditions(
            hottest if hot_outing else coldest, wet, windy,
            forecast_layer=coldest <= 12,
            removable_layer=hot_outing and self.temperature < 27,
        )

    @property
    def hot(self) -> bool:
        return self.temperature >= 27

    @property
    def needs_headwear(self) -> bool:
        return self.temperature <= -5 or (self.temperature <= 0 and self.windy)

    @property
    def needs_outerwear(self) -> bool:
        return self.temperature <= 10 or self.forecast_layer or ((self.windy or self.wet) and not self.hot)

    def minimum(self, slot: str) -> int:
        if self.temperature <= -15:
            return 3
        if self.temperature <= 0:
            return 3 if slot in {"shoes", "outerwear"} else 2
        if self.temperature < 13:
            return 2
        return 1


def describes(item: WardrobeItem | None, terms: tuple[str, ...]) -> bool:
    return item is not None and any(term in (item.use or "").casefold() for term in terms)


def work_style_cost(item: WardrobeItem, work: bool) -> int:
    if not work:
        return 0
    description = (item.use or "").casefold()
    if any(term in description for term in OFFICE_STYLE):
        return 0
    return 2 if any(term in description for term in SPORT_STYLE) else 1


def insulation(item: WardrobeItem | None) -> int:
    if item is None:
        return 0
    return 1 if describes(item, SUMMER_CUT) else WARMTH[item.warmth]


def assess(items: list[WardrobeItem], conditions: Conditions) -> list[ComfortIssue]:
    by_slot = {item.category: item for item in items}
    top = by_slot.get("one_piece") or by_slot.get("top")
    bottom = by_slot.get("one_piece") or by_slot.get("bottom")
    shoes = by_slot.get("shoes")
    outer = by_slot.get("outerwear")
    accessory = by_slot.get("accessory")
    issues: list[ComfortIssue] = []
    if not (top and bottom and shoes):
        issues.append("incomplete_outfit")
    if conditions.hot:
        if insulation(top) > 1:
            issues.append("hot_top")
        if insulation(bottom) > 1:
            issues.append("hot_bottom")
        if insulation(shoes) > 1:
            issues.append("hot_shoes")
        if insulation(outer) > 1 or (outer and not (conditions.wet or conditions.windy or conditions.removable_layer)):
            issues.append("hot_outerwear")
        if insulation(accessory) > 1:
            issues.append("hot_accessory")
    else:
        if conditions.temperature < 13:
            if insulation(top) < conditions.minimum("top"):
                issues.append("warm_top")
            if insulation(bottom) < conditions.minimum("bottom"):
                issues.append("warm_bottom")
            if insulation(shoes) < conditions.minimum("shoes"):
                issues.append("warm_shoes")
        if conditions.needs_outerwear and insulation(outer) < conditions.minimum("outerwear"):
            issues.append("warm_outerwear")
        if conditions.needs_headwear and (
            not describes(accessory, HEADWEAR) or insulation(accessory) < conditions.minimum("accessory")
        ):
            issues.append("warm_headwear")
        total = sum(map(insulation, (top, bottom, shoes, outer)))
        if conditions.temperature < 0 and total < (12 if conditions.temperature <= -15 else 10):
            issues.append("whole_outfit_cold")
    if conditions.wet:
        if not describes(outer, RAIN_PROTECTION):
            issues.append("rain_outerwear")
        if not describes(shoes, RAIN_PROTECTION):
            issues.append("rain_shoes")
    if conditions.windy and not describes(outer, WIND_PROTECTION):
        issues.append("wind_outerwear")
    return issues


def closest_outfit(
    items: list[WardrobeItem], conditions: Conditions, preferred: set[str], work: bool = False
) -> list[WardrobeItem]:
    def choose(category: str, slot: str, options: list[WardrobeItem]) -> WardrobeItem | None:
        def rank(item: WardrobeItem):
            warmth = insulation(item)
            protection_cost = int(
                conditions.wet and slot in {"shoes", "outerwear"} and not describes(item, RAIN_PROTECTION)
            ) + int(conditions.windy and slot == "outerwear" and not describes(item, WIND_PROTECTION))
            warmth_cost = max(0, conditions.minimum(slot) - warmth)
            style_cost = work_style_cost(item, work)
            if conditions.hot:
                return warmth + protection_cost, style_cost, item.id not in preferred
            if conditions.temperature <= 0:
                return warmth_cost, protection_cost, style_cost, -warmth, item.id not in preferred
            return warmth_cost + protection_cost, style_cost, item.id not in preferred, warmth
        return min((item for item in options if item.category == category), key=rank, default=None)

    top = choose("top", "top", items)
    bottom = choose("bottom", "bottom", items)
    one_piece = choose("one_piece", "top", items)
    shoes = choose("shoes", "shoes", items)
    outer = choose("outerwear", "outerwear", items) if conditions.needs_outerwear or conditions.wet or conditions.windy else None
    headwear = (
        choose("accessory", "accessory", [item for item in items if describes(item, HEADWEAR)])
        if conditions.needs_headwear else None
    )
    bases = [base for base in ([top, bottom], [one_piece]) if all(base) and shoes]
    if not bases:
        return [item for item in (top or one_piece, bottom, shoes, outer, headwear) if item is not None]
    options = [[item for item in (*base, shoes, outer, headwear) if item is not None] for base in bases]
    return min(options, key=lambda option: (
        len(assess(option, conditions)),
        sum(work_style_cost(item, work) == 2 for item in option),
        -len(preferred & {item.id for item in option}),
    ))


def discomfort_score(issues: list[ComfortIssue], items: list[WardrobeItem], conditions: Conditions) -> tuple[int, int]:
    warmth = sum(insulation(item) for item in items if item.category != "accessory" or describes(item, HEADWEAR))
    return len(issues), warmth if conditions.hot else -warmth


def check_comfort(
    data: RecommendationRequest, weather: Weather, proposed: Outfit, hours: tuple[ForecastHour, ...] = ()
) -> Recommendation:
    candidates = [item for item in data.wardrobe if item.id != data.excluded_item_id]
    by_id = {item.id: item for item in candidates}
    selected = [by_id[item_id] for item_id in proposed.item_ids]
    conditions = Conditions.from_weather(weather)
    if hours:
        conditions = conditions.with_forecast(hours)
    issues = assess(selected, conditions)
    work = data.purpose.casefold() == "робота" or any(
        term in data.purpose.casefold() for term in ("офіс", "ділова зустріч", "на роботу")
    )
    style_tradeoff = sum(work_style_cost(item, work) == 2 for item in selected)
    adjusted = False
    if issues or style_tradeoff:
        closest = closest_outfit(candidates, conditions, set(proposed.item_ids), work)
        alternatives = assess(closest, conditions)
        alternative_tradeoff = sum(work_style_cost(item, work) == 2 for item in closest)
        if "incomplete_outfit" not in alternatives and (
            (selected and discomfort_score(alternatives, closest, conditions) < discomfort_score(issues, selected, conditions))
            or (style_tradeoff > alternative_tradeoff and set(alternatives) <= set(issues))
            or not selected
        ):
            selected, issues, style_tradeoff, adjusted = closest, alternatives, alternative_tradeoff, True
        elif not selected:
            issues = alternatives if "incomplete_outfit" in alternatives else []
    reasons = list(proposed.reason_codes) if not adjusted else ([] if issues else ["weather"])
    # Outfit requires one reason for success. A fallback with a warning has a
    # separate flag and never presents Groq's original explanation as its own.
    if selected and not reasons:
        reasons = ["weather"]
    if issues and "weather" in reasons and len(reasons) > 1:
        reasons.remove("weather")
    signals = changes(weather, hours) if hours else []
    if conditions.removable_layer and any(item.category == "outerwear" for item in selected):
        signals.append("removable_layer")
    return Recommendation(
        weather=weather, status="success" if selected else "no_suitable_outfit",
        item_ids=[item.id for item in selected], reason_codes=reasons,
        comfort=Comfort(issues=issues, adjusted=adjusted, style_tradeoff=bool(style_tradeoff)),
        forecast=ForecastSummary(mode="forecast" if hours else "current_only", signals=signals),
    )
