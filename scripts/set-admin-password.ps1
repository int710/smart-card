[CmdletBinding()]
param([string]$ConfigPath = '')
$ErrorActionPreference = 'Stop'
if (!$ConfigPath) { $ConfigPath = Join-Path (Split-Path $PSScriptRoot -Parent) 'backend/application-local.properties' }
$ConfigPath = [IO.Path]::GetFullPath($ConfigPath)
if (!(Test-Path -LiteralPath $ConfigPath)) { throw 'Tạo application-local.properties từ file example và cấu hình database trước.' }

function Get-PlainText([Security.SecureString]$Secure) {
    $pointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($Secure)
    try { [Runtime.InteropServices.Marshal]::PtrToStringBSTR($pointer) }
    finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($pointer) }
}

$first = Read-Host 'Mật khẩu admin mới (10-128 ký tự)' -AsSecureString
$second = Read-Host 'Nhập lại mật khẩu admin' -AsSecureString
$derive = $null
$temporary = $null
try {
    $password = Get-PlainText $first
    $confirmation = Get-PlainText $second
    if ($password.Length -lt 10 -or $password.Length -gt 128) { throw 'Mật khẩu phải có từ 10 đến 128 ký tự.' }
    if ($password -cne $confirmation) { throw 'Hai mật khẩu không khớp.' }
    $salt = New-Object byte[] 16
    $random = [Security.Cryptography.RandomNumberGenerator]::Create()
    try { $random.GetBytes($salt) } finally { $random.Dispose() }
    # Cùng định dạng PBKDF2-HMAC-SHA256 với PasswordHasher trong backend.
    $derive = [Security.Cryptography.Rfc2898DeriveBytes]::new($password, $salt, 210000, [Security.Cryptography.HashAlgorithmName]::SHA256)
    $hash = '210000$' + [Convert]::ToBase64String($salt) + '$' + [Convert]::ToBase64String($derive.GetBytes(32))
    $content = [IO.File]::ReadAllText($ConfigPath)
    $content = [regex]::Replace($content, '(?m)^\s*locker\.admin\.password(?:-file|-hash)?\s*[:=][^\r\n]*(?:\r?\n|$)', '')
    $content = $content.TrimEnd([char[]]"`r`n") + [Environment]::NewLine + 'locker.admin.password-hash=' + $hash + [Environment]::NewLine
    # Ghi thay thế nguyên tử, không tạo bản backup chứa mật khẩu rõ.
    $temporary = $ConfigPath + '.' + [Guid]::NewGuid().ToString('N') + '.tmp'
    [IO.File]::WriteAllText($temporary, $content, [Text.UTF8Encoding]::new($false))
    [IO.File]::Replace($temporary, $ConfigPath, [NullString]::Value)
    $temporary = $null
    Write-Output 'Đã lưu bản băm mật khẩu admin. Khởi động lại backend để áp dụng.'
} finally {
    if ($derive) { $derive.Dispose() }
    $password = $null
    $confirmation = $null
    $first.Dispose()
    $second.Dispose()
    if ($temporary -and [IO.File]::Exists($temporary)) { [IO.File]::Delete($temporary) }
}
