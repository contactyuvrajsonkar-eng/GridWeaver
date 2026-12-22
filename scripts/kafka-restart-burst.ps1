param(
    [ValidateRange(1,50000)][int]$BeforeCount=50,
    [ValidateRange(1,50000)][int]$AfterCount=150,
    [switch]$RestartBroker,
    [string]$ReportPath='benchmarks/results/kafka/restart-burst-latest.json'
)
. (Join-Path $PSScriptRoot 'kafka-common.ps1')
$gridRunId=[Guid]::NewGuid().ToString('N')
$gridTopic="gridweaver.restart.$gridRunId"
$gridGroup="gridweaver-restart-$gridRunId"
$gridRestartWatch=[Diagnostics.Stopwatch]::StartNew()
$gridRestartReport=[ordered]@{ test='kafka-consumer-restart-burst'; status='running'; runId=$gridRunId; topic=$gridTopic; consumerGroup=$gridGroup; beforeCount=$BeforeCount; afterCount=$AfterCount; brokerRestartRequested=$RestartBroker.IsPresent; brokerImage=$script:GridKafkaImage; scope='Kafka CLI consumer offset recovery, not Harsh backend state recovery'; startedAtUtc=[DateTime]::UtcNow.ToString('o') }
try {
    Initialize-GridKafkaDocker
    Wait-GridKafkaReady
    [void](New-GridKafkaTopic $gridTopic)
    [void](Send-GridKafkaTelemetry $gridTopic (New-GridKafkaTelemetryLines $gridRunId $BeforeCount))
    $gridFirst=Receive-GridKafkaTelemetry $gridTopic $gridGroup $BeforeCount -FromBeginning -CommitOffsets
    [void](Test-GridKafkaTelemetryResult $gridFirst.Stdout $BeforeCount $gridRunId)
    $gridBefore=Get-GridKafkaGroupPosition $gridTopic $gridGroup
    if ($gridBefore.CurrentOffset -ne $BeforeCount -or $gridBefore.Lag -ne 0) { throw 'The first consumer did not commit the expected completed batch.' }
    $gridRestartReport.beforeRestart=$gridBefore
    if ($RestartBroker) {
        [void](Invoke-GridKafkaCompose @('restart','kafka') -TimeoutSeconds 90)
        Wait-GridKafkaReady
        $gridRestartReport.brokerRestarted=$true
    } else { $gridRestartReport.brokerRestarted=$false }
    # Consumer 1 has exited. Produce a bounded burst while that group has no member.
    [void](Send-GridKafkaTelemetry $gridTopic (New-GridKafkaTelemetryLines $gridRunId $AfterCount ($BeforeCount+1)))
    $gridLag=Get-GridKafkaGroupPosition $gridTopic $gridGroup
    if ($gridLag.CurrentOffset -ne $BeforeCount -or $gridLag.Lag -ne $AfterCount) { throw 'The offline consumer-group lag does not match the produced burst.' }
    $gridRestartReport.duringConsumerDowntime=$gridLag
    $gridSecond=Receive-GridKafkaTelemetry $gridTopic $gridGroup $AfterCount -CommitOffsets
    [void](Test-GridKafkaTelemetryResult $gridSecond.Stdout $AfterCount $gridRunId ($BeforeCount+1))
    $gridAfter=Get-GridKafkaGroupPosition $gridTopic $gridGroup
    if ($gridAfter.CurrentOffset -ne ($BeforeCount+$AfterCount) -or $gridAfter.Lag -ne 0) { throw 'The restarted consumer did not reach the expected offset with zero lag.' }
    $gridRestartReport.afterRecovery=$gridAfter
    $gridRestartReport.status='passed'
    $gridRestartReport.totalVerified=$BeforeCount+$AfterCount
    Write-Host "PASS: recovered $AfterCount burst records after consumer restart; lag returned to zero."
} catch {
    $gridRestartReport.status='failed'
    $gridRestartReport.error=$_.Exception.Message
    throw
} finally {
    $gridRestartWatch.Stop()
    $gridRestartReport.elapsedMs=$gridRestartWatch.ElapsedMilliseconds
    $gridRestartReport.finishedAtUtc=[DateTime]::UtcNow.ToString('o')
    Write-GridKafkaReport $gridRestartReport $ReportPath
}
