# AI Wardrobe Assistant

У збірці ЛР7 Android показує час і джерело погоди, розрізняє тривале очікування готовності сервера й відображає обмеження робочого комплекту. [Синтетичні контрольні кейси та результати ЛР7](backend/evaluation/lr7/cases-and-results.json) · [План і статус перевірок](docs/impl/ЛР7/plan.md)

На публічному Render перевірено нову схему ЛР7, пошук Миколаєва Львівської області, погоду WeatherAPI.com та живий підбір через Groq. [Результат перевірки Render](backend/evaluation/lr7/render-smoke.json) · [Коміт коду v1.4.0](https://github.com/AnatoliyBilyi/AI-Wardrobe-Assistant/commit/cdacaf18eeab8873fbcd4d606a790978c9cf574c)

Фінальна версія — **v1.4.0 (6)**. Підписаний APK встановлено в окремому Android 15, його SHA-256 підтверджено після завантаження з GitHub. Офлайн та відновлення з’єднання саме в Release залишилися непідтвердженими через збій емулятора. [GitHub Release](https://github.com/AnatoliyBilyi/AI-Wardrobe-Assistant/releases/tag/v1.4.0) · [Завантажити APK](https://github.com/AnatoliyBilyi/AI-Wardrobe-Assistant/releases/download/v1.4.0/app-release.apk)

Навчальний Android-проєкт у галузі «Торгівля», напрям «Одяг і мода». Застосунок дає змогу зберігати власні речі, обрати місто й мету виходу та запросити комплект із наявного гардероба. FastAPI шукає міста через Open-Meteo, отримує поточну погоду від WeatherAPI.com, передає контекст у Groq й перевіряє повернуті ID. У ЛР3 з готового комплекту можна виключити одну річ під час повторного підбору.

FastAPI перевіряє комплект за поточною і відчутною температурою, вітром та опадами WeatherAPI.com. Якщо можна покращити підбір, сервер замінює речі на доречніші з гардероба, враховуючи виключену річ. Android показує, чого бракує для захисту від холоду, спеки, дощу або вітру, і зберігає попередження разом із комплектом. Оцінка спирається на рівні утеплення й описи речей.

У версії 1.3.0 FastAPI та Groq додатково враховують погодинні показники на дві години вперед. Android показує прогнозні зміни або повідомлення про підбір за поточною погодою. Парне порівняння використовує п’ять нових синтетичних входів ЛР6, погоджених користувачем. Повні історичні входи ЛР4 не відновлено, погодження викладача не отримували. [План ЛР6](docs/impl/ЛР6/plan.md) · [Контрольні входи, результати і відтворення](backend/evaluation/lr6/README.md)

Після деплою ЛР6 публічний Render підтвердив живий підбір через Groq з погодинним прогнозом WeatherAPI.com. [Звіт ЛР6](docs/reports/ЛР6/Звіт_ЛР6_AI_Wardrobe_Assistant.docx) · [Реліз і підписаний APK v1.3.0](https://github.com/AnatoliyBilyi/AI-Wardrobe-Assistant/releases/tag/v1.3.0)

Версія Android 1.2.1 підтримує WeatherAPI.com і читання записів історії з Open-Meteo. Release використовує FastAPI на Render через HTTPS. Публічну доступність живого підбору слід перевіряти окремо від `/health`. [Зміни й межі перевірки](docs/impl/changelog.md)

## Локальний backend

Використай Python 3.14.7, як і в конфігурації Render. Виконай команди з кореня проєкту у PowerShell. Якщо `backend/.env` уже є, команди збережуть його. У новій копії заповни `GROQ_API_KEY` та `WEATHER_API_KEY` у локальному `backend/.env`.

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

Android за замовчуванням використовує `https://ai-wardrobe-assistant-fi8y.onrender.com/`. Перевірити сервіс можна через [health check](https://ai-wardrobe-assistant-fi8y.onrender.com/health) або [Swagger UI](https://ai-wardrobe-assistant-fi8y.onrender.com/docs).

Для відтворення розгортання відкрий Render Dashboard → **New → Web Service**, підключи `AnatoliyBilyi/AI-Wardrobe-Assistant` і обери гілку `main`. [FastAPI на Render](https://render.com/docs/deploy-fastapi)

| Налаштування | Значення |
| --- | --- |
| Language | Python 3 |
| Root Directory | Порожнє поле, щоб команди виконувались із кореня репозиторію |
| Instance Type | Free, якщо доступний у твоєму акаунті |
| Build Command | `python -m pip install -r backend/requirements.txt` |
| Start Command | `python -m uvicorn backend.main:app --host 0.0.0.0 --port $PORT` |
| Health Check Path | `/health` |
| Environment Variables | `PYTHON_VERSION=3.14.7` і приватні `GROQ_API_KEY` та `WEATHER_API_KEY` |

`$PORT` надає Render. Введи ключі Groq і WeatherAPI.com безпосередньо в Environment Variables сервісу. Для ручного керування наступними оновленнями встанови Auto-Deploy у `Off`. [Порт вебсервісу](https://render.com/docs/web-services#port-binding) · [Версія Python](https://render.com/docs/python-version) · [Secrets](https://render.com/docs/configure-environment-variables) · [Health Checks](https://render.com/docs/health-checks)

Після статусу Live відкрий `/health` і `/docs` за HTTPS-адресою сервісу. `/health` має повернути HTTP 200 і `{"status":"ok"}`. Це перевірка процесу FastAPI. Реальні виклики перевір окремо через пошук міста, поточну погоду WeatherAPI.com та підбір із синтетичним гардеробом. Якщо Groq поверне 401, сервер запише HTTP-статус у журнал, а API поверне `503 ai_unavailable`. Перевір `GROQ_API_KEY` у Render, не публікуючи значення. [HTTP-контракт](docs/architecture/api-contract.md)

Після деплою v1.2.1 на Render 18.12.2026 перевірено `/health`, оновлену схему `/openapi.json`, пошук Львова через Open-Meteo та поточну погоду WeatherAPI.com. У шести живих підборах через Groq API повертав тільки ID із переданого гардероба й попереджав про холод або перегрів, коли доречних речей бракувало. Публічна схема містить `Comfort`, `feels_like_c`, `wind_kph` і `precip_mm`. SHA активного деплою можна звірити в Render Dashboard. [Результати перевірки](docs/impl/changelog.md#2026-12-18--перевірка-render-після-деплою-v121) · [Ручний деплой у Render](https://render.com/docs/deploys#manual-deploys)

Якщо `/weather` повертає `503 weather_unavailable`, перевір наявність `WEATHER_API_KEY` у Render і записи з `operation=current` (поточна погода) або `operation=hourly_forecast` (прогноз). FastAPI зберігає поточні дані за координатами в пам’яті на 15 хвилин і об’єднує одночасні запити. Після HTTP 429 витримує `Retry-After` або 5 хвилин без заголовка. За тимчасової відмови може повернути дані віком менш як 30 хвилин із позначкою «з кешу». У журналі є статус, етап, тип помилки й час. Ключі, URL з параметрами та тіла відповідей залишаються поза журналом.

Команди серверних тестів і живої перевірки зібрано в [інструкції з тестування](docs/testing/testing.md#відтворення-лр2).

Swagger UI й API використовують той самий origin. Android звертається до backend через Retrofit/OkHttp. Для цих клієнтів окремий дозвіл CORS не потрібен. [CORS у FastAPI](https://fastapi.tiangolo.com/tutorial/cors/)

Для запуску з чинним Render збери APK, встанови його на телефон і відкрий застосунок. Телефону потрібен доступ до інтернету.

```powershell
.\gradlew.bat :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.example.anatolii/.MainActivity
```

## Android

Відкрий корінь в Android Studio. Використай JDK 25 для Gradle та Android SDK Platform 37. APK з’являється в `app/build/outputs/apk/debug/app-debug.apk`. Адресу можна перевизначити параметром `-PWARDROBE_BACKEND_URL` або однойменною змінною середовища.

Для локальної розробки запусти FastAPI за інструкцією вище та збери Debug із локальною адресою. Якщо під’єднано кілька пристроїв, вибери телефон через `adb -s <serial>`. Якщо встановлений Debug уже використовує локальну адресу, перевір `/health` на ПК та `adb reverse --list`. Порт в адресі збірки, у команді Uvicorn і в USB-перенаправленні має збігатися. Після втрати USB-маршруту віднови його через `adb reverse` без перевстановлення APK.

```powershell
adb devices -l
adb reverse tcp:8000 tcp:8000
.\gradlew.bat '-PWARDROBE_BACKEND_URL=http://127.0.0.1:8000/' :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.example.anatolii/.MainActivity
```

З емулятором можна також використати `adb reverse` або зібрати Debug з параметром `-PWARDROBE_BACKEND_URL=http://10.0.2.2:8000/`. Альтернатива для довіреної локальної мережі — bind Uvicorn на `0.0.0.0` і передача LAN-адреси комп’ютера в `WARDROBE_BACKEND_URL`. Для Release адреса задається через HTTPS. HTTP дозволений лише в Debug. Дозвіл Android — `INTERNET`. Місто вводиться вручну. [Мережа емулятора](https://developer.android.com/studio/run/emulator-networking)

Кнопка **«З каталогу»** відкриває 120 українських шаблонів у шести категоріях з емодзі. Шаблон можна знайти за назвою, кольором чи стилем і змінити у формі перед збереженням. Кнопка **«Додати річ»** відкриває порожню форму для власної речі. Новий гардероб містить 18 демонстраційних речей із позначкою **«Приклад»**. Їх можна редагувати й видаляти. Приклади додаються один раз під час створення бази. Наявні гардероби зберігають свій склад.

Картка показує назву речі й окремі поля «Категорія», «Колір», «Теплота», «Сезон» і «Призначення». Явно вказані сезони виділяються зі збереженого опису. Якщо даних немає, картка показує «Не вказано».

У розділі «Підбір одягу» знайди місто, обери збіг і мету, тоді натисни «Підібрати образ». Для підбору можна використовувати власні й демонстраційні речі. У результаті буде поточна погода й назви рекомендованих речей або повідомлення про відсутність придатного комплекту.

Під полем міста зберігаються три останні вибрані результати пошуку. Натискання повторно вибирає місто, а «Очистити» прибирає лише ці записи. Для мети **«Інше»** введи короткий опис події, наприклад «камерний концерт просто неба». Якщо застосунок не може визначити мету, він попросить її уточнити.

У вихідному коді ЛР7 екран результату містить комплект і пояснення. Виключення речі залишається сумісним із ЛР3 через `excluded_item_id` у `POST /recommendations`; річ залишається в гардеробі. [Перевірки ЛР3](docs/testing/testing.md#перевірка-лр3)

Перемикайся між гардеробом і підбором свайпом або вкладками. Кнопка **«Історія»** у верхній панелі відкриває комплекти від найновішого до найстарішого. Іконка поруч відкриває налаштування теми й діагностику FastAPI. У деталях історії видно дату, місто, мету, погоду, речі та пояснення. Історія доступна без мережі та після перезапуску. Очищення історії й видалення окремого запису потребують підтвердження. Дані гардероба зберігаються окремо.

У Real клієнт перевіряє `/health` перед першим пошуком або завантаженням погоди й перед підбором. Під час тривалого очікування готовності з’являється повідомлення про запуск сервера, під час швидкого запиту діє звичайна індикація. Для читання діє обмежений повтор. POST підбору автоматично повторюється лише після помилки встановлення з’єднання до відправлення. Екран погоди показує джерело й час оновлення, а за наявності часового поясу — його назву. Старі записи історії залишаються доступними. [Перевірки ЛР7](docs/testing/testing.md#функціональні-сценарії-лр7)

Історія використовує наявну `wardrobe.db`. Міграція до версії 2 зберігає гардероб. До історії потрапляє один знімок на успішний запит із валідним комплектом. Якщо записати його не вдалося, отриманий комплект залишається на екрані з повідомленням про помилку збереження. [Перевірки ЛР4](docs/testing/testing.md#перевірка-лр4)

## ЛР5. Android-підбір у Debug

Варіант А (Mobile Architecture) охоплює сценарій отримання рекомендації. Типовий Debug використовує Real через Retrofit. Для офлайн-демонстрації з синтетичною погодою й передбачуваним комплектом зберіть Debug Fake.

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat '-PWARDROBE_RECOMMENDATION_MODE=fake' :app:assembleDebug
```

Вибір режиму діє на час збірки. У Fake введіть «Львів» або `Lviv` і виберіть знайдене місто. Для контрольованої помилки знайдіть «Тестова помилка». Fake використовує наявні речі й пропускає запис синтетичних комплектів в історію. Release використовує Real. [Перевірки ЛР5](docs/testing/testing.md#перевірка-лр5) · [Підсумок ЛР5](docs/impl/ЛР5/changelog.md)

- [HTTP-контракт і приклади](docs/architecture/api-contract.md)
- [Архітектура](docs/architecture/architecture.md) · [Межі](docs/project/known-limitations.md)
- [Перевірки](docs/testing/testing.md) · [Фактичні результати ЛР2](docs/impl/ЛР2/changelog.md)
- [План ЛР1–7](docs/impl/plan.md) · [Карта документації](docs/README.md) · [Правила Codex](AGENTS.md)
