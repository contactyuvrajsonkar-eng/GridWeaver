. (Join-Path $PSScriptRoot 'kafka-common.ps1')
Initialize-GridKafkaDocker
Wait-GridKafkaReady
$gridTelemetryTopic=New-GridKafkaTopic -Topic 'gridweaver.telemetry.v1' -Partitions 6 -RetentionMs 86400000 -RetentionBytes 67108864
$gridDlqTopic=New-GridKafkaTopic -Topic 'gridweaver.telemetry.dlq.v1' -Partitions 3 -RetentionMs 604800000 -RetentionBytes 16777216
if ($gridTelemetryTopic.Stdout) { Write-Host $gridTelemetryTopic.Stdout.Trim() }
if ($gridDlqTopic.Stdout) { Write-Host $gridDlqTopic.Stdout.Trim() }
$gridDescription=Invoke-GridKafkaCli 'kafka-topics.sh' @('--bootstrap-server','kafka:19092','--describe','--topic','gridweaver.telemetry.*')
Write-Host $gridDescription.Stdout.Trim()
