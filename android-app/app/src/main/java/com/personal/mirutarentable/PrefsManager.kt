package com.personal.mirutarentable

import android.content.Context

data class DriverConfig(
    val minPerKm: Double = 500.0,
    val minPerHour: Double = 8000.0,
    val fuelPricePerLiter: Double = 1300.0,
    val fuelKmPerLiter: Double = 12.0,
    val wearPerKm: Double = 50.0,
    val commissionPct: Double = 0.0,
    val overlaySeconds: Int = 10
)

class PrefsManager(context: Context) {
    private val prefs = context.getSharedPreferences("mrr_prefs", Context.MODE_PRIVATE)

    fun load(): DriverConfig = DriverConfig(
        minPerKm = prefs.getFloat("min_per_km", 500f).toDouble(),
        minPerHour = prefs.getFloat("min_per_hour", 8000f).toDouble(),
        fuelPricePerLiter = prefs.getFloat("fuel_price", 1300f).toDouble(),
        fuelKmPerLiter = prefs.getFloat("fuel_km_per_l", 12f).toDouble(),
        wearPerKm = prefs.getFloat("wear_per_km", 50f).toDouble(),
        commissionPct = prefs.getFloat("commission_pct", 0f).toDouble(),
        overlaySeconds = prefs.getInt("overlay_seconds", 10)
    )

    fun save(config: DriverConfig) {
        prefs.edit()
            .putFloat("min_per_km", config.minPerKm.toFloat())
            .putFloat("min_per_hour", config.minPerHour.toFloat())
            .putFloat("fuel_price", config.fuelPricePerLiter.toFloat())
            .putFloat("fuel_km_per_l", config.fuelKmPerLiter.toFloat())
            .putFloat("wear_per_km", config.wearPerKm.toFloat())
            .putFloat("commission_pct", config.commissionPct.toFloat())
            .putInt("overlay_seconds", config.overlaySeconds.coerceIn(3, 60))
            .apply()
    }
}
