# Участие · Contributing

[Русский](README.md) · [English](README.en.md)

Самая полезная помощь — проверить, остаётся ли прежний канал в эфире на другой прошивке. Откройте [Issues](https://github.com/shayena84-byte/telegid-cultraview/issues/new/choose), укажите модель, версию прошивки, источник сигнала и **две разные вещи**: какой канал выделен и какой действительно показывает телевизор. Подойдёт и частичный результат. Перед изменением кода сравните [интерфейс прошивки](docs/ARCHITECTURE.md) и [план тестов](docs/TESTING.md).

1. Соберите локальный APK по [инструкции](docs/BUILD.md). Новый тестовый ключ несовместим с подписью установленного релиза.
2. Отделяйте чтение расписания от переключения. Не вызывайте выбор канала из обработки стрелок или загрузки событий.
3. Укажите, что проверили на настоящем телевизоре и что только собрали. Для новой модели приложите результаты по кнопкам, тюнеру и таймерам.
4. Не публикуйте прошивки, системные библиотеки, ключи, адреса устройств и полные журналы. Для изменений интерфейса используйте вымышленные названия и собственные изображения.
5. Обновляйте оба руководства при изменении управления. Отправляйте по одной исправляемой проблеме на запрос изменений.

## English

A useful contribution is a report from another firmware. Open [Issues](https://github.com/shayena84-byte/telegid-cultraview/issues/new/choose) and distinguish the highlighted channel from the actual tuned service. Include model, firmware and tuner source. Partial results are welcome.

1. [Build locally](docs/BUILD.md) and read the [architecture](docs/ARCHITECTURE.md). A local debug key will not update the published APK.
2. Keep schedule reads separate from tuning. Do not select a channel during navigation or asynchronous listing loads.
3. Include the [test cases](docs/TESTING.md) you actually ran, and separate compilation from TV results.
4. Exclude firmware, vendor libraries, signing material, device identifiers, full logs and personal schedules. Use fictional data in examples.
5. Keep both guides in sync. Submit one focused change per pull request. See [NOTICE](NOTICE.md) for licensing status.
