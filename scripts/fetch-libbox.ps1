$ErrorActionPreference = "Stop"

$ReleaseTag = "android-deps-1.17.0"
$BaseUrl = "https://github.com/Kanjilol/westline-vpn-android/releases/download/$ReleaseTag"
$RepoRoot = Split-Path -Parent (Split-Path -Parent $MyInvocation.MyCommand.Path)
$LibDir = Join-Path $RepoRoot "app\libs"
$ChecksumFile = Join-Path $LibDir "SHA256SUMS.txt"
$Files = @("libbox.aar", "libbox-legacy.aar")

New-Item -ItemType Directory -Path $LibDir -Force | Out-Null

Write-Host "Downloading libbox checksums..."
Invoke-WebRequest -Uri "$BaseUrl/SHA256SUMS.txt" -OutFile $ChecksumFile

foreach ($File in $Files) {
    $Target = Join-Path $LibDir $File
    Write-Host "Downloading $File..."
    Invoke-WebRequest -Uri "$BaseUrl/$File" -OutFile $Target
}

$Expected = @{}
foreach ($Line in Get-Content -Path $ChecksumFile) {
    if ($Line -match "^([a-fA-F0-9]{64})\s+\*?(.+)$") {
        $Expected[$Matches[2].Trim()] = $Matches[1].ToLowerInvariant()
    }
}

foreach ($File in $Files) {
    if (-not $Expected.ContainsKey($File)) {
        throw "SHA256SUMS.txt does not contain checksum for $File"
    }

    $Target = Join-Path $LibDir $File
    $Actual = (Get-FileHash -Algorithm SHA256 -Path $Target).Hash.ToLowerInvariant()
    if ($Actual -ne $Expected[$File]) {
        throw "Checksum mismatch for $File. Expected $($Expected[$File]), got $Actual"
    }
}

Write-Host "libbox files downloaded and verified."
