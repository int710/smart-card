[CmdletBinding()]
param(
    [switch]$Database,
    [switch]$Android,
    [switch]$Package,
    [string]$CardKit = ''
)
$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path $PSScriptRoot -Parent
$previousDbTests = $env:LOCKER_RUN_DB_TESTS

function Invoke-Checked {
    param([string]$Program, [string[]]$Arguments)
    & $Program @Arguments
    if ($LASTEXITCODE -ne 0) { throw "$Program failed (exit $LASTEXITCODE)." }
}

Push-Location $projectRoot
try {
    Invoke-Checked node @('scripts/check-architecture.mjs')
    if (!(Test-Path -LiteralPath 'frontend/node_modules')) { Invoke-Checked npm.cmd @('--prefix', 'frontend', 'ci') }
    Invoke-Checked npm.cmd @('--prefix', 'frontend', 'run', 'format:check')
    Invoke-Checked npm.cmd @('--prefix', 'frontend', 'test')
    Invoke-Checked npm.cmd @('--prefix', 'frontend', 'run', 'build')
    Invoke-Checked node @('--test', 'scripts/zalopay-public-proxy.test.mjs')
    $env:LOCKER_RUN_DB_TESTS = if ($Database) { 'true' } else { 'false' }
    $mavenGoal = if ($Package) { 'verify' } else { 'test' }
    Invoke-Checked mvn.cmd @('-B', $mavenGoal)
    if ($CardKit) { & './jcide-applet/build.ps1' -CardKit $CardKit }
    if ($Android) {
        Push-Location 'app'
        try {
            Invoke-Checked './gradlew.bat' @(':app:testDebugUnitTest', ':app:lintDebug', ':app:compileDebugAndroidTestKotlin', ':app:assembleDebug', '--console=plain')
        } finally { Pop-Location }
    }
} finally {
    $env:LOCKER_RUN_DB_TESTS = $previousDbTests
    Pop-Location
}
