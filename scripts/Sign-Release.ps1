using namespace System.Security.Cryptography
using namespace System.Security.Cryptography.X509Certificates
param([Parameter(Mandatory)][string]$Java,[Parameter(Mandatory)][string]$Tools,
 [Parameter(Mandatory)][string]$InputApk,[Parameter(Mandatory)][string]$InputHash,
 [Parameter(Mandatory)][string]$OutputApk,[Parameter(Mandatory)][int]$Code,
 [Parameter(Mandatory)][string]$Version)
$ErrorActionPreference='Stop'
$expected='90EF59FA3541018E1C01839EC0496B77A125ADA2652001385E630A26D06BE4B0'
$base=Join-Path ([Environment]::GetFolderPath('LocalApplicationData')) 'SilverLedger\Signing'
$store=Join-Path $base 'ledger.p12'
$jar=Join-Path $Tools 'lib/apksigner.jar'
if ((Test-Path $OutputApk) -or (Get-FileHash -LiteralPath $InputApk).Hash -ne $InputHash) { throw '目标已存在或输入摘要错误' }
$info=& "$Tools/aapt2.exe" dump badging $InputApk
if($LASTEXITCODE -or !($info -match "^package: name='com\.silverledger\.app' versionCode='$Code' versionName='$([regex]::Escape($Version))'") -or
   !($info -match "^application-label:'白银账本'") -or ($info -match 'application-debuggable|permission\.(INTERNET|MANAGE_EXTERNAL_STORAGE|READ_EXTERNAL_STORAGE|WRITE_EXTERNAL_STORAGE|READ_MEDIA_)')){throw '身份、权限或调试配置异常'}
$raw=[ProtectedData]::Unprotect([IO.File]::ReadAllBytes("$base\unlock.dpapi"),$null,[DataProtectionScope]::CurrentUser)
try {
 $pw=[Text.Encoding]::UTF8.GetString($raw)
 $cert=[X509CertificateLoader]::LoadPkcs12FromFile($store,$pw,[X509KeyStorageFlags]::EphemeralKeySet)
 if (!$cert.HasPrivateKey -or $cert.GetCertHashString([HashAlgorithmName]::SHA256) -ne $expected){throw '正式密钥不匹配'}
 $start=[Diagnostics.ProcessStartInfo]::new($Java)
 $start.UseShellExecute=$false
 $start.RedirectStandardInput=$true
 $start.CreateNoWindow=$true
 foreach($a in @('-jar',$jar,'sign','--ks',$store,'--ks-type','PKCS12','--ks-pass','stdin','--alignment-preserved','true','--v1-signing-enabled','false','--v2-signing-enabled','true','--v3-signing-enabled','true','--v4-signing-enabled','false','--out',$OutputApk,$InputApk)){$start.ArgumentList.Add($a)}
 $proc=[Diagnostics.Process]::Start($start)
 $proc.StandardInput.WriteLine($pw)
 $proc.StandardInput.Close()
 $proc.WaitForExit()
 if($proc.ExitCode){throw '正式签名失败'}
} finally {
 [Array]::Clear($raw,0,$raw.Length)
 $pw=$null
 if($cert){$cert.Dispose()}
 if($proc){$proc.Dispose()}
}
$result=& $Java -jar $jar verify --verbose --print-certs $OutputApk
if($LASTEXITCODE -or !($result -match "^Signer #1 certificate SHA-256 digest: $expected$") -or !($result -match '^Number of signers: 1$')) {throw '正式验签失败'}
$result | Select-String 'SHA-256 digest|Verified using'
(Get-FileHash -LiteralPath $OutputApk).Hash
