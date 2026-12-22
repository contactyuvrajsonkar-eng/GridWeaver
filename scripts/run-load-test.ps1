[CmdletBinding()]
param(
    [ValidateSet('small', '10k', 'storm')][string]$Profile = 'small',
    [ValidateRange(0, 86400)][int]$DurationSeconds = 0,
    [ValidateRange(0, 10000)][int]$Connections = 0,
    [ValidateRange(0, 50000)][int]$Devices = 0,
    [ValidateRange(0.01, 100)][double]$EventsPerDevicePerSecond = 1,
    [ValidateRange(1, 5000)][int]$ConnectRatePerSecond = 200,
    [ValidateRange(1, 3600)][int]$StartupTimeoutSeconds = 120,
    [ValidateRange(1, 65535)][int]$Port = 9000,
    [ValidateSet('solar', 'battery', 'consumer', 'mixed')][string]$DeviceType = 'solar',
    [ValidateSet('normal', 'storm', 'both')][string]$Scenario = 'both',
    [ValidateRange(0.0, 1.0)][double]$StormFactor = 0.1,
    [string[]]$JavaArgs = @('-Xms64m', '-Xmx512m'),
    [string]$JavaPath,
    [string]$OutputDirectory
)
$ErrorActionPreference = 'Stop'
$taskRoot = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
$taskReceiverJar = Join-Path $taskRoot 'benchmarks\target\gridweaver-benchmarks-1.0-SNAPSHOT.jar'
$taskSimulatorJar = Join-Path $taskRoot 'simulator\target\gridweaver-simulator-0.1.0-SNAPSHOT.jar'
foreach ($taskJar in @($taskReceiverJar, $taskSimulatorJar)) {
    if (-not (Test-Path -LiteralPath $taskJar)) { throw "Build both Maven modules before running. Missing: $taskJar" }
    $taskModule = if ($taskJar -eq $taskSimulatorJar) { 'simulator' } else { 'benchmarks' }
    $taskInputs = @(Get-ChildItem -LiteralPath (Join-Path $taskRoot "$taskModule\src\main") -Recurse -File) +
        @(Get-Item -LiteralPath (Join-Path $taskRoot "$taskModule\pom.xml"))
    $taskJarModified = (Get-Item -LiteralPath $taskJar).LastWriteTimeUtc
    if (@($taskInputs | Where-Object { $_.LastWriteTimeUtc -gt $taskJarModified }).Count) {
        throw "The $taskModule JAR predates its build inputs. Rebuild before measuring."
    }
}
switch ($Profile) {
    'small' { $taskDefaults = @{ connections = 100; devices = 100; duration = 15 } }
    '10k' { $taskDefaults = @{ connections = 10000; devices = 10000; duration = 600 } }
    'storm' { $taskDefaults = @{ connections = 10000; devices = 50000; duration = 60 } }
}
if ($Connections -eq 0) { $Connections = $taskDefaults.connections }
if ($Devices -eq 0) { $Devices = $taskDefaults.devices }
if ($DurationSeconds -eq 0) { $DurationSeconds = $taskDefaults.duration }
if ($Connections -gt $Devices) { throw 'Connections must not exceed Devices.' }
if (($DurationSeconds + $StartupTimeoutSeconds + 60) -gt 86400) {
    throw 'Measurement plus startup/cleanup allowance exceeds the receiver 86400-second limit. Shorten the requested duration.'
}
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
    $OutputDirectory = Join-Path $taskRoot ('output\benchmarks\load-' + $Profile + '-' + [DateTime]::UtcNow.ToString('yyyyMMddTHHmmssZ') + '-' + [Guid]::NewGuid().ToString('N').Substring(0, 8))
}
$OutputDirectory = [IO.Path]::GetFullPath($OutputDirectory)
New-Item -ItemType Directory -Path $OutputDirectory -Force | Out-Null
$taskReceiverReport = Join-Path $OutputDirectory 'receiver.json'
$taskSimulatorReport = Join-Path $OutputDirectory 'simulator.json'
$taskReady = Join-Path $OutputDirectory 'receiver.ready.json'
$taskStop = Join-Path $OutputDirectory 'receiver.stop'
if ((Test-Path -LiteralPath $taskReady) -or (Test-Path -LiteralPath $taskStop)) { throw 'Choose a fresh output directory without receiver control files.' }

function ConvertTo-TaskArgument([string]$Value) {
    if ($Value.Length -gt 0 -and $Value -notmatch '[\s"]') { return $Value }
    $taskQuoted = [regex]::Replace($Value, '(\\*)"', '${1}${1}\"')
    $taskQuoted = [regex]::Replace($taskQuoted, '(\\+)$', '${1}${1}')
    return '"' + $taskQuoted + '"'
}

function Start-TaskJava([string]$Name, [string[]]$Arguments) {
    $taskInfo = New-Object System.Diagnostics.ProcessStartInfo
    $taskInfo.FileName = $JavaPath
    $taskInfo.Arguments = ($Arguments | ForEach-Object { ConvertTo-TaskArgument $_ }) -join ' '
    $taskInfo.WorkingDirectory = $taskRoot
    $taskInfo.UseShellExecute = $false
    $taskInfo.CreateNoWindow = $true
    $taskInfo.RedirectStandardOutput = $true
    $taskInfo.RedirectStandardError = $true
    $taskProcess = New-Object System.Diagnostics.Process
    $taskProcess.StartInfo = $taskInfo
    if (-not $taskProcess.Start()) { $taskProcess.Dispose(); throw "Could not start $Name" }
    return [pscustomobject]@{ name = $Name; process = $taskProcess; stdout = $taskProcess.StandardOutput.ReadToEndAsync()
        stderr = $taskProcess.StandardError.ReadToEndAsync(); peakRssBytes = 0L; cpuMillis = 0.0; peakSampledNativeThreads = 0; sampleCount = 0 }
}

$taskSamples = New-Object 'System.Collections.Generic.List[object]'
$taskCounterSamples = New-Object 'System.Collections.Generic.List[object]'
$taskWatch = [Diagnostics.Stopwatch]::StartNew()
function Add-TaskSample($Child) {
    if ($null -eq $Child -or $Child.process.HasExited) { return }
    try {
        $Child.process.Refresh()
        $taskRss = $Child.process.WorkingSet64
        $Child.peakRssBytes = [Math]::Max($Child.peakRssBytes, [Math]::Max($taskRss, $Child.process.PeakWorkingSet64))
        $Child.cpuMillis = $Child.process.TotalProcessorTime.TotalMilliseconds
        $taskNativeThreads = $Child.process.Threads.Count
        $Child.peakSampledNativeThreads = [Math]::Max($Child.peakSampledNativeThreads, $taskNativeThreads)
        $Child.sampleCount++
        $taskSamples.Add([pscustomobject]@{ elapsedSeconds = $taskWatch.Elapsed.TotalSeconds; process = $Child.name
            pid = $Child.process.Id; rssBytes = $taskRss; cpuMillis = $Child.cpuMillis; nativeThreads = $taskNativeThreads })
    } catch [System.InvalidOperationException] { }
}

function Read-TaskJson([string]$Path) {
    if (-not (Test-Path -LiteralPath $Path)) { return $null }
    try { return (Get-Content -LiteralPath $Path -Raw | ConvertFrom-Json) } catch { return $null }
}

function Get-TaskMaximumSampleGap($Entries) {
    $taskTimes = @($Entries | ForEach-Object { [double]$_.elapsedSeconds } | Sort-Object)
    if ($taskTimes.Count -lt 2) { return $null }
    $taskMaximumGap = 0.0
    for ($taskTimeIndex = 1; $taskTimeIndex -lt $taskTimes.Count; $taskTimeIndex++) {
        $taskMaximumGap = [Math]::Max($taskMaximumGap, $taskTimes[$taskTimeIndex] - $taskTimes[$taskTimeIndex - 1])
    }
    return $taskMaximumGap
}

function Complete-TaskChild($Child) {
    if ($null -eq $Child) { return }
    $Child.process.WaitForExit()
    try {
        $Child.process.Refresh()
        $Child.peakRssBytes = [Math]::Max($Child.peakRssBytes, $Child.process.PeakWorkingSet64)
        $Child.cpuMillis = $Child.process.TotalProcessorTime.TotalMilliseconds
    } catch [System.InvalidOperationException] { }
    [IO.File]::WriteAllText((Join-Path $OutputDirectory ($Child.name + '.stdout.log')), $Child.stdout.GetAwaiter().GetResult())
    [IO.File]::WriteAllText((Join-Path $OutputDirectory ($Child.name + '.stderr.log')), $Child.stderr.GetAwaiter().GetResult())
}

$taskPhysicalMemory = $null
$taskProcessor = $null
try {
    $taskPhysicalMemory = (Get-CimInstance Win32_ComputerSystem).TotalPhysicalMemory
    $taskProcessor = (@(Get-CimInstance Win32_Processor | Select-Object -ExpandProperty Name) -join '; ')
} catch { }
$taskEnvironment = @{ profile = $Profile; loopbackOnly = $true; receiverIsTestHarness = $true; javaPath = $JavaPath
    simulatorJarSha256 = (Get-FileHash -LiteralPath $taskSimulatorJar -Algorithm SHA256).Hash
    receiverJarSha256 = (Get-FileHash -LiteralPath $taskReceiverJar -Algorithm SHA256).Hash
    javaVersion = $taskJavaVersion; javaArgs = $JavaArgs; os = [Environment]::OSVersion.VersionString
    physicalMemoryBytes = $taskPhysicalMemory; processor = $taskProcessor; logicalProcessors = [Environment]::ProcessorCount
    requestedConnections = $Connections; requestedDevices = $Devices; durationSeconds = $DurationSeconds
    eventsPerDevicePerSecond = $EventsPerDevicePerSecond; connectRatePerSecond = $ConnectRatePerSecond
    deviceType = $DeviceType; scenario = $Scenario; stormFactor = $StormFactor; tcpPort = $Port; identityMode = 'isolated'
    rssMethod = 'System.Diagnostics.Process.WorkingSet64 sampled every100ms plus observed PeakWorkingSet64; CPU TotalProcessorTime'
    limitations = @('Load generator and receiver share this host; no production backend or UI is measured.',
        'receivedFrames counts bounded UTF8 object-envelope frames, not full JSON Schema validation.',
        'framesSent means completed socket write, not server acknowledgment; retries can create raw duplicates.') }
$taskEnvironment | ConvertTo-Json -Depth 6 | Set-Content -LiteralPath (Join-Path $OutputDirectory 'environment.json') -Encoding UTF8
$taskReceiver = $null
$taskSimulator = $null
$taskFailure = $null
$taskRateText = $EventsPerDevicePerSecond.ToString('R', [Globalization.CultureInfo]::InvariantCulture)
try {
    $taskReceiverArguments = @($JavaArgs) + @('-cp', $taskReceiverJar, 'com.gridweaver.benchmarks.ReferenceTcpReceiver',
        '--host', '127.0.0.1', '--port', "$Port", '--report', $taskReceiverReport, '--ready-file', $taskReady,
        '--stop-file', $taskStop, '--duration-seconds', "$($DurationSeconds + $StartupTimeoutSeconds + 60)",
        '--max-connections', "$([Math]::Min(100000, [Math]::Max(20000, $Connections + 100)))")
    $taskReceiver = Start-TaskJava 'receiver' $taskReceiverArguments
    $taskReadyWatch = [Diagnostics.Stopwatch]::StartNew()
    while (-not (Test-Path -LiteralPath $taskReady)) {
        if ($taskReceiver.process.HasExited) { throw 'Receiver exited before readiness; check receiver.stderr.log.' }
        if ($taskReadyWatch.Elapsed.TotalSeconds -gt 30) { throw 'Receiver readiness timed out.' }
        Add-TaskSample $taskReceiver
        Start-Sleep -Milliseconds 100
    }
    $taskRateText = $EventsPerDevicePerSecond.ToString('R', [Globalization.CultureInfo]::InvariantCulture)
    $taskStormText = $StormFactor.ToString('R', [Globalization.CultureInfo]::InvariantCulture)
    $taskSimulatorArguments = @($JavaArgs) + @('-cp', $taskSimulatorJar, 'com.gridweaver.simulator.SimulatorMain',
        '--mode', 'tcp', '--identity-mode', 'isolated', '--host', '127.0.0.1', '--port', "$Port", '--devices', "$Devices", '--connections', "$Connections",
        '--device-type', $DeviceType, '--events-per-device-per-second', $taskRateText,
        '--duration-seconds', "$DurationSeconds", '--scenario', $Scenario, '--storm-after-seconds', "$([Math]::Floor($DurationSeconds / 2))",
        '--storm-factor', $taskStormText, '--connect-rate-per-second', "$ConnectRatePerSecond",
        '--connect-timeout-ms', '3000', '--startup-timeout-seconds', "$StartupTimeoutSeconds", '--write-timeout-ms', '5000',
        '--reconnect-attempts', '2', '--report', $taskSimulatorReport)
    $taskSimulator = Start-TaskJava 'simulator' $taskSimulatorArguments
    $taskNextCounter = 0.0
    $taskNextProgress = 10.0
    while (-not $taskSimulator.process.HasExited) {
        if ($taskReceiver.process.HasExited) { throw 'Reference receiver exited during the workload.' }
        Add-TaskSample $taskReceiver
        Add-TaskSample $taskSimulator
        if ($taskWatch.Elapsed.TotalSeconds -ge $taskNextCounter) {
            $taskReceiverNow = Read-TaskJson $taskReceiverReport
            if ($null -ne $taskReceiverNow) {
                $taskCounterSamples.Add([pscustomobject]@{ elapsedSeconds = $taskWatch.Elapsed.TotalSeconds
                    activeConnections = $taskReceiverNow.activeConnections; peakConnections = $taskReceiverNow.peakConnections
                    receivedFrames = $taskReceiverNow.receivedFrames; framingErrors = $taskReceiverNow.framingErrors })
            }
            $taskNextCounter = $taskWatch.Elapsed.TotalSeconds + 1
        }
        if ($taskWatch.Elapsed.TotalSeconds -ge $taskNextProgress) {
            Write-Host ("Load elapsed={0:F0}s active={1} receivedFrames={2}" -f $taskWatch.Elapsed.TotalSeconds,
                $taskReceiverNow.activeConnections, $taskReceiverNow.receivedFrames)
            $taskNextProgress = $taskWatch.Elapsed.TotalSeconds + 10
        }
        if ($taskWatch.Elapsed.TotalSeconds -gt ($DurationSeconds + $StartupTimeoutSeconds + 45)) { throw 'Simulator exceeded bounded overall timeout.' }
        Start-Sleep -Milliseconds 100
    }
    Complete-TaskChild $taskSimulator
    if ($taskSimulator.process.ExitCode -ne 0) { $taskFailure = "Simulator exited $($taskSimulator.process.ExitCode)." }
    $taskDrain = [Diagnostics.Stopwatch]::StartNew()
    while ($taskDrain.Elapsed.TotalSeconds -lt 10 -and -not $taskReceiver.process.HasExited) {
        Add-TaskSample $taskReceiver
        $taskCurrent = Read-TaskJson $taskReceiverReport
        if ($null -ne $taskCurrent -and $taskCurrent.activeConnections -eq 0) { break }
        Start-Sleep -Milliseconds 100
    }
} catch {
    $taskFailure = $_.Exception.Message
} finally {
    # These Process objects were created by this script. Never enumerate/kill unrelated Java processes.
    if ($null -ne $taskSimulator -and -not $taskSimulator.process.HasExited) {
        $taskSimulator.process.Kill()
        $taskSimulator.process.WaitForExit(5000) | Out-Null
    }
    if ($null -ne $taskReceiver -and -not $taskReceiver.process.HasExited) {
        [IO.File]::WriteAllText($taskStop, 'stop')
        if (-not $taskReceiver.process.WaitForExit(10000)) {
            $taskReceiver.process.Kill()
            $taskReceiver.process.WaitForExit(5000) | Out-Null
            if (-not $taskFailure) { $taskFailure = 'Receiver required forced cleanup after graceful shutdown timeout.' }
        }
    }
    foreach ($taskChild in @($taskSimulator, $taskReceiver)) {
        if ($null -ne $taskChild -and $taskChild.process.HasExited) { Complete-TaskChild $taskChild }
    }
    $taskSamples | Export-Csv -LiteralPath (Join-Path $OutputDirectory 'process-samples.csv')
    $taskCounterSamples | Export-Csv -LiteralPath (Join-Path $OutputDirectory 'receiver-samples.csv')
}
$taskSent = Read-TaskJson $taskSimulatorReport
$taskReceived = Read-TaskJson $taskReceiverReport
if ($null -eq $taskSent -or $null -eq $taskReceived) { if (-not $taskFailure) { $taskFailure = 'One or both runtime reports are missing/unreadable.' } }
$taskResources = @(
    foreach ($taskChild in @($taskSimulator, $taskReceiver)) {
        if ($null -ne $taskChild) {
            [pscustomobject]@{ name = $taskChild.name; peakRssBytes = $taskChild.peakRssBytes; processCpuMillis = $taskChild.cpuMillis
                peakSampledNativeThreads = $taskChild.peakSampledNativeThreads; sampleCount = $taskChild.sampleCount; exitCode = $taskChild.process.ExitCode
                maximumObservedSampleGapSeconds = (Get-TaskMaximumSampleGap @($taskSamples | Where-Object process -eq $taskChild.name)) }
        }
    }
)
$taskMatched = $null -ne $taskSent -and $null -ne $taskReceived -and $taskSent.framesSent -eq $taskReceived.receivedFrames
$taskScheduleLedger = $null
$taskScheduleBalanced = $false
$taskLedgerFields = @('plannedScheduleSlots', 'eligibleScheduleSlots', 'unreachedScheduleSlots', 'scheduleAccountingComplete',
    'measurementWindowSeconds', 'measurementDeadlineOvershootSeconds')
$taskMissingLedgerFields = if ($null -eq $taskSent) { $taskLedgerFields } else {
    @($taskLedgerFields | Where-Object { $taskSent.PSObject.Properties.Name -notcontains $_ })
}
if ($null -ne $taskSent -and $taskSent.reportSchemaVersion -eq '1.1' -and @($taskMissingLedgerFields).Count -eq 0) {
    $taskScheduleBalanced = $taskSent.scheduleAccountingComplete -eq $true -and
        [long]$taskSent.plannedScheduleSlots -eq ([long]$taskSent.eligibleScheduleSlots + [long]$taskSent.unreachedScheduleSlots) -and
        [long]$taskSent.eligibleScheduleSlots -eq ([long]$taskSent.framesSubmitted + [long]$taskSent.skippedScheduleSlots) -and
        [long]$taskSent.framesSubmitted -eq ([long]$taskSent.framesSent + [long]$taskSent.framesFailed + [long]$taskSent.framesPending)
    $taskScheduleLedger = @{ balanced = $taskScheduleBalanced; planned = $taskSent.plannedScheduleSlots
        eligible = $taskSent.eligibleScheduleSlots; unreached = $taskSent.unreachedScheduleSlots
        submitted = $taskSent.framesSubmitted; skipped = $taskSent.skippedScheduleSlots
        measurementWindowSeconds = $taskSent.measurementWindowSeconds; deadlineOvershootSeconds = $taskSent.measurementDeadlineOvershootSeconds }
}
if (-not $taskScheduleBalanced -and -not $taskFailure) {
    $taskFailure = 'Expected a balanced simulator report v1.1 schedule ledger. Rebuild a stale JAR or inspect the raw counters.'
}
$taskClean = $taskMatched -and $taskSent.framesFailed -eq 0 -and $taskSent.framesPending -eq 0 -and
    $taskSent.framesSubmitted -eq $taskSent.framesSent -and $taskSent.sendErrors -eq 0 -and $taskSent.framesRetried -eq 0 -and
    $taskReceived.framingErrors -eq 0 -and $taskReceived.rejectedConnections -eq 0 -and $taskSent.status -eq 'completed' -and
    $taskSent.connectedBeforeMeasurement -eq $Connections -and $taskSent.measurementMinConnections -ge $Connections -and
    $taskReceived.peakConnections -ge $Connections -and $taskSent.measurementElapsedSeconds -ge ($DurationSeconds - 0.1) -and $taskScheduleBalanced
if (-not $taskClean -and -not $taskFailure) { $taskFailure = 'Counters did not meet a clean zero-error sent/received match; inspect raw reports.' }
$taskNominalFrames = [long]$Devices * [long][Math]::Ceiling($EventsPerDevicePerSecond * $DurationSeconds)
if ($null -ne $taskScheduleLedger) { $taskNominalFrames = [long]$taskScheduleLedger.planned }
$taskRateAssessment = @{ nominalFrameBudget = $taskNominalFrames; requestedAggregateFramesPerSecond = $Devices * $EventsPerDevicePerSecond
    achievedAggregateFramesPerSecond = $null; achievedEventsPerDevicePerSecond = $null; missingFromNominalBudget = $null; nominalBudgetFullySent = $false
    note = 'Completed status verifies transport/counts/connections/duration. It does not certify uniform pacing or the requested message rate.' }
if ($null -ne $taskSent -and $taskSent.measurementElapsedSeconds -gt 0) {
    $taskRateAssessment.achievedAggregateFramesPerSecond = $taskSent.framesSent / $taskSent.measurementElapsedSeconds
    $taskRateAssessment.achievedEventsPerDevicePerSecond = $taskRateAssessment.achievedAggregateFramesPerSecond / $Devices
    $taskRateAssessment.missingFromNominalBudget = [Math]::Max(0L, $taskNominalFrames - [long]$taskSent.framesSent)
    $taskRateAssessment.nominalBudgetFullySent = [long]$taskSent.framesSent -eq $taskNominalFrames
}
$taskSummary = @{ status = $(if ($taskFailure) { 'failed' } else { 'completed' }); failure = $taskFailure; profile = $Profile
    counterMatch = $taskMatched; cleanZeroErrorMatch = $taskClean; simulator = $taskSent; receiver = $taskReceived
    resources = $taskResources; totalWallSeconds = $taskWatch.Elapsed.TotalSeconds; rateAssessment = $taskRateAssessment
    scheduleLedger = $taskScheduleLedger; maximumObservedReceiverSampleGapSeconds = (Get-TaskMaximumSampleGap $taskCounterSamples)
    samplingNote = 'Sample intervals are observed, not guaranteed. Large gaps can indicate host scheduling/suspension; retain them when interpreting throughput.' }
$taskSummary | ConvertTo-Json -Depth 12 | Set-Content -LiteralPath (Join-Path $OutputDirectory 'summary.json') -Encoding UTF8
$taskMarkdown = @('# Local socket load result', '',
    "Status: $($taskSummary.status). Profile: $Profile. Receiver is a local framing test harness, not Harsh's backend.", '',
    "Requested: $Connections sockets; $Devices logical devices; $DurationSeconds measured seconds after all connections are ready; $taskRateText events/device/second. Identity mode: isolated (new device IDs for this load run).", '',
    "Simulator framesSent: $($taskSent.framesSent). Receiver receivedFrames: $($taskReceived.receivedFrames). Exact raw count match: $taskMatched.",
    "Peak receiver sockets: $($taskReceived.peakConnections). Simulator measurementMinConnections: $($taskSent.measurementMinConnections).", '',
    "Requested aggregate frames/second: $($taskRateAssessment.requestedAggregateFramesPerSecond). Achieved: $($taskRateAssessment.achievedAggregateFramesPerSecond). Missing from nominal frame budget: $($taskRateAssessment.missingFromNominalBudget).",
    $taskRateAssessment.note, '',
    'Process resources (working-set RSS measured by the OS, not Java heap):', '', '| Process | Peak RSS MiB | CPU ms | Samples |', '| --- | --- | --- | --- |')
foreach ($taskResource in $taskResources) {
    $taskMarkdown += ('| {0} | {1:F2} | {2:F1} | {3} |' -f $taskResource.name, ($taskResource.peakRssBytes / 1MB), $taskResource.processCpuMillis, $taskResource.sampleCount)
}
$taskMarkdown += @('', 'No server acknowledgments, full JSON Schema validation, state engine, UI latency, or production performance are claimed by this harness. Raw reports retain failures and retry counters. Generator and receiver share the same host.')
if ($taskFailure) { $taskMarkdown += @('', "Failure: $taskFailure") }
[IO.File]::WriteAllLines((Join-Path $OutputDirectory 'result.md'), $taskMarkdown, (New-Object Text.UTF8Encoding $false))
foreach ($taskChild in @($taskSimulator, $taskReceiver)) { if ($null -ne $taskChild) { $taskChild.process.Dispose() } }
Write-Host "Reports: $OutputDirectory"
if ($taskFailure) { throw $taskFailure }
