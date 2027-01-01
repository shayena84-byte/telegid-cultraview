# Проверка на телевизоре · Hardware test plan

[Русский](../README.md) · [English](../README.en.md) · [Compatibility](COMPATIBILITY.md)

## Перед началом / Before you start

Выберите два открытых канала A и B на разных частотах с заполненным расписанием. Запишите исходный канал, громкость и состояние MUTE. Для просмотра программы по таймеру выберите время, когда переключение никому не помешает. Проверьте часы. Не используйте для пробы время уже установленного таймера.

Choose two freely viewable channels A and B on different frequencies, both with listings. Note the original channel, volume and mute state. Check the clock. Choose a test slot that will not disrupt anyone or replace an existing timer.

| Проверка / Test | Действия / Steps | Критерий / Pass condition |
|---|---|---|
| Листание / Browse | Смотрите A, выделите B, подождите 10 с. / Watch A, highlight B, wait 10 s. | Заголовок эфира и звук остаются на A, справа программа B. / A stays on air while B's schedule appears. |
| Текст / Details | →, ↑, ↓ на нескольких фильмах. / Browse a few films. | До пяти строк, стрелки не переключают канал. / Up to five lines; the channel stays put. |
| Назад / Back | Закройте гид с выделенным B. / Close with B highlighted. | По INFO виден A. / INFO still identifies A. |
| OK | Откройте гид, выберите B, OK на текущей передаче. / Confirm a live entry on B. | Сразу видны B и эфир, без вопроса о таймере. / B tunes immediately, with no timer dialog. |
| Отказ / Decline | OK на будущей передаче A, затем Назад. / Select a future show on A and dismiss. | Без метки и без смены B. / No timer badge; B stays tuned. |
| Отмена / Cancel | Подтвердите, вернитесь к той же строке, OK, отмените. / Schedule, revisit, OK, cancel. | Метка появляется и исчезает. / The timer badge appears and disappears. |
| В эфире / Awake | Поставьте задание на A, закройте гид на B, дождитесь начала. / Schedule A, leave B playing. | В начале передачи проверьте номер A через INFO. / Verify A with INFO at the start time. |
| GUIDE | Сравните запуск из приложений и кнопкой GUIDE при включённой службе. / Compare launcher and redirected GUIDE. | Назад возвращает эфир; выключение службы возвращает штатный гид. / Back returns to TV; disabling the service restores stock GUIDE. |

## Ожидание / Standby

1. Поставьте таймер на B, когда включён A. Закройте гид. Выберите передачу с запасом в несколько минут. / Set a timer on B while watching A. Close the guide and leave several minutes before the start.
2. На пульте переведите ТВ в ожидание. До срабатывания не трогайте пульт. Не обесточивайте телевизор. / Enter standby using the remote. Leave the TV plugged in and do not touch the remote until the deadline.
3. Отдельно отметьте время включения экрана, появление Live TV, номер канала по INFO, изображение и звук. / Record screen-on time, Live TV focus, channel number from INFO, picture and sound separately.
4. При наличии ADB сохраните только нужные строки сразу после запуска. Потеря Wi-Fi не доказывает отключение экрана. / Capture relevant logs promptly. Loss of Wi-Fi is not evidence that the panel stayed off.
5. Верните исходный канал. Убедитесь, что тестовое задание больше не ожидает запуска. / Restore the original channel and verify the test alarm is no longer pending.

```sh
adb shell date
adb shell dumpsys alarm
adb shell dumpsys power
adb shell dumpsys window
adb logcat -d -s LocalGuide:I
adb logcat -d -b events -s power_screen_state:I
```

Ищите `local.epg.guide.TUNE`, `WakeScreen`, `timer` и активное окно Live TV. Счётчик старых срабатываний в статистике Android не означает, что таймер активен. Не публикуйте полные дампы.

Look for `local.epg.guide.TUNE`, `WakeScreen`, `timer` and the focused Live TV window. Historical wakeup counts are not pending alarms. Do not post full dumps.

## Результаты 1.3 / Version 1.3 evidence

- Просмотр расписания другого канала без переключения и выбор текущей передачи по OK проверены на тюнере. / Browsing without retuning and selecting a live listing with OK were verified on hardware.
- В работающем Live TV автоматическое переключение с № 129 на № 134 подтвердил отдельный запрос к тюнеру. / A separate tuner query confirmed 129 → 134 with Live TV running.
- В 11:05:01 система зарегистрировала включение экрана, запуск WakeScreen и возврат в Live TV. Подтверждение фактического номера после пробуждения отсутствует. / At 11:05:01 the system recorded screen-on, WakeScreen and return to Live TV. The tuned channel at that instant remains unverified.


## Дополнительная проверка 1.3.1 / Version 1.3.1 follow-up

- После установки обновления с той же подписью проверьте будущие таймеры и отмену после перезагрузки; используйте только специально выбранный тестовый таймер. / Check a future timer and cancellation across an in-place update and reboot; use a dedicated test slot.
- Проверка DVB-T2: на ТВ с уже настроенным эфирным тюнером выберите каналы A/B из разных мультиплексов, у которых есть EPG в штатном гиде. Смотрите A, выделите B минимум на 10 секунд, проверьте расписание B без смены картинки/звука; Назад + INFO должен показать A; OK на текущей передаче B + INFO, изображение и звук должны подтвердить B. Если штатный гид не получает расписание B, результат проверки EPG не определён. Не перенастраивайте действующий набор каналов только ради пробы. / On an existing scanned DVB-T2 lineup, use A/B from different multiplexes with EPG in the stock guide. Confirm browse-without-tuning, Back/INFO and deliberate OK/INFO tuning separately; missing stock EPG makes the EPG test inconclusive. Do not rescan just for this test.
- Для пробуждения повторите сценарий Standby и отметьте экран, активность Live TV, номер по INFO, картинку и звук отдельно. Запись `tunerReadback=true` означает только ответ API тюнера, а не доказательство изображения. / Record panel wake, Live TV focus, INFO channel, picture and sound separately; `tunerReadback=true` reports tuner API readback only.
- Эти испытания ещё не проведены на 1.3.1; результаты 1.3 выше не переносятся автоматически. / The 1.3.1 hardware follow-up is not yet verified.
