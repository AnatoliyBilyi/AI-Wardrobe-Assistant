# HTTP-контракт

Стан — реалізація ЛР2 у `backend/main.py` та `backend/schemas.py`. Інтерактивний опис доступний у `/docs` після запуску FastAPI.

| Метод і шлях | Вхід і результат |
| --- | --- |
| `GET /health` | `200 {"status":"ok"}` для процесу FastAPI |
| `GET /locations?query=Львів` | Запит від 2 до 80 символів. До шести збігів Open-Meteo з `name`, `latitude`, `longitude`, `region`, `country`. `[]` означає відсутність збігів |
| `GET /weather?name=Львів&latitude=49.842&longitude=24.032` | Поточний погодний зріз для координат містить `place`, `source`, `local_time`, `temperature_c`, `weather_code` |
| `POST /recommendations` | Приймає `location`, `purpose`, `wardrobe`. Сервер отримує свіжу погоду за координатами самостійно й повертає її з результатом |

У `location` обов’язкові `name`, широта від −90 до 90 і довгота від −180 до 180. У гардеробі від 1 до 100 речей зі стабільними унікальними `id` (латиниця, цифри, `_`, `-`, до 48 символів). Обов’язкові `category`, `color` і `warmth`, необов’язковий `use`. Назва речі зберігається локально. Текстові поля мають до 80 символів. Категорії — `top`, `bottom`, `one_piece`, `outerwear`, `shoes`, `accessory`. Теплота — `light`, `medium`, `warm`.

`200` має один із двох статусів. `success` містить унікальні `item_ids` з гардероба та `reason_codes` із набору `weather`, `purpose`, `color`, `layering`, `trend`. Для `no_suitable_outfit` обидва списки порожні. Погода повертається в обох випадках.

| HTTP | Тіло-приклад | Значення |
| --- | --- | --- |
| 422 | `{"code":"invalid_input"}` | Некоректні поля чи JSON |
| 502 | `{"code":"ai_invalid_response"}` | Непридатний JSON або комплект AI. Для погодної структури код `weather_invalid_response` |
| 503 | `{"code":"ai_unavailable"}` | Відсутня конфігурація AI або збій/тайм-аут провайдера. Для збою погоди код `weather_unavailable` |

## Приклади

Коректний запит до `POST /recommendations` із вигаданим гардеробом.

```json
{
  "location": {"name": "Львів", "latitude": 49.842, "longitude": 24.032},
  "purpose": "Прогулянка",
  "wardrobe": [
    {"id": "item-1", "category": "top", "color": "синій", "warmth": "warm"},
    {"id": "item-2", "category": "bottom", "color": "чорний", "warmth": "medium"},
    {"id": "item-3", "category": "shoes", "color": "коричневий", "warmth": "warm"},
    {"id": "item-4", "category": "outerwear", "color": "сірий", "warmth": "warm"}
  ]
}
```

Ілюстрація формату відповіді з умовною температурою і часом.

```json
{
  "status": "success",
  "item_ids": ["item-1", "item-2", "item-3", "item-4"],
  "reason_codes": ["weather", "purpose"],
  "weather": {
    "place": "Львів",
    "source": "Open-Meteo",
    "local_time": "2026-12-15T15:30",
    "temperature_c": 1.5,
    "weather_code": 3
  }
}
```

Некоректний запит `{"location":{"name":"Львів","latitude":49.842,"longitude":24.032},"purpose":"","wardrobe":[]}` повертає HTTP 422 з `{"code":"invalid_input"}`. Сирі помилки зовнішніх сервісів у відповіді відсутні.
