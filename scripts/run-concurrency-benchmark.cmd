@echo off
setlocal EnableExtensions DisableDelayedExpansion
call "%~dp0use-pwsh.cmd"
set "GRIDWEAVER_EXIT_CODE=%ERRORLEVEL%"
if not "%GRIDWEAVER_EXIT_CODE%"=="0" goto :GridWeaverDone
"%GRIDWEAVER_PWSH%" -NoProfile -File "%~dp0run-concurrency-benchmark.ps1" %*
set "GRIDWEAVER_EXIT_CODE=%ERRORLEVEL%"
:GridWeaverDone
endlocal & exit /b %GRIDWEAVER_EXIT_CODE%
