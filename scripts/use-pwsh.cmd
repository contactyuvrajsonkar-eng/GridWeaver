@echo off
rem Resolve an existing PowerShell 7 host without changing policy or global PATH.
setlocal EnableExtensions DisableDelayedExpansion
set "GRIDWEAVER_RESOLVED_PWSH="
for /f "delims=" %%P in ('where.exe pwsh.exe 2^>nul') do if not defined GRIDWEAVER_RESOLVED_PWSH set "GRIDWEAVER_RESOLVED_PWSH=%%P"
if defined GRIDWEAVER_RESOLVED_PWSH goto :GridWeaverPwshFound
if exist "%ProgramFiles%\PowerShell\7\pwsh.exe" set "GRIDWEAVER_RESOLVED_PWSH=%ProgramFiles%\PowerShell\7\pwsh.exe"
if defined GRIDWEAVER_RESOLVED_PWSH goto :GridWeaverPwshFound
if exist "%~dp0..\.tools\pwsh-path.txt" set /p "GRIDWEAVER_RESOLVED_PWSH="<"%~dp0..\.tools\pwsh-path.txt"
if not defined GRIDWEAVER_RESOLVED_PWSH goto :GridWeaverPwshMissing
if not exist "%GRIDWEAVER_RESOLVED_PWSH%" goto :GridWeaverPwshMissing

:GridWeaverPwshFound
"%GRIDWEAVER_RESOLVED_PWSH%" -NoLogo -NoProfile -NonInteractive -Command "if ($PSVersionTable.PSVersion.Major -lt 7) { exit 1 }" >nul 2>nul
if errorlevel 1 goto :GridWeaverPwshUnsupported
endlocal & set "GRIDWEAVER_PWSH=%GRIDWEAVER_RESOLVED_PWSH%"
exit /b 0

:GridWeaverPwshUnsupported
>&2 echo ERROR: The selected PowerShell executable did not start as PowerShell 7 or newer: "%GRIDWEAVER_RESOLVED_PWSH%".
>&2 echo Select an existing PowerShell 7 installation on PATH or in the project-local runtime receipt.
endlocal & exit /b 1

:GridWeaverPwshMissing
>&2 echo ERROR: PowerShell 7 was not found. Install it normally or provide a valid local .tools\pwsh-path.txt containing the existing pwsh.exe path.
>&2 echo No execution-policy or system PATH changes are made by GridWeaver.
endlocal & exit /b 1
