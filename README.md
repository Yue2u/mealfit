# MealFit

Android-приложение для учебного курса: подбирает блюда по продуктам, бюджету и локации, считает КБЖУ и работает офлайн.

Полный план развития: `/home/oleg/.opencode/plan/mealfit-plan.md`.

## Стек

- Kotlin 2.3.21, Compose (BOM 2026.05.01), Material 3
- Navigation Compose (type-safe routes)
- Retrofit 3 + kotlinx.serialization
- Room 2.8 + KSP, offline-first (сеть → Room → UI)
- DataStore Preferences для региона и города
- MediaPipe GenAI 0.10.35 + Qwen2.5-0.5B Instruct (`.task`, 547 МБ) для локального шефа
- Coil 3 для картинок
- minSdk 26, targetSdk 36, AGP 8.13.2, Gradle 8.14.3

## Структура

```
app/src/main/java/com/mealfit/
  data/network      Retrofit API, DTO, маппер, единая модель ошибок (Outcome/DataError)
  data/local        Room: сущности, DAO, relation, мапперы
  data/repository   RecipeRepository (offline-first)
  data/nutrition    загрузка бандла КБЖУ
  data/pricing      загрузка бандла цен
  data/location     регионы, цены по региону, геолокация
  data/settings     DataStore: выбранный регион и город
  data/ai           ModelManager (скачивание весов) и LocalChefEngine (MediaPipe)
  domain/model      доменные Recipe / RecipeIngredient
  domain/matching   матчер продуктов и движок ранжирования
  domain/nutrition  парсер мер и калькулятор КБЖУ
  domain/pricing    таблица цен и стоимость порции
  domain/location   регион, валюта, каталог регионов
  domain/planning   недельный план и бюджет
  domain/search     NL-роутер фильтров (кухня/диета/цена)
  domain/ai         промпт, эвристический офлайн-шеф, состояние модели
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

   **Важно (проверено на этой машине):** WSL не может достучаться до телефона напрямую — Windows в сети `192.168.100.x`, телефон в `192.168.1.x`, маршрут идёт через VPN/TUN. Поэтому используем adb-сервер на Windows:
   ```bash
   # один раз (и после перезагрузки): поднять сервер на Windows
   powershell.exe -NoProfile -Command "& 'C:\Users\belol\AppData\Local\Android\Sdk\platform-tools\adb.exe' -a server nodaemon"

   # в каждом новом терминале WSL
   source scripts/wsl-adb-env.sh

   adb pair 192.168.1.101:<pair-порт>       # код покажет телефон
   adb connect 192.168.1.101:<connect-порт>
   adb devices
   ```
   Порты пары и подключения разные и меняются при каждом включении «Отладки по Wi-Fi». `scripts/wsl-adb-env.sh` выставляет `ADB_SERVER_SOCKET` на `172.18.208.1:5037`, поэтому `./gradlew installDebug` тоже пойдёт через Windows-сервер.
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

## Тесты и эмулятор в WSL

```bash
./gradlew testDebugUnitTest   # 72 юнит-теста: маппер, репозитории, матчер, КБЖУ, цены, регионы, план, NL-фильтры
```

Эмулятор в WSL требует доступа к `/dev/kvm`. Если пользователь добавлен в группу `kvm` только что, текущая сессия группы не видит — запускайте через `newgrp`:

```bash
echo 'export ANDROID_HOME=$HOME/android-sdk; exec $ANDROID_HOME/emulator/emulator -avd mealfit_test -no-window -no-audio -gpu swiftshader_indirect' | newgrp kvm
```

## Что уже работает

- Скелет Compose-приложения с нижней навигацией, тёмной/светлой темой и русской локализацией (проверено на эмуляторе: EN и RU, включая русские плюралы).
- Каталог TheMealDB: загрузка всего каталога при первом запуске, кэш в Room, поиск с debounce, офлайн-просмотр сохранённого, баннер ошибки с retry.
- Кладовая: добавление продуктов с нормализацией имени (регистр/пробелы), защита от дублей, удаление чипсом, счётчик с плюралами, миграция БД 1→2.
- Ранжирование блюд по кладовой: нормализация продуктов, плюралы, синонимы, учёт уточнений («chicken breast» = «chicken»), фильтр «Только из кладовой», строки «Есть 4 из 5» и «Купить 2 ингредиента».
- Экран рецепта: have/buy ингредиенты, шаги, КБЖУ на порцию из бандла `assets/nutrition.json` с парсером мер («400g», «3/4 cup», «2 tbs», «1 onion», «Handful»).
- Список покупок: добавление недостающих ингредиентов из рецепта одной кнопкой, дедупликация, чекбоксы, «убрать отмеченные», миграция БД 2→3.
- Цены и бюджет: бандл `assets/prices.json` (68 продуктов, USD за кг), стоимость порции на экране рецепта, поле бюджета на порцию в подборе, фильтр и сортировка по цене при равном покрытии.
- Регионы и валюты: `assets/regions.json` (US/USD, EU/EUR, UK/GBP, RU/RUB), офлайн-курс и ценовой уровень, пересчёт всей таблицы цен; валюта зависит от региона, а не от языка UI; деньги форматируются `NumberFormat` под системную локаль.
- Профиль: выбор региона и города, определение региона по грубой геолокации через `Geocoder` с откатом на ручной выбор при отказе в разрешении; выбор хранится в DataStore.
- План на неделю: 7 дней × 3 приёма пищи, жадный подбор из блюд с известной ценой, докупка покрытия кладовой на остаток бюджета, сумма недели против бюджета, ккал в день, кнопка «пересобрать»; недельный бюджет хранится в DataStore и задаётся в валюте региона.
- Локальный шеф: экран чата на рецепте, детерминированный офлайн-ответ по КБЖУ/цене/заменам без модели и Qwen2.5-0.5B Instruct через MediaPipe GenAI, когда веса скачаны (547 МБ, `filesDir`, не в APK). Проверено на POCO F7 Ultra: модель отвечает офлайн.
- NL-фильтры: «vegetarian», «cheap Italian under 2», «веганский японский суп до 500» разбираются в кухню/диету/цену без модели и применяются к каталогу.
- 72 юнит-теста: маппер, репозитории каталога/кладовой/покупок, матчер ингредиентов, движок ранжирования с бюджетом, парсер мер, калькуляторы КБЖУ и стоимости, региональные цены, форматирование денег, недельный планировщик, NL-роутер и офлайн-шеф.

## Локальная модель: почему MediaPipe, а не LiteRT-LM

LiteRT-LM 0.18+ несёт Kotlin 2.4 metadata и требует Kotlin 2.4, а проект собран на Kotlin 2.3.21/AGP 8.13. Поэтому шеф работает через MediaPipe GenAI 0.10.35 (`maintenance-only`) с `.task`-моделью Qwen2.5-0.5B Instruct (Apache-2.0, без gating). Модель скачивается по кнопке, проверяется по размеру, лежит в `filesDir/models` и удаляется из профиля. Ответ приходит целиком: async-путь MediaPipe на рабочем потоке зависает, синхронный `generateResponse` стабилен.

На POCO F7 Ultra проверено: локальный инференс работает, но 0.5B путает цифры в длинном ответе. Для качества нужен апгрейд до Qwen2.5-1.5B (`.task`) или переход на Gemma 4 E2B / Qwen3.5 через LiteRT-LM после поднятия Kotlin.

## Дальше по плану

Более сильная локальная модель (Qwen2.5-1.5B или LiteRT-LM после апгрейда Kotlin), FunctionGemma-роутер и EmbeddingGemma-матчинг, визуальный полишинг UI.
