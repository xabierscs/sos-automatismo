$script:CredentialCatalog = Import-PowerShellDataFile (Join-Path $PSScriptRoot 'targets.psd1')

if (-not ('SosCredentialManager' -as [type])) {
    Add-Type -TypeDefinition @"
using System;
using System.Runtime.InteropServices;
public static class SosCredentialManager {
    [StructLayout(LayoutKind.Sequential, CharSet = CharSet.Unicode)]
    public struct CREDENTIAL {
        public UInt32 Flags; public UInt32 Type; public string TargetName; public string Comment;
        public System.Runtime.InteropServices.ComTypes.FILETIME LastWritten;
        public UInt32 CredentialBlobSize; public IntPtr CredentialBlob; public UInt32 Persist;
        public UInt32 AttributeCount; public IntPtr Attributes; public string TargetAlias; public string UserName;
    }
    [DllImport("advapi32.dll", EntryPoint = "CredWriteW", CharSet = CharSet.Unicode, SetLastError = true)]
    private static extern bool CredWrite(ref CREDENTIAL credential, UInt32 flags);
    public static void Write(string target, string username, string password, string comment) {
        byte[] secret = System.Text.Encoding.Unicode.GetBytes(password);
        IntPtr blob = Marshal.AllocCoTaskMem(secret.Length);
        try {
            Marshal.Copy(secret, 0, blob, secret.Length);
            CREDENTIAL credential = new CREDENTIAL { Type=1, TargetName=target, UserName=username,
                CredentialBlob=blob, CredentialBlobSize=(UInt32)secret.Length, Persist=2, Comment=comment };
            if (!CredWrite(ref credential, 0)) throw new System.ComponentModel.Win32Exception(Marshal.GetLastWin32Error());
        } finally {
            for (int i=0; i<secret.Length; i++) secret[i]=0;
            for (int i=0; i<password.Length*2; i++) Marshal.WriteByte(blob, i, 0);
            Marshal.FreeCoTaskMem(blob);
        }
    }
}
"@
}

function Get-CredentialTarget([string]$Category, [string]$Name) {
    $target = @($script:CredentialCatalog[$Category]) | Where-Object { $_.Name -eq $Name } | Select-Object -First 1
    if ($null -eq $target) { throw "Target no encontrado en catalogo: $Name" }
    return $target
}

function Save-SosCredential($Target, [Security.SecureString]$Secret, [string]$EmptyMessage, [bool]$TrimValue = $true) {
    if ($null -eq $Secret) { throw $EmptyMessage }
    $pointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($Secret)
    try {
        $plain = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($pointer)
        if ([string]::IsNullOrWhiteSpace($plain)) { throw $EmptyMessage }
        $value = if ($TrimValue) { $plain.Trim() } else { $plain }
        [SosCredentialManager]::Write($Target.Name, $Target.User, $value, $Target.Comment)
        Write-Host "Credencial '$($Target.Name)' guardada."
    } finally {
        if ($pointer -ne [IntPtr]::Zero) { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($pointer) }
        $plain = $null
        if ($null -ne $Secret) { $Secret.Dispose() }
    }
}

function Remove-SosCredentialCategory([string]$Category) {
    foreach ($target in @($script:CredentialCatalog[$Category])) {
        cmdkey.exe "/delete:$($target.Name)" | Out-Null
        if ($LASTEXITCODE -eq 0) { Write-Host "Credencial '$($target.Name)' eliminada." }
        else { Write-Warning "No se encontro la credencial '$($target.Name)'." }
    }
}
