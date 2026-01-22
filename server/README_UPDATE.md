# Система обновления приложения

## Настройка сервера обновлений

1. Установите зависимости:
```bash
npm install
```

2. Запустите сервер обновлений:
```bash
npm run start:update
```

Сервер будет доступен на `http://localhost:3001`

## Структура файлов

- `update-server.js` - сервер для проверки обновлений и раздачи APK
- `version.json` - файл с информацией о последней версии
- `apk/` - папка для размещения APK файлов

## Настройка версии

Отредактируйте файл `version.json`:

```json
{
  "versionCode": 2,
  "versionName": "1.1",
  "description": "Описание обновления",
  "forceUpdate": false
}
```

- `versionCode` - должен быть больше текущей версии в приложении
- `versionName` - строка версии (например, "1.1")
- `description` - описание обновления (опционально)
- `forceUpdate` - принудительное обновление (true/false)

## Размещение APK

1. Создайте папку `apk` в директории `server/`
2. Поместите APK файл с именем `app-v{versionCode}.apk`
   Например: `app-v2.apk` для versionCode = 2

## Настройка приложения

В файле `MainActivity.kt` установите URL сервера обновлений:

```kotlin
UpdateManager.serverUrl = "http://your-server-ip:3001/api/check-update"
```

Замените `your-server-ip` на IP адрес вашего сервера.

## API Endpoints

### GET /api/check-update?currentVersion={versionCode}
Проверяет наличие обновлений.

**Параметры:**
- `currentVersion` - текущий versionCode приложения

**Ответ:**
```json
{
  "versionCode": 2,
  "versionName": "1.1",
  "downloadUrl": "http://server:3001/api/download-apk/2",
  "description": "Описание обновления",
  "forceUpdate": false
}
```

### GET /api/download-apk/:versionCode
Скачивает APK файл для указанной версии.

**Параметры:**
- `versionCode` - код версии в URL

**Ответ:** APK файл

