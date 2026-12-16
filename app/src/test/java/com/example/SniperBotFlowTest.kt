package com.example

import com.example.data.firebase.BrokerAccount
import com.example.data.local.GuestLocalStore
import com.example.data.market.InstrumentMarketBundle
import com.example.data.market.MarketDataService
import com.example.domain.model.*
import com.example.ui.SniperViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SniperBotFlowTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun buildBullishMarketService(): MarketDataService = object : MarketDataService() {
        override suspend fun fetchInstrumentBundle(instrument: Instrument): Result<InstrumentMarketBundle> {
            val base = when (instrument) {
                Instrument.XAU_USD -> 2600.0
                Instrument.BTC_USD -> 92000.0
                Instrument.GBP_USD -> 1.2600
                Instrument.EUR_USD -> 1.0700
                Instrument.USD_JPY -> 150.00
            }
            val step = instrument.pipSize * 4.0
            val candles = mutableListOf<Candle>()
            var p = base
            val ts = 1_765_800_000_000L
            for (i in 0 until 240) {
                val isPullback = i > 10 && i < 236 && (i % 12 == 0)
                val delta = if (isPullback) -step * 1.1 else step
                val open = p
                var close = open + delta
                var high = maxOf(open, close) + step * 0.45
                var low = minOf(open, close) - step * 0.35
                if (i == 237) {
                    close = open - step * 0.6
                    high = open + step * 0.2
                    low = close - step * 0.2
                } else if (i == 238) {
                    val prevOpen = candles.last().open
                    close = prevOpen + step * 1.8
                    high = close + step * 0.2
                    low = open - step * 0.2
                }
                candles += Candle(ts + i * 60_000L, open, high, low, close, 1200.0 + i * 5.0)
                p = close
            }
            val last = candles.last().close
            val quote = MarketQuote(
                instrument = instrument,
                bid = last,
                ask = last + instrument.pipSize * 2.0,
                lastPrice = last,
                spreadPips = 2.0,
                changePercent24h = 1.2,
                sessionName = "London",
                providerName = "VerifiedTestFeed",
                timestampMs = System.currentTimeMillis()
            )
            val byTf = Timeframe.entries.associateWith { candles }
            return Result.success(InstrumentMarketBundle(quote, byTf))
        }
    }

    @Test
    fun autoBotRequiresBrokerConnectsMt5StartsScansPublishesWithTimestampAndStops() = runTest(testDispatcher) {
        val guestStore = GuestLocalStore(context = null)
        val vm = SniperViewModel(
            repository = null,
            currentUserId = null,
            guestStore = guestStore,
            marketDataService = buildBullishMarketService(),
            autoStartLoop = false
        )
        advanceUntilIdle()

        // 1. Attempting to start bot with no broker linked must block safely
        vm.startAutoBot()
        advanceUntilIdle()
        assertFalse("Bot must stay off when no broker is connected", vm.profile.value.autoTradingEnabled)
        assertTrue(vm.actionBanner.value?.contains("MT4/MT5", ignoreCase = true) == true)

        // 2. Link MT5 Broker Server + ID + Encrypted Token in guest (no-login) mode
        guestStore.addBroker(
            BrokerAccount(
                brokerName = "Exness",
                platformType = "MT5",
                accountMode = "DEMO",
                serverName = "Exness-MT5Trial",
                accountLogin = "9012345",
                encryptedCredential = "enc_test_token",
                connectionStatus = "PENDING_BRIDGE",
                autoTradeActive = true
            )
        )
        advanceUntilIdle()
        assertEquals(1, vm.brokers.value.size)

        // 3. Start Auto Bot -> arms bot, scans all 5 instruments, updates nextScanAtMs, publishes signal with timestamp, logs activity
        val beforeScanMs = System.currentTimeMillis()
        vm.startAutoBot()
        advanceUntilIdle()
        assertTrue("Auto Bot must be enabled after startAutoBot()", vm.profile.value.autoTradingEnabled)
        assertFalse(vm.profile.value.emergencyStopped)
        assertTrue("Next scan countdown target should be set ahead of current time", vm.nextScanAtMs.value > beforeScanMs)

        val scanLogs = vm.executionLogs.value.filter { it.eventType == "SCAN" }
        assertTrue("Bot must append SCAN log entries when started", scanLogs.isNotEmpty())
        assertTrue("Bot must auto-publish detected high-confluence signals", vm.signals.value.isNotEmpty())
        vm.signals.value.forEach { sig ->
            assertNotNull("Every published signal must have createdAt timestamp", sig.createdAt)
        }

        // 4. Stop Bot -> halts automation and logs EMERGENCY_STOP
        vm.stopAutoBot()
        advanceUntilIdle()
        assertFalse("Auto Bot must turn off after stopAutoBot()", vm.profile.value.autoTradingEnabled)
        assertTrue("Emergency stop lock must be set on stopAutoBot()", vm.profile.value.emergencyStopped)
        assertTrue(vm.executionLogs.value.any { it.eventType == "EMERGENCY_STOP" })
    }
}
