$ErrorActionPreference = "Stop"

$projectRoot = Split-Path -Parent $PSScriptRoot
$jar = Join-Path $projectRoot "backend\target\sos-automatismo.jar"
$configFile = Join-Path $env:LOCALAPPDATA "SOS-Automatismo\config\application-local.yml"
$webPort = 18080
$ports = @($webPort, 3360, 9502, 8081)
$baseUrl = "http://127.0.0.1:$webPort"
$homeUrl = "$baseUrl/home"
$statusUrl = "$baseUrl/api/system/status"

function Test-SosRunning {
    try {
        $response = Invoke-WebRequest -UseBasicParsing -Uri $statusUrl -TimeoutSec 2
        return $response.StatusCode -eq 200
    } catch {
        return $false
    }
}

function Stop-SosProcesses {
    try {
        Invoke-WebRequest -UseBasicParsing -Method Post `
            -Uri "$baseUrl/api/system/connections/stop" -TimeoutSec 5 | Out-Null
        Start-Sleep -Seconds 2
    } catch {
        # The API may already be unavailable during Ctrl+C or window shutdown.
    }

    Get-CimInstance Win32_Process | Where-Object {
        $_.Name -match '^javaw?\.exe$' -and $_.CommandLine -match 'sos-automatismo\.jar'
    } | ForEach-Object {
        Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue
    }

    Get-CimInstance Win32_Process -Filter "Name = 'session-manager-plugin.exe'" | Where-Object {
        $commandLine = $_.CommandLine
        $ports | Where-Object { $commandLine -like "*localPortNumber*$_*" }
    } | ForEach-Object {
        Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue
    }

    Get-NetTCPConnection -State Listen -ErrorAction SilentlyContinue | Where-Object {
        $_.LocalPort -in $ports -and $_.OwningProcess -notin @($PID, 0, 4)
    } | Select-Object -ExpandProperty OwningProcess -Unique | ForEach-Object {
        Stop-Process -Id $_ -Force -ErrorAction SilentlyContinue
    }
}

if (-not (Test-Path -LiteralPath $jar)) {
    Write-Error "No se encuentra $jar. Ejecute primero: mvn -f backend/pom.xml clean package"
    exit 1
}

if (Test-SosRunning) {
    Write-Host "SOS Automatismo ya esta ejecutandose en $homeUrl"
    Start-Process $homeUrl
    exit 0
}

if (-not (Test-Path -LiteralPath $configFile)) {
    Write-Warning "No existe $configFile. Las conexiones quedaran sin configurar."
}

Stop-SosProcesses
$configUri = "file:///" + $configFile.Replace('\', '/')
$javaProcess = $null

try {
    $javaProcess = Start-Process -FilePath "java" -WorkingDirectory $projectRoot `
        -ArgumentList @("-jar", $jar, "--spring.config.additional-location=optional:$configUri") `
        -NoNewWindow -PassThru

    $deadline = (Get-Date).AddSeconds(45)
    while ((Get-Date) -lt $deadline -and -not $javaProcess.HasExited) {
        if (Test-SosRunning) {
            Start-Process $homeUrl
            break
        }
        Start-Sleep -Milliseconds 500
    }

    $javaProcess.WaitForExit()
    exit $javaProcess.ExitCode
} finally {
    Stop-SosProcesses
    if ($javaProcess -and -not $javaProcess.HasExited) {
        Stop-Process -Id $javaProcess.Id -Force -ErrorAction SilentlyContinue
    }
}
