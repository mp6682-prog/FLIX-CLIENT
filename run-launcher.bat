@echo off
setlocal
cd /d "%~dp0"
where java >nul 2>nul || (
  echo Java 21 or newer is required.
  pause
  exit /b 1
)
java -jar build\libs\flix-client-launcher-3.2.1.jar
