[CmdletBinding()]
param([switch]$SkipBuild)
$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path $PSScriptRoot -Parent
$runDir = Join-Path $projectRoot '.sandbox'
$jar = Join-Path $projectRoot 'backend/target/smart-locker-pcsc-1.0.jar'
$profilePath = Join-Path $projectRoot 'backend/src/main/resources/application-zalopay-sandbox.properties'
$proxyProcess = $null
$tunnelProcess = $null

try {
    foreach ($port in @(7816, 7817)) {
        if (Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue) {
            throw "Port $port is already in use. Stop the previous demo/backend before starting."
        }
    }
    $node = (Get-Command node.exe -ErrorAction Stop).Source
    $cloudflared = (Get-Command cloudflared.exe -ErrorAction Stop).Source
    $java = (Get-Command java.exe -ErrorAction Stop).Source
    if (!$SkipBuild) {
        Push-Location $projectRoot
        try {
            & npm.cmd --prefix frontend run build
            if ($LASTEXITCODE -ne 0) { throw 'Frontend build failed.' }
            & mvn.cmd -B package
            if ($LASTEXITCODE -ne 0) { throw 'Backend build failed.' }
        } finally { Pop-Location }
    }
    if (!(Test-Path -LiteralPath $jar)) { throw 'Backend JAR missing. Run again without -SkipBuild.' }
    # Đọc một nguồn cấu hình để script và bài kiểm tra luôn dùng cùng merchant.
    $sandboxConfig = Get-Content -LiteralPath $profilePath -Raw | ConvertFrom-StringData
    New-Item -ItemType Directory -Path $runDir -Force | Out-Null
    $proxyLog = Join-Path $runDir 'proxy.log'
    $tunnelLog = Join-Path $runDir 'tunnel.log'
    Set-Content -LiteralPath $tunnelLog -Value ''
    $proxyScript = Join-Path $PSScriptRoot 'zalopay-public-proxy.mjs'
    $proxyOptions = @{
        FilePath = $node
        ArgumentList = @('"' + $proxyScript + '"')
        WindowStyle = 'Hidden'
        PassThru = $true
        RedirectStandardOutput = $proxyLog
        RedirectStandardError = Join-Path $runDir 'proxy-error.log'
    }
    $tunnelOptions = @{
        FilePath = $cloudflared
        ArgumentList = @('tunnel', '--url', 'http://127.0.0.1:7817', '--no-autoupdate', '--protocol', 'http2')
        WindowStyle = 'Hidden'
        PassThru = $true
        RedirectStandardOutput = Join-Path $runDir 'tunnel-out.log'
        RedirectStandardError = $tunnelLog
    }
    $proxyProcess = Start-Process @proxyOptions
    $tunnelProcess = Start-Process @tunnelOptions
    $publicUrl = $null
    $deadline = (Get-Date).AddSeconds(55)
    while ((Get-Date) -lt $deadline) {
        if ($proxyProcess.HasExited -or $tunnelProcess.HasExited) { throw "Proxy/tunnel stopped. Inspect $runDir" }
        # Tiến trình tunnel vẫn đang ghi log, phải mở chế độ cho phép đọc/ghi đồng thời.
        $logStream = [System.IO.File]::Open($tunnelLog, [System.IO.FileMode]::Open, [System.IO.FileAccess]::Read, [System.IO.FileShare]::ReadWrite)
        $logReader = [System.IO.StreamReader]::new($logStream)
        try { $logContents = $logReader.ReadToEnd() } finally { $logReader.Dispose() }
        if (![string]::IsNullOrWhiteSpace($logContents)) {
            $match = [regex]::Match($logContents, 'https://[a-z0-9-]+\.trycloudflare\.com')
            if ($match.Success) { $publicUrl = $match.Value; break }
        }
        Start-Sleep -Milliseconds 500
    }
    if (!$publicUrl) { throw "Tunnel did not become ready. Inspect $tunnelLog" }
    $callbackUrl = "$publicUrl/api/payments/zalopay/callback"
    $returnUrl = "$publicUrl/payments/zalopay/return"
    $merchantId = $sandboxConfig['locker.zalopay.app-id']
    @{ callbackUrl = $callbackUrl; returnUrl = $returnUrl; merchantAppId = [int]$merchantId } | ConvertTo-Json | Set-Content -LiteralPath (Join-Path $runDir 'endpoints.json') -Encoding utf8
    Write-Host "ZaloPay SANDBOX / public trial merchant $merchantId"
    Write-Host "Kiosk: http://localhost:7816"
    Write-Host "Callback: $callbackUrl"
    Write-Host 'Android emulator: http://10.0.2.2:7816/'
    Write-Host 'USB phone: adb reverse tcp:7816 tcp:7816, then http://127.0.0.1:7816/'
    Write-Host 'Keep this window open. Ctrl+C stops the backend and tunnel.'
    Push-Location $projectRoot
    try {
        $javaArguments = @(
            '-jar', $jar,
            '--spring.profiles.active=zalopay-sandbox',
            '--server.port=7816',
            "--locker.zalopay.callback-url=$callbackUrl",
            "--locker.zalopay.return-url=$returnUrl"
        )
        # Tham số dòng lệnh ưu tiên hơn cấu hình local còn sót từ lần chạy trước.
        foreach ($entry in $sandboxConfig.GetEnumerator()) {
            $javaArguments += "--$($entry.Key)=$($entry.Value)"
        }
        & $java @javaArguments
        if ($LASTEXITCODE -ne 0) { throw "Backend exited with code $LASTEXITCODE" }
    } finally { Pop-Location }
} finally {
    foreach ($childProcess in @($tunnelProcess, $proxyProcess)) {
        if ($null -ne $childProcess -and !$childProcess.HasExited) { Stop-Process -InputObject $childProcess -ErrorAction SilentlyContinue }
    }
}
