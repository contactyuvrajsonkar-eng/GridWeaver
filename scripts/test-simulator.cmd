@echo off
setlocal EnableExtensions DisableDelayedExpansion
for %%I in ("%~dp0..") do set "GRIDWEAVER_PROJECT_ROOT=%%~fI"
call "%~dp0use-java21.cmd" --quiet
set "GRIDWEAVER_EXIT_CODE=%ERRORLEVEL%"
if not "%GRIDWEAVER_EXIT_CODE%"=="0" goto :GridWeaverDone

if not defined MAVEN_OPTS set "MAVEN_OPTS=-Xms64m -Xmx512m"
call mvn.cmd -B -f "%GRIDWEAVER_PROJECT_ROOT%\simulator\pom.xml" test
set "GRIDWEAVER_EXIT_CODE=%ERRORLEVEL%"

:GridWeaverDone
endlocal & exit /b %GRIDWEAVER_EXIT_CODE%
