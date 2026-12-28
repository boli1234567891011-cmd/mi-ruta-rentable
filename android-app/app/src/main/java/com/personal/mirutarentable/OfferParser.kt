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
        "viaje exclusivo", "pedido exclusivo", "exclusivo", "solicitud de viaje",
        "accept", "decline", "reject", "exclusive", "match",
        "trip radar", "solicitar", "tomar viaje", "tomar pedido",
        "entrega", "flash", "paquete", "recoger en", "punto de recogida",
        "punto de entrega", "incluye propina", "tarifa estimada",
        "ganancia estimada", "propina incluida", "viaje con", "envio", "reparto"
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

    // Soporta CLP con punto O coma de miles: CLP2,935 | CLP 2.935 | $4.500 | $4,500 | $4500
    private val priceRegex = Regex(
        """(?:\$|CLP)\s*(\d{1,3}(?:[.,]\d{3})+|\d{3,6})(?![\d.,]*\s*(?:km|m|min))""",
        RegexOption.IGNORE_CASE
    )

    // Distancias: km (con punto o coma decimal: 8.0 km / 8,0 km) y metros (800 m)
    private val kmRegex = Regex("""([\d]+(?:[.,][\d]+)?)\s*(?:km|kms|kilometros?)\b""", RegexOption.IGNORE_CASE)
    private val meterRegex = Regex("""(\d{2,4})\s*(?:m|mts|metros?)\b""", RegexOption.IGNORE_CASE)

    // Tiempo en minutos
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

    /**
     * Detecta la plataforma y el tipo de servicio real.
     * Importante: en Chile, Uber Eats y Uber Flash llegan dentro de la app Uber Driver (com.ubercab.driver).
     */
    fun detectPlatform(packageName: String?, normalizedText: String): String {
        val pkgLabel = packageName?.let { SUPPORTED_PACKAGES[it] }

        if (pkgLabel == "UBER" || pkgLabel == "UBER EATS" || normalizedText.contains("uber")) {
            return when {
                normalizedText.contains("uber eats") ||
                    normalizedText.contains("entrega") ||
                    normalizedText.contains("comida") ||
                    normalizedText.contains("restaurante") ||
                    normalizedText.contains("delivery") -> "UBER EATS"
                normalizedText.contains("flash") ||
                    normalizedText.contains("paquete") ||
                    normalizedText.contains("envio") -> "UBER FLASH"
                normalizedText.contains("comfort") -> "UBER COMFORT"
                normalizedText.contains("black") -> "UBER BLACK"
                normalizedText.contains("moto") -> "UBER MOTO"
                else -> "UBER"
            }
        }

        if (pkgLabel != null) {
            return when {
                pkgLabel == "DIDI" && normalizedText.contains("entrega") -> "DIDI ENTREGA"
                pkgLabel == "DIDI" && normalizedText.contains("moto") -> "DIDI MOTO"
                else -> pkgLabel
            }
        }

        return when {
            normalizedText.contains("uber eats") -> "UBER EATS"
            normalizedText.contains("uber flash") || normalizedText.contains("flash") -> "UBER FLASH"
            normalizedText.contains("didi") -> "DIDI"
            normalizedText.contains("cabify") -> "CABIFY"
            normalizedText.contains("indrive") || normalizedText.contains("indriver") -> "INDRIVE"
            normalizedText.contains("rappi") -> "RAPPI"
            normalizedText.contains("pedidosya") -> "PEDIDOSYA"
            normalizedText.contains("wareclouds") || normalizedText.contains("clouder") -> "CLOUDER"
            else -> "APP"
        }
    }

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

        if (strictMode) {
            val matchedBlocked = BLOCKED_SCREEN_KEYWORDS.firstOrNull { norm.contains(it) }
            val hasStrongAccept = norm.contains("aceptar") || norm.contains("rechazar") ||
                norm.contains("accept") || norm.contains("decline") ||
                norm.contains("exclusivo") || norm.contains("nueva solicitud") ||
                norm.contains("nuevo pedido")
            if (matchedBlocked != null && !hasStrongAccept) {
                return null
            }

            // En modo estricto exigir señal real de oferta
            OFFER_KEYWORDS.firstOrNull { norm.contains(it) } ?: return null
        }

        // Extraer tarifa CLP ignorando líneas de saldo/ganancia acumulada
        val fareCandidates = mutableListOf<Double>()
        for (line in cleanLines) {
            val lineNorm = normalize(line)
            if (lineNorm.contains("saldo") || lineNorm.contains("billetera") ||
                lineNorm.contains("ganancias de hoy") || lineNorm.contains("semanal") ||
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

        // Extraer distancias (km y metros)
        val kms = mutableListOf<Double>()
        for (line in cleanLines) {
            kmRegex.findAll(line).forEach { m ->
                val v = parseLocalizedNumber(m.groupValues[1])
                if (v in 0.1..200.0) kms.add(v)
            }
            if (!kmRegex.containsMatchIn(line)) {
                meterRegex.findAll(line).forEach { m ->
                    val meters = parseLocalizedNumber(m.groupValues[1])
                    if (meters in 50.0..9999.0) kms.add(meters / 1000.0)
                }
            }
        }

        // Extraer tiempos en minutos
        val mins = mutableListOf<Double>()
        for (line in cleanLines) {
            minRegex.findAll(line).forEach { m ->
                val v = parseLocalizedNumber(m.groupValues[1])
                if (v in 1.0..240.0) mins.add(v)
            }
        }

        if (kms.isEmpty() && mins.isEmpty()) return null
        if (strictMode && kms.isEmpty()) return null

        val hasTotalLabel = norm.contains("total:")
        val pickupKm = if (kms.size >= 2 && !hasTotalLabel) kms[0] else 0.0
        val tripKm = if (kms.size >= 2 && !hasTotalLabel) kms[1] else kms.firstOrNull() ?: 0.0

        val pickupMin = if (mins.size >= 2 && !hasTotalLabel) mins[0] else 0.0
        val tripMin = if (mins.size >= 2 && !hasTotalLabel) mins[1] else mins.firstOrNull() ?: 0.0

        val totalKm = pickupKm + tripKm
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

    fun parse(text: String, strictMode: Boolean = false): ParsedOffer? {
        val lines = text.split("\n", "·", "|").map { it.trim() }.filter { it.isNotEmpty() }
        return parse(lines = lines, packageName = null, strictMode = strictMode)
    }
}
