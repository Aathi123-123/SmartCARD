param([string]$Sdk = "$env:LOCALAPPDATA\Android\Sdk")
$ErrorActionPreference = 'Stop'
$tools = Join-Path $Sdk 'build-tools\35.0.0'
$apk = (Resolve-Path "$PSScriptRoot\..\app\build\outputs\apk\release\app-release-unsigned.apk").Path
$aab = (Resolve-Path "$PSScriptRoot\..\app\build\outputs\bundle\release\app-release.aab").Path
$extension = if ($IsLinux -or $IsMacOS) { '' } else { '.exe' }
& (Join-Path $tools "zipalign$extension") -c -P 16 4 $apk
if ($LASTEXITCODE) { throw 'Invalid APK alignment' }
$badging = & (Join-Path $tools "aapt$extension") dump badging $apk
if ($LASTEXITCODE) { throw 'Cannot read manifest' }
if ($badging -match 'application-debuggable|android.permission.(INTERNET|USE_EXACT_ALARM|SCHEDULE_EXACT_ALARM|MANAGE_EXTERNAL_STORAGE)') { throw 'Unexpected permission or debug flag' }
if (!($badging -match "native-code:.*arm64-v8a")) { throw 'Missing arm64' }
$badging | Select-String '^(package:|sdkVersion|targetSdkVersion|native-code:|uses-permission:)'
Add-Type -AssemblyName System.IO.Compression.FileSystem
foreach ($file in @($apk,$aab)) {
    $zip=[IO.Compression.ZipFile]::OpenRead($file)
    try {
        $entries = @($zip.Entries | Where-Object FullName -Match 'lib/(arm64-v8a|x86_64)/.+\.so$')
        if (!$entries.Count) { throw 'No 64-bit libraries' }
        foreach($lib in $entries) {
            $stream = $lib.Open()
            $mem = [IO.MemoryStream]::new()
            try { $stream.CopyTo($mem); $b = $mem.ToArray() }
            finally { $stream.Dispose(); $mem.Dispose() }
            $off=[BitConverter]::ToInt64($b,32)
            $n=[BitConverter]::ToUInt16($b,56)
            $size=[BitConverter]::ToUInt16($b,54)
            for($i=0;$i -lt $n;$i++){
                $ptr=$off+($size*$i)
                if ([BitConverter]::ToInt32($b,$ptr) -eq 1 -and [BitConverter]::ToInt64($b,($ptr+48)) -lt 16384) {
                    throw "Unaligned native library $($lib.FullName)"
                }
            }
        }
        "$($entries.Count) aligned 64-bit libraries in $(Split-Path $file -Leaf)"
        if ($zip.Entries.FullName -match '\.(keystore|jks|p12|pem)$') { throw 'Review embedded key material' }
        $policy = $zip.Entries | Where-Object FullName -Match '(^|/)assets/privacy.txt$'
        if (!$policy) { throw 'Missing privacy policy' }
        $reader = [IO.StreamReader]::new($policy.Open())
        try { $body = $reader.ReadToEnd() } finally { $reader.Dispose() }
        if ($body.Trim() -ne (Get-Content "$PSScriptRoot\..\app\src\main\assets\privacy.txt" -Raw -Encoding utf8).Trim()) { throw 'Policy differs from source' }
    } finally { $zip.Dispose() }
}
