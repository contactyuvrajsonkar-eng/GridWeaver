@echo off
call "%~dp0use-pwsh.cmd"
if errorlevel 1 exit /b 1
"%GRIDWEAVER_PWSH%" -NoProfile -File "%~dp0kafka-status.ps1" %*
exit /b %ERRORLEVEL%
