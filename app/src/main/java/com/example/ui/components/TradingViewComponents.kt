package com.example.ui.components

import android.annotation.SuppressLint
import android.view.ViewGroup
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.domain.model.Instrument
import com.example.domain.model.Timeframe
import com.example.domain.model.tradingViewInterval
import com.example.domain.model.tradingViewSymbol
import com.example.ui.theme.*

/**
 * Embedded TradingView Ticker Tape Market Tracker widget.
 * Displays live institutional quotes, percentage changes, and price feeds
 * across XAU/USD, BTC/USD, GBP/USD, EUR/USD, and USD/JPY.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun TradingViewMarketTrackerWidget(
    modifier: Modifier = Modifier
) {
    val htmlContent = remember { buildTradingViewMarketTapeHtml() }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(72.dp)
            .clip(RoundedCornerShape(12.dp))
            .testTag("tradingview_market_tracker"),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, ObsidianBorder)
    ) {
        AndroidView(
            factory = { context ->
                WebView(context).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.loadWithOverviewMode = true
                    settings.useWideViewPort = true
                    settings.cacheMode = WebSettings.LOAD_DEFAULT
                    webViewClient = WebViewClient()
                    setBackgroundColor(0xFF080B11.toInt())
                    loadDataWithBaseURL("https://s3.tradingview.com", htmlContent, "text/html", "UTF-8", null)
                }
            },
            update = { webView ->
                webView.loadDataWithBaseURL("https://s3.tradingview.com", htmlContent, "text/html", "UTF-8", null)
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}

/**
 * Interactive TradingView Advanced Real-Time Chart widget.
 * Features institutional candlestick charts, multi-timeframe switching,
 * crosshairs, Fibonacci & SMC drawing tools, and real-time cloud data.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun TradingViewChartWidget(
    instrument: Instrument,
    timeframe: Timeframe,
    modifier: Modifier = Modifier
) {
    val symbol = remember(instrument) { instrument.tradingViewSymbol() }
    val interval = remember(timeframe) { timeframe.tradingViewInterval() }
    val htmlContent = remember(symbol, interval) { buildTradingViewChartHtml(symbol, interval) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(440.dp)
            .clip(RoundedCornerShape(16.dp))
            .testTag("tradingview_chart_widget"),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, ObsidianBorder)
    ) {
        AndroidView(
            factory = { context ->
                WebView(context).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.loadWithOverviewMode = true
                    settings.useWideViewPort = true
                    settings.cacheMode = WebSettings.LOAD_DEFAULT
                    webViewClient = WebViewClient()
                    setBackgroundColor(0xFF080B11.toInt())
                    loadDataWithBaseURL("https://s3.tradingview.com", htmlContent, "text/html", "UTF-8", null)
                }
            },
            update = { webView ->
                webView.loadDataWithBaseURL("https://s3.tradingview.com", htmlContent, "text/html", "UTF-8", null)
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}

/**
 * HTML payload embedding TradingView's embed-widget-ticker-tape for market tracking.
 */
fun buildTradingViewMarketTapeHtml(): String = """
<!DOCTYPE html>
<html>
<head>
    <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
    <style>
        body, html {
            margin: 0;
            padding: 0;
            width: 100%;
            height: 100%;
            background-color: #080B11;
            overflow: hidden;
        }
        .tradingview-widget-container {
            width: 100%;
            height: 100%;
        }
    </style>
</head>
<body>
    <div class="tradingview-widget-container">
        <div class="tradingview-widget-container__widget"></div>
        <script type="text/javascript" src="https://s3.tradingview.com/external-embedding/embed-widget-ticker-tape.js" async>
        {
            "symbols": [
                {"proName": "OANDA:XAUUSD", "title": "XAU/USD Gold"},
                {"proName": "BINANCE:BTCUSDT", "title": "BTC/USD Bitcoin"},
                {"proName": "FX:GBPUSD", "title": "GBP/USD"},
                {"proName": "FX:EURUSD", "title": "EUR/USD"},
                {"proName": "FX:USDJPY", "title": "USD/JPY"}
            ],
            "showSymbolLogo": true,
            "isTransparent": false,
            "displayMode": "adaptive",
            "colorTheme": "dark",
            "locale": "en"
        }
        </script>
    </div>
</body>
</html>
""".trimIndent()

/**
 * HTML payload embedding TradingView's Advanced Real-Time Chart widget.
 */
fun buildTradingViewChartHtml(symbol: String, interval: String): String = """
<!DOCTYPE html>
<html>
<head>
    <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
    <style>
        body, html {
            margin: 0;
            padding: 0;
            width: 100%;
            height: 100%;
            background-color: #080B11;
            overflow: hidden;
        }
        #tv_chart_container {
            width: 100%;
            height: 100%;
        }
    </style>
</head>
<body>
    <div id="tv_chart_container"></div>
    <script type="text/javascript" src="https://s3.tradingview.com/tv.js"></script>
    <script type="text/javascript">
        new TradingView.widget({
            "autosize": true,
            "symbol": "$symbol",
            "interval": "$interval",
            "timezone": "Etc/UTC",
            "theme": "dark",
            "style": "1",
            "locale": "en",
            "toolbar_bg": "#080B11",
            "enable_publishing": false,
            "allow_symbol_change": true,
            "hide_side_toolbar": false,
            "save_image": false,
            "backgroundColor": "#080B11",
            "gridColor": "rgba(255, 255, 255, 0.05)",
            "container_id": "tv_chart_container"
        });
    </script>
</body>
</html>
""".trimIndent()
