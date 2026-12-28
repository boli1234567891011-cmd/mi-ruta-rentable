package com.personal.mirutarentable

import android.content.Context

data class DriverConfig(
    val detectorEnabled: Boolean = true,
    val strictOfferMode: Boolean = true,
    val minPerKm: Double = 500.0,
    val minPerHour: Double = 8000.0,
    val fuelPricePerLiter: Double = 1300.0,
    val fuelKmPerLiter: Double = 12.0,
    val wearPerKm: Double = 50.0,
    val commissionPct: Double = 0.0,
    val overlaySeconds: Int = 12,
    val minFareClp: Double = 500.0
)

class PrefsManager(context: Context) {
    private val prefs = context.getSharedPreferences("mrr_prefs", Context.MODE_PRIVATE)

    fun load(): DriverConfig = DriverConfig(
        detectorEnabled = prefs.getBoolean("detector_enabled", true),
        strictOfferMode = prefs.getBoolean("strict_offer_mode", true),
        minPerKm = prefs.getFloat("min_per_km", 500f).toDouble(),
        minPerHour = prefs.getFloat("min_per_hour", 8000f).toDouble(),
        fuelPricePerLiter = prefs.getFloat("fuel_price", 1300f).toDouble(),
        fuelKmPerLiter = prefs.getFloat("fuel_km_per_l", 12f).toDouble(),
        wearPerKm = prefs.getFloat("wear_per_km", 50f).toDouble(),
        commissionPct = prefs.getFloat("commission_pct", 0f).toDouble(),
        overlaySeconds = prefs.getInt("overlay_seconds", 12),
        minFareClp = prefs.getFloat("min_fare_clp", 500f).toDouble()
    )

    fun save(config: DriverConfig) {
        prefs.edit()
            .putBoolean("detector_enabled", config.detectorEnabled)
            .putBoolean("strict_offer_mode", config.strictOfferMode)
            .putFloat("min_per_km", config.minPerKm.toFloat())
            .putFloat("min_per_hour", config.minPerHour.toFloat())
            .putFloat("fuel_price", config.fuelPricePerLiter.toFloat())
            .putFloat("fuel_km_per_l", config.fuelKmPerLiter.toFloat())
            .putFloat("wear_per_km", config.wearPerKm.toFloat())
            .putFloat("commission_pct", config.commissionPct.toFloat())
            .putInt("overlay_seconds", config.overlaySeconds.coerceIn(4, 60))
            .putFloat("min_fare_clp", config.minFareClp.toFloat().coerceAtLeast(100f))
            .apply()
    }

    fun saveLastLog(message: String) {
        prefs.edit().putString("last_log", message).apply()
    }

    fun loadLastLog(): String = prefs.getString(
        "last_log",
        "Sin ofertas reales detectadas todavía.\nAbre Uber, Uber Eats, DiDi, Cabify, inDrive, Rappi o Clouder y espera a que entre una solicitud."
    ) ?: ""
}
