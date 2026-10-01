# Credenciales

Para DataGravity, el campo `ClientSecret` debe ser el **Value** mostrado al crear
el secreto en Azure. El `Secret ID` es un UUID distinto y provoca
`AADSTS7000215 / invalid_client`.

Cada carpeta contiene scripts `configure.ps1` y `remove.ps1` independientes. Retool está separado
en `retool/resell` y `retool/repair-donate`. Los wrappers de `scripts/` conservan la compatibilidad con los
BAT raíz y aceptan `-Category`, por ejemplo:

```powershell
.\scripts\configure-credentials.ps1 -Category jira,datagravity
.\scripts\configure-credentials.ps1 -Category 'retool/repair-donate'
```

El catálogo central está en `common/targets.psd1`; la única implementación de `CredWriteW` está en
`common/CredentialManager.ps1`. Las contraseñas, claves Stripe y client secrets no se recortan.

Validación estructural (no escribe credenciales):

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\credentials\test-structure.ps1
```
