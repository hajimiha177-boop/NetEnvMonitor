package com.netenv.monitor.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.netenv.monitor.data.DeviceEnvironmentReader
import com.netenv.monitor.data.IpIntelClient
import com.netenv.monitor.data.LatencyTester
import com.netenv.monitor.data.NetworkTelemetryReader
import com.netenv.monitor.data.TrafficMonitor
import com.netenv.monitor.domain.consistency.EnvironmentConsistency
import com.netenv.monitor.domain.model.ConsistencyReport
import com.netenv.monitor.domain.model.LatencyResult
import com.netenv.monitor.domain.model.MergedIpIntel
import com.netenv.monitor.domain.model.NetworkTelemetry
import com.netenv.monitor.domain.model.SpeedSample
import com.netenv.monitor.domain.report.ReportFormatter
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class NetEnvUiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val liveMonitoring: Boolean = true,
    val latencyAutoRefresh: Boolean = true,
    val intel: MergedIpIntel? = null,
    val telemetry: NetworkTelemetry? = null,
    val consistency: ConsistencyReport? = null,
    val latency: List<LatencyResult> = emptyList(),
    val latencyRunning: Boolean = false,
    val speed: SpeedSample? = null,
    val speedHistory: List<SpeedSample> = emptyList(),
    val error: String? = null,
    val lastUpdatedMs: Long? = null,
    val copiedHint: Boolean = false,
)

class NetEnvViewModel(application: Application) : AndroidViewModel(application) {
    private val intelClient = IpIntelClient()
    private val telemetryReader = NetworkTelemetryReader(application)
    private val deviceReader = DeviceEnvironmentReader(application)
    private val latencyTester = LatencyTester()
    private val trafficMonitor = TrafficMonitor()

    private val _state = MutableStateFlow(NetEnvUiState())
    val state: StateFlow<NetEnvUiState> = _state.asStateFlow()

    private var liveJob: Job? = null
    private var detectJob: Job? = null

    init {
        refreshAll(initial = true)
        startLiveLoop()
    }

    fun setLiveMonitoring(enabled: Boolean) {
        _state.update { it.copy(liveMonitoring = enabled) }
        if (enabled) startLiveLoop() else liveJob?.cancel()
    }

    fun setLatencyAutoRefresh(enabled: Boolean) {
        _state.update { it.copy(latencyAutoRefresh = enabled) }
    }

    fun refreshAll(initial: Boolean = false) {
        detectJob?.cancel()
        detectJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    loading = initial && it.intel == null,
                    refreshing = !initial || it.intel != null,
                    error = null,
                )
            }
            runCatching {
                val telemetry = telemetryReader.read()
                val intel = intelClient.detect(telemetry.vpnActive)
                val device = deviceReader.read()
                val consistency = EnvironmentConsistency.evaluate(intel, device)
                val latency = latencyTester.testAll()
                _state.update {
                    it.copy(
                        loading = false,
                        refreshing = false,
                        intel = intel,
                        telemetry = telemetry,
                        consistency = consistency,
                        latency = latency,
                        lastUpdatedMs = System.currentTimeMillis(),
                        error = if (intel.successfulSources == 0) "全部出口情报源均失败，请检查网络后重试" else null,
                    )
                }
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        loading = false,
                        refreshing = false,
                        error = err.message ?: "检测失败",
                    )
                }
            }
        }
    }

    fun retestLatency() {
        viewModelScope.launch {
            _state.update { it.copy(latencyRunning = true) }
            val latency = latencyTester.testAll()
            _state.update { it.copy(latency = latency, latencyRunning = false) }
        }
    }

    fun buildReport(): String {
        val s = _state.value
        return ReportFormatter.format(s.intel, s.telemetry, s.consistency, s.latency, s.speed)
    }

    fun markCopied() {
        _state.update { it.copy(copiedHint = true) }
        viewModelScope.launch {
            delay(1800)
            _state.update { it.copy(copiedHint = false) }
        }
    }

    fun refreshLocalOnly() {
        viewModelScope.launch {
            val telemetry = telemetryReader.read()
            val device = deviceReader.read()
            val consistency = EnvironmentConsistency.evaluate(_state.value.intel, device)
            _state.update { it.copy(telemetry = telemetry, consistency = consistency) }
        }
    }

    private fun startLiveLoop() {
        liveJob?.cancel()
        liveJob = viewModelScope.launch {
            var ticks = 0
            trafficMonitor.snapshot()
            while (isActive && _state.value.liveMonitoring) {
                delay(1000)
                val sample = trafficMonitor.snapshot()
                _state.update {
                    val history = (it.speedHistory + sample).takeLast(48)
                    it.copy(speed = sample, speedHistory = history)
                }
                ticks += 1
                if (ticks % 2 == 0) {
                    val telemetry = telemetryReader.read()
                    _state.update { it.copy(telemetry = telemetry) }
                }
                if (ticks % 10 == 0 && _state.value.latencyAutoRefresh && !_state.value.latencyRunning) {
                    retestLatency()
                }
                if (ticks % 45 == 0 && !_state.value.refreshing) {
                    refreshAll(initial = false)
                }
            }
        }
    }
}
