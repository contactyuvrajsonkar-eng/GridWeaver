. (Join-Path $PSScriptRoot 'kafka-common.ps1')
Initialize-GridKafkaDocker
$gridStop=Invoke-GridKafkaCompose @('stop','kafka') -TimeoutSeconds 60
Write-Host $gridStop.Stdout
Write-Host $gridStop.Stderr
Write-Host 'Stopped only GridWeaver Kafka. The named data volume is retained.'
