@echo off
setlocal EnableExtensions DisableDelayedExpansion
for %%I in ("%~dp0..") do set "GRIDWEAVER_PROJECT_ROOT=%%~fI"
call "%~dp0use-java21.cmd" --quiet
if errorlevel 1 exit /b 1
where.exe mvn.cmd >nul 2>nul
if errorlevel 1 goto :GridWeaverMavenMissing
call mvn.cmd -B -f "%GRIDWEAVER_PROJECT_ROOT%\pom.xml" verify
set "GRIDWEAVER_EXIT_CODE=%ERRORLEVEL%"
endlocal & exit /b %GRIDWEAVER_EXIT_CODE%

:GridWeaverMavenMissing
>&2 echo ERROR: Maven was not found on PATH. Install Maven and open a new CMD terminal before running this helper.
endlocal & exit /b 1
