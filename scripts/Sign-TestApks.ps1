#Requires -Version 7.2
# 仅处理已通过全部检查的 main 构建。预期摘要来自 GitHub Artifact 元数据。
[CmdletBinding()]
param(
    [Parameter(Mandatory)][string]$Archive,
    [Parameter(Mandatory)][ValidatePattern('^[a-f0-9]{64}$')][string]$Sha256,
    [Parameter(Mandatory)][ValidatePattern('^[a-f0-9]{40}$')][string]$Commit,
    [Parameter(Mandatory)][string]$BuildTools,
    [Parameter(Mandatory)][string]$Java
)
$ErrorActionPreference = 'Stop'
$expected = 'e9fb75db47ec704c92fe8d7a5d74413f3c443cbe3038e0b0ab86c5f8ae0b16d2'
$base = Join-Path ([Environment]::GetFolderPath('LocalApplicationData')) 'MoneyBook\Signing\TestV1'
$store = Join-Path $base 'moneybook-test.p12'
$passPath = Join-Path $base 'store.dpapi'
$signer = Join-Path $BuildTools 'lib\apksigner.jar'
$aapt = Join-Path $BuildTools 'aapt2.exe'
if ((Get-FileHash -LiteralPath $Archive -Algorithm SHA256).Hash -ne $Sha256) { throw '构建输入摘要不一致' }
if ((Get-FileHash -LiteralPath (Join-Path $base 'test-public.der')).Hash -ne $expected) { throw '证书基线不匹配' }
foreach ($item in @($store,$passPath,$signer,$aapt,$Java)) {
    if (!(Test-Path -LiteralPath $item -PathType Leaf)) { throw '缺少固定密钥、密码文件或签名工具' }
}
$workspace = Join-Path $PSScriptRoot '..\app\build\fixed-signing'
$path = Join-Path $workspace ($Commit.Substring(0,12) + '-' + [guid]::NewGuid().ToString('N').Substring(0,8))
$null = New-Item -ItemType Directory -Path $path
$path = (Resolve-Path $path).Path
$zip = [IO.Compression.ZipFile]::OpenRead((Resolve-Path -LiteralPath $Archive).Path)
try {
    foreach ($entryName in 'code','commit','previous.bin','current.bin','instrumentation.bin') {
        $item = $zip.GetEntry($entryName)
        if (!$item -or $item.Length -gt 150MB) { throw '缺少构建输入或大小异常' }
        [IO.Compression.ZipFileExtensions]::ExtractToFile($item,(Join-Path $path $entryName),$false)
    }
} finally { $zip.Dispose() }
if ((Get-Content -LiteralPath "$path\commit" -Raw).Trim() -cne $Commit) { throw '构建来源不匹配' }
$code = [int](Get-Content -LiteralPath "$path\code" -Raw)
if ($code -lt 3 -or "moneybookTestVersionCode=$code" -notin (Get-Content "$PSScriptRoot\..\gradle.properties")) { throw '开发版本号不匹配' }

function New-VerifiedTestApk([string]$Name, [string]$Package, [int]$Version) {
    $source = Join-Path $path "$Name.bin"
    $output = Join-Path $path "$Name.apk"
    $badging = & $aapt dump badging $source
    if ($LASTEXITCODE -ne 0 -or !$badging[0].StartsWith("package: name='$Package' ")) { throw '包名不匹配' }
    if ($Version -gt 0 -and !$badging[0].Contains("versionCode='$Version' versionName='0.1.0-test.$Version' ")) { throw '版本不匹配' }
    if ($Version -gt 0 -and ($badging -match "android\.permission\.(INTERNET|MANAGE_EXTERNAL_STORAGE|READ_EXTERNAL_STORAGE|WRITE_EXTERNAL_STORAGE)'")) { throw '发现禁止的权限' }
    $start = [Diagnostics.ProcessStartInfo]::new($Java)
    $start.UseShellExecute = $false
    $start.CreateNoWindow = $true
    foreach ($arg in @('-jar',$signer,'sign','--ks',$store,'--ks-type','PKCS12','--ks-key-alias','moneybook-test',
        '--ks-pass','env:MONEYBOOK_STORE_PASS','--key-pass','env:MONEYBOOK_STORE_PASS',
        '--alignment-preserved','true','--v1-signing-enabled','false','--v2-signing-enabled','true',
        '--v3-signing-enabled','true','--v4-signing-enabled','false','--out',$output,$source)) {
        $start.ArgumentList.Add($arg)
    }
    try {
        $start.Environment['MONEYBOOK_STORE_PASS'] = [Net.NetworkCredential]::new('',(ConvertTo-SecureString ([IO.File]::ReadAllText($passPath)))).Password
        $process = [Diagnostics.Process]::Start($start)
        $process.WaitForExit()
        if ($process.ExitCode -ne 0) { throw '固定签名失败' }
    } finally { $null = $start.Environment.Remove('MONEYBOOK_STORE_PASS') }
    $report = & $Java -jar $signer verify --verbose --print-certs $output
    if ($LASTEXITCODE -ne 0 -or $report -notcontains 'Number of signers: 1' -or
        $report -notcontains "Signer #1 certificate SHA-256 digest: $expected") { throw '验签失败，禁止交付' }
    Write-Output "已验签 $Name $Package $Version $expected"
}
New-VerifiedTestApk previous com.personal.moneybook ($code-1)
New-VerifiedTestApk current com.personal.moneybook $code
New-VerifiedTestApk instrumentation com.personal.moneybook.test 0
Write-Output "待隔离模拟器验收 $path"
