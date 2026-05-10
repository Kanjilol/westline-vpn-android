# Westline VPN for Android

Это публичный исходный код Android-приложения Westline VPN.

Репозиторий содержит только Android-приложение. Backend, Telegram-бот, платежная логика, серверные настройки, ключи подписи APK и внутренняя рабочая документация сюда не входят.

## Зачем открыт код

Westline VPN распространяется APK-файлом, а не через Google Play. Открытый код нужен, чтобы пользователь мог проверить, что делает приложение, какие разрешения оно запрашивает и как устроена Android-часть.

## Что внутри

- Android-приложение Westline VPN.
- UI приложения.
- Логика подключения и управления VPN.
- Логика подписки, семейного доступа, промокодов и обновлений со стороны приложения.
- Код уведомлений, экрана запуска и выбора приложений для VPN.

## Чего здесь нет

- Серверного backend.
- Telegram-бота.
- Платежных ключей и приватных настроек.
- SSH-доступов, паролей и токенов.
- Ключа подписи release APK.
- Старой внутренней истории разработки.

## Сборка

Нужны Android Studio или JDK 17 + Android SDK.

Перед сборкой нужно скачать `libbox.aar` и `libbox-legacy.aar`. Это готовые Android-библиотеки с VPN-движком `sing-box`.

Windows:

```powershell
.\scripts\fetch-libbox.ps1
```

macOS/Linux:

```bash
./scripts/fetch-libbox.sh
```

Скрипт скачает файлы в `app/libs/` и проверит SHA-256. SHA-256 - это контрольная сумма, простыми словами "отпечаток файла", чтобы убедиться, что файл скачался без подмены.

Подробнее: [app/libs/README.md](app/libs/README.md).

Debug-сборка:

```powershell
.\gradlew.bat :app:assembleOtherDebug --console=plain
```

Legacy debug-сборка для старых Android:

```powershell
.\gradlew.bat :app:assembleOtherLegacyDebug --console=plain
```

Release-сборка требует собственный keystore и `PROVISIONING_BASE_URL` в `local.properties`. Эти данные приватные и не публикуются.

Пример `local.properties`:

```properties
PROVISIONING_BASE_URL=https://example.com
KEYSTORE_PASS=your-password
ALIAS_NAME=your-alias
ALIAS_PASS=your-password
```

## Лицензия

Проект основан на GPL-licensed коде. Условия лицензии находятся в [LICENSE](LICENSE).

Исходный код Android-приложения открыт. VPN-движок `libbox` поставляется как бинарная зависимость через GitHub Release.

Название Westline VPN и брендовые материалы нельзя использовать так, чтобы создавать впечатление официальной связи с сервисом без разрешения владельца.
