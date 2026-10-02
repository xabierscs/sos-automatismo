# Implementaciones realizadas

## 1. Resumen

Se ha creado una aplicacion web local para sustituir progresivamente la interfaz Swing de
SOS Automatismo. La solucion actual esta formada por:

- Backend Java 21 con Spring Boot 3.5.6.
- Frontend React con TypeScript y Vite.
- API REST local.
- Empaquetado del backend y del frontend en un unico JAR.
- Integracion con AWS SSO, SSM, Aurora MySQL, OpenSearch, ECS Importer y Aftersales.
- Almacenamiento seguro del usuario de acceso Inditex y la contraseña Aftersales en Windows Credential Manager.
- Herramientas web para estado del sistema, analisis de pedidos y generacion de informes.

El proyecto Swing original se conserva como referencia en:

```text
C:\Users\0019601\Documents\sos-automatismo
```

No se ha modificado el proyecto de referencia.

## 2. Tecnologias

### Backend

- Java 21.
- Spring Boot 3.5.6.
- Spring Web.
- Spring Validation.
- Spring Boot Actuator.
- AWS SDK v2.
- MySQL Connector/J.
- Apache POI 5.4.1.
- JNA 5.17.0.
- Jackson.

### Frontend

- React.
- TypeScript.
- Vite.
- Vitest.
- Testing Library.
- CSS propio responsive.

### Build

Maven ejecuta automaticamente:

1. `npm ci`.
2. Tests del frontend.
3. Build de Vite.
4. Copia de `frontend/dist` a los recursos estaticos.
5. Compilacion y tests Java.
6. Empaquetado Spring Boot.

Artefacto final:

```text
backend/target/sos-automatismo.jar
```

## 3. Ejecucion local

La aplicacion se ejecuta mediante:

```powershell
.\run.bat
```

El servidor escucha exclusivamente en:

```text
http://127.0.0.1:18080
```

Puertos utilizados:

| Puerto | Uso |
|---:|---|
| 18080 | Aplicacion web |
| 3360 | Tunel Aurora MySQL |
| 9502 | Tunel OpenSearch |
| 8081 | Tunel local del Importer |

El puerto remoto del Importer es `8080`, pero no se expone localmente en ese puerto.

### 3.1 Launcher

`run.bat` delega el ciclo de vida a `scripts/run.ps1`.

El launcher:

- Comprueba que el JAR exista.
- Detecta si la aplicacion ya esta ejecutandose.
- Abre `/home` si ya existe una instancia activa.
- Carga la configuracion externa desde `%LOCALAPPDATA%`.
- Limpia procesos anteriores de la aplicacion.
- Limpia procesos `session-manager-plugin.exe` asociados a sus puertos.
- Libera los puertos utilizados antes del arranque.
- Abre el navegador cuando el backend esta disponible.
- Al pulsar `Ctrl+C` o cerrar la consola, detiene conexiones, JVM, tuneles y puertos.

Como proteccion adicional, cada nuevo arranque realiza limpieza preventiva por si Windows
cerro una consola sin ejecutar el bloque final.

## 4. Configuracion externa

La configuracion local se carga desde:

```text
%LOCALAPPDATA%\SOS-Automatismo\config\application-local.yml
```

El repositorio contiene un ejemplo sin secretos:

```text
config/application-local.yml.example
```

La configuracion incluye:

- Perfil y region AWS.
- Bastion SSM.
- Tuneles Aurora, OpenSearch e Importer.
- Timeouts.
- Configuracion OpenAM/Aftersales.

## 5. Paginas web

| Ruta | Funcion |
|---|---|
| `/` | Redirige a `/home` |
| `/home` | Directorio principal de herramientas |
| `/status` | Estado y control de conexiones |
| `/revivir-pedido` | Consulta y analisis de pedidos Aftersales |
| `/cuadres/resell-informes` | Generacion de informes de productos y pedidos |

Todas las paginas funcionales incluyen un enlace para volver a `/home`.

## 6. Home y clasificacion

La portada funciona como un directorio operativo y mantiene tres categorias diferenciadas:

### SYSTEM STATUS

- `System Status`.

### TAREAS OPERATIVAS

- `Revivir Pedido`.

### CUADRES

- `Resell Informes`.

El diseño incluye:

- Indice de categorias.
- Tarjetas cuadradas.
- Cuatro herramientas por fila en escritorio.
- Tres herramientas por fila en pantallas intermedias.
- Dos herramientas por fila en movil.
- Codigos funcionales por herramienta.
- Navegacion por anclas entre categorias.

## 7. Estado y ciclo de conexiones

Servicios controlados:

- `AWS_SSO`.
- `AURORA`.
- `OPENSEARCH`.
- `IMPORTER`.
- `AFTERSALES_SESSION`.

Estados posibles:

```text
STOPPED
STARTING
AUTHENTICATING
CONNECTED
DEGRADED
ERROR
```

### 7.1 Endpoints

```http
GET  /api/system/status
POST /api/system/connections/stop
POST /api/system/connections/restart
```

Las operaciones de parada y reinicio estan serializadas. Una segunda operacion concurrente
recibe `409 Conflict`.

### 7.2 Arranque asincrono

Spring Boot inicia primero el servidor HTTP. Tras `ApplicationReadyEvent`, el orquestador
inicia las conexiones en un hilo independiente. La interfaz permanece accesible aunque una
dependencia falle.

### 7.3 Parada

La parada:

- Detiene health checks.
- Cierra procesos SSM.
- Elimina los procesos delegados de Session Manager Plugin.
- Invalida la sesion Aftersales.
- Elimina `itxtoken` y `session` de memoria.
- Mantiene el servidor web disponible cuando se usa el boton de parada.

## 8. AWS SSO

La sesion AWS se valida con:

```text
sts:GetCallerIdentity
```

Si la sesion no es valida y el login interactivo esta habilitado, se ejecuta:

```powershell
aws sso login --profile <perfil>
```

El perfil operativo configurado actualmente es `resell-pro`.

## 9. Tuneles SSM

Los tuneles se crean mediante:

```text
aws ssm start-session
AWS-StartPortForwardingSessionToRemoteHost
```

Cada tunel se representa mediante un proceso administrado y un puerto local.

Antes de iniciar un tunel se eliminan plugins huerfanos asociados al mismo puerto. Al parar,
se finalizan tanto el proceso `aws` como `session-manager-plugin.exe`.

## 10. Aurora MySQL

Aurora se expone en:

```text
127.0.0.1:3360
```

Las credenciales se obtienen de AWS Secrets Manager. El health check ejecuta:

```sql
SELECT 1
```

No se utiliza JPA. Los procesos implementados usan JDBC y conexiones explicitas.

## 11. OpenSearch

OpenSearch se expone en:

```text
127.0.0.1:9502
```

El health check llama a:

```text
GET /_cluster/health
```

La autenticacion Basic se obtiene de AWS Secrets Manager.

Se conserva la validacion de la cadena TLS. Solo se omite la comprobacion de hostname porque
el certificado pertenece al endpoint AWS y la conexion se realiza mediante `127.0.0.1`.

## 12. Importer

El Importer se expone localmente en:

```text
127.0.0.1:8081
```

Su IP privada se descubre dinamicamente mediante ECS:

1. `ListTasks` por cluster y servicio.
2. `DescribeTasks` de una tarea activa.
3. Lectura de `privateIPv4Address` de la ENI.

La IP efectiva se muestra en la tarjeta de estado y se recalcula al reiniciar.

El Importer no publica un endpoint de health de solo lectura. Por ese motivo el estado se
determina comprobando que el tunel TCP acepte conexiones, igual que en el proyecto Swing.

## 13. Aftersales y OpenAM

Se implemento el login programatico completo contra OpenAM sin navegador.

Flujo:

1. Inicio del login en Aftersales.
2. Captura de la URL `authorize`.
3. Inicio del endpoint REST de OpenAM.
4. Procesamiento de `NameCallback`.
5. Reenvio de pantallas intermedias completas.
6. Procesamiento de `PasswordCallback`.
7. Procesamiento de `ConfirmationCallback`.
8. Espera de `PollingWaitCallback` respetando `waitTime`.
9. Obtencion de `tokenId`.
10. Registro del token como cookie `itxtoken`.
11. Seguimiento manual de redirects hasta obtener el authorization code.
12. Callback a Aftersales.
13. Obtencion de la cookie `session`.

### 13.1 Valores almacenados

La aplicacion guarda exclusivamente en memoria:

```text
openAmToken   = tokenId de OpenAM
sessionCookie = session=<valor>
createdAt
expiresAt
```

Los secretos:

- No se envian al frontend.
- No se incluyen en DTOs.
- No se escriben en logs.
- No se guardan en YAML.
- Tienen `toString()` enmascarado.

### 13.2 Cache y renovacion

- Un unico login simultaneo mediante `ReentrantLock`.
- Reutilizacion mientras la sesion sea valida.
- TTL estimado de 45 minutos.
- Renovacion automatica al caducar.
- Invalidacion ante 401, 403 o redirect a login durante consultas.
- Un unico reintento automatico despues de renovar.
- Eliminacion de token y cookie al parar.

### 13.3 TLS

El cliente Aftersales puede usar un `SSLContext` dedicado para los certificados corporativos.
La relajacion TLS, cuando esta habilitada, afecta solo al cliente Aftersales y no al resto de
la JVM.

## 14. Windows Credential Manager

El usuario de acceso Inditex y la contraseña Aftersales pueden persistirse de forma cifrada en Windows Credential Manager.

Nombre de la credencial generica:

```text
SOS-Automatismo-Aftersales
```

Configurar o cambiar:

```powershell
.\configure-credentials.bat
```

Eliminar:

```powershell
.\remove-credentials.bat
```

La lectura se realiza desde Java mediante JNA y la API nativa `CredReadW`.

Prioridad de credenciales:

1. Variables `INDITEX_USERNAME` y `AFTERSALES_PASSWORD`.
2. Windows Credential Manager.
3. Estado `Credenciales no configuradas`.

La contraseña no se pasa como argumento del proceso ni se guarda en texto plano.

## 15. Revivir Pedido

Ruta:

```text
/revivir-pedido
```

Endpoint de consulta:

```http
POST /api/aftersales/orders/analyze
```

Contrato:

```json
{
  "lista_pedidos": [
    "110000000000360",
    "110000000443276"
  ]
}
```

Validaciones:

- Al menos un pedido.
- Solo IDs numericos.
- Maximo de 100 pedidos.
- Eliminacion de duplicados en frontend y backend.

### 15.1 Consulta

Los pedidos se consultan secuencialmente en Aftersales con:

- Store externo `1111`.
- `x-itx-app-client-id`.
- `x-itx-app-client-instance-id`.
- `Referer` de la SPA.
- Cookie `session` almacenada en memoria.
- Redirects manuales.

Si una consulta devuelve 401, 403 o 3xx:

1. Se invalida la sesion.
2. Se realiza un nuevo login.
3. Se reintenta el pedido una sola vez.

### 15.2 Analisis

Por pedido se calcula y muestra:

- Order ID.
- Group Order ID.
- Mercado y store principal.
- Estado externo.
- Fecha de creacion UTC.
- Fecha de cancelacion UTC.
- Motivo de cancelacion.
- Indicador de envio de correo si la cancelacion ocurre mas de seis dias despues.
- Total de expedicion.
- Tracking.

### 15.3 Mercados

Se implemento el mapeo de los mercados unificados a sus stores principales:

- ZARA EK (`10701`).
- ZARA US (`11719`).
- ZARA UK (`10706`).

Los stores que anteriormente pertenecian a EJ y EL se resuelven ahora como EK y usan `10701` como store principal.

### 15.4 Seleccion y acciones preparadas

Los pedidos consultados correctamente pueden seleccionarse:

- Individualmente con checkbox.
- Pulsando sobre la tarjeta.
- Mediante seleccionar todos/deseleccionar todos.

La pantalla incluye dos acciones preparadas:

- `Revivir`.
- `Crear Link Repago`.

Actualmente estos botones no llaman a un backend ni modifican pedidos. Muestran un aviso claro
de que la operacion se conectara en un incremento posterior. No se simulan resultados.

## 16. Cuadres - Resell Informes

Ruta:

```text
/cuadres/resell-informes
```

Se migro la funcionalidad de:

```text
ResellInformesWindow.java
```

Modos disponibles:

- Productos.
- Pedidos.
- Ambos.

### 16.1 Logica de base de datos

Cada informe usa una conexion JDBC exclusiva.

En la misma conexion:

1. Se crea `SALESMANAGER.temp_merchant_languages`.
2. Se insertan los mappings de merchant e idioma.
3. Se ejecuta el SELECT principal.
4. Se genera el XLSX.
5. Se cierra la conexion y desaparece la tabla temporal.

Mappings:

```text
(2, 3)
(600, 600)
(700, 700)
(750, 750)
(853, 856)
```

El modo `AMBOS` coordina dos informes consecutivos. Cada uno utiliza su propia conexion y su
propia tabla temporal.

### 16.2 Productos

El informe incluye mercado, producto, vendedor, universo, revisor, categoria, fechas, precio,
estado, SKU, rechazo, fecha de venta, ultimo login y talla.

Se conserva:

- Filtro de merchants operativos.
- Lista historica de productos excluidos.
- Subconsulta de fecha de venta.
- Orden por mercado, vendedor y producto.

`SKU` se fuerza a formato texto en Excel.

### 16.3 Pedidos

El informe incluye mercados de vendedor y comprador, IDs, estados, fechas, shipping, comprador,
producto, importes, impuestos, cancelacion, vendedor y ultimo login.

Se conserva:

- `SELECT DISTINCT`.
- Exclusiones de estados pendientes.
- Fecha minima `2023-09-06 20:00:00`.
- Filtro de merchants.
- Normalizacion de metodos de envio.
- Orden por Group Order ID.

Se fuerzan a texto los IDs y todos los importes definidos en el proceso original.

### 16.4 XLSX

- Apache POI SXSSF.
- Ventana de 500 filas.
- Archivos temporales comprimidos.
- Hoja `Data`.
- Cabecera en negrita.
- Streaming JDBC con `fetchSize = Integer.MIN_VALUE`.
- Saltos de linea sustituidos por espacios.
- Limite de filas de Excel respetado.

### 16.5 Carpetas y nombres

```text
result/resell-informes/producto
result/resell-informes/pedido
```

Nombres principales:

```text
ResellProductos_yyyyMMdd.xlsx
ResellPedidos_yyyyMMdd.xlsx
```

Si el archivo ya existe se añade `_HHmmss`. Si tambien coincide, se añade un contador.

`result/` esta excluido de Git.

### 16.6 Ejecuciones asincronas

Estados:

```text
PENDING
RUNNING
COMPLETED
FAILED
```

La ejecucion publica:

- Execution ID.
- Etapa.
- Mensaje.
- Filas procesadas.
- Porcentaje cuando esta disponible.
- Timestamps.
- Archivos generados.

Solo se permite una ejecucion simultanea por tipo. Las solicitudes duplicadas reciben `409`.

### 16.7 Endpoints

Iniciar:

```http
POST /api/resell-informes/executions
```

```json
{
  "type": "PRODUCTOS"
}
```

Tipos:

```text
PRODUCTOS
PEDIDOS
AMBOS
```

Consultar progreso:

```http
GET /api/resell-informes/executions/{executionId}
```

Descargar:

```http
GET /api/resell-informes/executions/{executionId}/files/{fileId}
```

El frontend no puede proporcionar rutas arbitrarias. Los archivos se resuelven mediante IDs
asociados a la ejecucion.

### 16.8 Progreso y notificaciones

Durante la generacion aparece un popup no intrusivo con:

- Estado.
- Etapa.
- Mensaje.
- Filas.
- Porcentaje.

Al finalizar se convierte en notificacion de exito o error con enlaces de descarga. Las
notificaciones finalizadas se pueden cerrar. Mientras una tarea sigue ejecutandose, el popup
permanece visible.

## 17. Manejo de errores

Formato general:

```json
{
  "code": "VALIDATION_ERROR",
  "message": "Mensaje funcional",
  "timestamp": "2026-09-30T00:00:00Z"
}
```

Casos tratados:

- Validacion de DTOs: `400`.
- Operacion de conexiones concurrente: `409`.
- Informe duplicado: `409`.
- Ejecucion o archivo no encontrado: respuesta controlada.
- Recurso estatico no encontrado: `404`, sin stack trace de error interno.

Se añadió un favicon para evitar la peticion fallida automatica del navegador.

## 18. Logs

Ubicacion:

```text
%LOCALAPPDATA%\SOS-Automatismo\logs\sos-automatismo.log
```

Configuracion:

- Rotacion diaria.
- Rotacion por tamaño de 20 MB.
- Historicos comprimidos.
- Retencion de 30 dias.
- Limite total de 1 GB.

No se registran contraseñas, `itxtoken` ni `session`.

## 19. Seguridad local

- Servidor ligado a `127.0.0.1`.
- Sin CORS global.
- Frontend y API en el mismo origen.
- Actuator limitado a health.
- Credenciales fuera del repositorio.
- Password Aftersales en Windows Credential Manager o variables temporales.
- Credenciales Aurora/OpenSearch en AWS Secrets Manager.
- Descargas ligadas a IDs internos.
- Consultas SQL no proporcionadas por el frontend.
- Confirmacion antes de operaciones de consulta masiva.
- Limpieza de procesos y sesiones al cerrar.

## 20. Tests y validacion

Se han añadido tests para:

- Registro y transiciones de estados.
- Concurrencia del orquestador.
- API de estado.
- Health del Importer.
- Cache de token OpenAM y cookie Aftersales.
- Invalidacion de sesiones.
- Contrato y validacion de pedidos.
- Rutas web.
- Escritura y formato XLSX.
- Nombres y carpetas de resultados.
- API de ejecuciones de informes.
- Home y enlaces funcionales.
- Interfaz de Resell Informes y popup de progreso.

Validaciones realizadas durante el desarrollo:

- Build Maven completo.
- Tests Java.
- Tests React.
- Build TypeScript/Vite.
- Arranque real del JAR.
- Conexiones reales AWS, Aurora, OpenSearch e Importer.
- Login real OpenAM/Aftersales.
- Consulta real de un pedido de referencia.
- Parada sin JVM ni plugins SSM huerfanos.

## 21. Limitaciones actuales

- `Revivir` esta preparado visualmente pero aun no ejecuta la operacion de revive.
- `Crear Link Repago` esta preparado visualmente pero aun no integra Stripe.
- No hay pantalla web para editar la configuracion local.
- No hay visor web de logs.
- No existe autorrecuperacion individual de tuneles; se usa reinicio global.
- Las ejecuciones de informes se mantienen en memoria y se pierden al reiniciar el JAR, aunque
  los XLSX permanecen en `result/`.
- No se ejecutaron automaticamente informes masivos de produccion durante los tests para evitar
  consultas pesadas involuntarias.

## 22. Comandos operativos

Comprobar requisitos:

```powershell
.\setup-check.bat
```

Instalar dependencias, ejecutar tests y compilar el frontend en otro equipo:

```powershell
.\install-frontend.bat
```

Este instalador requiere Node.js 20 o superior y genera `frontend\dist` mediante `npm ci`.

Configurar usuario de acceso Inditex y credenciales Aftersales:

```powershell
.\configure-credentials.bat
```

Eliminar usuario de acceso Inditex y credenciales Aftersales:

```powershell
.\remove-credentials.bat
```

Compilar:

```powershell
mvn -f backend/pom.xml clean package
```

Ejecutar:

```powershell
.\run.bat
```

Crear un acceso directo de arranque en el Escritorio:

```powershell
.\install-desktop-launcher.bat
```

El acceso directo `SOS Automatismo.lnk` ejecuta el `run.bat` original con el directorio de
trabajo del proyecto. Puede abrirse con doble clic desde el Escritorio; no es necesario abrir
PowerShell ni copiar el launcher fuera del repositorio.

Validar sin conexiones:

```powershell
java -jar backend\target\sos-automatismo.jar --sos.connections.auto-start=false
```
