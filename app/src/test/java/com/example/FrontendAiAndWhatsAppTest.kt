package com.example

import com.example.data.ai.GeminiTradingAdvisor
import com.example.data.local.GuestLocalStore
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FrontendAiAndWhatsAppTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun frontendAiAdvisorSynthesizesMarketInsightOfflineWithoutFirebase() = runTest(testDispatcher) {
        val advisor = GeminiTradingAdvisor()
        val instrument = Instrument.XAU_USD
        val quote = MarketQuote(
            instrument = instrument,
            bid = 2942.50,
            ask = 2942.80,
            lastPrice = 2942.65,
            spreadPips = 1.5,
            changePercent24h = 0.85,
            sessionName = "New York",
            providerName = "TwelveData",
            timestampMs = System.currentTimeMillis()
        )

        val layerAnalysis = LayerAnalysisResult(
            trendDirection = "BULLISH",
            trendStrengthAdx = 34.5,
            emaSmaAligned = true,
            marketStructureSummary = "Higher Highs and Higher Lows",
            bosDetected = true,
            chochDetected = true,
            liquiditySweep = true,
            supportZone = 2938.00,
            resistanceZone = 2955.00,
            momentumSummary = "Strong upside momentum",
            divergenceDetected = null,
            entryConfirmed = true,
            entryNotes = "M15 demand zone bounce",
            volatilityRegime = "NORMAL",
            isSafeToTrade = true,
            riskWarnings = emptyList()
        )

        val tfMap = Timeframe.entries.associateWith { tf ->
            TimeframeAnalysis(
                timeframe = tf,
                candles = emptyList(),
                indicators = listOf(
                    IndicatorResult(
                        name = "RSI",
                        category = "Oscillators & Trend",
                        currentValue = 62.4,
                        formattedValue = "62.4",
                        previousValue = 58.1,
                        formattedPrevValue = "58.1",
                        action = TradeAction.BUY,
                        movement = MovementDirection.UP,
                        detail = "Bullish momentum"
                    )
                ),
                buyCount = 14,
                sellCount = 2,
                neutralCount = 0,
                overallAction = TradeAction.BUY,
                layerAnalysis = layerAnalysis
            )
        }

        val snapshot = MultiTimeframeSnapshot(
            instrument = instrument,
            quote = quote,
            timeframeAnalyses = tfMap,
            buyScore = 88,
            sellScore = 12,
            signalStrength = SignalStrength.STRONG_BUY,
            generatedSignalCandidate = GeneratedSignalCandidate(
                instrument = instrument,
                direction = TradeAction.BUY,
                entryPrice = 2942.65,
                entryZoneLow = 2941.50,
                entryZoneHigh = 2943.00,
                stopLoss = 2936.50,
                takeProfit1 = 2950.00,
                takeProfit2 = 2958.00,
                takeProfit3 = 2965.00,
                riskRewardRatio = 2.4,
                confidenceScore = 88,
                h4Trend = "BULLISH",
                d1Trend = "BULLISH",
                h1Trend = "BULLISH",
                m15Confirmation = "CHOCH_CONFIRMED",
                indicatorAgreement = "14/16",
                structureExplanation = "SMC Demand Block Bounce",
                primaryTimeframe = Timeframe.H1
            ),
            lastScanTimestampMs = System.currentTimeMillis()
        )

        val result = advisor.analyzeSnapshot(snapshot)
        assertTrue("Analysis should succeed on-device in frontend Kotlin code", result.isSuccess)

        val insight = result.getOrThrow()
        assertNotNull(insight)
        assertTrue("Bias summary must be populated", insight.biasSummary.isNotBlank())
        assertTrue("Structure catalyst must mention liquidity or structure", insight.structureCatalyst.isNotBlank())
        assertTrue("Key levels note must have demand/supply levels", insight.keyLevelsNote.contains("Demand"))
        assertTrue("Risk caution must contain spread and risk guidance", insight.riskCaution.contains("Spread"))
        assertTrue("Insight timestamp must be valid", insight.generatedAtMs > 0L)
    }

    @Test
    fun guestLocalStoreAndViewModelPersistAndExposeWhatsAppNumber() = runTest(testDispatcher) {
        val guestStore = GuestLocalStore(context = null)
        val vm = SniperViewModel(
            repository = null,
            currentUserId = null,
            guestStore = guestStore,
            autoStartLoop = false
        )
        advanceUntilIdle()

        // Initial default number check
        assertTrue("WhatsApp number should be initialized", vm.whatsAppNumber.value.isNotBlank())

        // Update WhatsApp phone number
        val customNumber = "+255712345678"
        vm.updateWhatsAppNumber(customNumber)
        advanceUntilIdle()

        assertEquals("WhatsApp number must update in ViewModel", customNumber, vm.whatsAppNumber.value)
        assertEquals("WhatsApp number must update in GuestStore", customNumber, guestStore.whatsAppNumber.value)
        assertTrue(vm.actionBanner.value?.contains(customNumber) == true)
    }
}
