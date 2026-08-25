@echo off
echo Starting Redis Server...
start "" "C:\Users\phamh\redis\redis-server.exe" "C:\Users\phamh\redis\redis.windows.conf"
echo Redis is running in background on port 6379.
timeout /t 2 /nobreak >nul
"C:\Users\phamh\redis\redis-cli.exe" ping
