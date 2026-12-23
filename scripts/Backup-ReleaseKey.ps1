#Requires -Version 7.5
using namespace System.Security.Cryptography
using namespace System.Security.Cryptography.X509Certificates

# 在本机交互式终端运行。恢复验证只使用 U 盘和单独保存的恢复口令。
[CmdletBinding()]
param(
    [Parameter(Mandatory)][ValidatePattern('^[A-Za-z]$')][string]$Drive,
    [switch]$VerifyOnly
)
$ErrorActionPreference = 'Stop'
$expected = '90EF59FA3541018E1C01839EC0496B77A125ADA2652001385E630A26D06BE4B0'
$disk = Get-Partition -DriveLetter $Drive | Get-Disk
if ($disk.BusType -ne 'USB' -or $disk.IsBoot -or $disk.IsSystem) {
    throw '仅允许独立的 USB 数据盘。'
}
$target = "${Drive}:\SilverLedger-Release-Recovery.p12"
$flags = [X509KeyStorageFlags]::EphemeralKeySet

function Assert-SilverLedgerSigner([X509Certificate2]$Certificate) {
    if (!$Certificate.HasPrivateKey -or $Certificate.GetCertHashString([HashAlgorithmName]::SHA256) -ne $expected) {
        throw '正式证书指纹错误或缺少私钥。'
    }
    $privateKey = [RSACertificateExtensions]::GetRSAPrivateKey($Certificate)
    $publicKey = [RSACertificateExtensions]::GetRSAPublicKey($Certificate)
    try {
        $challenge = [RandomNumberGenerator]::GetBytes(32)
        $hash = [HashAlgorithmName]::SHA256
        $padding = [RSASignaturePadding]::Pkcs1
        $signature = $privateKey.SignData($challenge, $hash, $padding)
        if (!$publicKey.VerifyData($challenge, $signature, $hash, $padding)) {
            throw '签名验证失败。'
        }
    } finally {
        $privateKey.Dispose()
        $publicKey.Dispose()
    }
}

function New-SilverLedgerOfflineCopy {
    if (Test-Path -LiteralPath $target) { throw '目标已存在，不覆盖。请使用 -VerifyOnly 验证。' }
    $base = Join-Path ([Environment]::GetFolderPath('LocalApplicationData')) 'SilverLedger\Recovery'
    $first = Read-Host '请设置独立的长恢复口令，至少 16 个字符，并与 U 盘分开保存' -AsSecureString
    $second = Read-Host '再次输入恢复口令' -AsSecureString
    try {
        $recovery = [Net.NetworkCredential]::new('', $first).Password
        if ($first.Length -lt 16 -or ![string]::Equals($recovery, [Net.NetworkCredential]::new('', $second).Password, [StringComparison]::Ordinal)) {
            throw '口令过短或两次输入不一致。'
        }
        $bytes = [ProtectedData]::Unprotect([IO.File]::ReadAllBytes((Join-Path $base 'unlock.dpapi')),$null,[DataProtectionScope]::CurrentUser)
        $original = [Text.Encoding]::UTF8.GetString($bytes)
        [Array]::Clear($bytes,0,$bytes.Length)
        if ($recovery -ceq $original) { throw '请使用独立的恢复口令。' }
        $source = [X509CertificateLoader]::LoadPkcs12FromFile((Join-Path $base 'ledger.p12'), $original, ($flags -bor [X509KeyStorageFlags]::Exportable), $null)
        Assert-SilverLedgerSigner $source
        $pbe = [PbeParameters]::new([PbeEncryptionAlgorithm]::Aes256Cbc, [HashAlgorithmName]::SHA256, 300000)
        $bytes = $source.ExportPkcs12($pbe, $recovery)
        $check = [X509CertificateLoader]::LoadPkcs12($bytes, $recovery, $flags, $null)
        Assert-SilverLedgerSigner $check
        $currentDisk = Get-Partition -DriveLetter $Drive | Get-Disk
        if ($currentDisk.BusType -ne 'USB' -or $currentDisk.UniqueId -ne $disk.UniqueId) { throw '目标盘已改变。' }
        $stream = [IO.File]::Open($target, [IO.FileMode]::CreateNew, [IO.FileAccess]::Write, [IO.FileShare]::None)
        try {
            $stream.Write($bytes, 0, $bytes.Length)
            $stream.Flush($true)
        } finally { $stream.Dispose() }
    } finally {
        $first.Dispose()
        $second.Dispose()

        if ($source) { $source.Dispose() }
        if ($check) { $check.Dispose() }
        if ($bytes) { [Array]::Clear($bytes, 0, $bytes.Length) }
        $recovery = $original = $null
    }
}

if (!$VerifyOnly) {
    New-SilverLedgerOfflineCopy
    Write-Host '加密副本已写入。请安全弹出并重新接入 U 盘，再使用 -VerifyOnly 独立验证。'
    return
}
$file = Get-Item -LiteralPath $target -Force
if ($file.LinkType -or $file.Length -gt 1MB) { throw '恢复文件异常。' }
$password = Read-Host '请输入 U 盘恢复口令' -AsSecureString
try {
    $restored = [X509CertificateLoader]::LoadPkcs12FromFile($target, [Net.NetworkCredential]::new('', $password).Password, $flags, $null)
    Assert-SilverLedgerSigner $restored
    Write-Host "独立恢复验证通过，证书 SHA-256 $expected，随机数据签名与验签成功。"
} finally {
    if ($restored) { $restored.Dispose() }
    $password.Dispose()
}
