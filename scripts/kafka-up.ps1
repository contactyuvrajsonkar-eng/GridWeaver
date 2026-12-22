param([ValidateRange(30,600)][int]$TimeoutSeconds=150)
. (Join-Path $PSScriptRoot 'kafka-common.ps1')
Initialize-GridKafkaDocker
$gridUp=Invoke-GridKafkaCompose @('up','--detach','kafka') -TimeoutSeconds 600
if ($gridUp.Stdout) { Write-Host $gridUp.Stdout.Trim() }
if ($gridUp.Stderr) { Write-Host $gridUp.Stderr.Trim() }
Write-Host 'Waiting for the local GridWeaver Kafka broker...'
Wait-GridKafkaReady -TimeoutSeconds $TimeoutSeconds
& (Join-Path $PSScriptRoot 'kafka-topics.ps1')
Write-Host 'GridWeaver Kafka ready. Default host endpoint: 127.0.0.1:19092 (override in infra/.env); Docker network: kafka:19092.'
