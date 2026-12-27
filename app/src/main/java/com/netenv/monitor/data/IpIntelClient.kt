package com.netenv.monitor.data

import com.netenv.monitor.domain.merge.IpIntelMerger
import com.netenv.monitor.domain.model.IpIntelSourceResult
import com.netenv.monitor.domain.model.MergedIpIntel
import com.netenv.monitor.domain.parse.IpIntelParsers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

class IpIntelClient(
    private val client: OkHttpClient = defaultClient(),
) {
    suspend fun detect(vpnTunnelActive: Boolean): MergedIpIntel = withContext(Dispatchers.IO) {
        val results = coroutineScope {
            sources.map { source ->
                async { fetch(source) }
            }.awaitAll()
        }
        IpIntelMerger.merge(results, vpnTunnelActive)
    }

    private fun fetch(source: SourceSpec): IpIntelSourceResult {
        val started = System.currentTimeMillis()
        return try {
            val request = Request.Builder()
                .url(source.url)
                .header("User-Agent", USER_AGENT)
                .header("Accept", source.accept)
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                val elapsed = System.currentTimeMillis() - started
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return IpIntelParsers.fail(source.id, source.name, "HTTP ${response.code}", elapsed)
                }
                source.parser(body, elapsed)
            }
        } catch (t: Throwable) {
            val elapsed = System.currentTimeMillis() - started
            IpIntelParsers.fail(source.id, source.name, t.message ?: t.javaClass.simpleName, elapsed)
        }
    }

    private data class SourceSpec(
        val id: String,
        val name: String,
        val url: String,
        val accept: String = "application/json",
        val parser: (String, Long) -> IpIntelSourceResult,
    )

    companion object {
        private const val USER_AGENT = "NetEnvMonitor/1.0 (Android; zh-CN)"

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .writeTimeout(8, TimeUnit.SECONDS)
            .callTimeout(10, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()

        private val sources = listOf(
            SourceSpec("ipapi.is", "ipapi.is", "https://api.ipapi.is/") { body, elapsed ->
                IpIntelParsers.parseIpApiIs(body, elapsed)
            },
            SourceSpec("ipwho.is", "ipwho.is", "https://ipwho.is/") { body, elapsed ->
                IpIntelParsers.parseIpWhoIs(body, elapsed)
            },
            SourceSpec(
                "ip-api.com",
                "ip-api.com",
                "http://ip-api.com/json/?fields=status,message,country,countryCode,regionName,city,isp,org,as,asname,mobile,proxy,hosting,query,timezone,reverse",
            ) { body, elapsed ->
                IpIntelParsers.parseIpApiCom(body, elapsed)
            },
            SourceSpec("ipinfo.io", "ipinfo.io", "https://ipinfo.io/json") { body, elapsed ->
                IpIntelParsers.parseIpInfo(body, elapsed)
            },
            SourceSpec(
                "cloudflare",
                "Cloudflare Trace",
                "https://1.1.1.1/cdn-cgi/trace",
                accept = "text/plain",
            ) { body, elapsed ->
                IpIntelParsers.parseCloudflareTrace(body, elapsed)
            },
            SourceSpec("ipify4", "ipify IPv4", "https://api.ipify.org?format=json") { body, elapsed ->
                IpIntelParsers.parseIpify(body, "ipify4", "ipify IPv4", elapsed)
            },
            SourceSpec("ipify64", "ipify IPv4/IPv6", "https://api64.ipify.org?format=json") { body, elapsed ->
                IpIntelParsers.parseIpify(body, "ipify64", "ipify IPv4/IPv6", elapsed)
            },
            SourceSpec("ipify6", "ipify IPv6", "https://api6.ipify.org?format=json") { body, elapsed ->
                IpIntelParsers.parseIpify(body, "ipify6", "ipify IPv6", elapsed)
            },
            SourceSpec("geojs.io", "geojs.io", "https://get.geojs.io/v1/ip/geo.json") { body, elapsed ->
                IpIntelParsers.parseGeoJs(body, elapsed)
            },
        )
    }
}
