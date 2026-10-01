param([Security.SecureString]$ApiKey)
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot '..\..\common\CredentialManager.ps1')
if ($null -eq $ApiKey) { $ApiKey = Read-Host 'API key Retool Repair Donate' -AsSecureString }
Save-SosCredential (Get-CredentialTarget 'retool/repair-donate' 'SOS-Automatismo-Retool-Repair-Donate') $ApiKey 'La API key Retool Repair Donate no puede estar vacia.' $true
