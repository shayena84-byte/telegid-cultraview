# История версий · Changelog

[Русский](README.md) · [English](README.en.md) · [APK verification](docs/BUILD.md)

## 1.3 · versionCode 4

- Пробуждение по расписанию: запрос включения экрана, открытие Live TV, повторная проверка канала. На тестовом ТВ подтверждено включение экрана после ожидания. Номер выбранного канала в этом конкретном опыте остался неподтверждённым.
- Standby wake request, return to Live TV and a post-wake channel check. Screen wake was observed; the final service number in the standby run was not captured.
- [APK SHA-256](SHA256SUMS) · SHA-256 сертификата / certificate: `1a668e0773c05097161e39e7aaed3ac60fb806f7b13b1f4eef94905090d21e53`.

## 1.2

- Описание расширено с двух до пяти строк. OK на будущей передаче открывает подтверждение таймера. Повторный выбор позволяет отменить его.
- Five lines for programme details, scheduled tuning, confirmation and cancellation. Verified an automatic switch during live viewing.

## 1.1

- Добавлен необязательный запуск при открытии штатного GUIDE. / Optional redirection from the vendor EPG via an accessibility service.

## 1.0

- Две колонки, просмотр расписания без переключения, выбор по OK, выход через «Назад». / Two columns, browse without tuning, confirm with OK and close with Back.
