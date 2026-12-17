import os
from pathlib import Path


ENV_FILE = Path(__file__).with_name(".env")
DEFAULT_GROQ_MODEL = "qwen/qwen3.8-27b"
DEFAULT_GROQ_URL = "https://api.groq.com/openai/v1/chat/completions"
WEATHER_API_CURRENT_URL = "https://api.weatherapi.com/v1/current.json"
DEFAULT_GEOCODING_URL = "https://geocoding-api.open-meteo.com/v1/search"


def get_setting(name: str, default: str = "") -> str:
    configured = os.getenv(name)
    if configured is not None:
        return configured.strip()
    try:
        lines = ENV_FILE.read_text(encoding="utf-8-sig").splitlines()
    except FileNotFoundError:
        return default

    for line in lines:
        setting, separator, value = line.partition("=")
        if separator and setting.strip() == name:
            value = value.strip()
            if len(value) >= 2 and value[0] == value[-1] and value[0] in "\"'":
                value = value[1:-1]
            return value
    return default


def get_groq_api_key() -> str | None:
    return get_setting("GROQ_API_KEY") or None
