[CmdletBinding()]
param([switch]$Stop, [switch]$Build, [switch]$SkipInstall, [string]$Serial)
& "$PSScriptRoot\start-a35.ps1" -Joint @PSBoundParameters
