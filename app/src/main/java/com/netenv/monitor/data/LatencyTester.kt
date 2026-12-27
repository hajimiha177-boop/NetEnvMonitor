package com.netenv.monitor.data

import com.netenv.monitor.domain.model.LatencyResult
import com.netenv.monitor.domain.model.LatencyTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL

class LatencyTester {

    suspend fun testAll(targets: List<LatencyTarget> = DEFAULT_TARGETS): List<LatencyResult> =
        withContext(Dispatchers.IO) {
            coroutineScope {
                targets.map { target ->
                    async { testOne(target) }
                }.awaitAll()
            }
        }

    private fun testOne(target: LatencyTarget): LatencyResult {
        val tcp = tcpConnect(target.host, target.port, TIMEOUT_MS)
        if (tcp != null) {
            return LatencyResult(
                target = target,
                latencyMs = tcp,
                success = true,
                statusLabel = statusOf(tcp),
            )
        }
        val http = httpHead(target.host, TIMEOUT_MS)
        return if (http != null) {
            LatencyResult(
                target = target,
                latencyMs = http,
                success = true,
                statusLabel = statusOf(http),
            )
        } else {
            LatencyResult(
                target = target,
                latencyMs = null,
                success = false,
                statusLabel = "不可达",
                error = "TCP/HTTP 均超时或失败",
            )
        }
    }

    private fun tcpConnect(host: String, port: Int, timeoutMs: Int): Long? {
        return try {
            val start = System.nanoTime()
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), timeoutMs)
            }
            ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1)
        } catch (_: Throwable) {
            null
        }
    }

    private fun httpHead(host: String, timeoutMs: Int): Long? {
        return try {
            val url = URL("https://$host/")
            val start = System.nanoTime()
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "HEAD"
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "NetEnvMonitor/1.0")
            }
            try {
                conn.responseCode
            } finally {
                conn.disconnect()
            }
            ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1)
        } catch (_: Throwable) {
            null
        }
    }

    private fun statusOf(ms: Long): String = when {
        ms < 80 -> "优秀"
        ms < 160 -> "良好"
        ms < 300 -> "一般"
        else -> "偏高"
    }

    companion object {
        private const val TIMEOUT_MS = 3500

        val DEFAULT_TARGETS = listOf(
            LatencyTarget("cf", "Cloudflare", "1.1.1.1", 443, "国际"),
            LatencyTarget("google", "Google", "www.google.com", 443, "国际"),
            LatencyTarget("github", "GitHub", "github.com", 443, "国际"),
            LatencyTarget("baidu", "百度", "www.baidu.com", 443, "国内"),
            LatencyTarget("alidns", "阿里 DNS", "223.5.5.5", 443, "国内"),
        )
    }
}
