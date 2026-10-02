$ErrorActionPreference = "Stop"

$projectRoot = Split-Path -Parent $PSScriptRoot
$runBat = Join-Path $projectRoot "run.bat"
$desktop = [Environment]::GetFolderPath("Desktop")
$shortcutPath = Join-Path $desktop "SOS Automatismo.lnk"

if (-not (Test-Path -LiteralPath $runBat)) {
    throw "No se encuentra el launcher: $runBat"
}

if (-not (Test-Path -LiteralPath (Join-Path $projectRoot "backend\target\sos-automatismo.jar"))) {
    Write-Warning "El JAR aun no existe. Ejecute 'mvn -f backend/pom.xml clean package' antes del primer arranque."
}

$shell = New-Object -ComObject WScript.Shell
$shortcut = $shell.CreateShortcut($shortcutPath)
$shortcut.TargetPath = $env:ComSpec
$shortcut.Arguments = '/c ""' + $runBat + '""'
$shortcut.WorkingDirectory = $projectRoot
$shortcut.Description = "Iniciar SOS Automatismo"
$shortcut.IconLocation = "$env:SystemRoot\System32\shell32.dll,14"
$shortcut.WindowStyle = 1
$shortcut.Save()

Write-Host "Acceso directo creado correctamente:"
Write-Host "  $shortcutPath"
Write-Host "Proyecto enlazado:"
Write-Host "  $projectRoot"
