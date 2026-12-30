package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.firebase.InstrumentTrailingConfig
import com.example.data.firebase.TradeRecord
import com.example.data.local.GuestLocalStore
import com.example.data.market.MarketDataService
import com.example.domain.engine.StrategyAndScoringEngine
import com.example.domain.engine.TrailingStopEngine
import com.example.domain.model.*
import com.example.ui.SniperViewModel
import com.example.ui.components.buildTradingViewChartHtml
import com.example.ui.components.buildTradingViewMarketTapeHtml
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SmcFiboRobolectricQaTest {

    @Test
    fun qaAppNameAndNavigationDoNotContainTerminalOr16Indicators() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Sniper AI", appName)

        // Verify all bottom bar destinations
        SniperDestination.entries.forEach { dest ->
            assertFalse(
                "Destination title '${dest.title}' must not contain 'Terminal'",
                dest.title.contains("Terminal", ignoreCase = true)
            )
            assertFalse(
                "Destination shortLabel '${dest.shortLabel}' must not contain 'Terminal'",
                dest.shortLabel.contains("Terminal", ignoreCase = true)
            )
            assertFalse(
                "Destination title '${dest.title}' must not contain '16'",
                dest.title.contains("16", ignoreCase = true)
            )
            assertFalse(
                "Destination shortLabel '${dest.shortLabel}' must not contain '16'",
                dest.shortLabel.contains("16", ignoreCase = true)
            )
        }

        // Verify Dashboard tab label
        assertEquals("Dashboard", SniperDestination.DASHBOARD.title)
        assertEquals("Dashboard", SniperDestination.DASHBOARD.shortLabel)

        // Verify Technical Analysis destination is branded with SMC & Fibo
        assertEquals("SMC & Fibonacci", SniperDestination.TECHNICAL_ANALYSIS.title)
        assertEquals("SMC & Fibo", SniperDestination.TECHNICAL_ANALYSIS.shortLabel)

        // Verify Auto Trading is removed
        assertFalse(
            "Auto Trading destination must be removed from SniperDestination",
            SniperDestination.entries.any { it.name.contains("AUTO", ignoreCase = true) || it.title.contains("Auto", ignoreCase = true) }
        )
    }

    @Test
    fun qaSmcBuyOrderBlockAndFibonacciGoldenPocketConfluenceDetection() {
        // Construct a realistic SMC setup:
        // 1. Initial swing low and upward impulse
        // 2. Downward pullback (Order Block formation) retracing to the 61.8% Golden Pocket
        // 3. Demand reaction candle closing upward
        val basePrice = 2700.0
        val impulseHigh = 2750.0
        val impulseLow = 2700.0
        val rangeSpan = impulseHigh - impulseLow // 50.0
        val fib618 = impulseHigh - rangeSpan * 0.618 // 2719.10

        val candles = mutableListOf<Candle>()
        var ts = 1_765_000_000_000L

        // Generate prior candles leading up to impulse high
        for (i in 0 until 40) {
            val progress = i / 40.0
            val p = impulseLow + (rangeSpan * progress)
            candles += Candle(
                timestampMs = ts + i * 60_000L,
                open = p - 0.5,
                high = p + 1.0,
                low = p - 0.8,
                close = p + 0.3,
                volume = 1000.0
            )
        }

        // Retracement into the 0.618 Golden Pocket & creation of an SMC Order Block
        // Last 12 candles: bearish pullback candle (close < open)
        val obCandle = Candle(
            timestampMs = ts + 41 * 60_000L,
            open = fib618 + 2.0,
            high = fib618 + 2.5,
            low = fib618 - 0.5,
            close = fib618 - 0.2, // Bearish order block candle
            volume = 1500.0
        )
        candles += obCandle

        // Confirmation candle bouncing from Golden Pocket demand
        val confirmCandle = Candle(
            timestampMs = ts + 42 * 60_000L,
            open = fib618 - 0.2,
            high = fib618 + 4.0,
            low = fib618 - 0.4,
            close = fib618 + 3.5, // Bullish demand expansion
            volume = 2000.0
        )
        candles += confirmCandle

        val quote = MarketQuote(
            instrument = Instrument.XAU_USD,
            bid = confirmCandle.close,
            ask = confirmCandle.close + 0.30,
            lastPrice = confirmCandle.close,
            spreadPips = 3.0,
            changePercent24h = 1.1,
            sessionName = "London",
            providerName = "QATest",
            timestampMs = System.currentTimeMillis()
        )

        val analysis = StrategyAndScoringEngine.analyzeTimeframe(
            instrument = Instrument.XAU_USD,
            timeframe = Timeframe.M15,
            candles = candles,
            quote = quote,
            maxSpreadPips = 35.0
        )

        val layer = analysis.layerAnalysis
        assertNotNull("Layer analysis must be populated", layer)

        // Check entry notes contains SMC + Fibo confluence
        val hasSmcFiboConfluence = layer.entryNotes.contains("SMC", ignoreCase = true) &&
                layer.entryNotes.contains("Fibonacci", ignoreCase = true)
        assertTrue(
            "Expected entryNotes to mention SMC and Fibonacci confluence (actual: '${layer.entryNotes}')",
            hasSmcFiboConfluence
        )
    }

    @Test
    fun qaSmcSellOrderBlockAndFibonacciGoldenPocketConfluenceDetection() {
        // Construct a realistic bearish SMC setup:
        // 1. Initial swing high and downward impulse
        // 2. Upward pullback (Order Block formation) retracing to the 61.8% Golden Pocket
        // 3. Supply reaction candle closing downward
        val impulseHigh = 2800.0
        val impulseLow = 2720.0
        val rangeSpan = impulseHigh - impulseLow // 80.0
        val fib618Bear = impulseLow + rangeSpan * 0.618 // 2769.44

        val candles = mutableListOf<Candle>()
        var ts = 1_765_000_000_000L

        // Generate prior candles leading down to impulse low
        for (i in 0 until 40) {
            val progress = i / 40.0
            val p = impulseHigh - (rangeSpan * progress)
            candles += Candle(
                timestampMs = ts + i * 60_000L,
                open = p + 0.5,
                high = p + 0.8,
                low = p - 1.0,
                close = p - 0.3,
                volume = 1000.0
            )
        }

        // Retracement into the 0.618 Golden Pocket & creation of a bearish SMC Order Block
        // Bullish candle into supply (close > open)
        val obCandle = Candle(
            timestampMs = ts + 41 * 60_000L,
            open = fib618Bear - 2.0,
            high = fib618Bear + 0.5,
            low = fib618Bear - 2.2,
            close = fib618Bear + 0.2, // Bullish candle into supply block
            volume = 1500.0
        )
        candles += obCandle

        // Confirmation candle rejecting supply downward
        val confirmCandle = Candle(
            timestampMs = ts + 42 * 60_000L,
            open = fib618Bear + 0.2,
            high = fib618Bear + 0.4,
            low = fib618Bear - 4.0,
            close = fib618Bear - 3.5, // Bearish rejection expansion
            volume = 2000.0
        )
        candles += confirmCandle

        val quote = MarketQuote(
            instrument = Instrument.XAU_USD,
            bid = confirmCandle.close,
            ask = confirmCandle.close + 0.30,
            lastPrice = confirmCandle.close,
            spreadPips = 3.0,
            changePercent24h = -1.1,
            sessionName = "New York",
            providerName = "QATest",
            timestampMs = System.currentTimeMillis()
        )

        val analysis = StrategyAndScoringEngine.analyzeTimeframe(
            instrument = Instrument.XAU_USD,
            timeframe = Timeframe.M15,
            candles = candles,
            quote = quote,
            maxSpreadPips = 35.0
        )

        val layer = analysis.layerAnalysis
        assertNotNull("Layer analysis must be populated", layer)
        assertTrue(
            "Expected entryNotes to mention SMC and Fibonacci confluence (actual: '${layer.entryNotes}')",
            layer.entryNotes.contains("SMC", ignoreCase = true) && layer.entryNotes.contains("Fibonacci", ignoreCase = true)
        )
    }

    @Test
    fun qaMarketDataServiceGeneratesDeterministicOfflineBundlesForAllInstruments() = runBlocking {
        val service = MarketDataService()

        Instrument.entries.forEach { inst ->
            val result = service.fetchInstrumentBundle(inst)
            assertTrue("fetchInstrumentBundle for ${inst.symbol} should succeed (live or fallback)", result.isSuccess)
            val bundle = result.getOrThrow()
            assertNotNull("Quote must not be null for ${inst.symbol}", bundle.quote)
            assertTrue("Price must be > 0 for ${inst.symbol}", bundle.quote.lastPrice > 0.0)
            assertEquals("Must have 8 timeframes for ${inst.symbol}", 8, bundle.candlesByTimeframe.size)

            Timeframe.entries.forEach { tf ->
                val candles = bundle.candlesByTimeframe[tf]
                assertNotNull("Candles for ${inst.symbol} ${tf.code} must exist", candles)
                assertTrue("Candles for ${inst.symbol} ${tf.code} must not be empty", candles!!.isNotEmpty())
            }
        }
    }

    @Test
    fun qaTrailingStopEngineGuaranteesRiskFreeBreakEvenAndLocksProfits() {
        // Verify XAU/USD trailing configuration
        val config = InstrumentTrailingConfig.defaultsFor(Instrument.XAU_USD, "qa_user")
        val entryPrice = 2700.00
        val initialSl = 2690.00 // 100 pips risk
        val trade = TradeRecord(
            id = "qa_trade_1",
            instrument = "XAU/USD",
            direction = "BUY",
            entryPrice = entryPrice,
            stopLoss = initialSl,
            takeProfit = 2730.00,
            outcome = "OPEN"
        )

        // 1. Price below break-even trigger (+20 pips -> 2702.00) -> No trailing action
        val earlyQuote = MarketQuote(Instrument.XAU_USD, 2702.00, 2702.30, 2702.00, 3.0, 0.2, "LDN", "QA", 1000L)
        assertNull(TrailingStopEngine.evaluate(trade, earlyQuote, config))

        // 2. Price hits break-even trigger (+40 pips -> 2704.00) -> Moves SL above entry
        val beQuote = MarketQuote(Instrument.XAU_USD, 2704.00, 2704.30, 2704.00, 3.0, 0.4, "LDN", "QA", 1000L)
        val beStep = TrailingStopEngine.evaluate(trade, beQuote, config)
        assertNotNull("Break-even should trigger at +40 pips", beStep)
        assertTrue("New SL must be at least entry + profitLockOffset", beStep!!.newStopLoss >= entryPrice)

        // 3. Price runs up further (+120 pips -> 2712.00) -> Step trailing locks even more profit
        val armedTrade = trade.copy(stopLoss = beStep.newStopLoss)
        val stepQuote = MarketQuote(Instrument.XAU_USD, 2712.00, 2712.30, 2712.00, 3.0, 1.2, "LDN", "QA", 1000L)
        val stepResult = TrailingStopEngine.evaluate(armedTrade, stepQuote, config)
        assertNotNull("Step trailing must activate on strong expansion", stepResult)
        assertTrue("Step trailing must tighten SL further", stepResult!!.newStopLoss > armedTrade.stopLoss)

        // 4. Market pulls back -> Stop loss must NEVER widen
        val securedTrade = armedTrade.copy(stopLoss = stepResult.newStopLoss)
        val dipQuote = MarketQuote(Instrument.XAU_USD, 2706.00, 2706.30, 2706.00, 3.0, 0.6, "LDN", "QA", 1000L)
        val dipResult = TrailingStopEngine.evaluate(securedTrade, dipQuote, config)
        assertNull("Trailing stop must never widen on market pullbacks", dipResult)
    }

    @Test
    fun qaGuestStorePreservesDefaultWhatsAppConsultationContact() {
        val store = GuestLocalStore(context = null)
        assertEquals(
            "WhatsApp EA consultation contact must default to the official support line",
            "+255786659188",
            store.whatsAppNumber.value
        )
    }

    @Test
    fun qaTradingViewMarketTrackingAndChartApiIntegration() {
        // 1. Navigation Destination Branding
        assertEquals("TradingView Chart", SniperDestination.LIVE_CHART.title)
        assertEquals("TradingView", SniperDestination.LIVE_CHART.shortLabel)

        // 2. Instrument Symbol Mappings for TradingView
        assertEquals("OANDA:XAUUSD", Instrument.XAU_USD.tradingViewSymbol())
        assertEquals("BINANCE:BTCUSDT", Instrument.BTC_USD.tradingViewSymbol())
        assertEquals("FX:GBPUSD", Instrument.GBP_USD.tradingViewSymbol())
        assertEquals("FX:EURUSD", Instrument.EUR_USD.tradingViewSymbol())
        assertEquals("FX:USDJPY", Instrument.USD_JPY.tradingViewSymbol())

        // 3. Timeframe Interval Mappings for TradingView
        assertEquals("1", Timeframe.M1.tradingViewInterval())
        assertEquals("5", Timeframe.M5.tradingViewInterval())
        assertEquals("15", Timeframe.M15.tradingViewInterval())
        assertEquals("30", Timeframe.M30.tradingViewInterval())
        assertEquals("60", Timeframe.H1.tradingViewInterval())
        assertEquals("240", Timeframe.H4.tradingViewInterval())
        assertEquals("D", Timeframe.D1.tradingViewInterval())
        assertEquals("W", Timeframe.W1.tradingViewInterval())

        // 4. Market Tracker Ticker Tape Payload Verification
        val tapeHtml = buildTradingViewMarketTapeHtml()
        assertTrue("Must embed TradingView ticker tape widget JS", tapeHtml.contains("embed-widget-ticker-tape.js"))
        assertTrue("Must track OANDA:XAUUSD Gold", tapeHtml.contains("OANDA:XAUUSD"))
        assertTrue("Must track BINANCE:BTCUSDT Bitcoin", tapeHtml.contains("BINANCE:BTCUSDT"))
        assertTrue("Must track FX:EURUSD", tapeHtml.contains("FX:EURUSD"))
        assertTrue("Must use dark theme", tapeHtml.contains("\"colorTheme\": \"dark\""))

        // 5. Advanced Real-Time Chart Payload Verification
        val chartHtml = buildTradingViewChartHtml("OANDA:XAUUSD", "60")
        assertTrue("Must embed TradingView core script tv.js", chartHtml.contains("tv.js"))
        assertTrue("Must instantiate TradingView.widget", chartHtml.contains("TradingView.widget"))
        assertTrue("Must pass symbol", chartHtml.contains("\"symbol\": \"OANDA:XAUUSD\""))
        assertTrue("Must pass interval", chartHtml.contains("\"interval\": \"60\""))
        assertTrue("Must enable dark theme", chartHtml.contains("\"theme\": \"dark\""))
    }

    @Test
    fun qaLongScalpBuyNowAndShortScalpSellNowTrackingMarketFirstMovement() = runBlocking {
        val guestStore = GuestLocalStore(context = null)
        val vm = SniperViewModel(
            repository = null,
            currentUserId = null,
            guestStore = guestStore,
            autoStartLoop = false
        )

        // Initial guest store check: should have seeded scalp trades
        assertTrue("Trade history must contain initial trades", vm.trades.value.isNotEmpty())
        val initialScalp = vm.trades.value.firstOrNull { it.executionNote.contains("Long Scalp BUY NOW", ignoreCase = true) }
        assertNotNull("Must contain seeded Long Scalp BUY NOW trade", initialScalp)
        assertEquals("BUY", initialScalp!!.direction)
        assertEquals("M1", initialScalp.timeframe)
        assertTrue(initialScalp.executionNote.contains("first movement", ignoreCase = true))

        // 1. Execute Quick Long Scalp BUY NOW
        vm.executeQuickScalpTrade(Instrument.XAU_USD, "BUY")
        val latestBuy = vm.trades.value.first()
        assertEquals("XAU/USD", latestBuy.instrument)
        assertEquals("BUY", latestBuy.direction)
        assertEquals("SCALP_FAST", latestBuy.executionMode)
        assertEquals("M1", latestBuy.timeframe)
        assertTrue("Stop loss must be lower than entry on BUY scalp", latestBuy.stopLoss < latestBuy.entryPrice)
        assertTrue("Take profit must be higher than entry on BUY scalp", latestBuy.takeProfit > latestBuy.entryPrice)
        assertTrue("Execution note must record Long Scalp BUY NOW", latestBuy.executionNote.contains("Long Scalp BUY NOW"))
        assertTrue("Execution note must mention first movement", latestBuy.executionNote.contains("first movement"))

        // 2. Execute Quick Short Scalp SELL NOW
        vm.executeQuickScalpTrade(Instrument.BTC_USD, "SELL")
        val latestSell = vm.trades.value.first()
        assertEquals("BTC/USD", latestSell.instrument)
        assertEquals("SELL", latestSell.direction)
        assertEquals("SCALP_FAST", latestSell.executionMode)
        assertEquals("M1", latestSell.timeframe)
        assertTrue("Stop loss must be higher than entry on SELL scalp", latestSell.stopLoss > latestSell.entryPrice)
        assertTrue("Take profit must be lower than entry on SELL scalp", latestSell.takeProfit < latestSell.entryPrice)
        assertTrue("Execution note must record Short Scalp SELL NOW", latestSell.executionNote.contains("Short Scalp SELL NOW"))
        assertTrue("Execution note must mention first movement", latestSell.executionNote.contains("first movement"))

        // 3. Execution Logs must capture the SCALP events
        val scalpLogs = vm.executionLogs.value.filter { it.eventType == "SCALP" }
        assertTrue("Execution logs must capture SCALP entries", scalpLogs.isNotEmpty())
        assertTrue("Scalp log must record BUY NOW or SELL NOW", scalpLogs.any { it.message.contains("BUY NOW") || it.message.contains("SELL NOW") })
    }

    @Test
    fun qaOptionTradingRealAndDemoAccountExecutionAndSettlement() = runBlocking {
        // 1. Verify Destination exists
        val optionsDest = SniperDestination.OPTIONS_TRADING
        assertEquals("Options Trading", optionsDest.title)
        assertEquals("Options", optionsDest.shortLabel)
        assertEquals("nav_options", optionsDest.testTag)

        val guestStore = GuestLocalStore(context = null)
        val vm = SniperViewModel(
            repository = null,
            currentUserId = null,
            guestStore = guestStore,
            autoStartLoop = false
        )

        // 2. Default initial state
        assertEquals("DEMO", vm.optionsAccountMode.value)
        assertEquals(10_000.0, vm.demoOptionsBalance.value, 0.01)
        assertEquals(1_250.0, vm.realOptionsBalance.value, 0.01)
        assertTrue("Should have initial demo contracts", vm.optionsContracts.value.isNotEmpty())

        // 3. Switch to REAL and verify
        vm.setOptionsAccountMode("REAL")
        assertEquals("REAL", vm.optionsAccountMode.value)

        // 4. Place a REAL PUT option contract
        val initialRealBal = vm.realOptionsBalance.value
        vm.placeOptionContract(
            instrument = Instrument.BTC_USD,
            optionType = "PUT",
            expirySeconds = 30,
            investmentUsd = 100.0,
            mode = "REAL"
        )
        // Verify deduction
        assertEquals(initialRealBal - 100.0, vm.realOptionsBalance.value, 0.01)

        val placedReal = vm.optionsContracts.value.first()
        assertEquals(Instrument.BTC_USD, placedReal.instrument)
        assertEquals("PUT", placedReal.optionType)
        assertEquals("REAL", placedReal.mode)
        assertEquals(100.0, placedReal.investmentUsd, 0.01)
        assertEquals(90.0, placedReal.payoutPercent, 0.01)
        assertEquals("ACTIVE", placedReal.status)

        // 5. Switch back to DEMO and place CALL option
        vm.setOptionsAccountMode("DEMO")
        val initialDemoBal = vm.demoOptionsBalance.value
        vm.placeOptionContract(
            instrument = Instrument.XAU_USD,
            optionType = "CALL",
            expirySeconds = 60,
            investmentUsd = 200.0,
            mode = "DEMO"
        )
        assertEquals(initialDemoBal - 200.0, vm.demoOptionsBalance.value, 0.01)

        val placedDemo = vm.optionsContracts.value.first()
        assertEquals(Instrument.XAU_USD, placedDemo.instrument)
        assertEquals("CALL", placedDemo.optionType)
        assertEquals("DEMO", placedDemo.mode)
        assertEquals(200.0, placedDemo.investmentUsd, 0.01)
        assertEquals(88.0, placedDemo.payoutPercent, 0.01)
        assertEquals("ACTIVE", placedDemo.status)

        // 6. Test Demo Balance Reset
        vm.resetDemoOptionsBalance()
        assertEquals(10_000.0, vm.demoOptionsBalance.value, 0.01)

        // 7. Settlement check when time advances beyond expiry
        val futureTimeMs = System.currentTimeMillis() + 120_000L // 2 mins later
        vm.checkAndSettleOptions(nowMs = futureTimeMs)

        // Previously ACTIVE contracts should now be settled
        val remainingActive = vm.optionsContracts.value.filter { it.status == "ACTIVE" }
        assertEquals(0, remainingActive.size)

        val settledList = vm.optionsContracts.value.filter { it.status != "ACTIVE" }
        assertTrue("All contracts settled", settledList.isNotEmpty())
        assertTrue("Settled contracts have exit price", settledList.all { it.exitPrice != null })

        // 8. Verify option settlements are mirrored into trade records
        val optionTrades = vm.trades.value.filter { it.executionMode.startsWith("OPTIONS_") }
        assertTrue("Trade records must log option settlements", optionTrades.isNotEmpty())
    }
}

