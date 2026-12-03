# FichIN

Aplicación Android de fichaje laboral con ubicación, desarrollada por el grupo B en la asignatura Seguridad en Entornos Móviles de la Universidad de Málaga (UMA).

FichIN permite a un empleado autenticarse, registrar las entradas y salidas de su jornada y consultar su historial. Cada fichaje contiene un identificador, el tipo de registro, la fecha y hora asignadas por el servidor y la ubicación del dispositivo en el momento del fichaje.

La ubicación asociada a los horarios laborales es el dato más sensible de la aplicación, ya que puede revelar la presencia de una persona en lugares concretos, sus horarios y patrones de comportamiento. El proyecto utiliza exclusivamente cuentas y datos de demostración.

## Equipo

**Grupo B**

- Javier Gómez Barrios
- Julia Hernández Palma
- María Victoria Pedemonte
- Noelia Mate Ocón
- Francisco Enea

## Dominio y convenciones

| Parámetro | Valor |
|---|---|
| Dominio | Fichaje laboral con ubicación |
| Paquete Android | `es.uma.fichin` |
| Versión de la aplicación | `1.0` |
| `minSdk` | 26 (Android 8.0) |
| `compileSdk` / `targetSdk` | 37 |
| Backend | Python 3, biblioteca estándar y SQLite |
| URL de la API desde el emulador | `https://10.0.2.2:8443/` |

Se mantiene `targetSdk = 37` para que la aplicación esté sujeta a las restricciones de seguridad de la plataforma correspondiente al entorno de prácticas. La comprobación funcional de publicación se ha realizado en un emulador Android Studio con API 37; la compatibilidad con otras versiones no se ha verificado exhaustivamente.

### Requisitos del proyecto

| Requisito | Implementación | Responsables iniciales |
|---|---|---|
| Autenticación | Inicio de sesión del empleado antes de acceder a sus fichajes. | Javier Gómez Barrios |
| Almacenamiento local sensible | Historial de fichajes con fecha, hora, tipo y ubicación. | Julia Hernández Palma |
| API remota | Consulta y registro de fichajes mediante un servicio remoto. | Victoria Pedemonte |
| Permiso peligroso | Ubicación solicitada en el momento de realizar el fichaje. | Noelia Mate, Francisco Enea |

### Ramas y revisión

- `main`: rama estable.
- `feature/*`: ramas de trabajo.
- La integración se realiza mediante pull requests revisados por otro integrante del grupo.
- Las claves privadas, contraseñas de firma, bases de datos y configuraciones locales no se incorporan al repositorio.

## Funcionalidades

- Inicio y cierre de sesión con dos cuentas de demostración independientes.
- Protección y recuperación biométrica de la sesión guardada.
- Identificación del empleado autenticado.
- Consulta del estado de la jornada y registro alternado de entradas y salidas.
- Solicitud de ubicación únicamente al realizar un fichaje, sin seguimiento en segundo plano.
- Consulta del historial y del detalle de cada fichaje.
- Persistencia remota en SQLite y copia local cifrada del historial para consulta cuando falla la conexión.
- Acceso a detalles mediante enlaces profundos con validación de identificador y sesión, sujeto a la autorización del servidor.

## Arquitectura

La aplicación está desarrollada en Kotlin con Jetpack Compose. `VistaModelo` gestiona el estado de las pantallas y el repositorio centraliza el acceso a la sesión, la caché local de Room y la API REST mediante Retrofit y OkHttp.

El backend, implementado en Python 3 con la biblioteca estándar, almacena los fichajes en SQLite y mantiene las sesiones en memoria. La autorización se realiza en el servidor: cada empleado solo puede consultar y registrar sus propios fichajes.

| Directorio | Contenido |
|---|---|
| `app/src/main/java/es/uma/fichin/ui/` | Pantallas, navegación y gestión de permisos. |
| `app/src/main/java/es/uma/fichin/datos/` | Repositorio, API, sesión, almacenamiento local y cifrado. |
| `app/src/main/java/es/uma/fichin/modelo/` | Modelos de datos y estados de interfaz. |
| `app/src/main/res/` | Recursos, configuración de red y reglas de backup. |
| `backend/` | Servidor HTTPS y scripts auxiliares. |

## Medidas de seguridad implementadas

### Aplicación Android

- Cifrado AES-GCM de la sesión mediante Android Keystore y autenticación biométrica.
- Cifrado independiente de la caché de fichajes mediante AES-GCM, vinculando cada registro a su identificador y propietario con AAD.
- Cancelación de operaciones pendientes y eliminación de la caché del usuario al cerrar sesión. Revocación remota del token cuando el servidor es accesible.
- HTTPS obligatorio y pinning de claves públicas, con un certificado principal y otro de reserva. La CA de auditoría se limita a `10.0.2.2`; los pins caducan el 31 de diciembre de 2027. Se utiliza la misma política TLS en debug y release, sin excepciones de depuración.
- Validación de identificadores y del estado de sesión al acceder mediante enlaces profundos. La autorización definitiva corresponde al backend.
- Solicitud de ubicación al fichar y del permiso de red local en Android 17 o posterior cuando sea necesario.
- Protección del listado y detalle mediante `FLAG_SECURE`, configuración del teclado de contraseña y afinidad de tareas vacía en la actividad principal.
- Copias de seguridad deshabilitadas mediante `allowBackup=false` y exclusión de preferencias y bases de datos en las reglas de backup y transferencia.
- Registros de depuración restringidos a debug, firma de publicación del grupo, reducción y ofuscación mediante R8 y comprobación de la huella del certificado de firma. La comprobación de firma es diagnóstica, no bloqueante.
- Revisión del manifiesto fusionado y de las dependencias de publicación.

### Backend

- HTTPS obligatorio, con TLS 1.2 como versión mínima.
- Verificación de contraseñas mediante PBKDF2-HMAC-SHA256 (600 000 iteraciones y sal individual).
- Tokens aleatorios almacenados como resúmenes SHA-256, revocables y con caducidad absoluta de 8 horas y por inactividad de 30 minutos.
- Limitación de intentos de autenticación por cuenta y por IP.
- Autorización de lectura y escritura por usuario, validación de peticiones y coordenadas, consultas SQL parametrizadas y fecha de fichaje asignada por el servidor.
- Transacciones para evitar registros incompatibles simultáneos de entrada y salida.
- Reducción de los datos personales del perfil y eliminación de endpoints administrativos innecesarios.

## Backend propio

| Archivo | Función |
|---|---|
| `servidor.py` | API REST HTTPS de FichIN. |
| `generar_certificado.sh` | Generación de certificados para mantenimiento controlado. |
| `probar_backend.py` | Pruebas automáticas de seguridad en un entorno temporal. |

La base de datos `fichin.db` se genera automáticamente. No se incluyen bases de datos ni claves privadas en Git. No se necesitan dependencias Python adicionales.

## Ejecución

Para probar el APK firmado sin compilar ni acceder al código fuente Android, consultar la [nota de puesta en marcha](PUESTA_EN_MARCHA.md).

### 1. Preparar el entorno

Se necesita un emulador de Android Studio (API 37 recomendada) con una huella registrada, las herramientas `adb` y Python 3 en el mismo ordenador que ejecuta el emulador. En Windows se debe utilizar Python nativo, no WSL ni Docker para esta configuración.

Colocar los archivos `cert.pem`, `clave.pem` y `ca.pem` proporcionados por el grupo junto a `backend/servidor.py`. El material privado se comparte exclusivamente mediante un canal privado.

**No ejecutar `generar_certificado.sh` para utilizar el APK de entrega.** El script genera nuevas claves y los pins de la aplicación dejarían de coincidir. No se necesita modificar la IP, los pins ni instalar la CA en el dispositivo.

### 2. Arrancar el backend

Desde el directorio `backend/`:

**macOS / Linux:**

```bash
HOST=127.0.0.1 PUERTO=8443 CERT=cert.pem CLAVE=clave.pem python3 servidor.py
```

**Windows (PowerShell):**

```powershell
$env:HOST = "127.0.0.1"
$env:PUERTO = "8443"
$env:CERT = "cert.pem"
$env:CLAVE = "clave.pem"
py -3 servidor.py
```

Si `py` no está disponible, utilizar `python servidor.py` con Python 3.

El emulador accede al servidor mediante `https://10.0.2.2:8443/`. No depende de la IP Wi-Fi del ordenador.

### 3. Instalar la aplicación

Con el emulador iniciado y desde la carpeta que contiene el APK:

```bash
adb install FichIN.apk
adb shell am start -n es.uma.fichin/.MainActivity
```

Verificar previamente el SHA-256 del APK siguiendo la nota de puesta en marcha. Si existe una instalación firmada con otra clave, será necesario desinstalarla antes (se perderán sus datos locales).

Conceder el permiso de red local cuando se solicite en Android 17 y el permiso de ubicación al fichar. Una base de datos nueva empieza sin fichajes.

### Usuarios de prueba

| Usuario | Contraseña |
|---|---|
| `ana` | `Practica2024` |
| `luis` | `Practica2024` |

Credenciales de demostración, exclusivas del entorno académico. No utilizar datos reales.

## Desarrollo y compilación

Clonar el repositorio y abrir el proyecto en Android Studio con el SDK 37. Arrancar el backend con el material TLS correspondiente a la entrega. Para compilar debug:

```bash
./gradlew assembleDebug
```

Para compilar la release con la identidad del grupo, se requiere el almacén original `claves-grupo.jks` y un archivo local `claves.properties` en la raíz:

```properties
almacen=claves-grupo.jks
alias=grupo
clave_almacen=CONTRASENA_DEL_ALMACEN
clave_alias=CONTRASENA_DE_LA_CLAVE
```

Ambos archivos están excluidos de Git. Sustituir los valores ficticios únicamente en el archivo local y no compartir la clave de firma con los auditores.

```bash
./gradlew assembleRelease
```

En Windows, utilizar `gradlew.bat` (por ejemplo, `.\gradlew.bat assembleRelease` en PowerShell). El APK se genera en `app/build/outputs/apk/release/`. Una nueva compilación debe verificarse y acompañarse de su propio SHA-256.

Las pruebas automáticas del backend pueden ejecutarse desde `backend/` con `python3 probar_backend.py` (o `py -3 probar_backend.py` en Windows). Utilizan una base de datos temporal y no modifican el historial habitual. Los resultados detallados de seguridad y publicación se recogen en la memoria del proyecto. La release ha sido verificada en macOS; queda pendiente la comprobación independiente en Windows.

## Alcance y limitaciones

FichIN es un prototipo académico para un emulador y un backend local. La CA privada restringida al servidor de auditoría y la entrega privada de su clave TLS son decisiones específicas de este despliegue; no son una configuración de producción. Quien posea dicha clave puede reproducir la identidad del servidor de pruebas. Los pins deben renovarse antes de su expiración.

La ubicación puede simularse o manipularse, y la base de datos del servidor no está cifrada en reposo. El token se mantiene en memoria durante la sesión abierta; la caché conserva algunos metadatos. Sin conexión no se garantiza la revocación remota inmediata del token. Los controles de protección de pantalla, ofuscación y comprobación de firma no garantizan la seguridad frente a un dispositivo o proceso comprometido. Las decisiones y riesgos residuales se desarrollan en la memoria.

## Reconocimiento de una aplicación real: Bixpe (com.bixpe.chronos v3.2.74)

Se ha analizado **Bixpe Chronos**, una aplicación de control horario perteneciente al mismo dominio que nuestro proyecto de fichaje laboral. Se conserva a continuación el reconocimiento realizado en las prácticas anteriores (no constituye una nueva auditoría de la versión actual de Bixpe).

Paquete analizado: `com.bixpe.chronos`

| Qué mirar | Herramienta | Observación |
|---|---|---|
| Permisos declarados | `aapt2 dump permissions` | Se observan 20 permisos. Entre ellos aparecen permisos sensibles relacionados con ubicación (`ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`), cámara, cuentas (`GET_ACCOUNTS`) y notificaciones. También declara permisos heredados de almacenamiento (`READ_EXTERNAL_STORAGE`, `WRITE_EXTERNAL_STORAGE`) y permisos relacionados con publicidad y atribución (`AD_ID`, `ACCESS_ADSERVICES_AD_ID`, `ACCESS_ADSERVICES_ATTRIBUTION`, `BIND_GET_INSTALL_REFERRER_SERVICE`). La ubicación resulta coherente con la funcionalidad de fichaje; otros permisos, como cuentas o los relacionados con publicidad y atribución, no se justifican directamente a partir de la funcionalidad principal observada y merecen revisión. No se observa permiso de ubicación en segundo plano. |
| Componentes exportados | `apktool` + lectura de `AndroidManifest.xml` | Se encontraron **4 componentes con `android:exported="true"`**: `MainActivity`, un `FirebaseService` y dos `BroadcastReceiver`. `MainActivity` debe ser accesible para actuar como entrada de la aplicación. Los receivers están protegidos por permisos (`android.permission.DUMP` y `com.google.android.c2dm.permission.SEND`). `FirebaseService` aparece exportado sin un `android:permission` asociado en su declaración, por lo que merece una revisión adicional. |
| Esquemas de firma | `apksigner verify --print-certs` | Verifica mediante los esquemas **v1, v2 y v3**; v3.1 y v4 no aparecen verificados. Tiene un único firmante: `CN=Abbanza, OU=Abbanza, O=Abbanza, L=Madrid, ST=Madrid, C=34`. Utiliza una clave RSA de **1024 bits**. |
| minSdk y targetSdk | `aapt2 dump badging` | Versión **3.2.74** (`versionCode 531`), `minSdkVersion=23` (Android 6.0) y `targetSdkVersion=35` (Android 15). El target se encuentra dos niveles de API por debajo de la plataforma API 37 utilizada actualmente en nuestro entorno de prácticas. |
| Número de piezas instaladas | `adb shell pm path` | El comando devuelve una única ruta, correspondiente a `base.apk`, por lo que en el dispositivo analizado la aplicación está instalada como **una sola pieza**, sin split APKs visibles. |

### Observaciones del reconocimiento

- **¿Pide algún permiso que no sabríamos justificar?** Sí. Aunque la ubicación es coherente con una aplicación de fichaje, permisos como `GET_ACCOUNTS` y los relacionados con publicidad y atribución no se justifican directamente a partir de la funcionalidad principal observada y requerirían una justificación adicional.
- **¿Cuántos componentes tiene exportados?** Se han identificado **4 componentes exportados**. `FirebaseService` merece una revisión adicional porque aparece exportado sin un permiso asociado en su declaración.
