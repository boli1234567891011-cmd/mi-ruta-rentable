# Mi Ruta Rentable (Gratis y Personal)

Proyecto personal y **100% gratuito** (sin suscripciones) con dos soluciones para calcular al instante si un viaje de Uber, DiDi, Cabify o inDrive es rentable:

1. **[`iphone-pwa/`](./iphone-pwa/index.html)** — Mini App Web (PWA) optimizada para **iPhone 13** (y cualquier navegador). Se instala en la pantalla de inicio desde Safari, funciona sin conexión, calcula tu ganancia neta real con semáforo 🟢🟡🔴 y guarda tu historial diario.
2. **[`ios-shortcut/`](./ios-shortcut/GUIA_ATAJO_IPHONE13.md)** — Guía paso a paso para armar el **Atajo de iOS con "Tocar atrás" (Back Tap) + OCR nativo** en tu iPhone 13, para evaluar viajes desde Uber/DiDi con un doble toque en la parte trasera del teléfono.
3. **[`android-app/`](./android-app/README.md)** — App nativa para **Android (Kotlin)** con `AccessibilityService` (lectura automática de ofertas), **ventana flotante (Overlay)** con semáforo 🟢🟡🔴, configuración de costos y probador de texto integrado.

---

## ¿Qué datos evalúa el semáforo?

En todas las versiones se calcula con la misma lógica:

- **Kilómetros totales** = km de recogida (vacío) + km del viaje.
- **Minutos totales** = min de recogida + min del viaje.
- **Ingreso neto** = Tarifa bruta × (1 − comisión %) − (km totales × costo por km de combustible y desgaste).
- **Rentabilidad por km** = Ingreso neto ÷ km totales.
- **Rentabilidad por hora** = (Ingreso neto ÷ min totales) × 60.

Regla del semáforo:
- 🟢 **VERDE (Aceptar):** cumple tanto tu mínimo de `$/km` como tu mínimo de `$/hora`.
- 🟡 **AMARILLO (Revisar):** cumple solo uno de los dos mínimos (o está muy cerca del límite, dentro del 90%).
- 🔴 **ROJO (Rechazar):** no alcanza tus mínimos.

---

## Inicio rápido

- **iPhone 13:** Abre [`iphone-pwa/index.html`](./iphone-pwa/index.html) (idealmente subido gratis a GitHub Pages o Netlify para abrirlo desde Safari → *Compartir* → *Agregar a pantalla de inicio*). Luego sigue [`ios-shortcut/GUIA_ATAJO_IPHONE13.md`](./ios-shortcut/GUIA_ATAJO_IPHONE13.md).
- **Android:** Abre la carpeta [`android-app/`](./android-app/) en **Android Studio**, compila e instala el APK en tu teléfono. Sigue [`android-app/README.md`](./android-app/README.md).
