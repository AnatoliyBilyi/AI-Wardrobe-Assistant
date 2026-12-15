# AI Wardrobe Assistant

Навчальний Android-проєкт у галузі «Торгівля», напрям «Одяг і мода». За концепцією користувач додає речі з власного гардероба, обирає місто та мету виходу й отримує рекомендацію комплекту з урахуванням погоди. План охоплює лабораторні роботи №1–7.

У ЛР1 підготовлено мінімальний стартовий екран з назвою **AI Wardrobe Assistant** і текстом **Hello World!**. Гардероб, прогноз і підбір комплекту заплановані для наступних лабораторних.

## Локальний запуск

Відкрий корінь проєкту в Android Studio. Використай JDK 25 для Gradle та встанови Android SDK Platform 37. Запусти віртуальний пристрій через Device Manager або під'єднай фізичний Android-пристрій. Для запуску вибери модуль `app` і натисни Run.

```powershell
.\gradlew.bat :app:assembleDebug
```

APK після збірки доступний у `app/build/outputs/apk/debug/app-debug.apk`. Стан перевірок і докази наведено в журналі ЛР1. [Журнал ЛР1](docs/impl/ЛР1/changelog.md)

- [Огляд і межі](docs/project/project-overview.md)
- [Вимоги та джерела](docs/project/requirements.md)
- [Проєктна архітектура](docs/architecture/architecture.md)
- [План ЛР1–7](docs/impl/plan.md)
- [Карта документації](docs/README.md) та [правила Codex](AGENTS.md)
