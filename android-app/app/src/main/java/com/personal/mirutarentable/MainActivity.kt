package com.personal.mirutarentable

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: PrefsManager
    private lateinit var overlayManager: OverlayManager

    private lateinit var swDetectorEnabled: Switch
    private lateinit var swStrictMode: Switch
    private lateinit var txtPermStatus: TextView
    private lateinit var txtLastDetection: TextView
    private lateinit var etMinPerKm: EditText
    private lateinit var etMinPerHour: EditText
    private lateinit var etMinFareClp: EditText
    private lateinit var etFuelPrice: EditText
    private lateinit var etFuelKmPerL: EditText
    private lateinit var etWearPerKm: EditText
    private lateinit var etCommission: EditText
    private lateinit var etOverlaySeconds: EditText
    private lateinit var etTestOffer: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        prefs = PrefsManager(this)
        overlayManager = OverlayManager(this)

        swDetectorEnabled = findViewById(R.id.swDetectorEnabled)
        swStrictMode = findViewById(R.id.swStrictMode)
        txtPermStatus = findViewById(R.id.txtPermStatus)
        txtLastDetection = findViewById(R.id.txtLastDetection)
        etMinPerKm = findViewById(R.id.etMinPerKm)
        etMinPerHour = findViewById(R.id.etMinPerHour)
        etMinFareClp = findViewById(R.id.etMinFareClp)
        etFuelPrice = findViewById(R.id.etFuelPrice)
        etFuelKmPerL = findViewById(R.id.etFuelKmPerL)
        etWearPerKm = findViewById(R.id.etWearPerKm)
        etCommission = findViewById(R.id.etCommission)
        etOverlaySeconds = findViewById(R.id.etOverlaySeconds)
        etTestOffer = findViewById(R.id.etTestOffer)

        loadConfigIntoUi()

        swDetectorEnabled.setOnCheckedChangeListener { _, _ -> saveConfigFromUi() }
        swStrictMode.setOnCheckedChangeListener { _, _ -> saveConfigFromUi() }

        findViewById<Button>(R.id.btnGrantOverlay).setOnClickListener {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        }

        findViewById<Button>(R.id.btnGrantAccessibility).setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        findViewById<Button>(R.id.btnSaveSettings).setOnClickListener {
            saveConfigFromUi()
            Toast.makeText(this, "Configuración v2.0 guardada", Toast.LENGTH_SHORT).show()
        }

        findViewById<Button>(R.id.btnTestOverlay).setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Primero activa el permiso de ventana flotante", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            val offer = OfferParser.parse(etTestOffer.text.toString(), strictMode = false)
            if (offer == null) {
                Toast.makeText(this, "No se detectó tarifa o distancia en el texto", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val config = saveConfigFromUi()
            val result = ProfitCalculator.evaluate(offer, config)
            overlayManager.show("PRUEBA · ${offer.platform}", result, config.overlaySeconds)
        }
    }

    override fun onResume() {
        super.onResume()
        updatePermissionStatus()
        txtLastDetection.text = prefs.loadLastLog()
    }

    private fun updatePermissionStatus() {
        val overlayOk = Settings.canDrawOverlays(this)
        val enabledServices = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: ""
        val accOk = enabledServices.contains(packageName)

        val oText = if (overlayOk) "✅ Overlay activo" else "⚠️ Overlay pendiente"
        val aText = if (accOk) "✅ Accesibilidad activa" else "⚠️ Accesibilidad pendiente"
        txtPermStatus.text = "$oText   ·   $aText"
    }

    private fun loadConfigIntoUi() {
        val cfg = prefs.load()
        swDetectorEnabled.isChecked = cfg.detectorEnabled
        swStrictMode.isChecked = cfg.strictOfferMode
        etMinPerKm.setText(cfg.minPerKm.toInt().toString())
        etMinPerHour.setText(cfg.minPerHour.toInt().toString())
        etMinFareClp.setText(cfg.minFareClp.toInt().toString())
        etFuelPrice.setText(cfg.fuelPricePerLiter.toInt().toString())
        etFuelKmPerL.setText(cfg.fuelKmPerLiter.toString())
        etWearPerKm.setText(cfg.wearPerKm.toInt().toString())
        etCommission.setText(cfg.commissionPct.toString())
        etOverlaySeconds.setText(cfg.overlaySeconds.toString())
    }

    private fun saveConfigFromUi(): DriverConfig {
        val cfg = DriverConfig(
            detectorEnabled = swDetectorEnabled.isChecked,
            strictOfferMode = swStrictMode.isChecked,
            minPerKm = etMinPerKm.text.toString().toDoubleOrNull() ?: 500.0,
            minPerHour = etMinPerHour.text.toString().toDoubleOrNull() ?: 8000.0,
            minFareClp = etMinFareClp.text.toString().toDoubleOrNull() ?: 500.0,
            fuelPricePerLiter = etFuelPrice.text.toString().toDoubleOrNull() ?: 1300.0,
            fuelKmPerLiter = etFuelKmPerL.text.toString().toDoubleOrNull() ?: 12.0,
            wearPerKm = etWearPerKm.text.toString().toDoubleOrNull() ?: 50.0,
            commissionPct = etCommission.text.toString().toDoubleOrNull() ?: 0.0,
            overlaySeconds = etOverlaySeconds.text.toString().toIntOrNull() ?: 12
        )
        prefs.save(cfg)
        return cfg
    }
}
