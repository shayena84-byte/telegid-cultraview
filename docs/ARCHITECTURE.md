# Как работает гид · Architecture

[Русский](../README.md) · [English](../README.en.md) · [Build](BUILD.md)

## Главный принцип / Design invariant

Просмотр сетки меняет только выделение. Номер в строке «В эфире» и ▶ относятся к реальному каналу при открытии. Состояние чтения хранится отдельно. Единственная точка выбора канала в коде — `Guide.tune`: её вызывают явное подтверждение просмотра и сработавший таймер. Тестировать навигацию следует на каналах с разными частотами.

Browsing changes focus independently of the tuned channel. The header and ▶ reflect the channel when the guide opens. Only explicit confirmation to watch or a previously confirmed alarm should reach `Guide.tune`. Test this invariant with different frequencies, not just neighbouring services in one multiplex.

```mermaid
flowchart TD
    A[Apps / GUIDE] --> B[Guide]
    B --> C[Read tuned channel and channel list]
    C --> D[Browse listings]
    D -->|Arrows| D
    D -->|Back| E[Close without tuning]
    D -->|OK on channel or live item| F[Guide.tune]
    D -->|OK on future listing| G{Confirm timer?}
    G -->|No| D
    G -->|Yes| H[ProgramAlarm]
    H -->|Due while interactive| F
    H -->|Due in standby| I[Request screen wake and resume Live TV]
    I -->|Interactive| F
    F --> J[Verify channel with tuner]
```

## Исходники / Code map

| Файл / File | Задача / Responsibility |
|---|---|
| [Guide.java](../app/src/main/java/local/epg/guide/Guide.java) | Разметка, пульт, фокус, чтение EPG, подтверждение выбора и проверка канала. / Layout, D-pad focus, EPG lookup, confirmation and tuner verification. |
| [GuideShortcut.java](../app/src/main/java/local/epg/guide/GuideShortcut.java) | Переход от штатного EPG через «Назад». / Optional redirection when the vendor EPG opens. |
| [ProgramAlarm.java](../app/src/main/java/local/epg/guide/ProgramAlarm.java) | Установка, замена, отмена, восстановление, пробуждение и переключение. / Alarm lifecycle, wake request and channel selection. |
| [WakeScreen.java](../app/src/main/java/local/epg/guide/WakeScreen.java) | Временное окно с просьбой включить экран. / Brief turn-screen-on activity for standby. |
| [AndroidManifest.xml](../app/src/main/AndroidManifest.xml) · [shortcut.xml](../app/src/main/res/xml/shortcut.xml) | Обязательная библиотека, разрешения, область действия службы. / Required library, permissions and accessibility scope. |

## Данные тюнера / Firmware interface

Класс `android.cultraview.tv.CtvChannel` загружается через Java reflection. Системная библиотека уже находится в прошивке. Сборка обходится без вендорских бинарных файлов. Стандартный каталог Android TV при первоначальной проверке через ADB не вернул расписание. Здесь используется интерфейс производителя.

The app uses Java reflection to call a firmware library at runtime. The standard Android TV catalogue returned no listings for the ADB test, so the guide uses the vendor API. The class must be present even if the APK compiled successfully.

| Вызов / Call | Назначение / Purpose |
|---|---|
| `getInstance()` | Получить клиент тюнера / Obtain the tuner client |
| `getCurrentProgram()` | Прочитать настроенный канал / Read the tuned channel |
| `getProgramList()` | Каналы тюнера / Enumerate scanned services |
| `getProgramEventList(channel, 0)` | Получить доступное расписание выделенного канала / Read listings for the highlighted service |
| `selectProgram(channel)` | Переключить тюнер / Tune the selected service |

**Загрузка.** При движении по каналам гид откладывает запрос примерно на 140 мс. Каждое новое выделение меняет номер запроса. Если старый ответ приходит позднее, гид его отбрасывает. Передачи сортируются по времени начала. Текст собирается из короткого и расширенного описаний. Объём выдачи и доступный период определяет прошивка.

**Loading.** A roughly 140 ms delay coalesces repeated arrow presses. A revision counter discards stale responses, so a late result cannot replace a newer selection. Listings are sorted by start time. Short and extended descriptions are combined when present. The firmware decides the available time horizon. The guide does not fetch missing descriptions from the web.

**Таймеры.** Ключ — время начала в секундах Unix, значение — номер, частота и идентификатор программы. Пересканирование может изменить этот составной ключ. Внутреннее хранилище — SharedPreferences. Один и тот же момент соответствует одному заданию. Закрытие гида не отменяет подтверждённое задание.

**Alarms.** A start timestamp in Unix seconds maps to the channel number, frequency and programme ID. A rescan can invalidate this key. SharedPreferences stores the mapping. A timestamp-specific immutable PendingIntent separates alarms. On normal boot, future alarms are rearmed. A delivered timer is consumed once. Deliveries more than 120 seconds late are skipped. The app does not track future EPG revisions.

**Питание.** Версия 1.3 использует `RTC_WAKEUP` и `setExactAndAllowWhileIdle`. В ожидании приложение запрашивает пробуждение, ненадолго удерживает экран, запускает Live TV и проверяет канал после настройки. `RECEIVE_BOOT_COMPLETED` нужен для восстановления заданий, `WAKE_LOCK` — для пробуждения. Служба GUIDE отвечает за отдельную функцию перенаправления.

**Power.** Version 1.3 uses `RTC_WAKEUP` with `setExactAndAllowWhileIdle`. When the TV is not interactive, a time-limited wake lock and a short-lived activity request screen wake. The app resumes Live TV and checks the selected channel again. Android's interactive state does not prove a picture appeared. Waking the CPU, lighting the panel, tuning and displaying video are four different observations. Background-start and exact-alarm policies vary by firmware.

**Диагностика / Diagnostics.** `LocalGuide` logs channel keys, event counts, timer delivery and tuning. Log messages rotate. Capture only the needed lines promptly. The app has no network permission, embedded EPG backend, bundled station database or recording engine.
