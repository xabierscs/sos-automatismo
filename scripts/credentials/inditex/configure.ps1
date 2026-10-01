param([string]$Username, [Security.SecureString]$Password)
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot '..\common\CredentialManager.ps1')
if ([string]::IsNullOrWhiteSpace($Username)) { $Username = Read-Host 'Usuario de acceso Inditex' }
if ([string]::IsNullOrWhiteSpace($Username)) { throw 'El usuario no puede estar vacio.' }
if ($null -eq $Password) { $Password = Read-Host 'Contrasena Aftersales' -AsSecureString }
$aftersales = Get-CredentialTarget 'inditex' 'SOS-Automatismo-Aftersales'
$aftersales.User = $Username.Trim()
Save-SosCredential $aftersales $Password 'La contrasena no puede estar vacia.' $false
