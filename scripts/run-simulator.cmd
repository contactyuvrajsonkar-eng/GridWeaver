@echo off
setlocal EnableExtensions DisableDelayedExpansion
for %%I in ("%~dp0..") do set "GRIDWEAVER_PROJECT_ROOT=%%~fI"
call "%~dp0use-java21.cmd" --quiet
set "GRIDWEAVER_EXIT_CODE=%ERRORLEVEL%"
if not "%GRIDWEAVER_EXIT_CODE%"=="0" goto :GridWeaverDone

set "GRIDWEAVER_CLASSES=%GRIDWEAVER_PROJECT_ROOT%\simulator\target\classes"
if not exist "%GRIDWEAVER_CLASSES%\" mkdir "%GRIDWEAVER_CLASSES%" >nul
set "GRIDWEAVER_EXIT_CODE=%ERRORLEVEL%"
if not "%GRIDWEAVER_EXIT_CODE%"=="0" goto :GridWeaverDone

"%JAVA_HOME%\bin\javac.exe" --release 21 -encoding UTF-8 -d "%GRIDWEAVER_CLASSES%" "%GRIDWEAVER_PROJECT_ROOT%\simulator\src\main\java\com\gridweaver\simulator\SolarTelemetryEvent.java" "%GRIDWEAVER_PROJECT_ROOT%\simulator\src\main\java\com\gridweaver\simulator\SimulatorMain.java"
set "GRIDWEAVER_EXIT_CODE=%ERRORLEVEL%"
if not "%GRIDWEAVER_EXIT_CODE%"=="0" goto :GridWeaverDone

"%JAVA_HOME%\bin\java.exe" -cp "%GRIDWEAVER_CLASSES%" com.gridweaver.simulator.SimulatorMain %*
set "GRIDWEAVER_EXIT_CODE=%ERRORLEVEL%"

:GridWeaverDone
endlocal & exit /b %GRIDWEAVER_EXIT_CODE%
