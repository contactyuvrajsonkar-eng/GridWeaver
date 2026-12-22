param([Parameter(Mandatory=$true)][ValidatePattern('^[a-zA-Z0-9._-]+$')][string]$ConsumerGroup)
. (Join-Path $PSScriptRoot 'kafka-common.ps1')
Initialize-GridKafkaDocker
$gridLag=Invoke-GridKafkaCli 'kafka-consumer-groups.sh' @('--bootstrap-server','kafka:19092','--describe','--group',$ConsumerGroup) -TimeoutSeconds 30
Write-Host $gridLag.Stdout.Trim()
if ($gridLag.Stderr) { Write-Host $gridLag.Stderr.Trim() }
