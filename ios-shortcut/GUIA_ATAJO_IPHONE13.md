# Guía: Atajo de iPhone 13 con "Tocar atrás" + OCR (100% Gratis)

En iPhone 13, Apple no permite que ninguna app flote encima de Uber/DiDi ni lea la pantalla en segundo plano. La mejor alternativa **gratuita, rápida y sin Mac** es usar la app nativa **Atajos (Shortcuts)** junto con el botón invisible **Tocar atrás (Back Tap)** de tu iPhone 13.

Tienes **dos modos**:

---

## Modo A (Más fácil): Abrir tu PWA con el cálculo listo

1. Sube la carpeta `iphone-pwa/` a un hosting gratuito como **GitHub Pages**, **Netlify Drop** o **Cloudflare Pages** para tener una URL fija (por ejemplo: `https://tu-usuario.github.io/mi-ruta-rentable/`).
2. En tu iPhone 13, abre la app **Atajos** → toca **+** para crear un nuevo atajo llamado **`Evaluar Viaje`**.
3. Agrega estas **4 acciones** en orden:
   1. **Tomar captura de pantalla**
   2. **Extraer texto de la imagen** *(usa `Captura de pantalla`)*
   3. **Codificar URL** *(usa `Texto de la imagen`)*
   4. **Abrir URL** con:
      ```text
      https://TU-URL-AQUI/?text=[Texto codificado]
      ```
4. Activa **Tocar atrás**:
   - Ve a **Ajustes → Accesibilidad → Tocar → Tocar atrás → Doble toque**.
   - Selecciona **`Evaluar Viaje`**.

**Listo:** cuando entre un viaje en Uber/DiDi/Cabify/inDrive, haz **doble toque en la parte trasera de tu iPhone 13**. Tu PWA se abrirá con la tarifa, km y minutos ya analizados y el semáforo 🟢🟡🔴 encendido.

---

## Modo B (Sin salir de Uber/DiDi): Notificación flotante arriba

Si no quieres cambiar de app, puedes mostrar una **notificación banner** en la parte superior de la pantalla usando **Scriptable** (gratis en la App Store):

1. Instala **Scriptable** (gratuita) desde la App Store en tu iPhone 13.
2. Crea un nuevo script en Scriptable llamado `EvaluarViaje` y pega el contenido de [`evaluar_viaje.js`](./evaluar_viaje.js).
3. Ajusta tus metas en la parte superior del script (`MIN_PER_KM`, `MIN_PER_HOUR`, `FUEL_PRICE`, `FUEL_KM_PER_L`, `WEAR_PER_KM`).
4. En **Atajos**, crea el atajo **`Evaluar Viaje`** con:
   1. **Tomar captura de pantalla**
   2. **Extraer texto de la imagen** *(usa `Captura de pantalla`)*
   3. **Ejecutar script** *(Scriptable → `EvaluarViaje`, parámetro de entrada: `Texto de la imagen`)*
   4. **Mostrar notificación** *(título: `Mi Ruta Rentable`, cuerpo: `Resultado del script`)*
5. Asigna **`Evaluar Viaje`** a **Ajustes → Accesibilidad → Tocar → Tocar atrás → Doble toque**.

> **Tip:** En la primera ejecución, iOS te pedirá permiso para ejecutar el script y mostrar notificaciones. Selecciona **"Permitir siempre"**.

---

## Expresiones regulares (Regex) que usa el lector OCR

Por si quieres personalizarlo en Atajos directamente sin Scriptable:

| Dato | Regex |
|------|-------|
| Tarifa (`$4.500`, `$12.50`, `S/ 18.50`) | `(?:\$\|S\/\|CLP\|ARS\|MXN\|COP\|USD)\s*([\d.,]+)` |
| Distancia en km | `([\d.,]+)\s*(?:km\|kms\|kil[oó]metros?)\b` |
| Tiempo en min | `([\d.,]+)\s*(?:min\|mins\|minutos?)\b` |
