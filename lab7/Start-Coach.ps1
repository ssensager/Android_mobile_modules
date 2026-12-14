param(
    [string]$Model = "$HOME\Desktop\Qwen4-5080\models\qwen2.5-1.5b-instruct-fp16.gguf",
    [switch]$NoAdb,
    [string]$Adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
)

$ErrorActionPreference = 'Stop'
$modelFile = (Resolve-Path -LiteralPath $Model).Path
$listener = Get-NetTCPConnection -State Listen -LocalPort 8080 -ErrorAction SilentlyContinue |
    Select-Object -First 1
if ($listener) {
    $server = Get-CimInstance Win32_Process -Filter "ProcessId=$($listener.OwningProcess)"
    if ($server.Name -ne 'llama-server.exe' -or
        $server.CommandLine.Replace("/", "\") -notmatch [regex]::Escape($modelFile)) {
        throw 'Порт 8080 занят другим процессом или другой моделью.'
    }
    $health = Invoke-RestMethod 'http://127.0.0.1:8080/health' -TimeoutSec 5
    if ($health.status -ne 'ok') { throw 'Модель ещё не готова. Повторите запуск позже.' }
}
if (-not $NoAdb) {
    & $Adb reverse tcp:8080 tcp:8080
    if ($LASTEXITCODE -ne 0) { throw 'Подключите устройство или запустите скрипт с параметром -NoAdb.' }
    Write-Output 'Подключение Android через ADB настроено.'
}
if ($listener) {
    Write-Output 'Модель уже запущена на 127.0.0.1:8080.'
    return
}
try {
    llama-server -m $modelFile --alias local --ctx-size 8192 --host 127.0.0.1 --port 8080 -ngl 0 -t 6 --parallel 1
} finally {
    if (-not $NoAdb) { & $Adb reverse --remove tcp:8080 }
}
