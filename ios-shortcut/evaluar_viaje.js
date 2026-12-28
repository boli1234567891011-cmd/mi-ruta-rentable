// Script para Scriptable (iPhone 13 - GRATIS en App Store)
// Recibe el texto OCR desde el Atajo de iOS y devuelve el semáforo para Mostrar Notificación.

const CONFIG = {
  symbol: "$",
  decimals: 0,
  minPerKm: 500,      // Tu meta neta por km
  minPerHour: 8000,   // Tu meta neta por hora
  fuelPrice: 1300,    // Precio por litro de combustible
  fuelKmPerL: 12,     // Consumo km/L de tu auto
  wearPerKm: 50,      // Desgaste extra por km (aceite, frenos, neumáticos)
  commissionPct: 0    // 0% si la app ya muestra tu ganancia neta
};

function parseNum(raw) {
  let s = String(raw || "").trim().replace(/\s/g, "");
  if (s.includes(".") && s.includes(",")) {
    s = s.lastIndexOf(",") > s.lastIndexOf(".")
      ? s.replace(/\./g, "").replace(",", ".")
      : s.replace(/,/g, "");
  } else if (/^\d{1,3}(\.\d{3})+$/.test(s)) {
    s = s.replace(/\./g, "");
  } else if (/^\d{1,3}(,\d{3})+$/.test(s)) {
    s = s.replace(/,/g, "");
  } else if (s.includes(",")) {
    s = s.replace(",", ".");
  }
  const n = parseFloat(s);
  return Number.isFinite(n) ? n : 0;
}

function fmt(n) {
  return CONFIG.symbol + Number(n || 0).toFixed(CONFIG.decimals);
}

function evaluateOffer(text) {
  const clean = String(text || "").replace(/\n/g, " · ").replace(/\s+/g, " ");

  const priceMatches = [...clean.matchAll(/(?:\$|S\/|CLP|ARS|MXN|COP|USD)\s*([\d.,]+)/gi)];
  const fare = priceMatches.length ? Math.max(...priceMatches.map(m => parseNum(m[1]))) : 0;

  const kms = [...clean.matchAll(/([\d.,]+)\s*(?:km|kms|kil[oó]metros?)\b/gi)]
    .map(m => parseNum(m[1]))
    .filter(v => v > 0 && v < 250);

  const mins = [...clean.matchAll(/([\d.,]+)\s*(?:min|mins|minutos?)\b/gi)]
    .map(m => parseNum(m[1]))
    .filter(v => v > 0 && v < 300);

  const pickupKm = kms.length >= 2 ? kms[0] : 0;
  const tripKm = kms.length >= 2 ? kms[1] : (kms[0] || 0);
  const pickupMin = mins.length >= 2 ? mins[0] : 0;
  const tripMin = mins.length >= 2 ? mins[1] : (mins[0] || 0);

  const totalKm = pickupKm + tripKm;
  const totalMin = pickupMin + tripMin;

  if (fare <= 0 || (totalKm <= 0 && totalMin <= 0)) {
    return "⚠️ No se detectó tarifa o distancia.\nIntenta tomar la captura cuando la oferta esté visible.";
  }

  const costPerKm = (CONFIG.fuelPrice / Math.max(CONFIG.fuelKmPerL, 0.1)) + CONFIG.wearPerKm;
  const afterComm = fare * (1 - CONFIG.commissionPct / 100);
  const net = afterComm - (totalKm * costPerKm);
  const perKm = totalKm > 0 ? net / totalKm : 0;
  const perHour = totalMin > 0 ? (net / totalMin) * 60 : 0;

  const okKm = totalKm === 0 || perKm >= CONFIG.minPerKm;
  const okHr = totalMin === 0 || perHour >= CONFIG.minPerHour;

  let badge = "🔴 RECHAZAR";
  if (net > 0 && okKm && okHr) badge = "🟢 ACEPTAR";
  else if (net > 0 && (okKm || okHr)) badge = "🟡 REVISAR";

  return [
    `${badge}  (${fmt(fare)} oferta)`,
    `Neto: ${fmt(net)} | ${totalKm.toFixed(1)} km · ${Math.round(totalMin)} min`,
    `${fmt(perKm)}/km (meta ${fmt(CONFIG.minPerKm)})`,
    `${fmt(perHour)}/h (meta ${fmt(CONFIG.minPerHour)})`
  ].join("\n");
}

// Compatibilidad con Scriptable en iOS
const inputText = (typeof args !== "undefined" && (args.plainTexts?.[0] || args.shortcutParameter)) || "";
const message = evaluateOffer(inputText);

if (typeof Script !== "undefined") {
  Script.setShortcutOutput(message);
  Script.complete();
} else {
  console.log(message);
}
