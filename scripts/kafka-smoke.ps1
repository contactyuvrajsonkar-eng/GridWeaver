param(
    [ValidateRange(1,50000)][int]$Count=100,
    [string]$ReportPath='benchmarks/results/kafka/smoke-latest.json'
)
. (Join-Path $PSScriptRoot 'kafka-common.ps1')
$gridRunId=[Guid]::NewGuid().ToString('N')
$gridTopic="gridweaver.smoke.$gridRunId"
$gridGroup="gridweaver-smoke-$gridRunId"
$gridSmokeWatch=[Diagnostics.Stopwatch]::StartNew()
$gridSmokeReport=[ordered]@{ test='kafka-cli-roundtrip'; status='running'; runId=$gridRunId; topic=$gridTopic; consumerGroup=$gridGroup; expectedCount=$Count; brokerImage=$script:GridKafkaImage; scope='Kafka infrastructure CLI roundtrip; not the Harsh application pipeline'; startedAtUtc=[DateTime]::UtcNow.ToString('o') }
try {
    Initialize-GridKafkaDocker
    Wait-GridKafkaReady
    [void](New-GridKafkaTopic $gridTopic)
    $gridSend=Send-GridKafkaTelemetry $gridTopic (New-GridKafkaTelemetryLines $gridRunId $Count)
    $gridReceive=Receive-GridKafkaTelemetry $gridTopic $gridGroup $Count -FromBeginning
    $gridCheck=Test-GridKafkaTelemetryResult $gridReceive.Stdout $Count $gridRunId
    $gridSmokeReport.status='passed'
    $gridSmokeReport.receivedCount=$gridCheck.Count
    $gridSmokeReport.uniqueEventIds=$gridCheck.UniqueEventIds
    $gridSmokeReport.ordered=$gridCheck.Ordered
    $gridSmokeReport.producerExitCode=$gridSend.ExitCode
    $gridSmokeReport.consumerExitCode=$gridReceive.ExitCode
    Write-Host "PASS: $Count schema-shaped telemetry values survived the broker roundtrip in order."
} catch {
    $gridSmokeReport.status='failed'
    $gridSmokeReport.error=$_.Exception.Message
    throw
} finally {
    $gridSmokeWatch.Stop()
    $gridSmokeReport.elapsedMs=$gridSmokeWatch.ElapsedMilliseconds
    $gridSmokeReport.finishedAtUtc=[DateTime]::UtcNow.ToString('o')
    Write-GridKafkaReport $gridSmokeReport $ReportPath
}
