# MealFit

Android-приложение для учебного курса: подбирает блюда по продуктам, бюджету и локации, считает КБЖУ и работает офлайн.

Полный план развития: `/home/oleg/.opencode/plan/mealfit-plan.md`.

## Стек

- Kotlin 2.3.21, Compose (BOM 2026.05.01), Material 3
- Navigation Compose (type-safe routes)
- Retrofit 3 + kotlinx.serialization
- Room 2.8 + KSP, offline-first (сеть → Room → UI)
- Coil 3 для картинок
- minSdk 26, targetSdk 36, AGP 8.13.2, Gradle 8.14.3

## Структура

```
app/src/main/java/com/mealfit/
  data/network      Retrofit API, DTO, маппер, единая модель ошибок (Outcome/DataError)
  data/local        Room: сущности, DAO, relation, мапперы
  data/repository   RecipeRepository (offline-first)
  domain/model      доменные Recipe / RecipeIngredient
  di                AppContainer (ручной DI)
  ui/               Compose: тема, навигация, экраны по фичам
  ui/screens/*      ViewModel + Screen на каждую фичу
```

## Сборка

```bash
export ANDROID_HOME=$HOME/android-sdk
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

APK: `app/build/outputs/apk/debug/app-debug.apk`

Ключ TheMealDB лежит в `local.properties` (`MEALDB_API_KEY=1` — публичный тестовый). Для релиза получите свой бесплатный ключ на themealdb.com.

## Запуск на телефоне из WSL

USB-устройства в WSL не видны напрямую. Два рабочих пути:

1. **Wireless debugging (проще).** На телефоне: «Параметры разработчика» → «Отладка по Wi-Fi» → «Подключить устройство с кодом». В WSL:
   ```bash
   adb pair <IP_ТЕЛЕФОНА>:<pair-порт>
   adb connect <IP_ТЕЛЕФОНА>:<connect-порт>
   adb devices
   ```
   Телефон и Windows должны быть в одной сети; WSL2 обычно достаёт LAN-адреса.
2. **usbipd-win.** На Windows: `usbipd list`, `usbipd bind --busid <id>`, `usbipd attach --wsl --busid <id>`, затем `adb devices` в WSL.

Установка:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.mealfit.debug/com.mealfit.MainActivity
```

## Локализация

- `values/` — английский (default), `values-ru/` — русский.
- Язык следует системному; список языков объявлен в `res/xml/locales_config.xml`.
- Все строки только в ресурсах, плюрализация через `<plurals>` (в русском три формы).
- Язык из ресурсов используется и для ответов ИИ-шефа.

## Что уже работает

- Скелет Compose-приложения с нижней навигацией и русской локализацией.
- Каталог TheMealDB: загрузка, кэш в Room, поиск с debounce, офлайн-просмотр сохранённого, обработка сетевых ошибок с retry.
- Юнит-тесты маппера и репозитория (MockWebServer + fake DAO).

## Дальше по плану

Пантовая кладовая → движок ранжирования → рецепт и КБЖУ → локация/валюты → план на неделю → локальные модели (FunctionGemma / EmbeddingGemma / Qwen3-0.6B).
