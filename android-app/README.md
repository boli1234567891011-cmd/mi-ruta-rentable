# Mi Ruta Rentable — App Nativa Android (Kotlin)

Clon personal y **100% gratuito** estilo Ruta Rentable con:
- **`AccessibilityService`** que lee automáticamente las ofertas en pantalla de **Uber Driver, DiDi Driver, Cabify Driver e inDrive**.
- **Tarjeta flotante (`Overlay`)** con el semáforo 🟢 **ACEPTAR** / 🟡 **REVISAR** / 🔴 **RECHAZAR**.
- **Configuración local** de metas (`$/km`, `$/hora`), combustible, consumo (`km/L`), desgaste extra y comisión.
- **Simulador integrado** para probar el semáforo flotante sin esperar un viaje real.

---

## Cómo compilar e instalar el APK en tu Android

1. Descarga e instala **Android Studio** (gratis).
2. Abre la carpeta **`android-app/`** en Android Studio (`File → Open`).
3. Espera a que termine la sincronización de **Gradle**.
4. Conecta tu celular Android por USB (con *Depuración USB* activada) y pulsa **Run (▶)**, o genera el APK en:
   `Build → Build Bundle(s) / APK(s) → Build APK(s)`.
5. Instala el APK en tu teléfono.

## Permisos al abrir la app por primera vez

1. Pulsa **Activar ventana flotante (Overlay)** y concede el permiso a *Mi Ruta Rentable*.
2. Pulsa **Activar lectura de pantalla (Accesibilidad)** → *Apps descargadas* → activa **Mi Ruta Rentable (Lector de ofertas)**.
   > En Android 13/14+, si el botón aparece bloqueado por "Ajuste restringido", ve primero a *Ajustes → Apps → Mi Ruta Rentable → menú ⋮ → Permitir ajustes restringidos*.
3. Ajusta tus metas y pulsa **Guardar configuración**.
4. Usa **Mostrar tarjeta flotante de prueba** para ver el semáforo en acción.

---

## Apps soportadas (paquetes en `accessibility_service_config.xml`)

- Uber Driver: `com.ubercab.driver`
- DiDi Driver: `com.didiglobal.driver`
- Cabify Driver: `com.cabify.driver`
- inDrive: `sinet.startup.inDriver`
