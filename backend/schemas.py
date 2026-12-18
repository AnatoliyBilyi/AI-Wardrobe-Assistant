from typing import Annotated, Literal

from pydantic import BaseModel, ConfigDict, Field, StringConstraints, model_validator


ShortText = Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=80)]
ItemId = Annotated[str, StringConstraints(pattern=r"^[A-Za-z0-9_-]{1,48}$")]
Category = Literal["top", "bottom", "one_piece", "outerwear", "shoes", "accessory"]
Warmth = Literal["light", "medium", "warm"]
Reason = Literal["weather", "purpose", "color", "layering", "trend"]
WeatherCode = Literal[
    0, 1, 2, 3, 4, 5, 6, 7, 9, 17, 45, 48, 51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 68, 69,
    71, 73, 75, 77, 79, 80, 81, 82, 85, 86, 87, 88, 95, 96, 99,
]


class StrictModel(BaseModel):
    model_config = ConfigDict(extra="forbid", allow_inf_nan=False)


class Location(StrictModel):
    name: ShortText
    latitude: float = Field(ge=-90, le=90, strict=True)
    longitude: float = Field(ge=-180, le=180, strict=True)
    region: ShortText | None = None
    country: ShortText | None = None


class WardrobeItem(StrictModel):
    id: ItemId
    category: Category
    color: ShortText
    warmth: Warmth
    use: ShortText | None = None


class RecommendationRequest(StrictModel):
    location: Location
    purpose: ShortText
    wardrobe: list[WardrobeItem] = Field(min_length=1, max_length=100)
    excluded_item_id: ItemId | None = None

    @model_validator(mode="after")
    def validate_wardrobe(self):
        item_ids = {item.id for item in self.wardrobe}
        if len(item_ids) != len(self.wardrobe):
            raise ValueError("Wardrobe IDs must be unique")
        if self.excluded_item_id is not None and self.excluded_item_id not in item_ids:
            raise ValueError("Excluded item must belong to the wardrobe")
        return self


class Weather(StrictModel):
    place: ShortText
    source: Literal["Open-Meteo", "WeatherAPI.com"] = "Open-Meteo"
    local_time: Annotated[str, StringConstraints(pattern=r"^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}$")]
    time_zone: ShortText | None = None
    temperature_c: float = Field(ge=-100, le=70, strict=True)
    weather_code: WeatherCode
    stale: bool = False
    feels_like_c: float | None = Field(default=None, ge=-120, le=95, strict=True)
    wind_kph: float | None = Field(default=None, ge=0, strict=True)
    precip_mm: float | None = Field(default=None, ge=0, strict=True)


class Outfit(StrictModel):
    status: Literal["success", "no_suitable_outfit"]
    item_ids: list[ItemId] = Field(max_length=8)
    reason_codes: list[Reason] = Field(max_length=5)

    @model_validator(mode="after")
    def consistent_outfit(self):
        if len(set(self.item_ids)) != len(self.item_ids) or len(set(self.reason_codes)) != len(self.reason_codes):
            raise ValueError("Duplicate items or reasons")
        if self.status == "success" and (not self.item_ids or not self.reason_codes):
            raise ValueError("A successful outfit needs items and reasons")
        if self.status == "no_suitable_outfit" and (self.item_ids or self.reason_codes):
            raise ValueError("An unavailable outfit cannot contain items or reasons")
        return self


ComfortIssue = Literal[
    "warm_top", "warm_bottom", "warm_shoes", "warm_outerwear", "warm_headwear", "whole_outfit_cold",
    "hot_top", "hot_bottom", "hot_shoes", "hot_outerwear", "hot_accessory",
    "rain_outerwear", "rain_shoes", "wind_outerwear", "incomplete_outfit",
]


class Comfort(StrictModel):
    issues: list[ComfortIssue]
    adjusted: bool
    style_tradeoff: bool = False


ForecastSignal = Literal["cooling", "warming", "rain", "snow", "wind", "removable_layer"]


class ForecastSummary(StrictModel):
    mode: Literal["forecast", "current_only"]
    signals: list[ForecastSignal] = Field(default_factory=list)


class Recommendation(Outfit):
    weather: Weather
    comfort: Comfort | None = None
    forecast: ForecastSummary | None = None


class ApiError(StrictModel):
    code: str
