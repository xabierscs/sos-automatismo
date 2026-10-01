$ErrorActionPreference = 'Stop'
$catalogPath = Join-Path $PSScriptRoot 'common\targets.psd1'
$catalog = Import-PowerShellDataFile $catalogPath
$categories = @('inditex','retool/resell','retool/repair-donate','cancellation_donate','get_credit_donate','jira','stripe','datagravity')
$allTargets = @()
foreach ($category in $categories) {
    if (-not $catalog.ContainsKey($category)) { throw "Falta categoria $category" }
    foreach ($script in @('configure.ps1','remove.ps1')) {
        $path = Join-Path $PSScriptRoot "$category\$script"
        if (-not (Test-Path -LiteralPath $path -PathType Leaf)) { throw "Falta $path" }
    }
    $allTargets += @($catalog[$category] | ForEach-Object { $_.Name })
}
$duplicates = $allTargets | Group-Object | Where-Object Count -gt 1
if ($duplicates) { throw "Targets duplicados: $($duplicates.Name -join ', ')" }
$credWriteFiles = @(Get-ChildItem -LiteralPath $PSScriptRoot -Recurse -File -Filter '*.ps1' |
    Where-Object { (Get-Content -LiteralPath $_.FullName -Raw) -match 'EntryPoint\s*=\s*"CredWriteW"' })
if ($credWriteFiles.Count -ne 1 -or $credWriteFiles[0].FullName -ne (Join-Path $PSScriptRoot 'common\CredentialManager.ps1')) {
    throw 'CredWriteW debe existir una sola vez en common/CredentialManager.ps1'
}
Write-Host "OK: $($allTargets.Count) targets unicos y estructura valida."
