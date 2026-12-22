[CmdletBinding()]
param(
    [ValidateRange(1, 200000)][int]$Tasks = 50000,
    [ValidateRange(1, 1024)][int]$PlatformPool = 256,
    [ValidateRange(1, 5000)][int]$BlockingMillis = 100,
    [ValidateRange(1, 3600)][int]$TimeoutSeconds = 120,
    [ValidateRange(1, 20)][int]$Repeats = 3,
    [ValidateRange(0, 5)][int]$Warmups = 1,
    [string[]]$JavaArgs = @('-Xms64m', '-Xmx768m'),
    [string]$JavaPath,
    [string]$OutputDirectory
)
$ErrorActionPreference = 'Stop'
$taskRoot = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
$taskJar = Join-Path $taskRoot 'benchmarks\target\gridweaver-benchmarks-1.0-SNAPSHOT.jar'
if (-not (Test-Path -LiteralPath $taskJar)) { throw 'Build first: mvn.cmd -f benchmarks\pom.xml package' }
if (-not $JavaPath) {
    $taskCandidates = @(Get-ChildItem -LiteralPath (Join-Path $taskRoot '.tools\jdk-21') -Directory |
        ForEach-Object { Join-Path $_.FullName 'bin\java.exe' } | Where-Object { Test-Path -LiteralPath $_ })
    if ($taskCandidates.Count -ne 1) { throw 'Select one portable JDK 21 or pass -JavaPath.' }
    $JavaPath = $taskCandidates[0]
}
$JavaPath = (Resolve-Path -LiteralPath $JavaPath).Path
$taskJavaVersion = (& $JavaPath --version) -join "`n"
if ($LASTEXITCODE -ne 0 -or $taskJavaVersion -notmatch '(?m)(?:openjdk|java) 21(?:[. +]|$)') { throw 'Java 21 is required.' }
if (-not $OutputDirectory) {
    $OutputDirectory = Join-Path $taskRoot ('output\benchmarks\concurrency-' + [DateTime]::UtcNow.ToString('yyyyMMddTHHmmssZ') + '-' + [Guid]::NewGuid().ToString('N').Substring(0, 8))
}
$OutputDirectory = [IO.Path]::GetFullPath($OutputDirectory)
New-Item -ItemType Directory -Path $OutputDirectory -Force | Out-Null

function ConvertTo-TaskArgument([string]$Value) {
    if ($Value.Length -gt 0 -and $Value -notmatch '[\s"]') { return $Value }
    $taskQuoted = [regex]::Replace($Value, '(\\*)"', '${1}${1}\"')
    $taskQuoted = [regex]::Replace($taskQuoted, '(\\+)$', '${1}${1}')
    return '"' + $taskQuoted + '"'
}

function Invoke-TaskWorker([string]$Mode, [string]$Phase, [int]$Index) {
    $taskPrefix = Join-Path $OutputDirectory ("$Phase-$Index-$Mode")
    $taskReport = "$taskPrefix.json"
    $taskArguments = @($JavaArgs) + @('-cp', $taskJar, 'com.gridweaver.benchmarks.ConcurrencyBenchmark',
        '--mode', $Mode, '--tasks', "$Tasks", '--platform-pool', "$PlatformPool", '--blocking-millis', "$BlockingMillis",
        '--timeout-seconds', "$TimeoutSeconds", '--report', $taskReport)
    $taskStart = New-Object System.Diagnostics.ProcessStartInfo
    $taskStart.FileName = $JavaPath
    $taskStart.Arguments = ($taskArguments | ForEach-Object { ConvertTo-TaskArgument $_ }) -join ' '
    $taskStart.WorkingDirectory = $taskRoot
    $taskStart.UseShellExecute = $false
    $taskStart.CreateNoWindow = $true
    $taskStart.RedirectStandardOutput = $true
    $taskStart.RedirectStandardError = $true
    $taskProcess = New-Object System.Diagnostics.Process
    $taskProcess.StartInfo = $taskStart
    $taskSamples = New-Object 'System.Collections.Generic.List[object]'
    $taskWatch = [Diagnostics.Stopwatch]::StartNew()
    $taskPeakRss = 0L
    $taskCpuMs = 0.0
    $taskPeakNativeThreads = 0
    $taskStarted = $false
    try {
        if (-not $taskProcess.Start()) { throw 'Could not start benchmark worker.' }
        $taskStarted = $true
        $taskStdout = $taskProcess.StandardOutput.ReadToEndAsync()
        $taskStderr = $taskProcess.StandardError.ReadToEndAsync()
        while (-not $taskProcess.HasExited) {
            $taskProcess.Refresh()
            try {
                $taskRss = $taskProcess.WorkingSet64
                $taskPeakRss = [Math]::Max($taskPeakRss, [Math]::Max($taskRss, $taskProcess.PeakWorkingSet64))
                $taskCpuMs = $taskProcess.TotalProcessorTime.TotalMilliseconds
                $taskNativeThreads = $taskProcess.Threads.Count
                $taskPeakNativeThreads = [Math]::Max($taskPeakNativeThreads, $taskNativeThreads)
                $taskSamples.Add([pscustomobject]@{ elapsedSeconds = $taskWatch.Elapsed.TotalSeconds; rssBytes = $taskRss; cpuMillis = $taskCpuMs; nativeThreads = $taskNativeThreads })
            } catch [System.InvalidOperationException] { }
            if ($taskWatch.Elapsed.TotalSeconds -gt (2 * $TimeoutSeconds + 30)) { throw 'Worker process exceeded bounded startup/execution timeout.' }
            Start-Sleep -Milliseconds 50
        }
        $taskProcess.WaitForExit()
        try {
            $taskProcess.Refresh()
            $taskPeakRss = [Math]::Max($taskPeakRss, $taskProcess.PeakWorkingSet64)
            $taskCpuMs = $taskProcess.TotalProcessorTime.TotalMilliseconds
        } catch [System.InvalidOperationException] { }
        [IO.File]::WriteAllText("$taskPrefix.stdout.log", $taskStdout.GetAwaiter().GetResult())
        [IO.File]::WriteAllText("$taskPrefix.stderr.log", $taskStderr.GetAwaiter().GetResult())
        $taskSamples | Export-Csv -LiteralPath "$taskPrefix.samples.csv"
        if ($taskProcess.ExitCode -ne 0) { throw "Benchmark $Mode exited $($taskProcess.ExitCode); see $taskPrefix.stderr.log" }
        $taskResult = Get-Content -LiteralPath $taskReport -Raw | ConvertFrom-Json
        return [pscustomobject]@{
            phase = $Phase; run = $Index; mode = $Mode; tasks = $Tasks; platformPool = $PlatformPool; blockingMillis = $BlockingMillis
            waitingWorkersAtRelease = $taskResult.waitingWorkersAtRelease; peakLiveVirtualWorkers = $taskResult.peakLiveVirtualWorkers
            peakLivePlatformWorkers = $taskResult.peakLivePlatformWorkers; queuedTasksAtRelease = $taskResult.queuedTasksAtRelease
            completedTasks = $taskResult.completedTasks; elapsedSeconds = $taskResult.elapsedSeconds; setupSeconds = $taskResult.setupSeconds
            throughputTasksPerSecond = $taskResult.throughputTasksPerSecond; latencyP50Millis = $taskResult.latencyP50Millis
            latencyP95Millis = $taskResult.latencyP95Millis; latencyP99Millis = $taskResult.latencyP99Millis
            peakHeapUsedBytes = $taskResult.peakHeapUsedBytes; peakJvmPlatformThreads = $taskResult.peakJvmPlatformThreads
            peakRssBytes = $taskPeakRss; processCpuMillis = $taskCpuMs; peakSampledNativeThreads = $taskPeakNativeThreads
            wallSeconds = $taskWatch.Elapsed.TotalSeconds; rssSampleCount = $taskSamples.Count
        }
    } finally {
        if ($taskStarted -and -not $taskProcess.HasExited) { $taskProcess.Kill(); $taskProcess.WaitForExit(5000) | Out-Null }
        $taskProcess.Dispose()
    }
}

$taskPhysicalMemory = $null
$taskProcessor = $null
try {
    $taskPhysicalMemory = (Get-CimInstance Win32_ComputerSystem).TotalPhysicalMemory
    $taskProcessor = (@(Get-CimInstance Win32_Processor | Select-Object -ExpandProperty Name) -join '; ')
} catch { }
@{ javaPath = $JavaPath; javaVersion = $taskJavaVersion; javaArgs = $JavaArgs; logicalProcessors = [Environment]::ProcessorCount
   physicalMemoryBytes = $taskPhysicalMemory; processor = $taskProcessor; os = [Environment]::OSVersion.VersionString
   tasks = $Tasks; platformPool = $PlatformPool; blockingMillis = $BlockingMillis; repeats = $Repeats; warmups = $Warmups
   rssMethod = 'System.Diagnostics.Process.WorkingSet64 sampled every50ms plus observed PeakWorkingSet64; CPU TotalProcessorTime'
   latencyDefinition = 'Task completion minus shared gated release; includes platform queue waiting, excludes setup'
   workload = 'Timed wait simulating blocking I/O; no sockets and no state engine'
} | ConvertTo-Json -Depth 6 | Set-Content -LiteralPath (Join-Path $OutputDirectory 'environment.json') -Encoding UTF8
$taskRows = New-Object 'System.Collections.Generic.List[object]'
foreach ($taskPhase in @('warmup', 'measured')) {
    $taskCount = if ($taskPhase -eq 'warmup') { $Warmups } else { $Repeats }
    for ($taskIndex = 1; $taskIndex -le $taskCount; $taskIndex++) {
        $taskModes = if ($taskIndex % 2 -eq 1) { @('virtual', 'platform') } else { @('platform', 'virtual') }
        foreach ($taskMode in $taskModes) {
            Write-Host "Running $taskPhase $taskIndex/$taskCount mode=$taskMode tasks=$Tasks"
            $taskRows.Add((Invoke-TaskWorker $taskMode $taskPhase $taskIndex))
            $taskRows | Export-Csv -LiteralPath (Join-Path $OutputDirectory 'results.csv')
        }
    }
}
$taskSummary = New-Object 'System.Collections.Generic.List[string]'
$taskSummary.Add('# Concurrency comparison')
$taskSummary.Add('')
$taskSummary.Add('Measured locally; warmups excluded below. Each run uses a fresh JVM with identical arguments and logical work. A fresh warmup process checks the workload; it does not warm later JVMs.')
$taskSummary.Add('')
$taskSummary.Add('| Mode | Run | Workers at release | Queued | Throughput tasks/s | p95 completion ms | Peak RSS MiB | CPU ms |')
$taskSummary.Add('| --- | --- | --- | --- | --- | --- | --- | --- |')
foreach ($taskRow in @($taskRows | Where-Object phase -eq 'measured')) {
    $taskSummary.Add(('| {0} | {1} | {2} | {3} | {4:F1} | {5:F2} | {6:F2} | {7:F1} |' -f $taskRow.mode, $taskRow.run,
        $taskRow.waitingWorkersAtRelease, $taskRow.queuedTasksAtRelease, $taskRow.throughputTasksPerSecond,
        $taskRow.latencyP95Millis, ($taskRow.peakRssBytes / 1MB), $taskRow.processCpuMillis))
}
$taskSummary.Add('')
$taskSummary.Add('RSS is process working set, not Java heap. Peak JVM platform thread counts come from ThreadMXBean; virtual-worker counts are instrumented in this workload. Latency includes queue delay after release. Setup and process wall time are also in CSV/raw JSON.')
$taskSummary.Add('')
$taskSummary.Add('This timed-wait comparison does not prove socket capacity, CPU acceleration, a universal memory improvement, or the 50,000-device storm requirement. Assess both modes from the recorded results; no winner is assumed. OS/process samples and raw worker reports are retained.')
[IO.File]::WriteAllLines((Join-Path $OutputDirectory 'comparison.md'), $taskSummary, (New-Object Text.UTF8Encoding $false))
Write-Host "Reports: $OutputDirectory"
