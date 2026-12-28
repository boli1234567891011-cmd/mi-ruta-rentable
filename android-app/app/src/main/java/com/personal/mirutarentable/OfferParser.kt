package com.personal.mirutarentable

data class ParsedOffer(
    val fare: Double,
    val pickupKm: Double,
    val pickupMin: Double,
    val tripKm: Double,
    val tripMin: Double
) {
    val totalKm: Double get() = pickupKm + tripKm
    val totalMin: Double get() = pickupMin + tripMin
}

object OfferParser {
    private val priceRegex = Regex("""(?:\$|S/|CLP|ARS|MXN|COP|USD)\s*([\d.,]+)""", RegexOption.IGNORE_CASE)
    private val kmRegex = Regex("""([\d.,]+)\s*(?:km|kms|kil[oó]metros?)\b""", RegexOption.IGNORE_CASE)
    private val minRegex = Regex("""([\d.,]+)\s*(?:min|mins|minutos?)\b""", RegexOption.IGNORE_CASE)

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

    fun parse(text: String): ParsedOffer? {
        val clean = text.replace("\n", " · ").replace(Regex("""\s+"""), " ").trim()
        if (clean.isEmpty()) return null

        val fare = priceRegex.findAll(clean)
            .map { parseLocalizedNumber(it.groupValues[1]) }
            .maxOrNull() ?: 0.0

        val kms = kmRegex.findAll(clean)
            .map { parseLocalizedNumber(it.groupValues[1]) }
            .filter { it > 0.0 && it < 250.0 }
            .toList()

        val mins = minRegex.findAll(clean)
            .map { parseLocalizedNumber(it.groupValues[1]) }
            .filter { it > 0.0 && it < 300.0 }
            .toList()

        if (fare <= 0.0 || (kms.isEmpty() && mins.isEmpty())) return null

        val pickupKm = if (kms.size >= 2) kms[0] else 0.0
        val tripKm = if (kms.size >= 2) kms[1] else kms.firstOrNull() ?: 0.0

        val pickupMin = if (mins.size >= 2) mins[0] else 0.0
        val tripMin = if (mins.size >= 2) mins[1] else mins.firstOrNull() ?: 0.0

        return ParsedOffer(fare, pickupKm, pickupMin, tripKm, tripMin)
    }
}
