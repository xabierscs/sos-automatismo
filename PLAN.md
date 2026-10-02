# Plan de migracion de SOS Automatismo

## 1. Objetivo

Migrar la aplicacion de escritorio actual, basada en Java y Swing, a una aplicacion web local formada por:

- Un backend Spring Boot que exponga una API REST.
- Un frontend React con TypeScript servido por el mismo backend.
- Un unico JAR ejecutable que arranque la API, la interfaz y las conexiones necesarias.
- Un panel principal que muestre el estado de AWS SSO, Aurora MySQL, OpenSearch, Importer y la sesion de Aftersales.
- Acciones para detener y reiniciar las conexiones.
- Una pantalla para editar la configuracion local.
- Logs persistentes de arranque, conexiones y ejecuciones.
- Migracion progresiva de los workflows existentes, empezando por aquellos que no requieren Retool.

El objetivo inicial no incluye crear una base de datos propia ni migrar MongoDB. La aplicacion sera inicialmente stateless respecto a sus datos funcionales: consultara los sistemas existentes, procesara la informacion y devolvera resultados o ficheros al navegador.

## 2. Proyecto de referencia

Durante toda la migracion se debe conservar el proyecto actual como referencia funcional y tecnica:

```text
C:\Users\0019601\Documents\sos-automatismo
```

Antes de migrar una funcionalidad se debe consultar su implementacion actual en esta ruta. Las clases principales de referencia son:

```text
C:\Users\0019601\Documents\sos-automatismo\src\main\java\com\inditex\sos\Main.java
C:\Users\0019601\Documents\sos-automatismo\src\main\java\com\inditex\sos\config\AppConfig.java
C:\Users\0019601\Documents\sos-automatismo\src\main\java\com\inditex\sos\config\AppSettings.java
C:\Users\0019601\Documents\sos-automatismo\src\main\java\com\inditex\sos\core\DatabaseService.java
C:\Users\0019601\Documents\sos-automatismo\src\main\java\com\inditex\sos\core\TunnelManager.java
C:\Users\0019601\Documents\sos-automatismo\src\main\java\com\inditex\sos\core\OpenSearchService.java
C:\Users\0019601\Documents\sos-automatismo\src\main\java\com\inditex\sos\core\ImporterClient.java
C:\Users\0019601\Documents\sos-automatismo\src\main\java\com\inditex\sos\core\ImporterDiscovery.java
C:\Users\0019601\Documents\sos-automatismo\src\main\java\com\inditex\sos\core\RetoolClient.java
C:\Users\0019601\Documents\sos-automatismo\src\main\java\com\inditex\sos\ui\windows\DescuadreGridsWindow.java
C:\Users\0019601\Documents\sos-automatismo\src\main\java\com\inditex\sos\ui\windows\ResellInformesWindow.java
```

Tambien deben conservarse como referencia:

```text
C:\Users\0019601\Documents\sos-automatismo\README.md
C:\Users\0019601\Documents\sos-automatismo\pom.xml
C:\Users\0019601\Documents\sos-automatismo\src\main\resources\config\tunnels.yaml
```

La migracion debe hacerse de manera incremental. No se eliminara la interfaz Swing hasta que la funcionalidad equivalente haya sido implementada y validada en la aplicacion web.

## 3. Alcance por fases

### Fase 1: infraestructura y funcionalidades sin Retool

La primera fase incluira:

- Conversion del proyecto Maven actual en una aplicacion Spring Boot.
- Arranque automatico de AWS SSO y tuneles SSM.
- Estado de AWS SSO.
- Estado de Aurora MySQL.
- Estado de OpenSearch.
- Estado de Importer.
- Botones para detener y reiniciar conexiones.
- Pantalla de configuracion.
- Logs persistentes y consulta basica desde React.
- Migracion completa de Resell Informes.
- Migracion de las partes de Descuadre Grids que usan Aurora e Importer.
- Empaquetado del backend y del frontend en un unico JAR.

Quedaran fuera de la primera fase:

- Lista y conteos de grids obtenidos actualmente mediante Retool.
- Refresco de datos que actualmente dispara un workflow de Retool.
- Login programatico en OpenAM y sesion Aftersales.
- Cualquier consulta a MongoDB mediada por Retool.
- Cuadre Venta-Postventa si sigue dependiendo del workflow de Retool.

La interfaz mostrara las funciones pendientes de Retool como no disponibles o no las mostrara hasta que exista su sustituto. No se simularan resultados.

### Fase 2: sustitucion de Retool

Una vez estable y validada la primera fase se incorporaran:

- Cliente Java de autenticacion OpenAM.
- Cache en memoria de la cookie `session` de Aftersales.
- Estado y renovacion automatica de la sesion Aftersales.
- Sustitucion de `RetoolClient.fetchGridNames()`.
- Sustitucion de `RetoolClient.fetchGridCounts(...)`.
- Sustitucion del workflow de refresco de grids.
- Migracion del Cuadre Venta-Postventa cuando se conozca el acceso directo o la API sustituta de MongoDB.
- Eliminacion de API keys de Retool del codigo y revocacion de las credenciales antiguas.

## 4. Arquitectura objetivo

```text
Navegador
   |
   | HTTP en localhost
   v
React + TypeScript
   |
   | /api/**
   v
Spring Boot
   |
   +-- ConnectionOrchestrator
   |      +-- AWS SSO
   |      +-- TunnelManager
   |      +-- Aurora health check
   |      +-- OpenSearch health check
   |      +-- Importer health check
   |      +-- Aftersales session, en la fase 2
   |
   +-- ResellReportService
   |      +-- Aurora MySQL
   |      +-- Apache POI
   |
   +-- GridReconciliationService
   |      +-- Aurora MySQL
   |      +-- Importer
   |      +-- fuente externa que sustituya Retool, en la fase 2
   |
   +-- SettingsService
   |
   +-- ExecutionLogService
```

El frontend no debe conectarse directamente a Aurora, OpenSearch, Importer, AWS ni Aftersales. Todas las credenciales y comunicaciones internas deben permanecer en el backend.

## 5. Estructura propuesta del repositorio

Se recomienda mantener un unico repositorio con dos modulos principales:

```text
sos-automatismo/
├── PLAN.md
├── README.md
├── run.bat
├── setup-check.bat
├── config/
│   ├── application-local.yml.example
│   └── README.md
├── logs/                         # generada al ejecutar; no versionada
├── frontend/
│   ├── package.json
│   ├── vite.config.ts
│   ├── tsconfig.json
│   └── src/
│       ├── api/
│       ├── components/
│       ├── features/
│       ├── pages/
│       └── main.tsx
└── backend/
    ├── pom.xml
    └── src/main/
        ├── java/com/inditex/sos/
        │   ├── SosAutomatismoApplication.java
        │   ├── config/
        │   ├── connection/
        │   ├── aftersales/
        │   ├── grids/
        │   ├── reports/
        │   ├── logging/
        │   └── shared/
        └── resources/
            ├── application.yml
            ├── static/           # build generado de React
            └── config/
                └── tunnels.yaml  # compatibilidad temporal
```

Inicialmente se puede mantener un unico modulo Maven para reducir complejidad. El build de Maven compilara React y copiara `frontend/dist` a los recursos estaticos incluidos en el JAR.

## 6. Arranque y apagado

### 6.1 Arranque del JAR

El punto de entrada sera una clase Spring Boot:

```java
@SpringBootApplication
public class SosAutomatismoApplication {
    public static void main(String[] args) {
        SpringApplication.run(SosAutomatismoApplication.class, args);
    }
}
```

El proceso de arranque sera:

1. Spring Boot inicia el servidor HTTP integrado.
2. La interfaz React queda disponible aunque las conexiones aun no esten preparadas.
3. Un listener de `ApplicationReadyEvent` inicia las conexiones en segundo plano.
4. Se comprueba la sesion AWS SSO.
5. Se levantan los tuneles SSM.
6. Se comprueba Aurora.
7. Se comprueba OpenSearch.
8. Se comprueba Importer.
9. En la fase 2, se inicia o valida la sesion Aftersales.
10. La interfaz consulta periodicamente el estado y se actualiza.

El arranque de conexiones no debe bloquear el inicio del servidor web. Si una conexion falla, la pantalla debe seguir disponible para mostrar el error y permitir editar la configuracion o reiniciar.

### 6.2 Parada de conexiones

El boton `Parar conexiones` no detendra Spring Boot. Ejecutara:

- Detencion de los health checks.
- Cierre de conexiones o pools JDBC.
- Detencion de todos los procesos SSM.
- Invalidacion de la cookie Aftersales, cuando exista.
- Cambio de estados a `STOPPED`.

La interfaz seguira disponible para permitir un reinicio.

### 6.3 Reinicio de conexiones

El boton `Reiniciar conexiones` ejecutara una operacion serializada:

1. Bloquear nuevos reinicios concurrentes.
2. Detener los recursos actuales.
3. Recargar la configuracion.
4. Validar los campos obligatorios.
5. Verificar AWS SSO.
6. Levantar los tuneles.
7. Esperar a que los puertos locales esten disponibles.
8. Ejecutar los health checks.
9. Actualizar el estado final de cada dependencia.

Si una dependencia falla, las restantes continuaran arrancando siempre que no dependan de ella.

### 6.4 Cierre del proceso

Se conservara una parada ordenada mediante `@PreDestroy` o un bean `DisposableBean`:

- Detener health checks.
- Cerrar clientes y pools.
- Detener tuneles SSM.
- Limpiar secretos y cookies mantenidos en memoria.

## 7. Modelo de estados

Cada dependencia tendra un estado independiente:

```text
STOPPED
STARTING
AUTHENTICATING
CONNECTED
DEGRADED
ERROR
```

El DTO publico no incluira secretos:

```json
{
  "service": "AURORA",
  "state": "CONNECTED",
  "message": "SELECT 1 completado",
  "endpoint": "localhost:3360",
  "lastCheckedAt": "2026-09-29T12:30:14Z",
  "lastConnectedAt": "2026-09-29T12:29:55Z"
}
```

Servicios previstos:

- `AWS_SSO`
- `AURORA`
- `OPENSEARCH`
- `IMPORTER`
- `AFTERSALES_SESSION`

La comprobacion de cada servicio sera:

| Servicio | Comprobacion |
|---|---|
| AWS SSO | `sts:GetCallerIdentity` |
| Aurora | Puerto del tunel disponible y `SELECT 1` |
| OpenSearch | Peticion autenticada de salud a traves del tunel |
| Importer | Endpoint de salud o peticion HTTP minima a traves del tunel |
| Aftersales | Cookie en memoria y peticion autenticada de validacion |

## 8. API REST inicial

### 8.1 Estado y control

```http
GET  /api/system/status
POST /api/system/connections/stop
POST /api/system/connections/restart
GET  /api/system/logs?lines=500
GET  /api/system/logs/download
```

Las operaciones de parada y reinicio deben rechazar ejecuciones concurrentes con `409 Conflict`.

### 8.2 Configuracion

```http
GET  /api/settings
PUT  /api/settings
POST /api/settings/validate
```

`GET /api/settings` devolvera secretos enmascarados o indicara solamente si estan configurados. Nunca devolvera contrasenas, tokens ni cookies.

Ejemplo:

```json
{
  "awsProfile": "resell-pro",
  "awsRegion": "eu-west-1",
  "bastionId": "i-xxxxxxxx",
  "aftersalesUsername": "xab*******",
  "aftersalesPasswordConfigured": true
}
```

### 8.3 Resell Informes

```http
GET /api/resell/reports/products
GET /api/resell/reports/orders
```

Cada peticion:

1. Obtendra una conexion exclusiva a Aurora.
2. Creara `temp_merchant_languages` en esa conexion.
3. Ejecutara la consulta del informe sobre la misma conexion.
4. Generara el XLSX mediante Apache POI SXSSF.
5. Escribira el fichero directamente en la respuesta HTTP.
6. Cerrara `ResultSet`, `Statement`, workbook y conexion incluso si hay error.

No se mantendra una conexion compartida entre peticiones. Esto sustituye el flujo manual de dos pasos de `ResellInformesWindow` por una unica operacion atomica.

Cabeceras esperadas:

```http
Content-Type: application/vnd.openxmlformats-officedocument.spreadsheetml.sheet
Content-Disposition: attachment; filename="ResellProductos_YYYYMMDD.xlsx"
```

### 8.4 Descuadre Grids en la fase 1

La primera fase expondra las operaciones que no dependan de Retool:

```http
GET  /api/grids/kpis
POST /api/grids/repair/product-index-flags
POST /api/grids/repair/remove-empty-groups
POST /api/grids/reindex
POST /api/grids/clean
```

La API no aceptara SQL proporcionado por el frontend. Los filtros se transformaran en consultas parametrizadas dentro del backend.

Las acciones destructivas o de escritura deben:

- Validar los stores y merchants contra los enums existentes.
- Registrar usuario, parametros no sensibles, inicio, resultado y duracion.
- Incluir confirmacion explicita en React.
- Evitar ejecuciones duplicadas simultaneas.
- Aplicar transacciones a los cambios SQL relacionados.
- Devolver un identificador de ejecucion.

### 8.5 Descuadre Grids en la fase 2

Cuando se sustituyan los workflows de Retool se anadiran:

```http
GET  /api/grids
POST /api/grids/reconciliation
POST /api/grids/refresh
```

`POST /api/grids/reconciliation` devolvera datos estructurados:

```json
{
  "executionId": "uuid",
  "results": [
    {
      "gridId": "123",
      "gridName": "WOMAN",
      "storeId": 10703,
      "externalCount": 150,
      "databaseCount": 147,
      "difference": 3,
      "status": "MISMATCH"
    }
  ]
}
```

## 9. Backend Spring Boot

### 9.1 Dependencias iniciales

El `pom.xml` incluira como minimo:

- Spring Boot Web.
- Spring Boot Validation.
- Spring Boot Actuator, restringido a uso local.
- Jackson.
- MySQL Connector/J.
- AWS SDK v2 ya utilizado.
- Apache POI.
- Dependencias de test de Spring Boot.

No es necesario introducir JPA para las consultas actuales. Se puede comenzar con JDBC y consultas explicitas porque los workflows existentes son SQL operativo y exportaciones de gran volumen.

### 9.2 Servicios principales

```text
ConnectionOrchestrator
    Controla el ciclo de vida global y evita starts/stops concurrentes.

ConnectionStatusRegistry
    Mantiene en memoria el ultimo estado conocido de cada dependencia.

AwsSsoService
    Adapta SsoManager y verifica la identidad AWS.

TunnelService
    Adapta TunnelManager al ciclo de vida de Spring.

AuroraHealthService
    Ejecuta SELECT 1 con timeout.

OpenSearchHealthService
    Comprueba OpenSearch mediante su cliente actual.

ImporterHealthService
    Comprueba el endpoint del Importer.

ResellReportService
    Ejecuta la tabla temporal, consulta y exportacion XLSX.

GridReconciliationService
    Contiene la logica actualmente acoplada a DescuadreGridsWindow.

SettingsService
    Lee, valida y actualiza configuracion no sensible y secretos.
```

### 9.3 Eliminacion del acoplamiento con Swing

No se reutilizaran clases `JFrame`, `SwingWorker`, `JTable`, `JTextArea` ni componentes Swing desde controladores Spring.

La logica se extraera de las ventanas a servicios puros. La sustitucion conceptual sera:

| Swing actual | Spring Boot |
|---|---|
| `SwingWorker` | `TaskExecutor`, `CompletableFuture` o ejecucion sincrona controlada |
| `JTable` | DTO JSON |
| `JTextArea` | SLF4J/Logback y estado de ejecucion |
| `JFileChooser` o carpeta configurada | Descarga HTTP |
| botones | endpoints REST llamados por React |
| colores de fila | campo `status` interpretado por React |

### 9.4 Concurrencia

Se deben controlar explicitamente:

- Un solo arranque, parada o reinicio de infraestructura a la vez.
- Una sola limpieza por store a la vez.
- Limite de ejecuciones pesadas concurrentes.
- Timeouts para JDBC, OpenSearch e Importer.
- Cancelacion y cierre ordenado cuando se detenga la aplicacion.

Las tareas largas deberian evolucionar a un modelo de ejecuciones:

```http
POST /api/grids/clean        -> 202 Accepted + executionId
GET  /api/executions/{id}    -> estado, progreso y resultado
```

Para la primera version se puede mantener respuesta sincrona donde el tiempo sea corto. Las limpiezas de hasta 60 minutos deben ser asincronas para evitar mantener una peticion HTTP abierta durante todo el proceso.

## 10. Frontend React

### 10.1 Tecnologias

- React.
- TypeScript.
- Vite.
- Cliente HTTP pequeno basado en `fetch`.
- React Router si se crean varias pantallas.
- CSS propio o el sistema visual que se decida, evitando depender inicialmente de una libreria pesada.

### 10.2 Pantallas iniciales

#### Panel principal

Mostrara:

- Estado global.
- Tarjeta de AWS SSO.
- Tarjeta de Aurora.
- Tarjeta de OpenSearch.
- Tarjeta de Importer.
- Tarjeta de Aftersales marcada como pendiente en la fase 1.
- Hora de ultima comprobacion.
- Ultimo error resumido.
- Boton `Parar conexiones`.
- Boton `Reiniciar conexiones`.
- Acceso a configuracion.
- Acceso a logs.

La interfaz consultara `GET /api/system/status` cada 3-5 segundos. Server-Sent Events se podra introducir mas adelante si aporta valor.

#### Configuracion

Incluira:

- Perfil AWS.
- Region AWS.
- Bastion SSM.
- Hosts y puertos remotos.
- Puertos locales.
- Secretos de AWS referenciados por nombre.
- Cluster y servicio ECS del Importer.
- URL base de Aftersales.
- Usuario de Aftersales.
- Contrasena de Aftersales.
- TTL estimado de sesion.
- Timeouts.

Al guardar:

1. React valida los campos basicos.
2. Spring valida formatos y rangos.
3. Los secretos se almacenan por el mecanismo seguro elegido.
4. Se informa de que es necesario reiniciar conexiones.
5. El usuario puede ejecutar la validacion antes del reinicio.

#### Resell Informes

Incluira dos acciones:

- Descargar informe de productos.
- Descargar informe de pedidos.

La interfaz mostrara progreso indeterminado mientras el backend genera el archivo y presentara un error legible si falla la consulta o la descarga.

#### Descuadre Grids

En la fase 1 mostrara KPIs y acciones disponibles sin Retool. Las funciones que requieran datos externos de Retool se incorporaran en la fase 2.

### 10.3 Tratamiento de errores

El backend devolvera un formato estable:

```json
{
  "code": "AURORA_UNAVAILABLE",
  "message": "No se pudo conectar con Aurora",
  "executionId": "uuid",
  "timestamp": "2026-09-29T12:30:14Z"
}
```

React mostrara mensajes funcionales y no stack traces. El detalle tecnico quedara en los logs asociado al `executionId`.

## 11. Configuracion y secretos

### 11.1 Configuracion no sensible

Se guardara fuera del JAR para que pueda modificarse sin recompilar:

```text
%LOCALAPPDATA%\SOS-Automatismo\config\application-local.yml
```

El repositorio solo incluira un ejemplo sin datos sensibles:

```text
config/application-local.yml.example
```

Spring Boot podra cargarlo con:

```bash
java -jar sos-automatismo.jar --spring.config.additional-location=file:%LOCALAPPDATA%/SOS-Automatismo/config/
```

`run.bat` ocultara esta complejidad al usuario.

### 11.2 Secretos

No se guardaran en:

- El codigo fuente.
- `application.yml` versionado.
- El frontend React.
- Local Storage del navegador.
- Logs.
- Parametros de URL.

Orden recomendado de almacenamiento:

1. AWS Secrets Manager en un entorno desplegado.
2. Windows Credential Manager para ejecucion local.
3. Variables de entorno como alternativa inicial.

Hasta implementar Windows Credential Manager, se puede arrancar con:

```powershell
$env:INDITEX_USERNAME = "usuario"
$env:AFTERSALES_PASSWORD = "contrasena"
java -jar backend\target\sos-automatismo.jar
```

La API de configuracion nunca devolvera el valor de una contrasena existente. Solo devolvera `passwordConfigured: true`.

### 11.3 Certificados corporativos

No se desactivara globalmente la validacion TLS como hace actualmente Retool con `NODE_TLS_REJECT_UNAUTHORIZED=0`.

Se utilizara la CA corporativa mediante:

- Truststore Java externo, o
- `SSLContext` dedicado al cliente de OpenAM/Aftersales.

La contrasena del truststore tampoco se versionara.

## 12. Logs

### 12.1 Ubicacion

Los logs se escribiran fuera del repositorio y del JAR:

```text
%LOCALAPPDATA%\SOS-Automatismo\logs\sos-automatismo.log
```

Esto evita conflictos si el codigo se comparte mediante OneDrive y evita perder logs al reemplazar el JAR.

### 12.2 Rotacion

Configuracion objetivo:

- Rotacion diaria.
- Rotacion al alcanzar 20 MB.
- Historicos comprimidos.
- Retencion de 30 dias.
- Limite total aproximado de 1 GB.

### 12.3 Correlacion de ejecuciones

Cada operacion relevante tendra un `executionId` UUID guardado en MDC:

```text
2026-09-29 10:14:02 INFO [executionId=...] Inicio de informe de productos
2026-09-29 10:14:05 INFO [executionId=...] Consulta completada: 15234 filas
2026-09-29 10:14:09 INFO [executionId=...] XLSX generado correctamente
```

Se registraran:

- Arranque y parada.
- Cambios de estado de conexiones.
- Intentos de reconexion.
- Inicio y fin de cada workflow.
- Duracion.
- Numero de filas procesadas.
- Resultado.
- Errores con stack trace en fichero.

Nunca se registraran:

- Contrasenas.
- Cookies `session`.
- `itxtoken`.
- Authorization codes.
- API keys.
- Contenido completo de Secrets Manager.

### 12.4 Logs en la interfaz

La primera version expondra las ultimas lineas del log y permitira descargar el fichero actual. El backend usara rutas fijas y no aceptara rutas arbitrarias proporcionadas por el frontend.

## 13. Aftersales y OpenAM, fase 2

### 13.1 Flujo que se migrara

El cliente Java reproducira:

1. Inicio de login en Aftersales.
2. Captura de la URL `authorize`.
3. Inicio del flujo REST de OpenAM.
4. Envio de `NameCallback`.
5. Reenvio de pantallas intermedias completas.
6. Envio de `PasswordCallback` y `ConfirmationCallback`.
7. Procesamiento de `PollingWaitCallback` respetando `waitTime` y limites.
8. Obtencion de `tokenId`.
9. Registro de `itxtoken` en el cookie jar.
10. Seguimiento manual de redirecciones hasta obtener el authorization code.
11. Callback a Aftersales.
12. Extraccion de la cookie final `session`.

Se utilizara:

- `java.net.http.HttpClient`.
- `CookieManager`.
- `HttpClient.Redirect.NEVER`.
- Jackson para manipular los callbacks sin reconstruirlos manualmente.

### 13.2 Cache de sesion

La cookie se guardara exclusivamente en memoria dentro de un singleton Spring:

```text
AftersalesSessionService
    cookie: session=...
    createdAt
    estimatedExpiresAt
    state
```

Comportamiento:

- Primer uso: login completo.
- Usos posteriores: reutilizar cookie.
- `401`, `403` o redireccion a login: invalidar cookie.
- Reintentar una sola vez despues de autenticar de nuevo.
- Reinicio manual: invalidar y generar una sesion nueva.
- Parada del JAR: eliminar la sesion de memoria.
- Peticiones concurrentes: un solo login en curso.

La cookie nunca se devolvera a React.

### 13.3 Limitaciones

Si OpenAM introduce MFA real mediante OTP, push o aprobacion manual, el login completamente desatendido no sera viable. `PollingWaitCallback` por si solo no se considera MFA y puede automatizarse.

## 14. Empaquetado en un unico JAR

El build final ejecutara:

1. Instalacion reproducible de dependencias frontend con `npm ci`.
2. Tests y build de React.
3. Copia de `frontend/dist` a los recursos estaticos de Spring Boot.
4. Tests de Java.
5. Empaquetado mediante `spring-boot-maven-plugin`.

Resultado:

```text
backend/target/sos-automatismo.jar
```

Ejecucion:

```bash
java -jar backend/target/sos-automatismo.jar
```

La aplicacion estara disponible inicialmente en:

```text
http://127.0.0.1:18080
```

Opcionalmente, tras `ApplicationReadyEvent`, la aplicacion podra abrir automaticamente el navegador predeterminado. Esta opcion debera poder desactivarse por configuracion.

## 15. Seguridad local

Aunque la aplicacion se ejecute en un equipo de usuario, se aplicaran estas reglas:

- Escuchar en `127.0.0.1` por defecto, no en todas las interfaces.
- No habilitar CORS global; React y API se serviran desde el mismo origen.
- No exponer endpoints Actuator sensibles.
- Validar todos los DTO de entrada.
- Usar consultas SQL parametrizadas.
- Aplicar confirmacion a acciones destructivas.
- No permitir al frontend especificar hosts, URLs o rutas arbitrarias en endpoints operativos.
- Enmascarar secretos y datos sensibles en respuestas y logs.
- Evitar incluir credenciales en el artefacto final.
- Documentar los permisos AWS minimos necesarios.

Si en el futuro la aplicacion se expone en red a varios usuarios, sera obligatorio incorporar autenticacion, autorizacion, HTTPS y auditoria centralizada antes de hacerlo.

## 16. Estrategia de pruebas

### 16.1 Tests unitarios

- Transiciones del modelo de estados.
- Serializacion de respuestas sin secretos.
- Validacion de configuracion.
- Comparacion de conteos de grids.
- Mapeo merchant a external store ID.
- Division y ejecucion de scripts SQL.
- Normalizacion de valores para XLSX.
- Deteccion de sesion Aftersales expirada, en la fase 2.
- Procesamiento de callbacks OpenAM, en la fase 2.

### 16.2 Tests de integracion

- Controladores REST con `MockMvc`.
- Descarga de XLSX con nombre y tipo MIME correctos.
- Generacion de informe usando una base de datos de prueba o mocks JDBC.
- Arranque y parada idempotentes del orquestador.
- Respuesta parcial cuando una dependencia esta caida.
- Cliente HTTP del Importer con servidor simulado.
- Flujo OpenAM con servidor HTTP simulado, sin usar credenciales reales.

### 16.3 Validacion manual

- Arranque con AWS SSO valido.
- Arranque con AWS SSO expirado.
- Arranque sin AWS CLI o Session Manager Plugin.
- Aurora disponible y no disponible.
- OpenSearch disponible y no disponible.
- Importer disponible y no disponible.
- Parar y reiniciar varias veces.
- Cerrar el JAR y comprobar que no quedan procesos SSM huerfanos.
- Generar ambos informes y compararlos con los de Swing.
- Ejecutar reparaciones de grids en un entorno controlado.
- Verificar que ningun secreto aparece en consola, fichero o respuestas HTTP.

## 17. Plan de implementacion detallado

### Hito 0: linea base

- Compilar el proyecto actual con `mvn -f backend/pom.xml clean package`.
- Ejecutar los workflows actuales y guardar resultados de referencia.
- Documentar tiempos, numero de filas y errores conocidos.
- Identificar todas las claves y endpoints Retool para retirarlos posteriormente.
- Crear una rama o copia de seguridad antes de modificar la estructura.

Criterio de aceptacion:

- Existe una referencia verificable del comportamiento actual.
- El JAR Swing actual sigue pudiendo construirse antes de empezar la migracion.

### Hito 1: esqueleto Spring Boot

- Incorporar el parent/BOM de Spring Boot.
- Sustituir el punto de entrada por `SosAutomatismoApplication`.
- Mantener temporalmente las clases de dominio y core reutilizables.
- Crear endpoint `GET /api/system/status` con estados iniciales.
- Servir una pagina estatica minima.
- Configurar manejo global de errores.
- Configurar logs y perfiles.

Criterio de aceptacion:

- `mvn -f backend/pom.xml clean package` genera un JAR ejecutable.
- `java -jar backend/target/sos-automatismo.jar` inicia Spring.
- `GET /api/system/status` responde aunque no existan conexiones.

### Hito 2: orquestador de conexiones

- Adaptar `SsoManager` y `TunnelManager` como beans Spring.
- Crear `ConnectionStatusRegistry` thread-safe.
- Crear `ConnectionOrchestrator`.
- Implementar arranque automatico asincrono.
- Implementar stop y restart.
- Implementar health checks con timeouts.
- Implementar parada ordenada.

Criterio de aceptacion:

- La API refleja cada transicion de estado.
- Un fallo de una dependencia no impide abrir la aplicacion.
- Parar y reiniciar no deja procesos huerfanos.
- Dos reinicios simultaneos no se ejecutan a la vez.

### Hito 3: frontend de infraestructura

- Crear React + TypeScript + Vite.
- Crear panel de estados.
- Anadir acciones de parada y reinicio.
- Anadir mensajes de error y ultima comprobacion.
- Implementar polling.
- Integrar el build frontend en Maven.

Criterio de aceptacion:

- El mismo JAR sirve React y la API.
- La pantalla refleja los cambios sin recarga manual.
- Las acciones piden confirmacion y muestran su progreso.

### Hito 4: configuracion

- Definir propiedades tipadas con `@ConfigurationProperties`.
- Crear fichero externo de configuracion.
- Crear endpoints de lectura enmascarada, validacion y escritura.
- Definir almacenamiento seguro para secretos.
- Crear formulario React.
- Recargar configuracion al reiniciar conexiones.

Criterio de aceptacion:

- Se pueden modificar variables no sensibles sin recompilar.
- Las contrasenas nunca vuelven al navegador.
- La configuracion invalida no se aplica.

### Hito 5: logs

- Configurar Logback y rotacion.
- Introducir `executionId` con MDC.
- Sustituir logs de `JTextArea` por SLF4J.
- Crear endpoints limitados de consulta y descarga.
- Crear visor de logs en React.

Criterio de aceptacion:

- Los logs sobreviven al reinicio y reemplazo del JAR.
- Cada workflow puede seguirse por `executionId`.
- No aparecen secretos.

### Hito 6: Resell Informes

- Extraer SQL y reglas de exportacion desde `ResellInformesWindow`.
- Crear la tabla temporal y el informe en una unica conexion.
- Implementar streaming JDBC.
- Implementar XLSX con SXSSF.
- Crear endpoints de descarga.
- Crear pantalla React.
- Comparar resultados con la aplicacion Swing.

Criterio de aceptacion:

- Productos y pedidos producen el mismo conjunto de datos que Swing.
- IDs y columnas sensibles a conversion se conservan como texto.
- Saltos de linea se normalizan igual que actualmente.
- La memoria se mantiene estable con informes grandes.
- Los recursos temporales se cierran incluso cuando hay error.

### Hito 7: Descuadre Grids sin Retool

- Extraer los tres KPIs.
- Extraer la reparacion de flags de indexacion.
- Extraer la eliminacion de grupos sin productos activos.
- Adaptar llamadas de reindexacion al Importer.
- Adaptar limpieza de indices.
- Convertir procesos largos a ejecuciones asincronas.
- Crear pantalla React para las operaciones disponibles.

Criterio de aceptacion:

- Los KPIs coinciden con Swing.
- Los cambios SQL tienen transacciones y recuentos verificables.
- Los lotes del Importer mantienen el comportamiento existente.
- Clean e indexaciones muestran estado, progreso y resultado.

### Hito 8: OpenAM y sesion Aftersales

- Implementar cliente HTTP con cookie jar.
- Implementar callbacks OpenAM genericamente.
- Configurar truststore corporativo.
- Implementar cache de sesion en memoria.
- Implementar renovacion y reintento unico.
- Anadir estado Aftersales al panel.
- Anadir parada y reset de sesion.

Criterio de aceptacion:

- El login obtiene la cookie `session`, no solo `tokenId`.
- Varias peticiones reutilizan la misma sesion.
- Una sesion caducada se renueva automaticamente.
- Nunca se expone la cookie al frontend o a los logs.

### Hito 9: sustitucion completa de Retool en grids

- Documentar el origen real de nombres y conteos de grids.
- Implementar acceso directo a la fuente aprobada.
- Sustituir lista, conteos y refresco.
- Completar la pantalla de cuadre.
- Eliminar `RetoolClient` cuando no tenga consumidores.
- Revocar las API keys antiguas.

Criterio de aceptacion:

- El cuadre completo coincide con el resultado anterior de Retool.
- El proyecto no realiza ninguna llamada a Retool.
- No quedan API keys de Retool en codigo, configuracion ni historial distribuido.

### Hito 10: retirada de Swing

- Verificar que todas las funciones requeridas existen en React/Spring.
- Eliminar dependencias FlatLaf y Swing especificas de negocio.
- Eliminar `Main.java` y ventanas migradas.
- Actualizar README, scripts y documentacion operativa.
- Ejecutar la regresion completa.

Criterio de aceptacion:

- No existe ninguna dependencia funcional de Swing.
- El unico modo de ejecucion soportado es el JAR Spring Boot.
- Todos los workflows acordados estan disponibles desde React.

## 18. Riesgos y decisiones pendientes

### Riesgos

- Retool puede ocultar consultas o transformaciones que aun no estan documentadas.
- El login OpenAM puede cambiar callbacks o incorporar MFA real.
- AWS SSO interactivo abre navegador y condiciona el uso como servicio desatendido.
- Los tuneles actuales dependen de AWS CLI y Session Manager Plugin instalados.
- Las limpiezas del Importer pueden durar hasta 60 minutos.
- Las consultas de informes pueden producir XLSX grandes.
- Ejecutar varias instancias del JAR puede provocar conflictos de puertos locales.
- Las acciones de reparacion tienen efectos en produccion y requieren controles claros.

### Decisiones pendientes

- Version exacta de Spring Boot compatible con Java 21 y estandares internos.
- Puerto HTTP definitivo.
- Si el navegador debe abrirse automaticamente.
- Mecanismo local definitivo para guardar secretos.
- Endpoint real de salud del Importer.
- Comprobacion de salud concreta de OpenSearch.
- Identidad de usuario para auditoria si la aplicacion sigue siendo local.
- Fuente que sustituira los workflows Retool de grids.
- Estrategia para Cuadre Venta-Postventa y MongoDB.
- Necesidad de publicar y certificar formalmente la API en el ecosistema interno.

## 19. Definicion de terminado

La migracion se considerara terminada cuando:

- Un unico JAR inicia Spring Boot, React y las conexiones configuradas.
- La interfaz permanece accesible aunque fallen las conexiones.
- El panel muestra estados fiables de AWS SSO, Aurora, OpenSearch, Importer y Aftersales.
- Parar y reiniciar funciona de forma repetible y sin procesos huerfanos.
- La configuracion se puede modificar de forma segura.
- Los logs persisten fuera del proyecto y no contienen secretos.
- Resell Informes genera resultados equivalentes a Swing.
- Descuadre Grids funciona sin Retool.
- La sesion Aftersales se obtiene y renueva desde Java.
- No quedan llamadas ni credenciales activas de Retool.
- Los tests automaticos y la validacion manual documentada pasan.
- Swing puede retirarse sin perdida funcional.

## 20. Primer incremento recomendado

El primer incremento debe ser pequeno y demostrable:

1. Convertir el arranque a Spring Boot.
2. Mantener temporalmente la logica existente de tuneles.
3. Exponer `GET /api/system/status`.
4. Crear una pantalla React con las tarjetas de estado.
5. Implementar `Parar conexiones` y `Reiniciar conexiones`.
6. Configurar logs persistentes.
7. Generar un unico JAR.

Despues de validar este esqueleto, el siguiente incremento sera Resell Informes. De esta manera se prueba primero la arquitectura, el empaquetado y el ciclo de vida antes de mover las consultas y procesos operativos.
