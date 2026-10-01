param([Security.SecureString]$Authorization)
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot '..\common\CredentialManager.ps1')
if ($null -eq $Authorization) { $Authorization = Read-Host 'Authorization Basic para consultar creditos Donate' -AsSecureString }
Save-SosCredential (Get-CredentialTarget 'get_credit_donate' 'SOS-Automatismo-Get-Credit-Donate') $Authorization 'La autorizacion no puede estar vacia.' $true
