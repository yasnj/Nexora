<?php
declare(strict_types=1);

/*
 * Nexora Store private APK streaming endpoint.
 * Upload this file to: htdocs/api/download.php
 * APK binaries remain in: htdocs/private/store-files/
 */

require_once __DIR__ . '/../app/bootstrap.php';

if (($_SERVER['REQUEST_METHOD'] ?? '') !== 'GET') {
    json_response(405, ['ok' => false, 'message' => 'Method not allowed']);
}

$client = $_SERVER['HTTP_X_NEXORA_CLIENT'] ?? '';
if (!hash_equals('android-store', $client)) {
    json_response(403, ['ok' => false, 'message' => 'Download is available through Nexora Store only']);
}

$id = filter_input(INPUT_GET, 'id', FILTER_VALIDATE_INT);
if (!$id || $id < 1) {
    json_response(400, ['ok' => false, 'message' => 'Invalid app id']);
}

try {
    $pdo = db();
    $stmt = $pdo->prepare(
        "SELECT a.name, v.apk_path, v.file_size
         FROM store_apps AS a
         INNER JOIN store_app_versions AS v ON v.id = a.current_version_id
         WHERE a.id = :id
           AND a.status = 'published'
           AND v.status = 'published'
         LIMIT 1"
    );
    $stmt->execute([':id' => $id]);
    $app = $stmt->fetch(PDO::FETCH_ASSOC);

    if (!$app) {
        json_response(404, ['ok' => false, 'message' => 'App or published APK not found']);
    }

    $filename = (string)($app['apk_path'] ?? '');
    if (!preg_match('/^apk-[a-f0-9]{32}\.apk$/i', $filename)) {
        error_log('Nexora Store: invalid APK filename for app ' . $id);
        json_response(404, ['ok' => false, 'message' => 'APK file not found']);
    }

    $privateDir = realpath(dirname(__DIR__) . '/private/store-files');
    if ($privateDir === false) {
        json_response(500, ['ok' => false, 'message' => 'Private store storage is unavailable']);
    }

    $file = realpath($privateDir . DIRECTORY_SEPARATOR . $filename);
    if ($file === false || strpos($file, $privateDir . DIRECTORY_SEPARATOR) !== 0 || !is_file($file) || !is_readable($file)) {
        json_response(404, ['ok' => false, 'message' => 'APK file not found']);
    }

    $size = filesize($file);
    if ($size === false || $size < 1024) {
        json_response(404, ['ok' => false, 'message' => 'APK file is invalid']);
    }

    $appName = preg_replace('/[^A-Za-z0-9._-]+/', '_', (string)($app['name'] ?? 'Nexora-App'));
    $downloadName = trim($appName, '._-');
    if ($downloadName === '') {
        $downloadName = 'Nexora-App';
    }

    while (ob_get_level() > 0) {
        ob_end_clean();
    }

    header('Content-Type: application/vnd.android.package-archive');
    header('Content-Length: ' . $size);
    header('Content-Disposition: attachment; filename="' . $downloadName . '.apk"');
    header('X-Content-Type-Options: nosniff');
    header('Cache-Control: private, no-store, no-cache, must-revalidate');
    header('Pragma: no-cache');

    $handle = fopen($file, 'rb');
    if ($handle === false) {
        http_response_code(500);
        exit;
    }

    fpassthru($handle);
    fclose($handle);
    exit;
} catch (Throwable $e) {
    error_log('Nexora Store download error: ' . $e->getMessage());
    json_response(500, ['ok' => false, 'message' => 'Download failed']);
}
