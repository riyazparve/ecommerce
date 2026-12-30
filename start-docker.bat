@echo off
setlocal
cd /d "%~dp0"

where docker >nul 2>&1
if errorlevel 1 (
    echo Docker was not found. Install Docker Desktop and ensure docker is on PATH.
    goto failed
)

docker info >nul 2>&1
if errorlevel 1 (
    echo Docker is not running. Start Docker Desktop and try again.
    goto failed
)

if not defined JWT_SECRET (
    powershell.exe -NoProfile -ExecutionPolicy Bypass -Command "$ErrorActionPreference='Stop'; $envFile='.env'; $existing=if(Test-Path $envFile){Get-Content $envFile -Raw}else{''}; if($existing -notmatch 'JWT_SECRET=\S+'){$bytes=New-Object byte[] 32; $rng=[Security.Cryptography.RandomNumberGenerator]::Create(); $rng.GetBytes($bytes); $rng.Dispose(); Add-Content -Path $envFile -Value ('JWT_SECRET='+[Convert]::ToBase64String($bytes)) -Encoding ASCII}"
    if errorlevel 1 (
        echo Could not create or update the local JWT signing key in .env.
        goto failed
    )
)

docker compose up --build -d
if errorlevel 1 (
    echo Docker Compose failed to start the applications.
    goto failed
)

echo.
echo All applications have been started.
docker compose ps
echo.
echo Eureka dashboard: http://127.0.0.1:8761
echo To view logs: docker compose logs -f
echo To stop: docker compose down
pause
exit /b 0

:failed
pause
exit /b 1
