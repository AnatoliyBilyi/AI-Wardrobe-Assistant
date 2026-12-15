# AI Wardrobe Assistant

Навчальний Android-проєкт у галузі «Торгівля», напрям «Одяг і мода». MVP ЛР2 дає змогу зберігати власні речі, обрати місто й мету виходу та запросити один комплект із наявного гардероба. FastAPI отримує погоду від Open-Meteo, передає контекст у Groq й перевіряє повернуті ID.

## Локальний backend

Використай Python 3.14.7, як і в конфігурації Render. Виконай команди з кореня проєкту у PowerShell. Якщо `backend/.env` уже є, команди збережуть його. У новій копії заповни `GROQ_API_KEY` у локальному `backend/.env`.

```powershell
py -3.14 -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r backend\requirements.txt
if (-not (Test-Path -LiteralPath 'backend/.env')) {
    Copy-Item -LiteralPath 'backend/.env.example' -Destination 'backend/.env'
}
.\.venv\Scripts\python.exe -m uvicorn backend.main:app --host 127.0.0.1 --port 8000
```

Swagger UI відкривається за `http://127.0.0.1:8000/docs`. `GET /health` перевіряє доступність FastAPI. Мережеві URL і модель можна перевизначити змінними з `backend/.env.example`. Змінні процесу мають пріоритет над локальним файлом.

## Render Web Service

Після погодженої публікації backend у `main` відкрий Render Dashboard → **New → Web Service**. Підключи репозиторій `AnatoliyBilyi/AI-Wardrobe-Assistant` і обери гілку `main`. Задай параметри вручну. [FastAPI на Render](https://render.com/docs/deploy-fastapi)

| Налаштування | Значення |
| --- | --- |
| Language | Python 3 |
| Root Directory | Порожнє поле, щоб команди виконувались із кореня репозиторію |
| Instance Type | Free, якщо доступний у твоєму акаунті |
| Build Command | `python -m pip install -r backend/requirements.txt` |
| Start Command | `python -m uvicorn backend.main:app --host 0.0.0.0 --port $PORT` |
| Health Check Path | `/health` |
| Environment Variables | `PYTHON_VERSION=3.14.7` і приватний `GROQ_API_KEY` |

`$PORT` надає Render. Введи ключ Groq безпосередньо в Environment Variables сервісу. Для ручного керування наступними оновленнями встанови Auto-Deploy у `Off`. [Порт вебсервісу](https://render.com/docs/web-services#port-binding) · [Версія Python](https://render.com/docs/python-version) · [Secrets](https://render.com/docs/configure-environment-variables) · [Health Checks](https://render.com/docs/health-checks)

Після статусу Live відкрий `/health` і `/docs` за HTTPS-адресою сервісу. `/health` має повернути HTTP 200 і `{"status":"ok"}`. Це перевірка процесу FastAPI. Реальні виклики перевір окремо через пошук міста, прогноз Open-Meteo та підбір із синтетичним гардеробом. Якщо Groq поверне 401, сервер запише HTTP-статус у журнал, а API поверне `503 ai_unavailable`. Перевір `GROQ_API_KEY` у Render, не публікуючи значення. [HTTP-контракт](docs/architecture/api-contract.md)

Команди серверних тестів і живої перевірки зібрано в [інструкції з тестування](docs/testing/testing.md#відтворення-лр2).

Swagger UI й API використовують той самий origin. Android звертається до backend через Retrofit/OkHttp. Для цих клієнтів окремий дозвіл CORS не потрібен. [CORS у FastAPI](https://fastapi.tiangolo.com/tutorial/cors/)

Для збірки на телефон заміни приклад адреси на HTTPS URL свого сервісу та встанови APK.

```powershell
.\gradlew.bat '-PWARDROBE_BACKEND_URL=https://your-service.onrender.com/' :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Android

Відкрий корінь в Android Studio. Використай JDK 25 для Gradle та Android SDK Platform 37. Збірка Debug за замовчуванням використовує `http://127.0.0.1:8000/` на пристрої. APK з’являється в `app/build/outputs/apk/debug/app-debug.apk`.

Для фізичного пристрою з USB debugging запусти backend як вище та виконай у другому PowerShell. Якщо під’єднано кілька пристроїв, вибери телефон через `adb -s <serial>`.

```powershell
adb devices -l
adb reverse tcp:8000 tcp:8000
.\gradlew.bat :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.example.anatolii/.MainActivity
```

З емулятором можна також використати `adb reverse` або зібрати Debug з параметром `-PWARDROBE_BACKEND_URL=http://10.0.2.2:8000/`. Альтернатива для довіреної локальної мережі — bind Uvicorn на `0.0.0.0` і передача LAN-адреси комп’ютера в `WARDROBE_BACKEND_URL`. Для Release адреса задається через HTTPS. HTTP дозволений лише в Debug. Дозвіл Android — `INTERNET`. Місто вводиться вручну. [Мережа емулятора](https://developer.android.com/studio/run/emulator-networking)

Додай верх, низ, взуття й за потреби верхній одяг. У розділі «Підбір образу» знайди місто, обери збіг і мету, тоді натисни «Підібрати образ». У результаті буде поточна погода й назви рекомендованих речей або повідомлення про відсутність придатного комплекту.

- [HTTP-контракт і приклади](docs/architecture/api-contract.md)
- [Архітектура](docs/architecture/architecture.md) · [Межі](docs/project/known-limitations.md)
- [Перевірки](docs/testing/testing.md) · [Фактичні результати ЛР2](docs/impl/ЛР2/changelog.md)
- [План ЛР1–7](docs/impl/plan.md) · [Карта документації](docs/README.md) · [Правила Codex](AGENTS.md)
