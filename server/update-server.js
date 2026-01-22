const express = require('express');
const path = require('path');
const fs = require('fs');

const app = express();
const PORT = 3001; // Отдельный порт для обновлений

// Middleware для парсинга JSON
app.use(express.json());

// Статическая папка для APK файлов
const APK_DIR = path.join(__dirname, 'apk');

// Создаем папку для APK, если её нет
if (!fs.existsSync(APK_DIR)) {
    fs.mkdirSync(APK_DIR, { recursive: true });
}

/**
 * Endpoint для проверки обновлений
 * GET /api/check-update?currentVersion=1
 */
app.get('/api/check-update', (req, res) => {
    const currentVersion = parseInt(req.query.currentVersion) || 0;
    
    // Читаем информацию о последней версии из файла или базы данных
    // Для примера используем файл version.json
    const versionFile = path.join(__dirname, 'version.json');
    
    let latestVersion = {
        versionCode: 1,
        versionName: "1.0",
        downloadUrl: "",
        description: "Первая версия",
        forceUpdate: false
    };
    
    if (fs.existsSync(versionFile)) {
        try {
            const versionData = JSON.parse(fs.readFileSync(versionFile, 'utf8'));
            latestVersion = versionData;
        } catch (e) {
            console.error('Error reading version.json:', e);
        }
    }
    
    // Если текущая версия меньше последней, возвращаем информацию об обновлении
    if (currentVersion < latestVersion.versionCode) {
        // Формируем полный URL для скачивания APK
        latestVersion.downloadUrl = `http://${req.get('host')}/api/download-apk/${latestVersion.versionCode}`;
        
        res.json(latestVersion);
    } else {
        res.json({ updateAvailable: false });
    }
});

/**
 * Endpoint для скачивания APK
 * GET /api/download-apk/:versionCode
 */
app.get('/api/download-apk/:versionCode', (req, res) => {
    const versionCode = req.params.versionCode;
    const apkFile = path.join(APK_DIR, `app-v${versionCode}.apk`);
    
    if (fs.existsSync(apkFile)) {
        res.setHeader('Content-Type', 'application/vnd.android.package-archive');
        res.setHeader('Content-Disposition', `attachment; filename="app-v${versionCode}.apk"`);
        res.sendFile(apkFile);
    } else {
        res.status(404).json({ error: 'APK file not found' });
    }
});

/**
 * Endpoint для загрузки нового APK (для администратора)
 * POST /api/upload-apk
 * Требует: multipart/form-data с полем 'apk' и JSON с информацией о версии
 */
app.post('/api/upload-apk', (req, res) => {
    // В реальном приложении здесь должна быть аутентификация
    // Для примера используем простую проверку
    
    res.status(501).json({ error: 'Upload endpoint not implemented. Use file system to add APK files.' });
});

// Запуск сервера
app.listen(PORT, () => {
    console.log(`Update server running on http://localhost:${PORT}`);
    console.log(`APK directory: ${APK_DIR}`);
    console.log(`Place APK files in ${APK_DIR} and update version.json`);
});

