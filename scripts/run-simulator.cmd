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

set "GRIDWEAVER_SOURCE_LIST=%GRIDWEAVER_CLASSES%\main-sources.args"
type nul > "%GRIDWEAVER_SOURCE_LIST%"
for /r "%GRIDWEAVER_PROJECT_ROOT%\simulator\src\main\java" %%S in (*.java) do call :GridWeaverAppendSource "%%~fS"
"%JAVA_HOME%\bin\javac.exe" --release 21 -encoding UTF-8 -d "%GRIDWEAVER_CLASSES%" @"%GRIDWEAVER_SOURCE_LIST%"
set "GRIDWEAVER_EXIT_CODE=%ERRORLEVEL%"
if not "%GRIDWEAVER_EXIT_CODE%"=="0" goto :GridWeaverDone

if not defined GRIDWEAVER_JAVA_OPTS set "GRIDWEAVER_JAVA_OPTS=-Xms64m -Xmx512m"
"%JAVA_HOME%\bin\java.exe" %GRIDWEAVER_JAVA_OPTS% "-Dgridweaver.root=%GRIDWEAVER_PROJECT_ROOT%" -cp "%GRIDWEAVER_CLASSES%" com.gridweaver.simulator.SimulatorMain %*
set "GRIDWEAVER_EXIT_CODE=%ERRORLEVEL%"

:GridWeaverDone
endlocal & exit /b %GRIDWEAVER_EXIT_CODE%

:GridWeaverAppendSource
set "GRIDWEAVER_SOURCE_PATH=%~1"
>> "%GRIDWEAVER_SOURCE_LIST%" echo "%GRIDWEAVER_SOURCE_PATH:\=/%"
exit /b 0
