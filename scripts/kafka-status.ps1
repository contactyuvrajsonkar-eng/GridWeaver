. (Join-Path $PSScriptRoot 'kafka-common.ps1')
Initialize-GridKafkaDocker
$gridStatus=Invoke-GridKafkaCompose @('ps','--all')
Write-Host $gridStatus.Stdout.Trim()
$gridTopics=Invoke-GridKafkaCli 'kafka-topics.sh' @('--bootstrap-server','kafka:19092','--list') -TimeoutSeconds 20 -AllowFailure
if ($gridTopics.ExitCode -eq 0) { Write-Host "Topics:`n$($gridTopics.Stdout.Trim())" }
else { Write-Host $gridTopics.Stderr; throw 'The local broker is not ready.' }
