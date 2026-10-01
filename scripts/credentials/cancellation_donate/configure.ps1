param([Security.SecureString]$Authorization)
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot '..\common\CredentialManager.ps1')
if ($null -eq $Authorization) { $Authorization = Read-Host 'Authorization Basic para cancelar Donate' -AsSecureString }
Save-SosCredential (Get-CredentialTarget 'cancellation_donate' 'SOS-Automatismo-Cancellation-Donate') $Authorization 'La autorizacion no puede estar vacia.' $true
