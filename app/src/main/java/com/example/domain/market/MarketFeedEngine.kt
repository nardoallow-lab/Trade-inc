package com.example.domain.market

import com.example.data.model.BrokerAccount
import com.example.data.model.InstrumentCatalog
import com.example.data.model.MarketQuote
import com.example.domain.risk.RiskEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.random.Random

data class BrokerPingResult(
    val reachable: Boolean,
    val latencyMs: Long,
    val message: String,
)

/**
 * Provides simulated real-time Forex/CFD market quotes for safe Paper Demo mode
 * and OkHttp endpoint connectivity checks for configured Live/REST brokers.
 */
class MarketFeedEngine {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .build()

    private val random = Random(System.currentTimeMillis())

    fun initialQuotes(): Map<String, MarketQuote> {
        return InstrumentCatalog.specs.associate { spec ->
            val history = MutableList(28) { idx ->
                val drift = (idx - 14) * spec.tickVolatility * 0.15 + (random.nextDouble() - 0.5) * spec.tickVolatility * 1.4
                RiskEngine.roundTo(spec.basePrice + drift, spec.digits)
            }
            val mid = history.last()
            val spreadPips = RiskEngine.roundTo(spec.typicalSpreadPips, 1)
            val halfSpread = (spreadPips * spec.pipSize) / 2.0
            spec.symbol to MarketQuote(
                symbol = spec.symbol,
                bid = RiskEngine.roundTo(mid - halfSpread, spec.digits),
                ask = RiskEngine.roundTo(mid + halfSpread, spec.digits),
                spreadPips = spreadPips,
                atrPips = spec.defaultAtrPips,
                changePct = RiskEngine.roundTo(((mid - spec.basePrice) / spec.basePrice) * 100.0, 2),
                history = history,
            )
        }
    }

    fun tickQuotes(current: Map<String, MarketQuote>): Map<String, MarketQuote> {
        return InstrumentCatalog.specs.associate { spec ->
            val prev = current[spec.symbol]
            val prevMid = prev?.mid ?: spec.basePrice
            val delta = (random.nextDouble() - 0.495) * spec.tickVolatility
            val nextMid = RiskEngine.roundTo(max(spec.pipSize * 10, prevMid + delta), spec.digits)
            val spreadJitter = (random.nextDouble() - 0.4) * 0.25
            val spreadPips = RiskEngine.roundTo((spec.typicalSpreadPips + spreadJitter).coerceIn(0.1, 3.2), 1)
            val halfSpread = (spreadPips * spec.pipSize) / 2.0
            val atrShift = (random.nextDouble() - 0.5) * 0.35
            val atrPips = RiskEngine.roundTo((spec.defaultAtrPips + atrShift).coerceIn(spec.defaultAtrPips * 0.65, spec.defaultAtrPips * 1.6), 1)
            val newHistory = (prev?.history.orEmpty() + nextMid).takeLast(32)
            spec.symbol to MarketQuote(
                symbol = spec.symbol,
                bid = RiskEngine.roundTo(nextMid - halfSpread, spec.digits),
                ask = RiskEngine.roundTo(nextMid + halfSpread, spec.digits),
                spreadPips = spreadPips,
                atrPips = atrPips,
                changePct = RiskEngine.roundTo(((nextMid - spec.basePrice) / spec.basePrice) * 100.0, 2),
                history = newHistory,
            )
        }
    }

    suspend fun pingBroker(broker: BrokerAccount): BrokerPingResult = withContext(Dispatchers.IO) {
        val rawHost = broker.serverHost.trim()
        val url = when {
            rawHost.startsWith("http://") || rawHost.startsWith("https://") -> rawHost
            else -> "https://$rawHost"
        }
        val startNs = System.nanoTime()
        return@withContext try {
            val req = Request.Builder().url(url).head().build()
            httpClient.newCall(req).execute().use { resp ->
                val ms = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                BrokerPingResult(
                    reachable = true,
                    latencyMs = ms,
                    message = "Host responded (HTTP ${resp.code}) in ${ms}ms",
                )
            }
        } catch (e: Exception) {
            val ms = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            BrokerPingResult(
                reachable = false,
                latencyMs = ms,
                message = "No direct HTTP response (${e.javaClass.simpleName}) · Paper sim ready",
            )
        }
    }
}
