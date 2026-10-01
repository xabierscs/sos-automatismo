param([Security.SecureString]$JiraToken)
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot '..\common\CredentialManager.ps1')
if ($null -eq $JiraToken) { $JiraToken = Read-Host 'Bearer token de Jira' -AsSecureString }
Save-SosCredential (Get-CredentialTarget 'jira' 'SOS-Automatismo-Jira') $JiraToken 'El token no puede estar vacio.' $true
