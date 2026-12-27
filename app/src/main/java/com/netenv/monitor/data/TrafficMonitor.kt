package com.netenv.monitor.data

import android.net.TrafficStats
import com.netenv.monitor.domain.model.SpeedSample

class TrafficMonitor {
    private var lastRx = TrafficStats.getTotalRxBytes()
    private var lastTx = TrafficStats.getTotalTxBytes()
    private var lastTs = System.currentTimeMillis()

    fun snapshot(): SpeedSample {
        val now = System.currentTimeMillis()
        val rx = TrafficStats.getTotalRxBytes()
        val tx = TrafficStats.getTotalTxBytes()
        val dt = (now - lastTs).coerceAtLeast(1L) / 1000.0
        val rxRate = if (rx == TrafficStats.UNSUPPORTED.toLong() || lastRx == TrafficStats.UNSUPPORTED.toLong()) {
            0.0
        } else {
            ((rx - lastRx).coerceAtLeast(0L)) / dt
        }
        val txRate = if (tx == TrafficStats.UNSUPPORTED.toLong() || lastTx == TrafficStats.UNSUPPORTED.toLong()) {
            0.0
        } else {
            ((tx - lastTx).coerceAtLeast(0L)) / dt
        }
        lastRx = rx
        lastTx = tx
        lastTs = now
        return SpeedSample(now, rxRate, txRate)
    }
}
