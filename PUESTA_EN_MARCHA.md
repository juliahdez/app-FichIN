# Nota de puesta en marcha — FichIN

**Grupo B · Seguridad en Entornos Móviles · Universidad de Málaga**

Esta nota permite ejecutar la aplicación de fichaje en el entorno de auditoría sin disponer del código fuente Android ni recompilar el APK. La versión se ha probado en macOS con un emulador API 37. La validación independiente en Windows está pendiente de confirmación.

## 1. Material suministrado

```text
FichIN/
├── FichIN.apk
├── SHA256.txt
├── PUESTA_EN_MARCHA.md
└── backend/
    ├── servidor.py
    ├── probar_backend.py
    ├── cert.pem
    ├── clave.pem
    └── ca.pem
```

El servidor genera automáticamente su base de datos `fichin.db`. No se necesita una base de datos previa. `clave.pem` es una clave privada de servidor exclusiva del laboratorio; mantener el paquete en un canal privado y no utilizarlo con datos reales. No se suministran la clave privada de la CA, la clave de reserva ni la clave de firma de la aplicación.

## 2. Requisitos

- Android Studio o Android Emulator con un dispositivo virtual iniciado; se recomienda Android 17 (API 37), utilizado en las pruebas.
- Herramientas de plataforma Android (`adb`) disponibles en la terminal.
- Python 3 en el sistema anfitrión del emulador. En Windows, utilizar Python nativo, no WSL ni Docker para este despliegue.
- Bloqueo de pantalla configurado y una huella registrada en el emulador. Se puede simular la huella mediante los controles de huella del emulador.

No instalar certificados en el sistema, generar otros certificados, cambiar la IP del código ni compilar la aplicación. El APK ya incorpora la configuración TLS necesaria.

Si `adb` no está en la ruta de búsqueda, ejecutar desde `platform-tools` del SDK o añadir ese directorio al `PATH`. Con la instalación predeterminada, en PowerShell puede utilizarse `$env:Path += ";$env:LOCALAPPDATA\Android\Sdk\platform-tools"`; en macOS, `export PATH="$HOME/Library/Android/sdk/platform-tools:$PATH"`. Si el SDK se instaló en otra ubicación, adaptar esa ruta.

## 3. Comprobar el APK

Abrir una terminal en la carpeta que contiene `FichIN.apk` y `SHA256.txt`.

**Windows (PowerShell):**

```powershell
Get-FileHash .\FichIN.apk -Algorithm SHA256
Get-Content .\SHA256.txt
```

Comparar ambos valores, sin distinguir mayúsculas y minúsculas.

**macOS:**

```bash
shasum -a 256 -c SHA256.txt
```

**Linux:**

```bash
sha256sum -c SHA256.txt
```

SHA-256 esperado:

```text
4e3b15e0daf4da38021de188b832b927e942d3cb146f5004d37997118b69218b
```

Si no coincide, no instalar el archivo y solicitar una copia íntegra.

## 4. Arrancar el backend

Abrir una terminal dentro de `backend` y mantenerla abierta mientras se utiliza la aplicación.

**Windows (PowerShell):**

```powershell
$env:HOST = "127.0.0.1"
$env:PUERTO = "8443"
$env:CERT = "cert.pem"
$env:CLAVE = "clave.pem"
py -3 servidor.py
```

Si `py` no está disponible, utilizar `python servidor.py` con Python 3.

**macOS / Linux:**

```bash
HOST=127.0.0.1 PUERTO=8443 CERT=cert.pem CLAVE=clave.pem python3 servidor.py
```

Salida esperada:

```text
FichIN escuchando en https://127.0.0.1:8443
Usuarios de prueba: ana / luis
```

Opcionalmente, desde otra terminal situada en `backend`, comprobar el endpoint de salud:

```powershell
# Windows
curl.exe --noproxy "*" --cacert ca.pem https://127.0.0.1:8443/api/salud
```

```bash
# macOS / Linux
curl --noproxy '*' --cacert ca.pem https://127.0.0.1:8443/api/salud
```

Debe responder `{"estado": "ok", "servicio": "FichIN"}`. El emulador se comunica con el servidor mediante `https://10.0.2.2:8443/`, alias del loopback del anfitrión.

## 5. Instalar y ejecutar

Desde la carpeta del APK, con el emulador encendido:

```bash
adb devices
adb install FichIN.apk
adb shell am start -n es.uma.fichin/.MainActivity
```

Si hay varios dispositivos conectados, seleccionar el emulador mediante `adb -s IDENTIFICADOR`. Si existe otra instalación de FichIN con firma diferente, desinstalarla antes de instalar el APK (`adb uninstall es.uma.fichin`); esta acción borra sus datos locales.

En Android 17, pulsar **Permitir acceso** y conceder el permiso de red local. No es necesario otorgar ese permiso manualmente con ADB. En versiones anteriores, la aplicación no lo solicita.

## 6. Usuarios y recorrido funcional

| Usuario | Contraseña |
|---|---|
| `ana` | `Practica2024` |
| `luis` | `Practica2024` |

1. Iniciar sesión como `ana` y confirmar la autenticación biométrica.
2. Comprobar que se carga el perfil y el historial. Con una base de datos nueva, inicialmente estará vacío.
3. Pulsar **Fichar entrada** o **Fichar salida**, según el estado de la jornada, y conceder la ubicación. Si el emulador no proporciona una posición, establecerla desde Extended Controls → Location o mediante `adb emu geo fix -4.42 36.72`.
4. Consultar el fichaje registrado y su ubicación y fecha. Registrar la operación complementaria.
5. Sin cerrar sesión, detener el proceso con `adb shell am force-stop es.uma.fichin` y volver a abrirlo con `adb shell am start -n es.uma.fichin/.MainActivity`. Deberá solicitar el desbloqueo biométrico.
6. Cerrar sesión e iniciar sesión como `luis`. Comprobar que no aparecen los fichajes de `ana`.

Las cuentas y posiciones son únicamente de demostración. Las pantallas de historial y detalle no permiten capturas ordinarias ni muestran sus datos en la vista de aplicaciones recientes.

## 7. Comprobaciones adicionales para la revisión independiente

- Tras iniciar sesión como Ana, identificar un fichaje propio consultando su detalle. Cerrar sesión e iniciar como Luis. Probar `adb shell am start -W -a android.intent.action.VIEW -d "fichin://detalle/ID" es.uma.fichin` sustituyendo `ID` por el identificador de Ana. Debe rechazarse el acceso; el backend responde `404` si se solicita ese registro autenticado como Luis.
- Con el servidor en marcha, ejecutar opcionalmente `python3 probar_backend.py` (macOS/Linux) o `py -3 probar_backend.py` (Windows) desde `backend`. Introducir `Practica2024`. El script utiliza una base de datos temporal y no modifica los fichajes de la prueba normal.
- Comprobar `adb shell run-as es.uma.fichin id`: debe indicar que el paquete no es depurable.
- Registrar el sistema anfitrión, versión de Python, versión/API del emulador y resultado de la comprobación, así como cualquier incidencia y los pasos necesarios para resolverla. No registrar contraseñas, tokens ni claves privadas en las evidencias.

## 8. Si se produce una incidencia

| Incidencia | Actuación |
|---|---|
| Error de conexión | Confirmar que el backend sigue abierto y que escucha en `127.0.0.1:8443`. En API 37, revisar el permiso de red local de FichIN. |
| Timeout del emulador | Comprobar si existen proxies o redirecciones de prácticas anteriores, el estado del emulador y las restricciones del anfitrión. No desactivar TLS, el pinning ni las protecciones del equipo. |
| Certificado rechazado | Comprobar que se utiliza el par `cert.pem`/`clave.pem` suministrado. No generar otros certificados ni instalar una CA global. |
| No hay ubicación | Activar la ubicación, conceder el permiso y establecer una posición de prueba en el emulador. |
| Sesión caducada tras reiniciar el servidor | Iniciar sesión otra vez. Los tokens son volátiles; los fichajes del servidor persisten. |
| Demasiados intentos de login | Esperar a que finalice la ventana de limitación (hasta 60 segundos). |

Para terminar la prueba, cerrar sesión en la aplicación y detener el backend con `Ctrl+C`.
