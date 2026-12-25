# Builds dist\KiteLink-<version>-windows-<arch>.zip: a self-contained folder (no runtime to install) with install.ps1 in it.
#   .\windows\build.ps1 [-Arch amd64|arm64]        needs the .NET 10 SDK; Visual Studio is not needed
param([ValidateSet('amd64', 'arm64')] [string] $Arch = 'amd64')
$ErrorActionPreference = 'Stop'; $ProgressPreference = 'SilentlyContinue'
& "$PSScriptRoot\fetch-core.ps1" -Arch $Arch
$platform = if ($Arch -eq 'arm64') { 'ARM64' } else { 'x64' }
$rid = if ($Arch -eq 'arm64') { 'win-arm64' } else { 'win-x64' }
$out = "$PSScriptRoot\build\KiteLink-$Arch"
if (Test-Path $out) { Remove-Item $out -Recurse -Force }
dotnet publish "$PSScriptRoot\KiteLink\KiteLink.csproj" -c Release -r $rid -p:Platform=$platform -o $out -v q -clp:NoSummary
if ($LASTEXITCODE) { throw 'publish failed' }
New-Item -ItemType Directory "$out\core" | Out-Null
Copy-Item "$PSScriptRoot\build\core-$Arch\*" "$out\core"
Copy-Item "$PSScriptRoot\install.ps1", "$PSScriptRoot\..\LICENSE" $out
$version = ([xml](Get-Content "$PSScriptRoot\KiteLink\KiteLink.csproj")).Project.PropertyGroup.Version
$dist = New-Item -ItemType Directory -Force "$PSScriptRoot\..\dist"
$zip = "$dist\KiteLink-$version-windows-$Arch.zip"
if (Test-Path $zip) { Remove-Item $zip }
Add-Type -AssemblyName System.IO.Compression.FileSystem
[IO.Compression.ZipFile]::CreateFromDirectory($out, $zip, 'Optimal', $false)
"{0}  {1:N1} MB  {2}" -f (Get-FileHash $zip).Hash.ToLower(), ((Get-Item $zip).Length / 1MB), $zip
