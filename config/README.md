# Configuración local

Copie `application-local.yml.example` como
`%LOCALAPPDATA%\SOS-Automatismo\config\application-local.yml` y reemplace los placeholders.

Los campos `secret-name` son referencias a AWS Secrets Manager, nunca valores secretos. El backend
solo solicita los campos de usuario y contraseña en memoria para los health checks. La API y React no
reciben esos valores.

También pueden sobrescribirse las propiedades Spring con variables de entorno, por ejemplo
`SOS_AWS_PROFILE`, `SOS_AWS_REGION` y `SOS_BASTION_ID`.

DataGravity es una conexión HTTP directa (sin túnel). Su comprobación `COUNT` usa
`sos.cuadre-tec.health-interval` (60 segundos por defecto). Configure sus tres credenciales con
`scripts/credentials/datagravity/configure.ps1`; no escriba secretos en este YAML.
