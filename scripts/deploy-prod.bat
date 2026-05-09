@echo off
setlocal

cd /d "%~dp0\.."

echo ==> 공매딜스캔 production deploy started
powershell -ExecutionPolicy Bypass -File "%~dp0deploy-prod.ps1"

if errorlevel 1 (
    echo.
    echo Deployment failed.
    pause
    exit /b 1
)

echo.
echo Deployment finished successfully.
pause
