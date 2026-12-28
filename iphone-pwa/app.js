(() => {
  const STORAGE_SETTINGS = 'mrr_settings_v1';
  const STORAGE_TRIPS = 'mrr_trips_v1';

  const PRESETS = {
    CLP: { symbol: '$', decimals: 0, minPerKm: 500, minPerHour: 8000, fuelPrice: 1300, fuelKmPerL: 12, wearPerKm: 50, commission: 0 },
    ARS: { symbol: '$', decimals: 0, minPerKm: 700, minPerHour: 10000, fuelPrice: 1200, fuelKmPerL: 12, wearPerKm: 70, commission: 0 },
    MXN: { symbol: '$', decimals: 1, minPerKm: 10, minPerHour: 150, fuelPrice: 24, fuelKmPerL: 12, wearPerKm: 1.2, commission: 0 },
    COP: { symbol: '$', decimals: 0, minPerKm: 2000, minPerHour: 28000, fuelPrice: 4200, fuelKmPerL: 12, wearPerKm: 200, commission: 0 },
    PEN: { symbol: 'S/', decimals: 2, minPerKm: 1.8, minPerHour: 22, fuelPrice: 4.5, fuelKmPerL: 12, wearPerKm: 0.2, commission: 0 },
    UYU: { symbol: '$', decimals: 0, minPerKm: 25, minPerHour: 380, fuelPrice: 75, fuelKmPerL: 12, wearPerKm: 2.5, commission: 0 },
    USD: { symbol: '$', decimals: 2, minPerKm: 0.8, minPerHour: 18, fuelPrice: 1.1, fuelKmPerL: 12, wearPerKm: 0.1, commission: 0 }
  };

  const DEFAULT_SETTINGS = {
    preset: 'CLP',
    ...PRESETS.CLP
  };

  let settings = loadJson(STORAGE_SETTINGS, DEFAULT_SETTINGS);
  let trips = loadJson(STORAGE_TRIPS, []);

  // Elements
  const $ = (id) => document.getElementById(id);
  const el = {
    currencyBadge: $('currencyBadge'),
    fareCurrency: $('fareCurrency'),
    signalCard: $('signalCard'),
    lightRed: $('lightRed'),
    lightYellow: $('lightYellow'),
    lightGreen: $('lightGreen'),
    signalStatus: $('signalStatus'),
    signalReason: $('signalReason'),
    resPerKm: $('resPerKm'),
    targetPerKm: $('targetPerKm'),
    resPerHour: $('resPerHour'),
    targetPerHour: $('targetPerHour'),
    resNet: $('resNet'),
    resCosts: $('resCosts'),
    resTotalDist: $('resTotalDist'),
    resTotalTime: $('resTotalTime'),
    rawOffer: $('rawOffer'),
    platformSelect: $('platformSelect'),
    inFare: $('inFare'),
    inPickupKm: $('inPickupKm'),
    inPickupMin: $('inPickupMin'),
    inTripKm: $('inTripKm'),
    inTripMin: $('inTripMin'),
    tripList: $('tripList'),
    todayCount: $('todayCount'),
    todayNet: $('todayNet'),
    todayKm: $('todayKm'),
    todayAvgKm: $('todayAvgKm'),
    setPreset: $('setPreset'),
    setMinPerKm: $('setMinPerKm'),
    setMinPerHour: $('setMinPerHour'),
    setFuelPrice: $('setFuelPrice'),
    setFuelKmPerL: $('setFuelKmPerL'),
    setWearPerKm: $('setWearPerKm'),
    setCommission: $('setCommission'),
    costPreview: $('costPreview'),
    shortcutUrlSample: $('shortcutUrlSample'),
    toast: $('toast')
  };

  function loadJson(key, fallback) {
    try {
      const raw = localStorage.getItem(key);
      if (!raw) return fallback;
      const parsed = JSON.parse(raw);
      return Array.isArray(fallback)
        ? (Array.isArray(parsed) ? parsed : fallback)
        : { ...fallback, ...parsed };
    } catch {
      return fallback;
    }
  }

  function saveTrips() {
    localStorage.setItem(STORAGE_TRIPS, JSON.stringify(trips));
  }

  function formatMoney(value) {
    const num = Number.isFinite(value) ? value : 0;
    const dec = settings.decimals ?? 0;
    return `${settings.symbol}${num.toLocaleString('es-CL', {
      minimumFractionDigits: dec,
      maximumFractionDigits: dec
    })}`;
  }

  function costPerKm(cfg = settings) {
    const kmPerL = Math.max(Number(cfg.fuelKmPerL) || 12, 0.1);
    const fuel = (Number(cfg.fuelPrice) || 0) / kmPerL;
    const wear = Number(cfg.wearPerKm) || 0;
    return fuel + wear;
  }

  function parseLocalizedNumber(raw) {
    if (!raw) return 0;
    let s = String(raw).trim().replace(/\s/g, '');
    // Handle formats like 4.500 (thousands) vs 2,4 (decimal) vs 1,234.56
    if (s.includes('.') && s.includes(',')) {
      if (s.lastIndexOf(',') > s.lastIndexOf('.')) {
        s = s.replace(/\./g, '').replace(',', '.');
      } else {
        s = s.replace(/,/g, '');
      }
    } else if (/^\d{1,3}(\.\d{3})+$/.test(s)) {
      s = s.replace(/\./g, '');
    } else if (/^\d{1,3}(,\d{3})+$/.test(s)) {
      s = s.replace(/,/g, '');
    } else if (s.includes(',')) {
      s = s.replace(',', '.');
    }
    const val = parseFloat(s);
    return Number.isFinite(val) ? val : 0;
  }

  /**
   * Extrae tarifa, recogida (km/min) y viaje (km/min) desde texto OCR
   * de Uber, DiDi, Cabify o inDrive.
   */
  function parseOfferText(text) {
    const clean = (text || '').replace(/\n/g, ' · ').replace(/\s+/g, ' ').trim();
    if (!clean) return null;

    // Plataforma detectada
    let platform = el.platformSelect.value;
    if (/uber\s*eats/i.test(clean)) platform = 'Uber Eats';
    else if (/didi/i.test(clean)) platform = 'DiDi';
    else if (/wareclouds|clouder|warducks/i.test(clean)) platform = 'Wareclouds (Clouder)';
    else if (/uber/i.test(clean)) platform = 'Uber';

    // Montos monetarios ($ 4.500, $12.50, S/ 18.50, etc.)
    const priceMatches = [...clean.matchAll(/(?:\$|S\/|CLP|ARS|MXN|COP|USD)\s*([\d.,]+)/gi)];
    let fare = 0;
    if (priceMatches.length > 0) {
      // Tomamos el mayor monto detectado (suele ser la tarifa principal y no un bono pequeño)
      fare = Math.max(...priceMatches.map((m) => parseLocalizedNumber(m[1])));
    }

    // Distancias en km
    const kmMatches = [...clean.matchAll(/([\d.,]+)\s*(?:km|kms|kil[oó]metros?)\b/gi)]
      .map((m) => parseLocalizedNumber(m[1]))
      .filter((v) => v > 0 && v < 250);

    // Tiempos en minutos
    const minMatches = [...clean.matchAll(/([\d.,]+)\s*(?:min|mins|minutos?)\b/gi)]
      .map((m) => parseLocalizedNumber(m[1]))
      .filter((v) => v > 0 && v < 300);

    // Heurística: si hay 2 o más distancias/tiempos, el primero es recogida y el segundo es viaje.
    const pickupKm = kmMatches.length >= 2 ? kmMatches[0] : 0;
    const tripKm = kmMatches.length >= 2 ? kmMatches[1] : (kmMatches[0] || 0);

    const pickupMin = minMatches.length >= 2 ? minMatches[0] : 0;
    const tripMin = minMatches.length >= 2 ? minMatches[1] : (minMatches[0] || 0);

    return { platform, fare, pickupKm, pickupMin, tripKm, tripMin };
  }

  function evaluate(data) {
    const fare = Math.max(Number(data.fare) || 0, 0);
    const pickupKm = Math.max(Number(data.pickupKm) || 0, 0);
    const pickupMin = Math.max(Number(data.pickupMin) || 0, 0);
    const tripKm = Math.max(Number(data.tripKm) || 0, 0);
    const tripMin = Math.max(Number(data.tripMin) || 0, 0);

    const totalKm = pickupKm + tripKm;
    const totalMin = pickupMin + tripMin;

    const commissionRate = Math.min(Math.max(Number(settings.commission) || 0, 0), 90) / 100;
    const afterCommission = fare * (1 - commissionRate);
    const vehicleCost = totalKm * costPerKm();
    const netProfit = afterCommission - vehicleCost;

    const perKm = totalKm > 0 ? netProfit / totalKm : 0;
    const perHour = totalMin > 0 ? (netProfit / totalMin) * 60 : 0;

    const minKm = Number(settings.minPerKm) || 0;
    const minHr = Number(settings.minPerHour) || 0;

    let status = 'neutral';
    let label = 'LISTO';
    let reason = 'Ingresa datos o pega el texto de la oferta';

    if (fare > 0 && (totalKm > 0 || totalMin > 0)) {
      const okKm = totalKm === 0 || perKm >= minKm;
      const okHr = totalMin === 0 || perHour >= minHr;
      const nearKm = totalKm > 0 && perKm >= minKm * 0.9;
      const nearHr = totalMin > 0 && perHour >= minHr * 0.9;

      if (netProfit <= 0) {
        status = 'red';
        label = 'RECHAZAR';
        reason = 'Este viaje no cubre tus costos de operación';
      } else if (okKm && okHr) {
        status = 'green';
        label = 'ACEPTAR';
        reason = 'Cumple tus metas de $/km y $/hora';
      } else if (okKm || okHr || (nearKm && nearHr)) {
        status = 'yellow';
        label = 'REVISAR';
        reason = !okKm ? 'Por debajo de tu meta por km' : 'Por debajo de tu meta por hora';
      } else {
        status = 'red';
        label = 'RECHAZAR';
        reason = 'No alcanza tus mínimos de $/km ni $/hora';
      }
    }

    return {
      fare, pickupKm, pickupMin, tripKm, tripMin,
      totalKm, totalMin, vehicleCost, netProfit,
      perKm, perHour, status, label, reason
    };
  }

  function renderCalculation() {
    const data = {
      fare: parseFloat(el.inFare.value) || 0,
      pickupKm: parseFloat(el.inPickupKm.value) || 0,
      pickupMin: parseFloat(el.inPickupMin.value) || 0,
      tripKm: parseFloat(el.inTripKm.value) || 0,
      tripMin: parseFloat(el.inTripMin.value) || 0
    };
    const res = evaluate(data);

    el.signalCard.className = `signal-card ${res.status}`;
    el.lightRed.classList.toggle('on', res.status === 'red');
    el.lightYellow.classList.toggle('on', res.status === 'yellow');
    el.lightGreen.classList.toggle('on', res.status === 'green');

    el.signalStatus.textContent = res.label;
    el.signalReason.textContent = res.reason;

    el.resPerKm.textContent = formatMoney(res.perKm);
    el.targetPerKm.textContent = `Meta: ${formatMoney(settings.minPerKm)}`;
    el.resPerHour.textContent = formatMoney(res.perHour);
    el.targetPerHour.textContent = `Meta: ${formatMoney(settings.minPerHour)}`;
    el.resNet.textContent = formatMoney(res.netProfit);
    el.resCosts.textContent = `Costo: ${formatMoney(res.vehicleCost)}`;
    el.resTotalDist.textContent = `${res.totalKm.toFixed(1)} km`;
    el.resTotalTime.textContent = `${Math.round(res.totalMin)} min`;

    return res;
  }

  function applyParsed(text, showNotification = true) {
    const parsed = parseOfferText(text);
    if (!parsed) {
      if (showNotification) showToast('Pega primero el texto de una oferta');
      return;
    }
    el.platformSelect.value = parsed.platform;
    if (parsed.fare > 0) el.inFare.value = parsed.fare;
    el.inPickupKm.value = parsed.pickupKm || '';
    el.inPickupMin.value = parsed.pickupMin || '';
    el.inTripKm.value = parsed.tripKm || '';
    el.inTripMin.value = parsed.tripMin || '';

    const res = renderCalculation();
    if (showNotification) {
      showToast(`Oferta analizada: ${res.label}`);
    }
  }

  function renderSettings() {
    el.currencyBadge.textContent = `${settings.preset} ${settings.symbol}`;
    el.fareCurrency.textContent = settings.symbol;
    el.setPreset.value = settings.preset;
    el.setMinPerKm.value = settings.minPerKm;
    el.setMinPerHour.value = settings.minPerHour;
    el.setFuelPrice.value = settings.fuelPrice;
    el.setFuelKmPerL.value = settings.fuelKmPerL;
    el.setWearPerKm.value = settings.wearPerKm;
    el.setCommission.value = settings.commission;
    updateCostPreview();
    renderCalculation();

    const baseUrl = window.location.href.split('?')[0];
    el.shortcutUrlSample.textContent = `${baseUrl}?text=[Texto codificado]`;
  }

  function updateCostPreview() {
    const preview = costPerKm({
      fuelPrice: el.setFuelPrice.value,
      fuelKmPerL: el.setFuelKmPerL.value,
      wearPerKm: el.setWearPerKm.value
    });
    el.costPreview.textContent = `Costo total por km: ${formatMoney(preview)}/km`;
  }

  function renderHistory() {
    const todayStr = new Date().toISOString().slice(0, 10);
    const todayTrips = trips.filter((t) => (t.date || '').startsWith(todayStr));
    const sumNet = todayTrips.reduce((s, t) => s + (t.netProfit || 0), 0);
    const sumKm = todayTrips.reduce((s, t) => s + (t.totalKm || 0), 0);

    el.todayCount.textContent = todayTrips.length;
    el.todayNet.textContent = formatMoney(sumNet);
    el.todayKm.textContent = `${sumKm.toFixed(1)} km`;
    el.todayAvgKm.textContent = formatMoney(sumKm > 0 ? sumNet / sumKm : 0);

    if (trips.length === 0) {
      el.tripList.innerHTML = '<p class="empty-msg">Aún no has guardado viajes.</p>';
      return;
    }

    el.tripList.innerHTML = trips
      .slice()
      .reverse()
      .map((t) => {
        const d = new Date(t.date);
        const time = d.toLocaleTimeString('es-CL', { hour: '2-digit', minute: '2-digit' });
        const day = d.toLocaleDateString('es-CL', { day: '2-digit', month: '2-digit' });
        return `
          <div class="trip-item ${t.status}">
            <div class="trip-meta">
              <strong>${escapeHtml(t.platform)} · ${formatMoney(t.fare)}</strong>
              <span>${day} ${time} · ${t.totalKm.toFixed(1)} km · ${Math.round(t.totalMin)} min</span>
            </div>
            <div class="trip-right">
              <span class="trip-net">${formatMoney(t.netProfit)}</span>
              <span class="trip-rate">${formatMoney(t.perKm)}/km · ${formatMoney(t.perHour)}/h</span>
            </div>
          </div>
        `;
      })
      .join('');
  }

  function escapeHtml(str) {
    return String(str).replace(/[&<>"']/g, (c) => ({
      '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
    }[c]));
  }

  function showToast(msg) {
    el.toast.textContent = msg;
    el.toast.classList.add('show');
    clearTimeout(showToast._t);
    showToast._t = setTimeout(() => el.toast.classList.remove('show'), 2400);
  }

  // Events: Tabs
  document.querySelectorAll('.nav-btn').forEach((btn) => {
    btn.addEventListener('click', () => {
      document.querySelectorAll('.nav-btn').forEach((b) => b.classList.remove('active'));
      document.querySelectorAll('.tab').forEach((t) => t.classList.remove('active'));
      btn.classList.add('active');
      $(btn.dataset.tab).classList.add('active');
    });
  });

  // Live calculation inputs
  ['inFare', 'inPickupKm', 'inPickupMin', 'inTripKm', 'inTripMin'].forEach((id) => {
    $(id).addEventListener('input', renderCalculation);
  });

  // Paste & Parse
  $('btnPaste').addEventListener('click', async () => {
    try {
      const txt = await navigator.clipboard.readText();
      el.rawOffer.value = txt;
      applyParsed(txt);
    } catch {
      showToast('Mantén presionado el campo y toca "Pegar"');
    }
  });

  $('btnParse').addEventListener('click', () => applyParsed(el.rawOffer.value));

  $('btnClear').addEventListener('click', () => {
    el.rawOffer.value = '';
    el.inFare.value = '';
    el.inPickupKm.value = '';
    el.inPickupMin.value = '';
    el.inTripKm.value = '';
    el.inTripMin.value = '';
    renderCalculation();
  });

  // Save trip
  $('btnSaveTrip').addEventListener('click', () => {
    const res = renderCalculation();
    if (res.fare <= 0) {
      showToast('Ingresa una tarifa mayor a 0');
      return;
    }
    trips.push({
      date: new Date().toISOString(),
      platform: el.platformSelect.value,
      fare: res.fare,
      totalKm: res.totalKm,
      totalMin: res.totalMin,
      netProfit: res.netProfit,
      perKm: res.perKm,
      perHour: res.perHour,
      status: res.status
    });
    saveTrips();
    renderHistory();
    showToast('Viaje guardado en tu historial');
  });

  // History actions
  $('btnExportCsv').addEventListener('click', () => {
    if (trips.length === 0) {
      showToast('No hay viajes para exportar');
      return;
    }
    const header = 'Fecha,Plataforma,Tarifa,KmTotal,MinTotal,GananciaNeta,PorKm,PorHora,Semaforo';
    const rows = trips.map((t) => [
      t.date, t.platform, t.fare, t.totalKm.toFixed(2), Math.round(t.totalMin),
      t.netProfit.toFixed(2), t.perKm.toFixed(2), t.perHour.toFixed(2), t.status
    ].join(','));
    const blob = new Blob([[header, ...rows].join('\n')], { type: 'text/csv;charset=utf-8;' });
    const a = document.createElement('a');
    a.href = URL.createObjectURL(blob);
    a.download = `ruta-rentable-${new Date().toISOString().slice(0, 10)}.csv`;
    a.click();
  });

  $('btnClearHistory').addEventListener('click', () => {
    if (trips.length === 0) return;
    if (confirm('¿Seguro que deseas borrar todo tu historial?')) {
      trips = [];
      saveTrips();
      renderHistory();
      showToast('Historial borrado');
    }
  });

  // Settings
  el.setPreset.addEventListener('change', () => {
    const p = PRESETS[el.setPreset.value];
    if (!p) return;
    el.setMinPerKm.value = p.minPerKm;
    el.setMinPerHour.value = p.minPerHour;
    el.setFuelPrice.value = p.fuelPrice;
    el.setFuelKmPerL.value = p.fuelKmPerL;
    el.setWearPerKm.value = p.wearPerKm;
    el.setCommission.value = p.commission;
    updateCostPreview();
  });

  ['setFuelPrice', 'setFuelKmPerL', 'setWearPerKm'].forEach((id) => {
    $(id).addEventListener('input', updateCostPreview);
  });

  $('btnSaveSettings').addEventListener('click', () => {
    const code = el.setPreset.value;
    const p = PRESETS[code] || PRESETS.CLP;
    settings = {
      preset: code,
      symbol: p.symbol,
      decimals: p.decimals,
      minPerKm: parseFloat(el.setMinPerKm.value) || 0,
      minPerHour: parseFloat(el.setMinPerHour.value) || 0,
      fuelPrice: parseFloat(el.setFuelPrice.value) || 0,
      fuelKmPerL: Math.max(parseFloat(el.setFuelKmPerL.value) || 12, 0.1),
      wearPerKm: parseFloat(el.setWearPerKm.value) || 0,
      commission: parseFloat(el.setCommission.value) || 0
    };
    localStorage.setItem(STORAGE_SETTINGS, JSON.stringify(settings));
    renderSettings();
    showToast('Configuración guardada');
  });

  // Sample offer
  $('btnLoadSample').addEventListener('click', () => {
    const sample = 'UberX · $5.800 · 4 min (1,6 km) · 13 min (6,2 km)';
    el.rawOffer.value = sample;
    document.querySelector('[data-tab="tab-calc"]').click();
    applyParsed(sample);
  });

  // Service worker
  if ('serviceWorker' in navigator) {
    navigator.serviceWorker.register('./sw.js').catch(() => {});
  }

  // Handle query param from iOS Shortcut (?text=...)
  function checkQueryOffer() {
    const params = new URLSearchParams(window.location.search);
    const incoming = params.get('text');
    if (incoming) {
      el.rawOffer.value = incoming;
      applyParsed(incoming, true);
    }
  }

  renderSettings();
  renderHistory();
  checkQueryOffer();
})();
