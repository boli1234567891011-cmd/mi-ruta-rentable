package com.personal.mirutarentable

import java.text.Normalizer

data class ParsedOffer(
    val platform: String,
    val fare: Double,
    val pickupKm: Double,
    val pickupMin: Double,
    val tripKm: Double,
    val tripMin: Double,
    val confidenceReason: String
) {
    val totalKm: Double get() = pickupKm + tripKm
    val totalMin: Double get() = pickupMin + tripMin
}

object OfferParser {

    // Paquetes soportados en Chile
    val SUPPORTED_PACKAGES = mapOf(
        "com.ubercab.driver" to "UBER",
        "com.ubercab.eats" to "UBER EATS",
        "com.didiglobal.driver" to "DIDI",
        "com.cabify.driver" to "CABIFY",
        "sinet.startup.inDriver" to "INDRIVE",
        "com.rappi.rappitendero" to "RAPPI",
        "com.grability.rappi" to "RAPPI",
        "com.logistics.rider.pedidosya" to "PEDIDOSYA",
        "com.wareclouds.clouder" to "CLOUDER"
    )

    // Palabras que indican una OFERTA REAL entrando en pantalla (normalizadas sin tildes)
    private val OFFER_KEYWORDS = listOf(
        "aceptar", "rechazar", "ignorar", "declinar", "ofrecer",
        "nueva solicitud", "nuevo pedido", "nueva entrega", "nuevo viaje",
        "viaje exclusivo", "pedido exclusivo", "solicitud de viaje",
        "accept", "decline", "reject", "exclusive", "match",
        "trip radar", "solicitar", "tomar viaje", "tomar pedido",
        "entrega en", "recoger en", "punto de recogida", "punto de entrega",
        "incluye propina", "tarifa estimada", "ganancia estimada",
        "propina incluida", "viaje con", "envio", "reparto", "ver detalles"
    )

    // Pantallas que NO son ofertas (evita falsos positivos con ganancias del día o historial)
    private val BLOCKED_SCREEN_KEYWORDS = listOf(
        "ganancias de hoy", "tus ganancias", "resumen semanal", "resumen diario",
        "billetera", "saldo disponible", "transferir saldo", "retirar dinero",
        "historial de viajes", "mis viajes", "actividad reciente",
        "estado de cuenta", "calificaciones", "tasa de aceptacion",
        "meta diaria", "progreso semanal", "centro de ayuda",
        "bandeja de entrada", "mensajes", "configuracion de cuenta",
        "estadisticas", "deposito", "pagos realizados"
    )

    // Patrones de precio en CLP (ej: $4.500, CLP 5.200, $ 12.800)
    private val priceRegex = Regex(
        """(?:\$|CLP)\s*([\d]{1,3}(?:\.[\d]{3})+|\d{3,6})(?![\d.,]*\s*(?:km|m|min))""",
        RegexOption.IGNORE_CASE
    )

    // Patrones de distancia: km y también metros (común en Uber Eats / Rappi)
    private val kmRegex = Regex("""([\d]+(?:[.,][\d]+)?)\s*(?:km|kms|kilometros?)\b""", RegexOption.IGNORE_CASE)
    private val meterRegex = Regex("""(\d{2,4})\s*(?:m|mts|metros?)\b""", RegexOption.IGNORE_CASE)

    // Patrones de tiempo en minutos
    private val minRegex = Regex("""(\d{1,3})\s*(?:min|mins|minutos?)\b""", RegexOption.IGNORE_CASE)

    private fun normalize(text: String): String {
        val lower = text.lowercase()
        return Normalizer.normalize(lower, Normalizer.Form.NFD)
            .replace(Regex("""\p{InCombiningDiacriticalMarks}+"""), "")
    }

    fun parseLocalizedNumber(raw: String): Double {
        var s = raw.trim().replace(" ", "")
        if (s.contains(".") && s.contains(",")) {
            s = if (s.lastIndexOf(',') > s.lastIndexOf('.')) {
                s.replace(".", "").replace(",", ".")
            } else {
                s.replace(",", "")
            }
        } else if (Regex("""^\d{1,3}(\.\d{3})+$""").matches(s)) {
            s = s.replace(".", "")
        } else if (Regex("""^\d{1,3}(,\d{3})+$""").matches(s)) {
            s = s.replace(",", "")
        } else if (s.contains(",")) {
            s = s.replace(",", ".")
        }
        return s.toDoubleOrNull() ?: 0.0
    }

    fun detectPlatform(packageName: String?, normalizedText: String): String {
        packageName?.let { pkg ->
            SUPPORTED_PACKAGES[pkg]?.let { return it }
        }
        return when {
            normalizedText.contains("uber eats") -> "UBER EATS"
            normalizedText.contains("uber") -> "UBER"
            normalizedText.contains("didi") -> "DIDI"
            normalizedText.contains("cabify") -> "CABIFY"
            normalizedText.contains("indrive") || normalizedText.contains("indriver") -> "INDRIVE"
            normalizedText.contains("rappi") -> "RAPPI"
            normalizedText.contains("pedidosya") -> "PEDIDOSYA"
            normalizedText.contains("wareclouds") || normalizedText.contains("clouder") -> "CLOUDER"
            else -> "APP"
        }
    }

    /**
     * Analiza las líneas de texto de una pantalla.
     * Si [strictMode] es true, exige palabras de una oferta real y descarta pantallas de ganancias/historial.
     */
    fun parse(
        lines: List<String>,
        packageName: String? = null,
        strictMode: Boolean = true,
        minFareClp: Double = 500.0
    ): ParsedOffer? {
        val cleanLines = lines.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanLines.isEmpty()) return null

        val joined = cleanLines.joinToString(" · ")
        val norm = normalize(joined)

        // 1. Bloquear pantallas de resumen/billetera/historial (solo en modo estricto)
        if (strictMode) {
            val matchedBlocked = BLOCKED_SCREEN_KEYWORDS.firstOrNull { norm.contains(it) }
            val hasStrongAccept = norm.contains("aceptar") || norm.contains("rechazar") ||
                norm.contains("accept") || norm.contains("decline") || norm.contains("nueva solicitud") ||
                norm.contains("viaje exclusivo") || norm.contains("nuevo pedido")
            if (matchedBlocked != null && !hasStrongAccept) {
                return null
            }

            // 2. Exigir al menos una señal real de oferta entrante
            val matchedOffer = OFFER_KEYWORDS.firstOrNull { norm.contains(it) } ?: return null
            if (matchedOffer.isEmpty()) return null
        }

        // 3. Extraer precios válidos en CLP (ignorando líneas de "saldo", "hoy", "bono")
        val fareCandidates = mutableListOf<Double>()
        for (line in cleanLines) {
            val lineNorm = normalize(line)
            if (lineNorm.contains("saldo") || lineNorm.contains("billetera") ||
                lineNorm.contains("hoy") || lineNorm.contains("semanal") ||
                lineNorm.contains("acumulado")
            ) {
                continue
            }
            priceRegex.findAll(line).forEach { match ->
                val value = parseLocalizedNumber(match.groupValues[1])
                if (value >= minFareClp && value <= 250_000.0) {
                    fareCandidates.add(value)
                }
            }
        }
        val fare = fareCandidates.maxOrNull() ?: return null

        // 4. Extraer distancias (km y metros)
        val kms = mutableListOf<Double>()
        for (line in cleanLines) {
            kmRegex.findAll(line).forEach { m ->
                val v = parseLocalizedNumber(m.groupValues[1])
                if (v in 0.1..200.0) kms.add(v)
            }
            // Solo convertir metros si la línea no menciona ya km
            if (!kmRegex.containsMatchIn(line)) {
                meterRegex.findAll(line).forEach { m ->
                    val meters = parseLocalizedNumber(m.groupValues[1])
                    if (meters in 50.0..9999.0) kms.add(meters / 1000.0)
                }
            }
        }

        // 5. Extraer tiempos en minutos
        val mins = mutableListOf<Double>()
        for (line in cleanLines) {
            minRegex.findAll(line).forEach { m ->
                val v = parseLocalizedNumber(m.groupValues[1])
                if (v in 1.0..240.0) mins.add(v)
            }
        }

        // Debe existir al menos distancia y tiempo, o en modo estricto una distancia válida
        if (kms.isEmpty() && mins.isEmpty()) return null
        if (strictMode && kms.isEmpty()) return null

        val pickupKm = if (kms.size >= 2) kms[0] else 0.0
        val tripKm = if (kms.size >= 2) kms[1] else kms.firstOrNull() ?: 0.0

        val pickupMin = if (mins.size >= 2) mins[0] else 0.0
        val tripMin = if (mins.size >= 2) mins[1] else mins.firstOrNull() ?: 0.0

        val totalKm = pickupKm + tripKm
        // Filtro anti-basura: si la tarifa por km es absurdamente alta (> $15.000/km en CLP), probablemente fue ruido
        if (totalKm > 0.0 && (fare / totalKm) > 15_000.0) return null

        val platform = detectPlatform(packageName, norm)
        val reason = if (strictMode) "Oferta real detectada en $platform" else "Prueba manual ($platform)"

        return ParsedOffer(
            platform = platform,
            fare = fare,
            pickupKm = pickupKm,
            pickupMin = pickupMin,
            tripKm = tripKm,
            tripMin = tripMin,
            confidenceReason = reason
        )
    }

    /** Compatibilidad para pruebas manuales con un solo String */
    fun parse(text: String, strictMode: Boolean = false): ParsedOffer? {
        val lines = text.split("\n", "·", "|").map { it.trim() }.filter { it.isNotEmpty() }
        return parse(lines = lines, packageName = null, strictMode = strictMode)
    }
}
