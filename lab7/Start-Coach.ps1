param(
    [string]$Model = "$HOME\Desktop\Qwen4-5080\models\qwen2.5-1.5b-instruct-fp16.gguf",
    [string]$Adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
)

$ErrorActionPreference = 'Stop'
$modelFile = (Resolve-Path -LiteralPath $Model).Path
if (Get-NetTCPConnection -State Listen -LocalPort 8080 -ErrorAction SilentlyContinue) {
    throw 'Порт 8080 занят. Проверьте уже запущенный сервер.'
}
& $Adb reverse tcp:8080 tcp:8080
if ($LASTEXITCODE -ne 0) { throw 'Подключите одно устройство или запустите эмулятор.' }
try {
    llama-server -m $modelFile --alias local --ctx-size 8192 --host 127.0.0.1 --port 8080 -ngl 0 -t 6 --parallel 1
} finally {
    & $Adb reverse --remove tcp:8080
}
