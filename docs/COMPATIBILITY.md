# Совместимость Topdevice и Cultraview · Compatibility

[Русский](../README.md) · [English](../README.en.md) · [Отчёты / Reports](https://github.com/shayena84-byte/telegid-cultraview/issues/new/choose)

## Что именно проверять

**Topdevice** — марка телевизора. **Cultraview** — часть его программной платформы: библиотека тюнера, штатный просмотр и экран электронного гида. В названиях Android используется написание `cultraview`. Надпись «Android 11» не говорит о том, какие системные библиотеки добавил производитель.

На **Topdevice TDTV65BS05U_BK** проверяли встроенный кабельный тюнер. У телевизора может быть другое торговое название на наклейке, чем в Android. Для сопоставления укажите оба, если они расходятся. Не публикуйте серийный номер. [Руководство Topdevice, линейка WildRed UHD](https://files.topdevice.ru/Topdevice_WildRed_Smart_UHD_User_Manual_%28ULTRA%29.pdf) помогает найти меню телевизора. Упоминание модели в общей инструкции не подтверждает работу APK.

| Проверка / Check | Ожидаемый результат / Expected result |
|---|---|
| Установка / Installation | Android API ≥ 26; `adb shell pm list libraries` lists **android.cultraview.tv** |
| Тюнер / Tuner | `adb shell pm path com.cultraview.livetv` returns a path. The internal tuner has a scanned channel list and working Live TV |
| Расписание / Listings | Manufacturer API provides a channel object, programme start/end times and event text |
| Штатный GUIDE / Stock shortcut | `com.cultraview.setting.EpgActivity` opens on GUIDE, followed by `com.cultraview.livetv.MainActivity` on Back |
| Пробуждение / Wake | Android delivers an alarm in standby, starts an activity and restores the video path. Check screen, audio and channel independently |

Не устанавливайте чужие системные APK для прохождения этой проверки. Если класс отсутствует, нужен адаптер для конкретной платформы. Если список каналов есть, а служба GUIDE не работает, приложение всё равно можно запускать из меню. У разных прошивок могут различаться только отдельные функции.

## How to report a different TV

Topdevice is the television brand. Cultraview is the firmware integration, including the tuner API, Live TV and the original guide. The cable tuner on **Topdevice TDTV65BS05U_BK** is the tested configuration. A different model in the [same family manual](https://files.topdevice.ru/Topdevice_WildRed_Smart_UHD_User_Manual_%28ULTRA%29.pdf) is not evidence of compatibility.

1. Compare the model label and the Android model string. Report differences without publishing the serial number.
2. Check the table above and try opening the app normally. A launcher shortcut cannot provide a missing tuner library.
3. Test a channel on a different frequency. Some networks broadcast EPG data only for the current multiplex. An empty schedule can coexist with a working tuner.
4. Check browsing, OK, Back, future timers, GUIDE and wake individually. Report partial results, including any source changes needed on wake. An app that installs is not necessarily a working guide.
5. If the firmware lacks the library, port the adapter against a documented TV interface. Do not transplant system apps or vendor JARs from another TV.

### Диагностика / Diagnostics

```sh
adb shell getprop ro.product.model
adb shell getprop ro.build.version.release
adb shell getprop ro.build.display.id
adb shell pm list libraries
adb shell pm path com.cultraview.livetv
adb shell pm path com.cultraview.setting
adb shell dumpsys package local.epg.guide
adb shell dumpsys window
adb logcat -d -s LocalGuide:I
```

Показывайте только отдельные строки с ошибкой или названием активного окна. Уберите серийные номера, IP, MAC, учётные записи и историю просмотра. Если ADB вам не нужен, можно просто заполнить [анкету совместимости](https://github.com/shayena84-byte/telegid-cultraview/issues/new/choose) по меню телевизора.

Share only individual relevant lines. Redact serials, IPs, MACs, accounts and viewing history. You can also fill in the [device report](https://github.com/shayena84-byte/telegid-cultraview/issues/new/choose) from the settings screen without ADB.
