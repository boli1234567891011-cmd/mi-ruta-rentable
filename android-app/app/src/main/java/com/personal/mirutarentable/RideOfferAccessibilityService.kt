package com.personal.mirutarentable

import android.accessibilityservice.AccessibilityService
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class RideOfferAccessibilityService : AccessibilityService() {

    private lateinit var prefs: PrefsManager
    private lateinit var overlayManager: OverlayManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale("es", "CL"))

    private var lastSignature: String = ""
    private var lastShownAt: Long = 0L
    private var consecutiveMisses: Int = 0
    private var pendingCheck: Runnable? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        prefs = PrefsManager(this)
        overlayManager = OverlayManager(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString() ?: return

        // Ignorar nuestra propia app o cualquier app que no sea de transporte/delivery
        if (pkg == packageName || !OfferParser.SUPPORTED_PACKAGES.containsKey(pkg)) {
            return
        }

        // Debounce de 300ms para esperar que la tarjeta de oferta termine de dibujarse
        pendingCheck?.let { mainHandler.removeCallbacks(it) }
        val check = Runnable { inspectCurrentWindow(pkg) }
        pendingCheck = check
        mainHandler.postDelayed(check, 300L)
    }

    private fun inspectCurrentWindow(pkg: String) {
        val config = prefs.load()
        if (!config.detectorEnabled) {
            overlayManager.dismiss()
            return
        }

        val root = rootInActiveWindow ?: return
        val rootPkg = root.packageName?.toString()
        if (rootPkg != null && !OfferParser.SUPPORTED_PACKAGES.containsKey(rootPkg)) {
            return
        }

        val lines = mutableListOf<String>()
        collectLines(root, lines, 0)

        val offer = OfferParser.parse(
            lines = lines,
            packageName = rootPkg ?: pkg,
            strictMode = config.strictOfferMode,
            minFareClp = config.minFareClp
        )

        if (offer == null) {
            consecutiveMisses++
            // Si el usuario ya salió de la oferta, cerrar el semáforo flotante automáticamente
            if (consecutiveMisses >= 4) {
                overlayManager.dismiss()
            }
            return
        }

        consecutiveMisses = 0
        val signature = "${offer.platform}_${offer.fare.toInt()}_${String.format(Locale.US, "%.1f", offer.totalKm)}_${offer.totalMin.toInt()}"
        val now = System.currentTimeMillis()

        // Evita volver a mostrar la misma oferta mientras sigue en pantalla
        if (signature == lastSignature && (now - lastShownAt) < 15_000L) return

        lastSignature = signature
        lastShownAt = now

        val result = ProfitCalculator.evaluate(offer, config)
        overlayManager.show(offer.platform, result, config.overlaySeconds)

        val stamp = timeFormat.format(Date(now))
        prefs.saveLastLog(
            "[$stamp] ${offer.platform} · ${result.label}\n" +
                "Oferta: $${offer.fare.toInt()} | ${String.format(Locale.US, "%.1f", offer.totalKm)} km | ${offer.totalMin.toInt()} min\n" +
                "Neto: $${result.netProfit.toInt()} ($${result.perKm.toInt()}/km · $${result.perHour.toInt()}/h)"
        )
    }

    private fun collectLines(node: AccessibilityNodeInfo?, out: MutableList<String>, depth: Int) {
        if (node == null || depth > 28 || out.size > 220) return
        node.text?.toString()?.trim()?.let {
            if (it.isNotEmpty()) out.add(it)
        }
        node.contentDescription?.toString()?.trim()?.let {
            if (it.isNotEmpty()) out.add(it)
        }
        for (i in 0 until node.childCount) {
            collectLines(node.getChild(i), out, depth + 1)
        }
    }

    override fun onInterrupt() {
        pendingCheck?.let { mainHandler.removeCallbacks(it) }
        if (::overlayManager.isInitialized) {
            overlayManager.dismiss()
        }
    }

    override fun onDestroy() {
        pendingCheck?.let { mainHandler.removeCallbacks(it) }
        if (::overlayManager.isInitialized) {
            overlayManager.dismiss()
        }
        super.onDestroy()
    }
}
