param([Security.SecureString]$EkToken, [Security.SecureString]$EjToken, [Security.SecureString]$ElToken, [Security.SecureString]$UsToken, [Security.SecureString]$UkToken)
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot '..\common\CredentialManager.ps1')
$values = @{ EK=$EkToken; EJ=$EjToken; EL=$ElToken; US=$UsToken; UK=$UkToken }
foreach ($market in @('EK','EJ','EL','US','UK')) {
    $secret = $values[$market]
    if ($null -eq $secret) { $secret = Read-Host "Secret key de Stripe $market" -AsSecureString }
    Save-SosCredential (Get-CredentialTarget 'stripe' "SOS-Automatismo-Stripe-$market") $secret "El token $market no puede estar vacio." $false
}
