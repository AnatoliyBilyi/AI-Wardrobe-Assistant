from typing import Annotated

from pydantic import Field

from .schemas import ForecastSignal, StrictModel, Weather, WeatherCode


class ForecastHour(StrictModel):
    time_epoch: int = Field(gt=0, strict=True)
    temp_c: float = Field(ge=-100, le=70, strict=True)
    feelslike_c: float = Field(ge=-120, le=95, strict=True)
    wind_kph: float = Field(ge=0, strict=True)
    precip_mm: float = Field(ge=0, strict=True)
    weather_code: WeatherCode
    chance_of_rain: Annotated[int, Field(ge=0, le=100, strict=True)]
    chance_of_snow: Annotated[int, Field(ge=0, le=100, strict=True)]


def select_hours(result: dict, at: int, code_map: dict[int, int]) -> tuple[ForecastHour, ...]:
    hours = {}
    for day in result["forecast"]["forecastday"]:
        for row in day["hour"]:
            epoch = row.get("time_epoch")
            if type(epoch) is not int or not at < epoch <= at + 7200:
                continue
            if epoch in hours:
                raise ValueError("Duplicate forecast hour")
            code = row["condition"]["code"]
            if type(code) is not int:
                raise ValueError("Invalid forecast condition code")
            fields = ForecastHour.model_fields.keys() - {"weather_code"}
            hours[epoch] = ForecastHour(**{name: row[name] for name in fields}, weather_code=code_map[code])
    epochs = sorted(hours)
    if len(epochs) != 2 or epochs[1] - epochs[0] != 3600:
        raise ValueError("Forecast window is incomplete")
    return tuple(hours[epoch] for epoch in epochs)


def changes(weather: Weather, hours: tuple[ForecastHour, ...]) -> list[ForecastSignal]:
    feels = weather.feels_like_c if weather.feels_like_c is not None else weather.temperature_c
    signals: list[ForecastSignal] = []
    if min(hour.feelslike_c for hour in hours) <= feels - 5:
        signals.append("cooling")
    if max(hour.feelslike_c for hour in hours) >= feels + 5:
        signals.append("warming")
    if any(hour.chance_of_rain >= 50 for hour in hours):
        signals.append("rain")
    if any(hour.chance_of_snow >= 50 for hour in hours):
        signals.append("snow")
    if any(hour.wind_kph >= 25 for hour in hours):
        signals.append("wind")
    return signals
