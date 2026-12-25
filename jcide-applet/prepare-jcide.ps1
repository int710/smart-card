param([string]$CardKit = 'C:\JavaCardKit')
$ErrorActionPreference = 'Stop'

# JCIDE chỉ nhận src/<package>; junction giúp IDE và Maven dùng chung mã nguồn.
$source = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot 'src/main/java/locker')).Path
$link = Join-Path $PSScriptRoot 'src/locker'
$existing = Get-Item -LiteralPath $link -Force -ErrorAction SilentlyContinue
if ($existing) {
    if ($existing.LinkType -ne 'Junction') {
        throw "Đường dẫn $link đã tồn tại nhưng không trỏ đến $source. Không tự ghi đè."
    }
    if ($existing.Target -notcontains $source) {
        # Chỉ gỡ liên kết cũ khi chuyển repository; không duyệt/xóa nội dung đích.
        [IO.Directory]::Delete($existing.FullName)
        New-Item -ItemType Junction -Path $link -Target $source | Out-Null
    }
} else {
    New-Item -ItemType Junction -Path $link -Target $source | Out-Null
}

$jdk = Join-Path $CardKit 'JDK'
$sdk = Join-Path $CardKit 'SDK/Tools/JCIDE/lib/java_card_kit/2_2_2'
foreach ($required in @((Join-Path $jdk 'bin/javac.exe'), (Join-Path $sdk 'lib/api.jar'))) {
    if (-not (Test-Path -LiteralPath $required)) { throw "Không tìm thấy $required" }
}

$javaConfig = Join-Path $PSScriptRoot 'LocalJavahomeProperty.xml'
[xml]$javaXml = Get-Content -LiteralPath $javaConfig -Raw
$javaXml.Local_Env_Config.Javac_Option.localJavaHomePath = $jdk
$javaXml.Save($javaConfig)
$cardConfig = Join-Path $PSScriptRoot 'LocalJChomeProperty.xml'
[xml]$cardXml = Get-Content -LiteralPath $cardConfig -Raw
$cardXml.Local_Env_Config.JCKit_Option.JavaCardVersion = 'java_card_kit-2_2_2'
$cardXml.Save($cardConfig)
Write-Output "Sẵn sàng: mở $PSScriptRoot/jcide-applet.jcproj, F7 để build, Ctrl+F8 để Run."
