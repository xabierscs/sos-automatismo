param([ValidateSet('inditex','retool/resell','retool/repair-donate','cancellation_donate','get_credit_donate','jira','stripe','datagravity')][string[]]$Category = @('inditex','retool/resell','retool/repair-donate','cancellation_donate','get_credit_donate','jira','stripe','datagravity'))
$ErrorActionPreference = 'Stop'
foreach ($name in $Category) { & (Join-Path $PSScriptRoot "credentials\$name\configure.ps1") }
