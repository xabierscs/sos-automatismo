@echo off
setlocal enabledelayedexpansion
set "OK=1"
echo === Verificando requisitos de SOS Automatismo ===
where java >nul 2>&1 || (echo [FALTA] Java 21+ & set "OK=0")
for /f "tokens=3" %%V in ('java -version 2^>^&1 ^| findstr /i "version"') do set "JAVA_VERSION=%%~V"
for /f "tokens=1 delims=." %%M in ("!JAVA_VERSION!") do set "JAVA_MAJOR=%%M"
if defined JAVA_MAJOR if !JAVA_MAJOR! LSS 21 (echo [FALTA] Java 21+ ^(detectado !JAVA_VERSION!^) & set "OK=0")
where aws >nul 2>&1 || (echo [FALTA] AWS CLI v2 & set "OK=0")
where session-manager-plugin >nul 2>&1 || (echo [FALTA] Session Manager Plugin & set "OK=0")
if defined SOS_AWS_PROFILE (
  set "PROFILE=%SOS_AWS_PROFILE%"
) else (
  set "PROFILE=resell-pro"
)
if not "!PROFILE!"=="your-sso-profile" (
  aws configure list-profiles 2>nul | findstr /x /i /c:"!PROFILE!" >nul || (echo [FALTA] Perfil AWS !PROFILE! & set "OK=0")
)
if "!OK!"=="1" (
  echo Requisitos disponibles.
  exit /b 0
) else (
  echo Faltan requisitos.
  exit /b 1
)
