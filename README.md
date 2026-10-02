# SOS Automatismo Web

Aplicación local Java 21 + Spring Boot 3.5 + React/TypeScript/Vite empaquetada en un único JAR.
Centraliza herramientas de soporte operativo, conciliaciones, logs y gestión de conexiones de PreOwned.

## Funcionalidad

- `GET /api/system/status` con AWS SSO, Aurora, OpenSearch, Importer, DataGravity y Aftersales.
- `POST /api/system/connections/stop` y `/restart`, serializados; una operación concurrente recibe 409.
- Inicio automático asíncrono después de levantar HTTP. Un fallo no impide abrir el panel.
- SSO mediante `sts:GetCallerIdentity` y, opcionalmente, `aws sso login`.
- Túneles mediante `aws ssm start-session`; Importer puede descubrir su IP privada en ECS.
- Health: Aurora usa TCP y `SELECT 1` cuando existe secreto+database; OpenSearch usa cluster health con
  Basic Auth; Importer comprueba el túnel TCP porque no publica un endpoint de health y muestra la IP privada
  descubierta mediante ECS. No se exponen secretos.
- Parada ordenada de scheduler y procesos SSM.
- DataGravity se activa de forma independiente de AWS, valida disponibilidad con `COUNT` y limpia su token
  OAuth al parar. Su health periódico se configura con `sos.cuadre-tec.health-interval` (60 s por defecto).
- Login programatico OpenAM para Aftersales. Conserva `itxtoken` y la cookie `session` exclusivamente
  en memoria, los renueva al caducar y los elimina al parar.
- `Revivir Pedido` en `/revivir-pedido`: consulta Aftersales, conserva el `orderId` y `storeId` de cada
  resultado seleccionado y ejecuta tracking, revive-order y sincronización. Los pedidos se procesan de
  forma estrictamente secuencial, con dos segundos entre pasos, progreso visible y resultado individual.
- Cada ejecución de revivir pedido genera JSONL estructurado bajo `logs/revivir-pedido`, sin registrar
  cookies, tokens ni cuerpos de respuesta.
- `Crear Link Repago` usa `totalExpedicionRaw` para crear secuencialmente producto, precio y Payment Link
  de un solo uso en la cuenta Stripe del mercado. Los links quedan visibles y copiables en cada pedido.
- Las ejecuciones Stripe generan JSONL bajo `logs/revivir-pedido/stripe` sin tokens ni URLs de pago.
- Logs rotados en `%LOCALAPPDATA%\SOS-Automatismo\logs` (20 MB, diarios, 30 días, 1 GB máximo).
- `Cancelar Donaciones` en `/tareas-operativas/cancelar-donaciones`: consulta pedidos en
  `DonateOnlineCollection`, permite seleccionar manualmente cuáles procesar y los cancela respetando
  estrictamente su orden. Para cada pedido espera a obtener `creditId` y no avanza hasta que la API de
  crédito devuelve `creditStatus.description=COMPLETED`.
- El progreso de Cancelar Donaciones permanece en la esquina inferior derecha y cada petición externa,
  incluidos los sondeos, se registra de forma estructurada sin guardar credenciales ni cabeceras sensibles.
- Cancelar Donaciones mantiene un H2 independiente en `result/cancelar-donaciones`. La consulta previa indica
  si un pedido ya fue completado por la herramienta. Si una sesión se interrumpe después de cancelar, el pedido
  queda como `REVIEW_REQUIRED`; **Revisar Credit** consulta el crédito guardado y **Update Credit** persiste el
  estado revisado, marcándolo completado cuando corresponde.
- El explorador `/system/logs` consulta el histórico operativo persistido en H2 bajo `result/logs`.

## Requisitos

- JDK 21 o superior, con `JAVA_HOME` configurado.
- Maven 3.9 o superior.
- Node.js 20.19 o superior y npm.
- AWS CLI v2.
- AWS Session Manager Plugin.

Ejecute `setup-check.bat` desde la raíz para comprobar el entorno antes de compilar.

## Configuración segura

```bat
mkdir "%LOCALAPPDATA%\SOS-Automatismo\config"
copy config\application-local.yml.example "%LOCALAPPDATA%\SOS-Automatismo\config\application-local.yml"
```

Edite la copia y sustituya placeholders. El repositorio no contiene hosts, IDs o credenciales reales.
Las contraseñas se obtienen por referencia desde AWS Secrets Manager y no se registran ni se devuelven.

Las credenciales se guardan en Windows Credential Manager. Las categorías disponibles son:

- `inditex`: usuario y contraseña corporativos usados por Aftersales.
- `retool/resell`: API key Retool usada por Cuadre Postventa.
- `retool/repair-donate`: API key Retool usada por Repair/Donate.
- `cancellation_donate`: autorización Basic para cancelar donaciones.
- `get_credit_donate`: autorización Basic para consultar el crédito de una donación.
- `jira`, `stripe` y `datagravity`.

El wrapper global permite configurar todas las categorías de forma guiada:

```powershell
.\configure-credentials.bat
```

También se puede configurar solo una categoría:

```powershell
.\scripts\configure-credentials.ps1 -Category 'retool/resell'
.\scripts\configure-credentials.ps1 -Category 'retool/repair-donate'
.\scripts\configure-credentials.ps1 -Category cancellation_donate,get_credit_donate
```

El usuario y la contraseña no se incluyen en el JAR. La contraseña nunca se escribe en el YAML ni en logs.

Los targets existentes se conservan y quedan cifrados para el usuario actual. Consulte
`scripts/credentials/README.md`. Las variables de entorno, cuando existen, tienen prioridad.

```powershell
.\remove-credentials.bat
```

## Primera puesta en marcha

1. Compruebe los requisitos:

```bat
setup-check.bat
```

2. Cree la configuración local si todavía no existe:

```bat
mkdir "%LOCALAPPDATA%\SOS-Automatismo\config"
copy config\application-local.yml.example "%LOCALAPPDATA%\SOS-Automatismo\config\application-local.yml"
```

3. Edite `%LOCALAPPDATA%\SOS-Automatismo\config\application-local.yml` con la configuración del entorno.

4. Configure las credenciales necesarias:

```bat
configure-credentials.bat
```

5. Compile frontend y backend, ejecute todos los tests y genere el JAR:

```bat
mvn -f backend/pom.xml clean package
```

6. Inicie la aplicación:

```bat
run.bat
```

No es necesario ejecutar manualmente `npm ci` ni `npm run build` antes de Maven: `mvn -f backend/pom.xml clean package`
ejecuta la instalación, los tests y el build del frontend, copia `frontend/dist`, ejecuta los tests Java y
genera `backend/target/sos-automatismo.jar`.

Para trabajar únicamente con el frontend puede usarse `install-frontend.bat` o ejecutar los comandos npm
desde `frontend`, pero esto no sustituye el empaquetado final de Maven.

La aplicación escucha solo en `127.0.0.1:18080`. La portada está en
<http://127.0.0.1:18080/home>, el panel de conexiones en <http://127.0.0.1:18080/status>,
Cancelar Donaciones en <http://127.0.0.1:18080/tareas-operativas/cancelar-donaciones> y Actuator
únicamente publica `/actuator/health`.
`run.bat` carga explícitamente `%LOCALAPPDATA%\SOS-Automatismo\config\application-local.yml`.
La ruta `/` redirige a `/home`; la API JSON bajo `/api/**` es de uso interno del frontend.
Al pulsar `Ctrl+C` o cerrar la consola, el launcher detiene la JVM, los túneles SSM y los puertos usados.

Después de modificar código es necesario cerrar la instancia anterior, ejecutar de nuevo
`mvn -f backend/pom.xml clean package`, lanzar `run.bat` y recargar el navegador con `Ctrl+F5`. Una recarga del navegador
no actualiza un JAR que ya estaba en ejecución.

### Actualizar una instalación existente

Si el proyecto ya estaba configurado y solo se quiere incorporar una nueva versión:

1. Cierre la consola en la que se está ejecutando `run.bat` y espere a que termine la JVM.
2. Ejecute `mvn -f backend/pom.xml clean package` desde la raíz del proyecto.
3. Ejecute `run.bat`.
4. Recargue el navegador con `Ctrl+F5`.

Si se va a utilizar **Cancelar Donaciones** por primera vez, configure además sus tres credenciales:

```powershell
.\scripts\configure-credentials.ps1 -Category 'retool/repair-donate'
.\scripts\configure-credentials.ps1 -Category cancellation_donate
.\scripts\configure-credentials.ps1 -Category get_credit_donate
```

La credencial `retool/resell` existente no se reemplaza ni se reutiliza para Donate.

Para comprobar que el arranque terminó correctamente:

```powershell
Invoke-WebRequest -UseBasicParsing http://127.0.0.1:18080/api/system/status
```

La respuesta debe tener código HTTP `200`. El campo `overallState` puede tardar en pasar a `READY` mientras
se abren túneles y se validan las dependencias.

### Problemas frecuentes

- Si Maven muestra que no puede borrar `backend/target` o `backend/target/sos-automatismo.jar`, la aplicación anterior sigue
  ejecutándose. Cierre la consola de `run.bat`, compruebe que el puerto `18080` queda libre y repita
  `mvn -f backend/pom.xml clean package`.
- Si `run.bat` indica que no encuentra `backend/target/sos-automatismo.jar`, primero debe terminar correctamente
  `mvn -f backend/pom.xml clean package`.
- Si el frontend no refleja la última versión pero el build fue correcto, use `Ctrl+F5` para evitar la caché
  del navegador.
- Si Cancelar Donaciones informa de una credencial ausente, configure la categoría exacta indicada en el
  mensaje. Las credenciales se guardan para el usuario actual de Windows, por lo que otro usuario del equipo
  debe configurarlas de nuevo.
- Si el sistema todavía no está `READY`, revise <http://127.0.0.1:18080/status>. La web puede abrirse mientras
  AWS SSO, los túneles o las sesiones internas continúan arrancando.

Para crear un acceso directo en el Escritorio y arrancar la aplicacion con doble clic:

```bat
install-desktop-launcher.bat
```

El acceso directo apunta al proyecto original y establece automaticamente el directorio de trabajo.
No se debe copiar `run.bat` de forma aislada al Escritorio.

Para una validación sin intentar AWS/túneles:

```bat
java -jar backend\target\sos-automatismo.jar --sos.connections.auto-start=false
  curl http://127.0.0.1:18080/api/system/status
```

## Decisiones y límites

- Se adaptó el comportamiento de `SsoManager`, `Tunnel`, `TunnelManager` e `ImporterDiscovery` de la
  referencia sin modificarla ni copiar su configuración productiva.
- El health HTTPS de OpenSearch conserva la validación de la cadena TLS del truststore Java. Solo omite el
  hostname porque el endpoint AWS se alcanza mediante `127.0.0.1` a través del túnel SSM.
- No hay autorrecuperación individual de túneles en este incremento: el health periódico informa del fallo
  y el usuario puede reiniciar todo de forma controlada.
## Resell Informes

La opción **CUADRES → Resell Informes** genera los informes de productos y pedidos en
`result/resell-informes/producto` y `result/resell-informes/pedido`, respectivamente.
El nombre diario original (`ResellProductos_yyyyMMdd.xlsx` o `ResellPedidos_yyyyMMdd.xlsx`)
se conserva cuando está libre. Para no sobrescribir resultados, una segunda generación del
mismo día añade `_HHmmss`; si también existe, añade además un contador incremental.

## Cuadre Postventa

La opción **CUADRES → Cuadre Postventa** cruza Venta (Aurora) con Postventa
(MongoDB vía Retool), genera el XLSX en `result/cuadre-postventa` y muestra el progreso
en un diálogo. Al finalizar permite abrir el archivo o su carpeta, sin descargarlo desde
el navegador. La API key correspondiente se configura bajo la categoría `retool/resell`:

```powershell
.\scripts\configure-credentials.ps1 -Category 'retool/resell'
```

La variable
`CUADRE_POSTVENTA_RETOOL_API_KEY`, cuando existe, tiene prioridad.

## Cuadre TEC Pedidos

La opción **CUADRES → Cuadre TEC Pedidos** descarga DataGravity de forma paginada, clasifica y reconcilia los
pedidos en H2 (`result/cuadre-tec/workspace/cuadre-tec.mv.db`). La identidad técnica `RECORD_ID` permite tratar
duplicados de `ORDER_ID` por separado. Los comentarios, desaparecidos/reaparecidos e histórico se conservan;
El XLSX es una exportación regenerable y no mantiene backups propios; la recuperación se realiza con los workspace ZIP.
El workspace puede entregarse por turnos mediante un ZIP lógico validado desde la propia pantalla. Consulte
[`GESTION_WORKSPACE_CUADRE_TEC.md`](GESTION_WORKSPACE_CUADRE_TEC.md) antes de compartirlo; no copie el `.mv.db`
con la aplicación abierta. Configure client ID, client secret y resource mediante
`configure-credentials.bat`; se guardan en tres entradas independientes de Windows Credential Manager.
`CUADRE_TEC_CLIENT_ID`, `CUADRE_TEC_CLIENT_SECRET` y `CUADRE_TEC_RESOURCE` tienen prioridad y nunca se registran.
Al configurar DataGravity debe introducirse el **Value** del client secret de Azure, no su `Secret ID`.
H2 es la fuente de verdad operativa. El XLSX se conserva únicamente como importación inicial de instalaciones
anteriores y como exportación bajo demanda mediante **Generar Excel**; ya no se reescribe después de cada comentario.
Los Excel generados se guardan en `result/cuadre-tec/excel/cuadre-tec-YYYYMMDD.xlsx`.
