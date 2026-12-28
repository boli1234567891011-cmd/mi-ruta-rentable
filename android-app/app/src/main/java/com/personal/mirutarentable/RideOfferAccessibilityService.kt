package com.personal.mirutarentable

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class RideOfferAccessibilityService : AccessibilityService() {

    private lateinit var prefs: PrefsManager
    private lateinit var overlayManager: OverlayManager
    private var lastSignature: String = ""
    private var lastShownAt: Long = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        prefs = PrefsManager(this)
        overlayManager = OverlayManager(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val root = rootInActiveWindow ?: return
        val collected = StringBuilder()
        collectText(root, collected)

        val offer = OfferParser.parse(collected.toString()) ?: return
        val signature = "${offer.fare.toInt()}_${offer.totalKm}_${offer.totalMin}"
        val now = System.currentTimeMillis()

        // Evita re-disparar el mismo viaje cada pocos milisegundos
        if (signature == lastSignature && (now - lastShownAt) < 12_000L) return

        lastSignature = signature
        lastShownAt = now

        val config = prefs.load()
        val result = ProfitCalculator.evaluate(offer, config)
        overlayManager.show(result, config.overlaySeconds)
    }

    private fun collectText(node: AccessibilityNodeInfo?, out: StringBuilder) {
        if (node == null) return
        node.text?.let {
            if (it.isNotBlank()) out.append(it).append(" · ")
        }
        node.contentDescription?.let {
            if (it.isNotBlank()) out.append(it).append(" · ")
        }
        for (i in 0 until node.childCount) {
            collectText(node.getChild(i), out)
        }
    }

    override fun onInterrupt() {
        if (::overlayManager.isInitialized) {
            overlayManager.dismiss()
        }
    }

    override fun onDestroy() {
        if (::overlayManager.isInitialized) {
            overlayManager.dismiss()
        }
        super.onDestroy()
    }
}
