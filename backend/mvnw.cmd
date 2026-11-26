@echo off
setlocal
powershell -ExecutionPolicy Bypass -NoProfile -File "%~dp0.mvn\wrapper\mvnw.ps1" %*
exit /b %ERRORLEVEL%
