param([Security.SecureString]$ClientId, [Security.SecureString]$ClientSecret, [Security.SecureString]$Resource)
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot '..\common\CredentialManager.ps1')
if ($null -eq $ClientId) { $ClientId = Read-Host 'Client ID de DataGravity' -AsSecureString }
Save-SosCredential (Get-CredentialTarget 'datagravity' 'SOS-Automatismo-CuadreTEC-ClientId') $ClientId 'El client ID no puede estar vacio.' $true
if ($null -eq $ClientSecret) { $ClientSecret = Read-Host 'Value del client secret de DataGravity (no Secret ID)' -AsSecureString }
Save-SosCredential (Get-CredentialTarget 'datagravity' 'SOS-Automatismo-CuadreTEC-ClientSecret') $ClientSecret 'El client secret no puede estar vacio.' $false
if ($null -eq $Resource) { $Resource = Read-Host 'Resource de DataGravity' -AsSecureString }
Save-SosCredential (Get-CredentialTarget 'datagravity' 'SOS-Automatismo-CuadreTEC-Resource') $Resource 'El resource no puede estar vacio.' $true
