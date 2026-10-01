param([Security.SecureString]$ApiKey)
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot '..\..\common\CredentialManager.ps1')
if ($null -eq $ApiKey) { $ApiKey = Read-Host 'API key Retool Resell' -AsSecureString }
Save-SosCredential (Get-CredentialTarget 'retool/resell' 'SOS-Automatismo-Retool') $ApiKey 'La API key Retool Resell no puede estar vacia.' $true
