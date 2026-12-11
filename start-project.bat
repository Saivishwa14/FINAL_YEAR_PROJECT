@echo off
setlocal
title AI Interview Coach - Startup Manager
echo ===================================================
echo   AI Interview Coach Launcher
echo ===================================================
echo.

powershell -NoProfile -Command "$backendPort = if ($env:SERVER_PORT) { [int]$env:SERVER_PORT } else { 8080 }; $mlPort = if ($env:PORT) { [int]$env:PORT } else { 5000 }; $listeners = [Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners(); $busy = $listeners.Where({ $_.Port -in $backendPort,$mlPort,5173 }).Port; if ($busy) { Write-Host ('Already in use: ' + ($busy -join ', ')); exit 1 }"
if errorlevel 1 (
    echo Close previous InterviewIQ service windows or free the listed ports, then retry.
    pause
    exit /b 1
)

if /I "%~1"=="postgres" (
    powershell -NoProfile -File "%~dp0database\start-postgres.ps1"
    if errorlevel 1 exit /b 1
    set "SPRING_PROFILES_ACTIVE=postgres"
)

if not defined JAVA_HOME if exist "%ProgramFiles%\Java\jdk-23\bin\java.exe" set "JAVA_HOME=%ProgramFiles%\Java\jdk-23"
if defined JAVA_HOME set "PATH=%JAVA_HOME%\bin;%PATH%"
if not defined FACE_LANDMARKER_MODEL if exist "%~dp0ml_service\models\face_landmarker.task" set "FACE_LANDMARKER_MODEL=%~dp0ml_service\models\face_landmarker.task"

echo Starting Backend Service (Spring Boot)...
start "Backend - Spring Boot" cmd /k "cd /d ""%~dp0backend"" && mvnw.cmd spring-boot:run"

echo Starting ML Service (Python)...
if exist "%~dp0ml_service\venv\Scripts\python.exe" (
    start "ML Service - Python" /D "%~dp0ml_service" cmd /k venv\Scripts\python.exe app.py
) else if exist "%~dp0ml_service\.venv\Scripts\python.exe" (
    start "ML Service - Python" /D "%~dp0ml_service" cmd /k .venv\Scripts\python.exe app.py
) else (
    start "ML Service - Python" /D "%~dp0ml_service" cmd /k python app.py
)

echo Starting Frontend Service (Vite + React)...
start "Frontend - Vite/React" cmd /k "cd /d ""%~dp0frontend"" && npm run dev -- --strictPort"

echo.
echo ===================================================
echo   Service windows opened. Wait for each service to finish starting.
echo   - Backend: http://localhost:8080
echo   - Frontend: http://localhost:5173
echo   - ML Service: http://localhost:5000
echo ===================================================
pause
