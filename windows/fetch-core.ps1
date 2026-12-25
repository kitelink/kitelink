# Fetches the pinned mihomo (core/mihomo.version, sha256 of the unpacked binary) and the geo data into windows/build/core-<arch>.
param([ValidateSet('amd64', 'arm64')] [string] $Arch = 'amd64')
$ErrorActionPreference = 'Stop'; $ProgressPreference = 'SilentlyContinue'
$out = Join-Path $PSScriptRoot "build\core-$Arch"
New-Item -ItemType Directory -Force $out | Out-Null
$tag, $asset, $sha = (Get-Content (Join-Path $PSScriptRoot '..\core\mihomo.version') | Where-Object { $_ -match "mihomo-windows-$Arch-" } | Select-Object -First 1) -split ' '
$exe = Join-Path $out 'mihomo.exe'
if (!(Test-Path $exe) -or (Get-FileHash $exe).Hash -ne $sha) {
    Write-Host "fetching mihomo $tag ($asset)"
    $zip = Join-Path $out 'mihomo.zip'
    Invoke-WebRequest "https://github.com/MetaCubeX/mihomo/releases/download/$tag/$asset" -OutFile $zip -UseBasicParsing
    $tmp = Join-Path $out 'unzip'
    Expand-Archive $zip $tmp -Force
    Move-Item (Get-ChildItem $tmp -Filter *.exe).FullName $exe -Force
    Remove-Item $zip, $tmp -Recurse
    if ((Get-FileHash $exe).Hash -ne $sha) { Remove-Item $exe; throw 'sha256 mismatch for mihomo' }
}
foreach ($f in 'geoip.metadb', 'geosite.dat', 'country.mmdb') {
    $dst = Join-Path $out $f
    if (!(Test-Path $dst) -or (Get-Item $dst).LastWriteTime -lt (Get-Date).AddDays(-1)) {
        Write-Host "fetching $f"
        Invoke-WebRequest "https://github.com/MetaCubeX/meta-rules-dat/releases/download/latest/$f" -OutFile $dst -UseBasicParsing
    }
}
