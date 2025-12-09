@echo off
cd /d %~dp0

copy /Y env.local .env >nul

rem поднимаем стек в фоне
docker compose --profile local up -d

echo.
echo Press any key to stop and remove local stack...
pause >nul

docker compose --profile local down -v
exit /b 0