@echo off
setlocal EnableExtensions EnableDelayedExpansion

set "ROOT=%~dp0"
set "FRONTEND=%ROOT%frontend"

echo ============================================================
echo   SOS Automatismo - Instalacion del frontend
echo ============================================================
echo.

if not exist "%FRONTEND%\package.json" (
  echo [ERROR] No se encuentra frontend\package.json.
  echo         Ejecute este archivo desde el proyecto completo.
  goto :error
)

if not exist "%FRONTEND%\package-lock.json" (
  echo [ERROR] No se encuentra frontend\package-lock.json.
  echo         No es posible realizar una instalacion reproducible.
  goto :error
)

where node >nul 2>&1
if errorlevel 1 (
  echo [ERROR] Node.js no esta instalado o no esta disponible en PATH.
  echo.
  echo Instale Node.js 20 LTS o superior desde:
  echo   https://nodejs.org/
  echo.
  echo Alternativa con winget:
  echo   winget install OpenJS.NodeJS.LTS
  goto :error
)

where npm >nul 2>&1
if errorlevel 1 (
  echo [ERROR] npm no esta instalado o no esta disponible en PATH.
  echo         Reinstale Node.js 20 LTS o superior.
  goto :error
)

for /f "tokens=1 delims=." %%V in ('node -p "process.versions.node"') do set "NODE_MAJOR=%%V"
if not defined NODE_MAJOR (
  echo [ERROR] No se pudo determinar la version de Node.js.
  goto :error
)
if !NODE_MAJOR! LSS 20 (
  echo [ERROR] Se requiere Node.js 20 o superior.
  echo         Version detectada:
  node --version
  goto :error
)

echo [OK] Node.js:
node --version
echo [OK] npm:
call npm --version
echo.

pushd "%FRONTEND%" || goto :error

echo [1/3] Instalando dependencias con npm ci...
call npm ci
if errorlevel 1 goto :frontend_error
echo.

echo [2/3] Ejecutando tests del frontend...
call npm run test:run
if errorlevel 1 goto :frontend_error
echo.

echo [3/3] Generando build de produccion...
call npm run build
if errorlevel 1 goto :frontend_error
echo.

if not exist "%FRONTEND%\dist\index.html" (
  echo [ERROR] El build termino sin generar frontend\dist\index.html.
  goto :frontend_error
)

popd
echo ============================================================
echo   Frontend instalado y compilado correctamente
echo ============================================================
echo.
echo Dependencias: frontend\node_modules
echo Build:         frontend\dist
echo.
echo Para incluir este frontend en el JAR ejecute:
echo   mvn -f backend/pom.xml clean package
echo.
exit /b 0

:frontend_error
set "EXIT_CODE=%ERRORLEVEL%"
popd
echo.
echo [ERROR] La instalacion del frontend ha fallado.
if "%EXIT_CODE%"=="0" set "EXIT_CODE=1"
exit /b %EXIT_CODE%

:error
echo.
echo La instalacion no se ha completado.
exit /b 1
