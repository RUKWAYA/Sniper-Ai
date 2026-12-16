package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.broker.BrokerLogoStyle
import com.example.domain.engine.TechnicalIndicatorsEngine
import com.example.domain.model.Candle
import com.example.domain.model.GeneratedSignalCandidate
import com.example.domain.model.Instrument
import com.example.domain.model.SignalStrength
import com.example.ui.theme.*
import kotlin.math.max
import kotlin.math.min

/**
 * Custom crisp vector brand logos for all 6 recommended partner brokers.
 */
@Composable
fun BrokerLogoBadge(
    style: BrokerLogoStyle,
    modifier: Modifier = Modifier
) {
    val bgColor = when (style) {
        BrokerLogoStyle.XM -> Color(0xFF1A0A0D)
        BrokerLogoStyle.EXNESS -> Color(0xFF141106)
        BrokerLogoStyle.WELTRADE -> Color(0xFF071B24)
        BrokerLogoStyle.HEADWAY -> Color(0xFF0A1429)
        BrokerLogoStyle.FBS -> Color(0xFF081F12)
        BrokerLogoStyle.DERIV -> Color(0xFF220A0E)
    }
    val borderColor = when (style) {
        BrokerLogoStyle.XM -> Color(0xFFD92638)
        BrokerLogoStyle.EXNESS -> Color(0xFFFFD000)
        BrokerLogoStyle.WELTRADE -> Color(0xFF06B6D4)
        BrokerLogoStyle.HEADWAY -> Color(0xFF3B82F6)
        BrokerLogoStyle.FBS -> Color(0xFF22C55E)
        BrokerLogoStyle.DERIV -> Color(0xFFFF444F)
    }

    Box(
        modifier = modifier
            .size(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(1.2.dp, borderColor.copy(alpha = 0.65f), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(30.dp)) {
            val w = size.width
            val h = size.height
            when (style) {
                BrokerLogoStyle.XM -> {
                    // Crimson X chevron + M peak
                    val stroke = Stroke(width = w * 0.14f, cap = StrokeCap.Round)
                    drawLine(Color(0xFFEF233C), Offset(w * 0.15f, h * 0.2f), Offset(w * 0.52f, h * 0.8f), strokeWidth = w * 0.13f, cap = StrokeCap.Round)
                    drawLine(Color(0xFFFFFFFF), Offset(w * 0.52f, h * 0.2f), Offset(w * 0.15f, h * 0.8f), strokeWidth = w * 0.13f, cap = StrokeCap.Round)
                    val path = Path().apply {
                        moveTo(w * 0.56f, h * 0.78f)
                        lineTo(w * 0.66f, h * 0.24f)
                        lineTo(w * 0.78f, h * 0.54f)
                        lineTo(w * 0.90f, h * 0.24f)
                        lineTo(w * 0.92f, h * 0.78f)
                    }
                    drawPath(path, color = Color(0xFFEF233C), style = stroke)
                }
                BrokerLogoStyle.EXNESS -> {
                    // Geometric gold Exness E / chevron
                    val gold = Color(0xFFFFD000)
                    drawRoundRect(
                        color = gold.copy(alpha = 0.22f),
                        topLeft = Offset(w * 0.1f, h * 0.1f),
                        size = Size(w * 0.8f, h * 0.8f),
                        cornerRadius = CornerRadius(w * 0.18f, w * 0.18f)
                    )
                    val path = Path().apply {
                        moveTo(w * 0.75f, h * 0.26f)
                        lineTo(w * 0.30f, h * 0.26f)
                        lineTo(w * 0.30f, h * 0.74f)
                        lineTo(w * 0.75f, h * 0.74f)
                        moveTo(w * 0.30f, h * 0.50f)
                        lineTo(w * 0.68f, h * 0.50f)
                    }
                    drawPath(path, gold, style = Stroke(width = w * 0.13f, cap = StrokeCap.Round))
                }
                BrokerLogoStyle.WELTRADE -> {
                    // Cyan wave orb W
                    drawCircle(
                        brush = Brush.linearGradient(listOf(Color(0xFF06B6D4), Color(0xFF0EA5E9))),
                        radius = w * 0.44f,
                        center = Offset(w * 0.5f, h * 0.5f),
                        style = Stroke(width = w * 0.09f)
                    )
                    val wPath = Path().apply {
                        moveTo(w * 0.22f, h * 0.34f)
                        lineTo(w * 0.36f, h * 0.68f)
                        lineTo(w * 0.50f, h * 0.42f)
                        lineTo(w * 0.64f, h * 0.68f)
                        lineTo(w * 0.78f, h * 0.34f)
                    }
                    drawPath(wPath, Color(0xFF38BDF8), style = Stroke(width = w * 0.11f, cap = StrokeCap.Round))
                }
                BrokerLogoStyle.HEADWAY -> {
                    // Cobalt upward trajectory arrow
                    val arrow = Path().apply {
                        moveTo(w * 0.18f, h * 0.76f)
                        lineTo(w * 0.48f, h * 0.46f)
                        lineTo(w * 0.62f, h * 0.58f)
                        lineTo(w * 0.84f, h * 0.24f)
                    }
                    drawPath(arrow, Color(0xFF60A5FA), style = Stroke(width = w * 0.13f, cap = StrokeCap.Round))
                    drawCircle(Color(0xFF10B981), radius = w * 0.11f, center = Offset(w * 0.84f, h * 0.24f))
                }
                BrokerLogoStyle.FBS -> {
                    // Green FBS diamond shield
                    val diamond = Path().apply {
                        moveTo(w * 0.50f, h * 0.10f)
                        lineTo(w * 0.90f, h * 0.50f)
                        lineTo(w * 0.50f, h * 0.90f)
                        lineTo(w * 0.10f, h * 0.50f)
                        close()
                    }
                    drawPath(diamond, Color(0xFF22C55E), style = Stroke(width = w * 0.11f))
                    drawLine(Color(0xFF4ADE80), Offset(w * 0.32f, h * 0.50f), Offset(w * 0.68f, h * 0.50f), strokeWidth = w * 0.12f, cap = StrokeCap.Round)
                    drawLine(Color(0xFF4ADE80), Offset(w * 0.50f, h * 0.32f), Offset(w * 0.50f, h * 0.68f), strokeWidth = w * 0.12f, cap = StrokeCap.Round)
                }
                BrokerLogoStyle.DERIV -> {
                    // Deriv coral angular D mark
                    val dPath = Path().apply {
                        moveTo(w * 0.28f, h * 0.20f)
                        lineTo(w * 0.64f, h * 0.20f)
                        lineTo(w * 0.82f, h * 0.50f)
                        lineTo(w * 0.64f, h * 0.80f)
                        lineTo(w * 0.28f, h * 0.80f)
                        close()
                    }
                    drawPath(dPath, Color(0xFFFF444F), style = Stroke(width = w * 0.13f, cap = StrokeCap.Round))
                    drawCircle(Color(0xFFFFFFFF), radius = w * 0.09f, center = Offset(w * 0.48f, h * 0.50f))
                }
            }
        }
    }
}

@Composable
fun ConfluenceScoreGauge(
    buyScore: Int,
    sellScore: Int,
    strength: SignalStrength,
    modifier: Modifier = Modifier
) {
    val dominantScore = max(buyScore, sellScore)
    val accent = when (strength) {
        SignalStrength.STRONG_BUY, SignalStrength.BUY -> BullEmerald
        SignalStrength.STRONG_SELL, SignalStrength.SELL -> BearCrimson
        SignalStrength.WAIT -> NeutralAmber
    }

    Box(
        modifier = modifier.size(110.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeW = 10.dp.toPx()
            drawArc(
                color = ObsidianBorder,
                startAngle = 140f,
                sweepAngle = 260f,
                useCenter = false,
                style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )
            drawArc(
                color = accent,
                startAngle = 140f,
                sweepAngle = 260f * (dominantScore.coerceIn(0, 100) / 100f),
                useCenter = false,
                style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$dominantScore",
                style = MonoPriceLarge.copy(fontSize = 24.sp),
                color = accent,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = strength.label,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }
    }
}

@Composable
fun CandlestickChartCanvas(
    candles: List<Candle>,
    instrument: Instrument,
    signalCandidate: GeneratedSignalCandidate?,
    showEmaOverlays: Boolean,
    modifier: Modifier = Modifier
) {
    val visible = candles.takeLast(56)
    if (visible.size < 5) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(260.dp)
                .background(ObsidianSurface, RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text("Awaiting live candles...", color = TextSecondary)
        }
        return
    }

    val ema20Full = TechnicalIndicatorsEngine.calculateEmaSeries(candles.map { it.close }, 20)
    val ema50Full = TechnicalIndicatorsEngine.calculateEmaSeries(candles.map { it.close }, 50)
    val ema20 = ema20Full.takeLast(visible.size)
    val ema50 = ema50Full.takeLast(visible.size)

    var minPrice = visible.minOf { it.low }
    var maxPrice = visible.maxOf { it.high }
    if (signalCandidate != null && signalCandidate.instrument == instrument) {
        minPrice = min(minPrice, min(signalCandidate.stopLoss, signalCandidate.takeProfit1))
        maxPrice = max(maxPrice, max(signalCandidate.stopLoss, signalCandidate.takeProfit2))
    }
    val padding = (maxPrice - minPrice).coerceAtLeast(instrument.pipSize * 4.0) * 0.08
    val chartLow = minPrice - padding
    val chartHigh = maxPrice + padding
    val range = (chartHigh - chartLow).coerceAtLeast(1e-9)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(280.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(ObsidianSurface)
            .border(1.dp, ObsidianBorder, RoundedCornerShape(16.dp))
            .padding(12.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            fun yFor(price: Double): Float = ((chartHigh - price) / range * h).toFloat()

            // Horizontal telemetry grid
            for (i in 1..4) {
                val y = h * (i / 5f)
                drawLine(
                    color = ObsidianBorder.copy(alpha = 0.55f),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            // Signal SL / Entry / TP overlays if present
            if (signalCandidate != null && signalCandidate.instrument == instrument) {
                val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                val entryY = yFor(signalCandidate.entryPrice)
                val slY = yFor(signalCandidate.stopLoss)
                val tp1Y = yFor(signalCandidate.takeProfit1)

                drawLine(GoldChampagne, Offset(0f, entryY), Offset(w, entryY), strokeWidth = 1.4.dp.toPx(), pathEffect = dash)
                drawLine(BearCrimson, Offset(0f, slY), Offset(w, slY), strokeWidth = 1.4.dp.toPx(), pathEffect = dash)
                drawLine(BullEmerald, Offset(0f, tp1Y), Offset(w, tp1Y), strokeWidth = 1.4.dp.toPx(), pathEffect = dash)
            }

            // Candlesticks
            val step = w / visible.size.toFloat()
            val bodyW = (step * 0.62f).coerceAtLeast(3f)
            visible.forEachIndexed { idx, c ->
                val cx = idx * step + step / 2f
                val isBull = c.close >= c.open
                val col = if (isBull) BullEmerald else BearCrimson
                val yHigh = yFor(c.high)
                val yLow = yFor(c.low)
                val yOpen = yFor(c.open)
                val yClose = yFor(c.close)

                drawLine(col, Offset(cx, yHigh), Offset(cx, yLow), strokeWidth = 1.3.dp.toPx())
                val top = min(yOpen, yClose)
                val bodyH = max(2f, kotlin.math.abs(yClose - yOpen))
                drawRect(
                    color = col,
                    topLeft = Offset(cx - bodyW / 2f, top),
                    size = Size(bodyW, bodyH)
                )
            }

            // EMA 20 & EMA 50 Curves
            if (showEmaOverlays && ema20.size == visible.size) {
                val p20 = Path()
                val p50 = Path()
                visible.indices.forEach { idx ->
                    val x = idx * step + step / 2f
                    val y20 = yFor(ema20[idx])
                    val y50 = yFor(ema50[idx])
                    if (idx == 0) {
                        p20.moveTo(x, y20)
                        p50.moveTo(x, y50)
                    } else {
                        p20.lineTo(x, y20)
                        p50.lineTo(x, y50)
                    }
                }
                drawPath(p20, GoldChampagne, style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round))
                drawPath(p50, CyanTelemetry, style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round))
            }
        }

        // Corner price bounds overlay
        Column(
            modifier = Modifier.align(Alignment.TopEnd),
            horizontalAlignment = Alignment.End
        ) {
            Text(
                text = instrument.formatPrice(chartHigh),
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }
        Column(
            modifier = Modifier.align(Alignment.BottomEnd),
            horizontalAlignment = Alignment.End
        ) {
            Text(
                text = instrument.formatPrice(chartLow),
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }
    }
}
