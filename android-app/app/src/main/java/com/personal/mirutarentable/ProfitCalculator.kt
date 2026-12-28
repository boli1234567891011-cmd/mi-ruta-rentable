package com.personal.mirutarentable

enum class SignalLevel { GREEN, YELLOW, RED }

data class EvaluationResult(
    val level: SignalLevel,
    val label: String,
    val netProfit: Double,
    val perKm: Double,
    val perHour: Double,
    val totalKm: Double,
    val totalMin: Double,
    val vehicleCost: Double
)

object ProfitCalculator {
    fun evaluate(offer: ParsedOffer, config: DriverConfig): EvaluationResult {
        val kmPerL = config.fuelKmPerLiter.coerceAtLeast(0.1)
        val costPerKm = (config.fuelPricePerLiter / kmPerL) + config.wearPerKm
        val commissionRate = (config.commissionPct / 100.0).coerceIn(0.0, 0.9)

        val afterCommission = offer.fare * (1.0 - commissionRate)
        val vehicleCost = offer.totalKm * costPerKm
        val netProfit = afterCommission - vehicleCost

        val perKm = if (offer.totalKm > 0) netProfit / offer.totalKm else 0.0
        val perHour = if (offer.totalMin > 0) (netProfit / offer.totalMin) * 60.0 else 0.0

        val okKm = offer.totalKm == 0.0 || perKm >= config.minPerKm
        val okHr = offer.totalMin == 0.0 || perHour >= config.minPerHour
        val nearKm = offer.totalKm > 0 && perKm >= config.minPerKm * 0.9
        val nearHr = offer.totalMin > 0 && perHour >= config.minPerHour * 0.9

        val (level, label) = when {
            netProfit <= 0 -> SignalLevel.RED to "🔴 RECHAZAR"
            okKm && okHr -> SignalLevel.GREEN to "🟢 ACEPTAR"
            okKm || okHr || (nearKm && nearHr) -> SignalLevel.YELLOW to "🟡 REVISAR"
            else -> SignalLevel.RED to "🔴 RECHAZAR"
        }

        return EvaluationResult(
            level = level,
            label = label,
            netProfit = netProfit,
            perKm = perKm,
            perHour = perHour,
            totalKm = offer.totalKm,
            totalMin = offer.totalMin,
            vehicleCost = vehicleCost
        )
    }
}
