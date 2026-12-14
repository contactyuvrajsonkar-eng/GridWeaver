@echo off
rem Run with CALL from another batch file. Changes affect only the caller's CMD process.
setlocal EnableExtensions DisableDelayedExpansion
for %%I in ("%~dp0..") do set "GRIDWEAVER_PROJECT_ROOT=%%~fI"
set "GRIDWEAVER_JDK_DIRECTORY=%GRIDWEAVER_PROJECT_ROOT%\.tools\jdk-21"
set "GRIDWEAVER_JDK_COUNT=0"
set "GRIDWEAVER_JDK_HOME="
set "GRIDWEAVER_JAVA_VERSION="

if not exist "%GRIDWEAVER_JDK_DIRECTORY%\" goto :GridWeaverMissingJdk
for /d %%D in ("%GRIDWEAVER_JDK_DIRECTORY%\*") do call :GridWeaverCheckJdk "%%~fD"
if "%GRIDWEAVER_JDK_COUNT%"=="0" goto :GridWeaverMissingJdk
if not "%GRIDWEAVER_JDK_COUNT%"=="1" goto :GridWeaverMultipleJdks

rem Remove existing copies of this JDK bin before placing it first on PATH.
set "GRIDWEAVER_REMAINING_PATH="
for %%P in ("%PATH:;=" "%") do call :GridWeaverAppendPath "%%~P"
set "GRIDWEAVER_NEW_PATH=%GRIDWEAVER_JDK_HOME%\bin"
if defined GRIDWEAVER_REMAINING_PATH set "GRIDWEAVER_NEW_PATH=%GRIDWEAVER_NEW_PATH%;%GRIDWEAVER_REMAINING_PATH%"
if /i not "%~1"=="--quiet" echo GridWeaver JDK %GRIDWEAVER_JAVA_VERSION% selected for this CMD terminal: %GRIDWEAVER_JDK_HOME%
endlocal & set "JAVA_HOME=%GRIDWEAVER_JDK_HOME%" & set "PATH=%GRIDWEAVER_NEW_PATH%"
exit /b 0

:GridWeaverCheckJdk
if not exist "%~1\bin\java.exe" exit /b 0
if not exist "%~1\bin\javac.exe" exit /b 0
if not exist "%~1\release" exit /b 0
set "GRIDWEAVER_RELEASE_VERSION="
for /f "usebackq tokens=1,* delims==" %%V in ("%~1\release") do if "%%V"=="JAVA_VERSION" set "GRIDWEAVER_RELEASE_VERSION=%%~W"
if "%GRIDWEAVER_RELEASE_VERSION%"=="21" goto :GridWeaverValidJdk
if "%GRIDWEAVER_RELEASE_VERSION:~0,3%"=="21." goto :GridWeaverValidJdk
if "%GRIDWEAVER_RELEASE_VERSION:~0,3%"=="21-" goto :GridWeaverValidJdk
if "%GRIDWEAVER_RELEASE_VERSION:~0,3%"=="21+" goto :GridWeaverValidJdk
exit /b 0

:GridWeaverValidJdk
set /a GRIDWEAVER_JDK_COUNT+=1 >nul
set "GRIDWEAVER_JDK_HOME=%~1"
set "GRIDWEAVER_JAVA_VERSION=%GRIDWEAVER_RELEASE_VERSION%"
exit /b 0

:GridWeaverAppendPath
if "%~1"=="" exit /b 0
if /i "%~1"=="%GRIDWEAVER_JDK_HOME%\bin" exit /b 0
if /i "%~1"=="%GRIDWEAVER_JDK_HOME%\bin\" exit /b 0
if defined GRIDWEAVER_REMAINING_PATH goto :GridWeaverExtendPath
set "GRIDWEAVER_REMAINING_PATH=%~1"
exit /b 0

:GridWeaverExtendPath
set "GRIDWEAVER_REMAINING_PATH=%GRIDWEAVER_REMAINING_PATH%;%~1"
exit /b 0

:GridWeaverMissingJdk
>&2 echo ERROR: No valid project-local JDK 21 was found under "%GRIDWEAVER_JDK_DIRECTORY%".
>&2 echo Expected one JDK folder with bin\java.exe, bin\javac.exe and a release file whose JAVA_VERSION starts with 21.
endlocal & exit /b 1

:GridWeaverMultipleJdks
>&2 echo ERROR: Found %GRIDWEAVER_JDK_COUNT% valid JDK 21 folders under "%GRIDWEAVER_JDK_DIRECTORY%". Keep exactly one before continuing.
endlocal & exit /b 1
