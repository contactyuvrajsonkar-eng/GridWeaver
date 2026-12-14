# Dot-source this script to select GridWeaver's portable JDK for this terminal:
# . .\scripts\use-java21.ps1
# JAVA_HOME and PATH are changed only in the current PowerShell process.

& {
    $gridWeaverProjectRoot = [System.IO.Path]::GetFullPath(
        (Join-Path -Path $PSScriptRoot -ChildPath '..')
    )
    $gridWeaverJdkDirectory = Join-Path -Path $gridWeaverProjectRoot -ChildPath '.tools\jdk-21'

    if (-not (Test-Path -LiteralPath $gridWeaverJdkDirectory -PathType Container)) {
        throw "GridWeaver's portable JDK 21 is missing. Expected one JDK folder under '$gridWeaverJdkDirectory' with a release file, bin\java.exe and bin\javac.exe."
    }

    $gridWeaverJdkCandidates = @(
        foreach ($gridWeaverJdkFolder in (Get-ChildItem -LiteralPath $gridWeaverJdkDirectory -Directory -ErrorAction Stop)) {
            $gridWeaverReleasePath = Join-Path -Path $gridWeaverJdkFolder.FullName -ChildPath 'release'
            $gridWeaverJavaPath = Join-Path -Path $gridWeaverJdkFolder.FullName -ChildPath 'bin\java.exe'
            $gridWeaverJavacPath = Join-Path -Path $gridWeaverJdkFolder.FullName -ChildPath 'bin\javac.exe'

            if (-not ((Test-Path -LiteralPath $gridWeaverReleasePath -PathType Leaf) -and
                      (Test-Path -LiteralPath $gridWeaverJavaPath -PathType Leaf) -and
                      (Test-Path -LiteralPath $gridWeaverJavacPath -PathType Leaf))) {
                continue
            }

            $gridWeaverReleaseText = [System.IO.File]::ReadAllText($gridWeaverReleasePath)
            $gridWeaverVersionMatch = [regex]::Match(
                $gridWeaverReleaseText,
                '(?m)^\s*JAVA_VERSION\s*=\s*"(?<version>[^"]+)"\s*$'
            )
            if (-not $gridWeaverVersionMatch.Success) {
                continue
            }

            $gridWeaverJavaVersion = $gridWeaverVersionMatch.Groups['version'].Value
            if ($gridWeaverJavaVersion -notmatch '^21(?:[.+-]|$)') {
                continue
            }

            [pscustomobject]@{
                Directory = $gridWeaverJdkFolder.FullName
                Version = $gridWeaverJavaVersion
            }
        }
    )

    if ($gridWeaverJdkCandidates.Count -eq 0) {
        throw "No valid portable JDK 21 was found under '$gridWeaverJdkDirectory'. Each JDK folder must contain bin\java.exe, bin\javac.exe and a release file whose JAVA_VERSION starts with 21."
    }
    if ($gridWeaverJdkCandidates.Count -gt 1) {
        $gridWeaverCandidatePaths = ($gridWeaverJdkCandidates.Directory | ForEach-Object { "'$_'" }) -join ', '
        throw "Multiple valid portable JDK 21 folders were found: $gridWeaverCandidatePaths. Keep exactly one JDK folder under '$gridWeaverJdkDirectory' before running this script."
    }

    function Get-GridWeaverComparablePath {
        param([string] $GridWeaverPath)

        $gridWeaverComparablePath = [Environment]::ExpandEnvironmentVariables(
            $GridWeaverPath.Trim().Trim('"')
        )
        try {
            $gridWeaverComparablePath = [System.IO.Path]::GetFullPath($gridWeaverComparablePath)
        }
        catch {
            # Preserve unusual PATH entries; they should not prevent JDK selection.
        }
        return $gridWeaverComparablePath.Replace('/', '\').TrimEnd('\')
    }

    $gridWeaverSelectedJdk = $gridWeaverJdkCandidates[0]
    $gridWeaverSelectedBin = Join-Path -Path $gridWeaverSelectedJdk.Directory -ChildPath 'bin'
    $gridWeaverComparableBin = Get-GridWeaverComparablePath -GridWeaverPath $gridWeaverSelectedBin
    $gridWeaverRemainingPath = @(
        foreach ($gridWeaverPathEntry in ($env:PATH -split [regex]::Escape([string][System.IO.Path]::PathSeparator))) {
            if ([string]::IsNullOrWhiteSpace($gridWeaverPathEntry)) {
                continue
            }
            $gridWeaverComparableEntry = Get-GridWeaverComparablePath -GridWeaverPath $gridWeaverPathEntry
            if (-not [string]::Equals(
                $gridWeaverComparableEntry,
                $gridWeaverComparableBin,
                [System.StringComparison]::OrdinalIgnoreCase
            )) {
                $gridWeaverPathEntry
            }
        }
    )

    $env:JAVA_HOME = $gridWeaverSelectedJdk.Directory
    $env:PATH = (@($gridWeaverSelectedBin) + $gridWeaverRemainingPath) -join [System.IO.Path]::PathSeparator

    Write-Host "GridWeaver JDK $($gridWeaverSelectedJdk.Version) selected for this terminal: $env:JAVA_HOME"
}
