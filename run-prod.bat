@echo off
cd /d %~dp0
copy /Y env.prod .env >nul

echo Starting file-service with profile=prod...
docker compose -f docker-compose.yml --profile prod up -d

echo.
docker compose -f docker-compose.yml ps

echo.
echo Press any key to stop prod stack...
pause >nul

docker compose -f docker-compose.yml --profile prod down

exit /b 0