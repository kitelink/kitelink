# Installs KiteLink for the current user (no elevation): copies this folder to %LOCALAPPDATA%\Programs\KiteLink, adds the
# Start menu entry, the clash:// links and an entry in Settings › Apps.
#   install.ps1              install or update, then start
#   install.ps1 -NoStart     install only
#   install.ps1 -Uninstall   remove the app; the data in %LOCALAPPDATA%\KiteLink stays
param([switch] $Uninstall, [switch] $NoStart)
$ErrorActionPreference = 'Stop'
$app = "$env:LOCALAPPDATA\Programs\KiteLink"
$exe = "$app\KiteLink.exe"
$link = "$([Environment]::GetFolderPath('Programs'))\KiteLink.lnk"
$entry = 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Uninstall\KiteLink'
$run = 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Run'
$schemes = 'clash', 'clashmeta', 'kitelink'

# A running copy puts the system proxy back before it leaves.
if (Test-Path $exe) {
    & $exe --quit | Out-Null
    for ($i = 0; $i -lt 40 -and (Get-Process KiteLink -ErrorAction SilentlyContinue | Where-Object Path -eq $exe); $i++) { Start-Sleep -Milliseconds 250 }
}

if ($Uninstall) {
    foreach ($s in $schemes) {
        $k = "HKCU:\Software\Classes\$s"
        if ((Get-ItemProperty "$k\shell\open\command" -ErrorAction SilentlyContinue).'(default)' -like "*$exe*") { Remove-Item $k -Recurse }
    }
    Remove-ItemProperty $run KiteLink -ErrorAction SilentlyContinue
    Remove-Item $entry, $link -Recurse -ErrorAction SilentlyContinue
    # From outside the folder: Windows will not remove the directory a process stands in.
    Set-Location $env:TEMP
    if (Test-Path $exe) { Remove-Item $app -Recurse -Force }
    "KiteLink is removed. Your profiles are still in $env:LOCALAPPDATA\KiteLink."
    return
}

if (!(Test-Path "$PSScriptRoot\KiteLink.exe")) { throw 'Run install.ps1 from the unpacked KiteLink folder.' }
if ($PSScriptRoot -ne $app) {
    if (Test-Path $exe) { Remove-Item $app -Recurse -Force }
    New-Item -ItemType Directory -Force $app | Out-Null
    Copy-Item "$PSScriptRoot\*" $app -Recurse -Force
    Get-ChildItem $app -Recurse -File | Unblock-File
}

$lnk = (New-Object -ComObject WScript.Shell).CreateShortcut($link)
$lnk.TargetPath = $exe; $lnk.WorkingDirectory = $app; $lnk.Description = 'Paste a link, pick a node, fly.'
$lnk.Save()

foreach ($s in $schemes) {
    $k = "HKCU:\Software\Classes\$s"
    New-Item "$k\shell\open\command" -Force | Out-Null
    Set-ItemProperty $k '(default)' "URL:$s"
    Set-ItemProperty $k 'URL Protocol' ''
    Set-ItemProperty "$k\shell\open\command" '(default)' "`"$exe`" `"%1`""
}

New-Item $entry -Force | Out-Null
$version = (Get-Item $exe).VersionInfo.ProductVersion -replace '\+.*'
$removal = "powershell.exe -NoProfile -ExecutionPolicy Bypass -File `"$app\install.ps1`" -Uninstall"
$values = @{ DisplayName = 'KiteLink'; DisplayVersion = $version; Publisher = 'KiteLink'; DisplayIcon = $exe; InstallLocation = $app; UninstallString = $removal }
foreach ($n in $values.Keys) { Set-ItemProperty $entry $n $values[$n] }
Set-ItemProperty $entry NoModify 1 -Type DWord
Set-ItemProperty $entry NoRepair 1 -Type DWord
Set-ItemProperty $entry EstimatedSize ([int]((Get-ChildItem $app -Recurse -File | Measure-Object Length -Sum).Sum / 1KB)) -Type DWord

ie4uinit.exe -show  # Windows keeps drawing the old icon after an update otherwise
"KiteLink $version is installed in $app"
if (!$NoStart) { Start-Process $exe }
