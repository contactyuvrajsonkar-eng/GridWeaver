@echo off
setlocal EnableExtensions DisableDelayedExpansion
for %%I in ("%~dp0..") do set "GRIDWEAVER_PROJECT_ROOT=%%~fI"
call "%~dp0use-java21.cmd" --quiet
set "GRIDWEAVER_EXIT_CODE=%ERRORLEVEL%"
if not "%GRIDWEAVER_EXIT_CODE%"=="0" goto :GridWeaverDone
set "GRIDWEAVER_BENCHMARK_JAR=%GRIDWEAVER_PROJECT_ROOT%\benchmarks\target\gridweaver-benchmarks-1.0-SNAPSHOT.jar"
if exist "%GRIDWEAVER_BENCHMARK_JAR%" goto :GridWeaverRun
echo Build benchmarks first: mvn.cmd -f benchmarks\pom.xml package 1>&2
set "GRIDWEAVER_EXIT_CODE=2"
goto :GridWeaverDone
:GridWeaverRun
"%JAVA_HOME%\bin\java.exe" -Xms64m -Xmx512m -cp "%GRIDWEAVER_BENCHMARK_JAR%" com.gridweaver.benchmarks.ReferenceTcpReceiver %*
set "GRIDWEAVER_EXIT_CODE=%ERRORLEVEL%"
:GridWeaverDone
endlocal & exit /b %GRIDWEAVER_EXIT_CODE%
