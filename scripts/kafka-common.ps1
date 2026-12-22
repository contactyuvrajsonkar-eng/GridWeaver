# Shared implementation for GridWeaver's local Kafka tools. Dot-source from the wrappers.
Set-StrictMode -Version 2.0
$ErrorActionPreference = 'Stop'
$script:GridKafkaRoot = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
$script:GridKafkaCompose = Join-Path $script:GridKafkaRoot 'infra/compose.yaml'
$script:GridKafkaImage = 'apache/kafka:4.1.2'
$script:GridKafkaDocker = $null
$script:GridKafkaContext = $null

function ConvertTo-GridKafkaArgument {
    param([AllowEmptyString()][string] $Value)
    if ($Value.Length -gt 0 -and $Value -notmatch '[\s"]') { return $Value }
    $gridArgumentBuilder = New-Object Text.StringBuilder
    [void]$gridArgumentBuilder.Append('"')
    $gridArgumentSlashes = 0
    foreach ($gridArgumentCharacter in $Value.ToCharArray()) {
        if ($gridArgumentCharacter -eq '\') { $gridArgumentSlashes++; continue }
        if ($gridArgumentCharacter -eq '"') {
            [void]$gridArgumentBuilder.Append(('\' * (2 * $gridArgumentSlashes + 1)))
        } else {
            [void]$gridArgumentBuilder.Append(('\' * $gridArgumentSlashes))
        }
        [void]$gridArgumentBuilder.Append($gridArgumentCharacter)
        $gridArgumentSlashes = 0
    }
    [void]$gridArgumentBuilder.Append(('\' * (2 * $gridArgumentSlashes)))
    [void]$gridArgumentBuilder.Append('"')
    return $gridArgumentBuilder.ToString()
}

function Invoke-GridKafkaProcess {
    param(
        [Parameter(Mandatory=$true)][string] $FileName,
        [Parameter(Mandatory=$true)][AllowEmptyString()][string[]] $Arguments,
        [AllowNull()][string] $InputText = $null,
        [ValidateRange(1,600)][int] $TimeoutSeconds = 90,
        [switch] $AllowFailure
    )
    $gridProcessInfo = New-Object Diagnostics.ProcessStartInfo
    $gridProcessInfo.FileName = $FileName
    $gridProcessInfo.Arguments = (($Arguments | ForEach-Object { ConvertTo-GridKafkaArgument $_ }) -join ' ')
    $gridProcessInfo.WorkingDirectory = $script:GridKafkaRoot
    $gridProcessInfo.UseShellExecute = $false
    $gridProcessInfo.CreateNoWindow = $true
    $gridProcessInfo.RedirectStandardOutput = $true
    $gridProcessInfo.RedirectStandardError = $true
    $gridProcessInfo.RedirectStandardInput = ($null -ne $InputText)
    $gridUtf8 = New-Object Text.UTF8Encoding($false)
    $gridProcessInfo.StandardOutputEncoding = $gridUtf8
    $gridProcessInfo.StandardErrorEncoding = $gridUtf8
    if ($gridProcessInfo.PSObject.Properties.Name -contains 'StandardInputEncoding') {
        $gridProcessInfo.StandardInputEncoding = $gridUtf8
    }
    $gridProcess = New-Object Diagnostics.Process
    $gridProcess.StartInfo = $gridProcessInfo
    $gridProcessWatch = [Diagnostics.Stopwatch]::StartNew()
    $gridProcessStarted = $false
    try {
        if (-not $gridProcess.Start()) { throw "Could not start $FileName." }
        $gridProcessStarted = $true
        $gridOutputTask = $gridProcess.StandardOutput.ReadToEndAsync()
        $gridErrorTask = $gridProcess.StandardError.ReadToEndAsync()
        if ($null -ne $InputText) {
            $gridWriteTask = $gridProcess.StandardInput.WriteAsync($InputText)
            if (-not $gridWriteTask.Wait($TimeoutSeconds * 1000)) {
                throw "Timed out writing input to the owned process $($gridProcess.Id)."
            }
            $gridProcess.StandardInput.Close()
        }
        $gridTimeRemaining = [Math]::Max(1, ($TimeoutSeconds * 1000) - [int]$gridProcessWatch.ElapsedMilliseconds)
        if (-not $gridProcess.WaitForExit($gridTimeRemaining)) {
            throw "Timed out after $TimeoutSeconds seconds: $FileName $($Arguments -join ' ')"
        }
        $gridOutput = $gridOutputTask.GetAwaiter().GetResult()
        $gridError = $gridErrorTask.GetAwaiter().GetResult()
        $gridResult = [pscustomobject]@{
            ExitCode = $gridProcess.ExitCode
            Stdout = $gridOutput
            Stderr = $gridError
            ElapsedMs = $gridProcessWatch.ElapsedMilliseconds
        }
        if ($gridResult.ExitCode -ne 0 -and -not $AllowFailure) {
            throw "Command exited $($gridResult.ExitCode): $FileName $($Arguments -join ' ')`n$gridError`n$gridOutput"
        }
        return $gridResult
    } finally {
        if ($gridProcessStarted -and -not $gridProcess.HasExited) {
            # Only this helper's own docker CLI process is terminated on a timeout.
            $gridProcess.Kill()
            [void]$gridProcess.WaitForExit(5000)
        }
        $gridProcess.Dispose()
        $gridProcessWatch.Stop()
    }
}

function Initialize-GridKafkaDocker {
    # Duplicate PATH entries may make Get-Command return multiple applications.
    # Preserve normal PATH priority and pass exactly one executable to ProcessStartInfo.
    $gridDockerApplication = Get-Command docker -CommandType Application -ErrorAction Stop | Select-Object -First 1
    $script:GridKafkaDocker = [string]$gridDockerApplication.Source
    if ([string]::IsNullOrWhiteSpace($script:GridKafkaDocker)) { throw 'Could not resolve the Docker executable.' }
    $gridContextResult = Invoke-GridKafkaProcess $script:GridKafkaDocker @('context','show') -TimeoutSeconds 15
    $script:GridKafkaContext = $gridContextResult.Stdout.Trim()
    if ([string]::IsNullOrWhiteSpace($script:GridKafkaContext)) { throw 'Docker has no selected context.' }
    $gridInspectResult = Invoke-GridKafkaProcess $script:GridKafkaDocker @('context','inspect',$script:GridKafkaContext) -TimeoutSeconds 15
    $gridInspect = @($gridInspectResult.Stdout | ConvertFrom-Json)
    $gridDockerEndpoint = [string]$gridInspect[0].Endpoints.docker.Host
    if ($gridDockerEndpoint -notmatch '^(npipe://|unix://)') {
        throw "This script manages local development infrastructure only; Docker context '$script:GridKafkaContext' is not a local pipe/socket."
    }
    # The explicit context below prevents DOCKER_HOST from silently redirecting work elsewhere.
}

function Get-GridKafkaComposeArguments {
    $gridComposeArguments = @('--context',$script:GridKafkaContext,'compose','--project-name','gridweaver-local','--file',$script:GridKafkaCompose)
    $gridEnvironmentFile = Join-Path $script:GridKafkaRoot 'infra/.env'
    if (Test-Path -LiteralPath $gridEnvironmentFile -PathType Leaf) { $gridComposeArguments += @('--env-file',$gridEnvironmentFile) }
    return $gridComposeArguments
}

function Invoke-GridKafkaCompose {
    param([string[]] $Arguments,[AllowNull()][string] $InputText=$null,[int]$TimeoutSeconds=90,[switch]$AllowFailure)
    return Invoke-GridKafkaProcess -FileName $script:GridKafkaDocker -Arguments (@(Get-GridKafkaComposeArguments) + $Arguments) -InputText $InputText -TimeoutSeconds $TimeoutSeconds -AllowFailure:$AllowFailure
}

function Invoke-GridKafkaCli {
    param([string]$Tool,[string[]]$Arguments,[AllowNull()][string]$InputText=$null,[int]$TimeoutSeconds=90,[switch]$AllowFailure)
    return Invoke-GridKafkaCompose -Arguments (@('exec','-T','kafka',"/opt/kafka/bin/$Tool") + $Arguments) -InputText $InputText -TimeoutSeconds $TimeoutSeconds -AllowFailure:$AllowFailure
}

function Wait-GridKafkaReady {
    param([int]$TimeoutSeconds=150)
    $gridReadyWatch = [Diagnostics.Stopwatch]::StartNew()
    while ($gridReadyWatch.Elapsed.TotalSeconds -lt $TimeoutSeconds) {
        $gridReady = Invoke-GridKafkaCli 'kafka-topics.sh' @('--bootstrap-server','kafka:19092','--list') -TimeoutSeconds 15 -AllowFailure
        if ($gridReady.ExitCode -eq 0) { return }
        Start-Sleep -Seconds 2
    }
    throw "GridWeaver Kafka did not become ready within $TimeoutSeconds seconds. Use scripts/kafka-status.ps1 and docker compose logs."
}

function New-GridKafkaTopic {
    param([string]$Topic,[int]$Partitions=1,[long]$RetentionMs=3600000,[long]$RetentionBytes=67108864)
    if ($Topic -notmatch '^[a-zA-Z0-9._-]{1,200}$') { throw 'Invalid Kafka topic name.' }
    return Invoke-GridKafkaCli 'kafka-topics.sh' @('--bootstrap-server','kafka:19092','--create','--if-not-exists','--topic',$Topic,'--partitions',[string]$Partitions,'--replication-factor','1','--config',"retention.ms=$RetentionMs",'--config',"retention.bytes=$RetentionBytes",'--config','cleanup.policy=delete','--config','segment.bytes=16777216','--config','max.message.bytes=131072','--config','min.insync.replicas=1')
}

function Write-GridKafkaReport {
    param([object]$Report,[string]$Path)
    if (-not [IO.Path]::IsPathRooted($Path)) { $Path=Join-Path $script:GridKafkaRoot $Path }
    $gridReportParent = Split-Path -Parent $Path
    [void](New-Item -ItemType Directory -Force -Path $gridReportParent)
    [IO.File]::WriteAllText($Path, ($Report | ConvertTo-Json -Depth 12), (New-Object Text.UTF8Encoding($false)))
    Write-Host "Report: $Path"
}

function New-GridKafkaTelemetryLines {
    param([string]$RunId,[int]$Count,[int]$StartSequence=1)
    $gridFixture = Get-Content -LiteralPath (Join-Path $script:GridKafkaRoot 'contracts/examples/normal.json') -Raw | ConvertFrom-Json
    $gridLines = New-Object 'Collections.Generic.List[string]'
    for ($gridSequence = $StartSequence; $gridSequence -lt ($StartSequence + $Count); $gridSequence++) {
        $gridFixture.eventId = [Guid]::NewGuid().ToString()
        $gridFixture.deviceId = "smoke-$($RunId.Substring(0,12))-solar-0001"
        $gridFixture.sequence = $gridSequence
        $gridFixture.observedAt = [DateTime]::UtcNow.ToString("yyyy-MM-dd'T'HH:mm:ss.fffffff'Z'",[Globalization.CultureInfo]::InvariantCulture)
        $gridJson = $gridFixture | ConvertTo-Json -Compress -Depth 10
        # Tab-separated key/value input; the Kafka value remains a strict telemetry object.
        $gridLines.Add("$($gridFixture.deviceId)`t$gridJson")
    }
    return (($gridLines -join "`n") + "`n")
}

function Send-GridKafkaTelemetry {
    param([string]$Topic,[string]$Lines)
    return Invoke-GridKafkaCli 'kafka-console-producer.sh' @('--bootstrap-server','kafka:19092','--topic',$Topic,'--property','parse.key=true','--property',"key.separator=`t",'--producer-property','acks=all','--producer-property','enable.idempotence=true','--producer-property','delivery.timeout.ms=30000','--producer-property','request.timeout.ms=10000','--producer-property','max.block.ms=10000','--producer-property','linger.ms=5') -InputText $Lines -TimeoutSeconds 90
}

function Receive-GridKafkaTelemetry {
    param([string]$Topic,[string]$Group,[int]$Count,[switch]$FromBeginning,[switch]$CommitOffsets)
    $gridConsumerArguments = @('--bootstrap-server','kafka:19092','--topic',$Topic,'--group',$Group,'--max-messages',[string]$Count,'--timeout-ms','20000','--consumer-property',"enable.auto.commit=$($CommitOffsets.IsPresent.ToString().ToLowerInvariant())",'--consumer-property','auto.commit.interval.ms=100','--consumer-property','auto.offset.reset=earliest','--property','print.key=false','--property','print.value=true')
    if ($FromBeginning) { $gridConsumerArguments += '--from-beginning' }
    return Invoke-GridKafkaCli 'kafka-console-consumer.sh' $gridConsumerArguments -TimeoutSeconds 90
}

function Test-GridKafkaTelemetryResult {
    param([string]$Text,[int]$ExpectedCount,[string]$RunId,[int]$StartSequence=1)
    $gridValues = @($Text -split '\r?\n' | Where-Object { -not [string]::IsNullOrWhiteSpace($_) })
    if ($gridValues.Count -ne $ExpectedCount) { throw "Expected $ExpectedCount records; received $($gridValues.Count)." }
    $gridSeen = New-Object 'Collections.Generic.HashSet[string]'
    for ($gridIndex=0;$gridIndex -lt $gridValues.Count;$gridIndex++) {
        $gridValue = $gridValues[$gridIndex] | ConvertFrom-Json
        $gridExpectedDevice="smoke-$($RunId.Substring(0,12))-solar-0001"
        if ($gridValue.deviceId -ne $gridExpectedDevice -or [long]$gridValue.sequence -ne ($StartSequence+$gridIndex)) { throw "Unexpected identity/order at record $gridIndex." }
        if (-not $gridSeen.Add([string]$gridValue.eventId)) { throw 'Duplicate event ID returned by Kafka.' }
        if ($gridValue.schemaVersion -ne '1.0' -or $gridValue.deviceType -ne 'SOLAR' -or $gridValue.fault -ne $false) { throw 'Kafka returned an unexpected telemetry value.' }
    }
    return [pscustomobject]@{ Count=$gridValues.Count; UniqueEventIds=$gridSeen.Count; Ordered=$true }
}

function Get-GridKafkaGroupPosition {
    param([string]$Topic,[string]$Group)
    $gridGroupResult=Invoke-GridKafkaCli 'kafka-consumer-groups.sh' @('--bootstrap-server','kafka:19092','--describe','--group',$Group) -TimeoutSeconds 30
    $gridGroupPattern='^\s*'+[regex]::Escape($Group)+'\s+'+[regex]::Escape($Topic)+'\s+0\s+(\d+)\s+(\d+)\s+(\d+)\s+'
    foreach ($gridGroupLine in ($gridGroupResult.Stdout -split '\r?\n')) {
        $gridGroupMatch=[regex]::Match($gridGroupLine,$gridGroupPattern)
        if ($gridGroupMatch.Success) {
            return [pscustomobject]@{ CurrentOffset=[long]$gridGroupMatch.Groups[1].Value; LogEndOffset=[long]$gridGroupMatch.Groups[2].Value; Lag=[long]$gridGroupMatch.Groups[3].Value; Raw=$gridGroupResult.Stdout }
        }
    }
    throw "No committed partition-0 offset was reported for $Group / $Topic. Raw output:`n$($gridGroupResult.Stdout)`n$($gridGroupResult.Stderr)"
}
