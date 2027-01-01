@echo off
setlocal EnableExtensions DisableDelayedExpansion
for %%I in ("%~dp0..") do set "GRIDWEAVER_PROJECT_ROOT=%%~fI"
where.exe python.exe >nul 2>nul
if errorlevel 1 goto :GridWeaverPythonMissing
python "%GRIDWEAVER_PROJECT_ROOT%\scripts\validate-contracts.py"
if errorlevel 1 exit /b 1
call "%~dp0build-local.cmd"
set "GRIDWEAVER_EXIT_CODE=%ERRORLEVEL%"
endlocal & exit /b %GRIDWEAVER_EXIT_CODE%

:GridWeaverPythonMissing
>&2 echo ERROR: Python was not found on PATH. Install Python 3.12 or newer and the dependencies from requirements-dev.txt.
endlocal & exit /b 1
