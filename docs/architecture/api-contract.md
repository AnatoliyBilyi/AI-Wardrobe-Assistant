# HTTP-контракт

Контракт визначено в `backend/schemas.py` та `backend/services.py`. Схема локального FastAPI доступна в `/docs`. Виключення речі передається через необов’язкове поле `excluded_item_id`.

У ЛР6 `POST /recommendations` отримує від WeatherAPI.com погодинні записи в межах наступних двох годин і додає їх до контексту Groq. Тіло запиту сумісне з попередньою версією. Нове поле відповіді `forecast` містить `mode` (`forecast` або `current_only`) і список `signals`: `cooling`, `warming`, `rain`, `snow`, `wind`, `removable_layer`. У резервному режимі використовується поточна погода, а список сигналів порожній. Старі Android-знімки можуть не містити `forecast`. `GET /weather` і далі повертає поточні дані.

У ЛР7 `Weather.time_zone` містить часовий пояс провайдера за його наявності. `local_time` залишається часом оновлення поточних погодних даних, зокрема при читанні з кешу. `Comfort.style_tradeoff` додає ознаку спортивної речі в робочому комплекті, коли доречніша заміна не забезпечує зіставного захисту. Обидва поля сумісні зі старими знімками, а вхідний `excluded_item_id` і перевірка дозволених ID діють далі.

У відповідях `/weather` і `/recommendations` поле `source` називає фактичного провайдера. `local_time` містить місцевий час оновлення даних провайдером, `stale: true` позначає кешовані дані під час збою. Коди WeatherAPI.com зводяться до погодних категорій WMO. Android 1.2 вимагає `Open-Meteo`, тому змінювати провайдера на сервері слід після оновлення клієнта.

| Метод і шлях | Вхід і результат |
| --- | --- |
| `GET /health` | `200 {"status":"ok"}` для процесу FastAPI |
| `GET /locations?query=Львів` | Запит від 2 до 80 символів. До шести збігів Open-Meteo з `name`, `latitude`, `longitude`, `region`, `country`. `[]` означає відсутність збігів |
| `GET /weather?name=Львів&latitude=49.842&longitude=24.032` | Поточний погодний зріз для координат містить `place`, `source`, `local_time`, `temperature_c`, `weather_code` і `stale` |
| `POST /recommendations` | Приймає `location`, `purpose`, `wardrobe` та необов’язковий `excluded_item_id`. Повертає комплект і погодні дані з того самого кешу, що й `/weather` |

У `location` обов’язкові `name`, широта від −90 до 90 і довгота від −180 до 180. У гардеробі від 1 до 100 речей зі стабільними унікальними `id` (латиниця, цифри, `_`, `-`, до 48 символів). Обов’язкові `category`, `color` і `warmth`, необов’язковий `use`. Назва речі зберігається локально. Текстові поля мають до 80 символів. Категорії — `top`, `bottom`, `one_piece`, `outerwear`, `shoes`, `accessory`. Теплота — `light`, `medium`, `warm`.

`200` має один із двох статусів. `success` містить унікальні `item_ids` з гардероба та `reason_codes` із набору `weather`, `purpose`, `color`, `layering`, `trend`. Для `no_suitable_outfit` обидва списки порожні. Погода повертається в обох випадках.

Погода може містити `feels_like_c`, `wind_kph` і `precip_mm`. Рекомендація може містити `comfort` зі списком `issues` і прапорцем `adjusted`. Коди `warm_*` і `whole_outfit_cold` позначають недостатнє утеплення, `hot_*` — надмірне, `rain_*` і `wind_outerwear` — брак захисту від опадів або вітру. `incomplete_outfit` позначає брак базових речей. `adjusted: true` означає, що FastAPI замінив запропонований комплект доречнішим із наявного гардероба. Відсутність нових полів підтримується для старих відповідей і записів історії.

Ці поля є в реалізації коміту `b53fbd56` і після деплою 18.12.2026 підтверджені в публічній схемі Render. Під час живих перевірок зміна комплекту з `adjusted: true` повертала `hot_top`, `hot_bottom`, `hot_shoes` за спеки й `warm_*` разом із `whole_outfit_cold` за браку теплих речей. Точний SHA активного деплою доступний у Render Dashboard.

Для підбору без `item-4` до наведеного нижче запиту додай `"excluded_item_id": "item-4"` поруч із `wardrobe`. Гардероб передається повністю. Відсутнє поле або `null` дає звичайний підбір. Невідомий чи некоректний ID виключення дає `422 invalid_input` до виклику погоди й AI. Якщо Groq поверне виключений ID, сервер відповість `502 ai_invalid_response`. Якщо після виключення бракує базових категорій для комплекту, сервер повертає `200 no_suitable_outfit` з погодою без виклику Groq.

| HTTP | Тіло-приклад | Значення |
| --- | --- | --- |
| 422 | `{"code":"invalid_input"}` | Некоректні поля чи JSON |
| 422 | `{"code":"invalid_purpose"}` | Некоректна мета або Groq не розпізнав у тексті подію чи заняття |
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
    "source": "WeatherAPI.com",
    "stale": false,
    "local_time": "2026-12-15T15:30",
    "temperature_c": 1.5,
    "weather_code": 3
  }
}
```

Некоректний запит `{"location":{"name":"Львів","latitude":49.842,"longitude":24.032},"purpose":"","wardrobe":[]}` повертає HTTP 422 з `{"code":"invalid_input"}`. Сирі помилки зовнішніх сервісів у відповіді відсутні.
