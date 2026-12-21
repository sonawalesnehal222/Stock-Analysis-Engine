
package com.smartstock.analyzer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.smartstock.analyzer.data.StockHistory
import com.smartstock.analyzer.data.StockSearchResult
import com.smartstock.analyzer.data.YahooFinanceClient
import com.smartstock.analyzer.domain.analysis.StockAnalysis
import com.smartstock.analyzer.domain.analysis.StockAnalysisEngine
import com.smartstock.analyzer.domain.analysis.ResearchSignal
import com.smartstock.analyzer.domain.forcast.ForecastDirection
import com.smartstock.analyzer.domain.forcast.ThreeDayForecast
import com.smartstock.analyzer.domain.forcast.ThreeDayForecastEngine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.pow

class MainActivity : ComponentActivity() {

    private val financeClient = YahooFinanceClient()
    private val analysisEngine = StockAnalysisEngine()
    private val forecastEngine = ThreeDayForecastEngine()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {

            var query by remember { mutableStateOf("") }

            var suggestions by remember {
                mutableStateOf<List<StockSearchResult>>(emptyList())
            }

            var history by remember {
                mutableStateOf<StockHistory?>(null)
            }

            var analysis by remember {
                mutableStateOf<StockAnalysis?>(null)
            }

            var forecast by remember {
                mutableStateOf<ThreeDayForecast?>(null)
            }

            var status by remember {
                mutableStateOf("Enter a company name or NSE/BSE symbol.")
            }

            var loading by remember { mutableStateOf(false) }
            var loadingHistory by remember { mutableStateOf(false) }

            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFF62D6A5),
                    secondary = Color(0xFF8DB8FF),
                    background = Color(0xFF0B1220),
                    surface = Color(0xFF152238),
                    onSurface = Color(0xFFF2F5FA)
                )
            ) {

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {

                        item {
                            Text(
                                "SMART STOCK ANALYZER",
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.labelLarge
                            )

                            Text(
                                "Research before you invest",
                                style = MaterialTheme.typography.headlineMedium
                            )

                            Text(
                                "Indian equities · Long-term analysis",
                                color = Color.LightGray
                            )
                        }

                        item {
                            Card {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("Monthly investment budget")

                                    Text(
                                        "₹5,000",
                                        style = MaterialTheme.typography.headlineLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )

                                    Text(
                                        "You make all purchases manually.",
                                        color = Color.LightGray
                                    )
                                }
                            }
                        }

                        item {

                            Text(
                                "Find a stock",
                                style = MaterialTheme.typography.titleLarge
                            )

                            OutlinedTextField(
                                value = query,
                                onValueChange = {
                                    query = it
                                    suggestions = emptyList()
                                    history = null
                                    analysis = null
                                    forecast = null
                                },
                                modifier = Modifier.fillMaxWidth(),
                                label = {
                                    Text("Company name or symbol (e.g. TCS)")
                                },
                                singleLine = true
                            )

                            Button(
                                onClick = {

                                    loading = true
                                    status = "Searching Indian listings..."

                                    suggestions = emptyList()
                                    history = null
                                    analysis = null
                                    forecast = null

                                    lifecycleScope.launch {
                                        try {

                                            val found = withContext(
                                                Dispatchers.IO
                                            ) {
                                                financeClient.search(query)
                                            }

                                            suggestions = found

                                            status = if (found.isEmpty()) {
                                                "No NSE/BSE listing found."
                                            } else {
                                                "Select the correct listing."
                                            }

                                        } catch (e: Exception) {
                                            status = e.message
                                                ?: "Search failed."
                                        } finally {
                                            loading = false
                                        }
                                    }
                                },
                                enabled = !loading && query.isNotBlank(),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    if (loading) "Searching..."
                                    else "Search stock"
                                )
                            }
                        }

                        if (loading) {
                            item {
                                CircularProgressIndicator()
                            }
                        }

                        if (suggestions.isNotEmpty()) {

                            item {
                                Text(
                                    "Choose a listing",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }

                            items(suggestions) { stock ->

                                Card {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {

                                        Text(
                                            stock.name,
                                            style = MaterialTheme.typography.titleMedium
                                        )

                                        Text(
                                            "${stock.symbol} · ${stock.exchange}",
                                            color = Color.LightGray
                                        )

                                        Button(
                                            onClick = {

                                                loadingHistory = true
                                                status =
                                                    "Downloading five years of history..."

                                                history = null
                                                analysis = null
                                                forecast = null

                                                lifecycleScope.launch {
                                                    try {

                                                        val loaded = withContext(
                                                            Dispatchers.IO
                                                        ) {
                                                            financeClient.loadFiveYears(
                                                                stock
                                                            )
                                                        }

                                                        val computed = withContext(
                                                            Dispatchers.Default
                                                        ) {
                                                            analysisEngine.analyze(
                                                                stock.symbol,
                                                                loaded.candles
                                                            )
                                                        }

                                                        val computedForecast =
                                                            withContext(
                                                                Dispatchers.Default
                                                            ) {
                                                                forecastEngine.predict(
                                                                    loaded.candles
                                                                )
                                                            }

                                                        history = loaded
                                                        analysis = computed
                                                        forecast = computedForecast

                                                        status =
                                                            "Analysis completed. " +
                                                                    "${loaded.candles.size} sessions analysed."

                                                    } catch (e: Exception) {

                                                        status = e.message
                                                            ?: "Unable to load stock history."

                                                    } finally {
                                                        loadingHistory = false
                                                    }
                                                }
                                            },
                                            enabled = !loadingHistory,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("Analyse stock")
                                        }
                                    }
                                }
                            }
                        }

                        if (loadingHistory) {
                            item {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator()
                                    Text("Loading and analysing...")
                                }
                            }
                        }

                        item {
                            Text(
                                status,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }

                        if (history != null &&
                            analysis != null &&
                            forecast != null
                        ) {
                            item {
                                FiveYearReport(
                                    history = history!!,
                                    analysis = analysis!!,
                                    forecast = forecast!!
                                )
                            }
                        }

                        item {
                            Text(
                                "Investment decisions are based on data quality " +
                                        "and multiple checks. Historical performance " +
                                        "does not guarantee future returns.",
                                color = Color.LightGray,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FiveYearReport(
    history: StockHistory,
    analysis: StockAnalysis,
    forecast: ThreeDayForecast
) {

    val first = history.firstAdjustedClose
    val last = history.lastAdjustedClose

    // Current stock price
    val currentStockPrice = history.candles.last().close

// Illustrative 3-day price estimate
    val predictedStockPrice = currentStockPrice *
            (1.0 + (forecast.score.coerceIn(-100.0, 100.0) / 100.0) * 0.015)

    val totalReturn = ((last / first) - 1.0) * 100.0

    val years =
        (history.candles.last().timestamp -
                history.candles.first().timestamp).toDouble() /
                (365.25 * 24 * 60 * 60)

    val cagr = if (years > 0 && first > 0) {
        (last / first).pow(1.0 / years).minus(1.0) * 100.0
    } else {
        0.0
    }

    val maxDrawdown = calculateMaxDrawdown(
        history.candles.map { it.close }
    )

    val indicators = analysis.indicators

    // Conservative decision:
    // Do not show BUY until fundamental, valuation
    // and broad-market checks are implemented and passed.
    val buyDecision = "NOT BUY"

    Card(
        modifier = Modifier.fillMaxWidth()
    ) {

        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            Text(
                history.name,
                style = MaterialTheme.typography.titleLarge
            )

            Text(
                "${history.symbol} · ${history.exchange} · ${history.currency}",
                color = Color.LightGray
            )

            HorizontalDivider()

            // FINAL INVESTMENT DECISION

            Text(
                "FINAL INVESTMENT DECISION",
                style = MaterialTheme.typography.labelLarge,
                color = Color.LightGray
            )

            Text(
                buyDecision,
                color = Color.Red,
                fontWeight = FontWeight.ExtraBold,
                style = MaterialTheme.typography.headlineLarge
            )

            Text(
                "Fundamental, valuation and market-wide checks are not " +
                        "yet available. BUY is disabled until these checks are completed.",
                color = Color(0xFFFFD28A),
                style = MaterialTheme.typography.bodySmall
            )

            HorizontalDivider()

            // FIVE YEAR ANALYSIS

            Text(
                "Five-Year Historical Analysis",
                style = MaterialTheme.typography.titleLarge
            )

            Metric(
                "Latest adjusted close",
                money(last, history.currency)
            )

            Metric(
                "Total price return",
                percent(totalReturn)
            )

            Metric(
                "Annualised CAGR",
                percent(cagr)
            )

            Metric(
                "Maximum drawdown",
                percent(maxDrawdown)
            )

            Metric(
                "Daily sessions",
                analysis.candlesAnalyzed.toString()
            )

            HorizontalDivider()

            // TECHNICAL ANALYSIS

            Text(
                "Technical Analysis",
                style = MaterialTheme.typography.titleLarge
            )

            Metric(
                "Technical signal",
                analysis.signal.name
            )

            Metric(
                "Technical score",
                analysis.score.toString()
            )

            Metric(
                "RSI (14)",
                "%.2f".format(Locale.US, indicators.rsi14)
            )

            Metric(
                "SMA (20)",
                money(indicators.sma20, history.currency)
            )

            Metric(
                "EMA (20)",
                money(indicators.ema20, history.currency)
            )

            Metric(
                "EMA (50)",
                money(indicators.ema50, history.currency)
            )

            Metric(
                "MACD histogram",
                "%.3f".format(
                    Locale.US,
                    indicators.macdHistogram
                )
            )

            Metric(
                "Annualised volatility",
                "%.1f%% · %s".format(
                    Locale.US,
                    indicators.annualizedVolatilityPercent,
                    analysis.volatilityRisk
                )
            )

            Text(
                "Technical analysis explanations",
                style = MaterialTheme.typography.titleMedium
            )

            analysis.explanations.forEach {
                Text(
                    "• $it",
                    style = MaterialTheme.typography.bodySmall
                )
            }

            HorizontalDivider()

            // THREE DAY FORECAST

            Text(
                "3-Day Stock Forecast",
                style = MaterialTheme.typography.titleLarge
            )

            Metric(
                "Current stock price",
                money(currentStockPrice, history.currency)
            )

            Metric(
                "Predicted price after 3 days",
                money(predictedStockPrice, history.currency)
            )

            val forecastColor = when (forecast.direction) {
                ForecastDirection.UP -> Color(0xFF62D6A5)
                ForecastDirection.DOWN -> Color(0xFFFF7070)
                ForecastDirection.SIDEWAYS -> Color(0xFFFFD28A)
                ForecastDirection.NO_CLEAR_DIRECTION -> Color.LightGray
            }

            Text(
                forecast.direction.name.replace("_", " "),
                color = forecastColor,
                fontWeight = FontWeight.ExtraBold,
                style = MaterialTheme.typography.headlineMedium
            )

            Metric(
                "UP score share",
                "%.1f%%".format(
                    Locale.US,
                    forecast.upProbability
                )
            )

            Metric(
                "DOWN score share",
                "%.1f%%".format(
                    Locale.US,
                    forecast.downProbability
                )
            )

            Metric(
                "SIDEWAYS score share",
                "%.1f%%".format(
                    Locale.US,
                    forecast.sidewaysProbability
                )
            )

            Metric(
                "Signal strength",
                forecast.confidence
            )

            Metric(
                "Forecast score",
                "%.1f".format(
                    Locale.US,
                    forecast.score
                )
            )

            Text(
                "Forecast supporting signals",
                style = MaterialTheme.typography.titleMedium
            )

            forecast.reasons.forEach {
                Text(
                    "• $it",
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Text(
                forecast.warning,
                color = Color(0xFFFFD28A),
                style = MaterialTheme.typography.bodySmall
            )

            Text(
                "Forecast percentages are heuristic score shares, " +
                        "not statistically calibrated probabilities.",
                color = Color.LightGray,
                style = MaterialTheme.typography.bodySmall
            )

            HorizontalDivider()

            Text(
                "Data Information",
                style = MaterialTheme.typography.titleMedium
            )

            Text(
                "Source: ${history.dataSource}",
                color = Color.LightGray,
                style = MaterialTheme.typography.bodySmall
            )

            Text(
                "Last available date: " +
                        formatDate(history.candles.last().timestamp),
                color = Color.LightGray,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun Metric(
    label: String,
    value: String
) {

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {

        Text(
            label,
            color = Color.LightGray,
            modifier = Modifier.weight(1f)
        )

        Text(
            value,
            fontWeight = FontWeight.Medium
        )
    }
}

private fun calculateMaxDrawdown(
    prices: List<Double>
): Double {

    var peak = Double.MIN_VALUE
    var worst = 0.0

    prices.forEach { price ->

        if (price > peak) {
            peak = price
        }

        if (peak > 0.0) {
            worst = minOf(
                worst,
                (price / peak) - 1.0
            )
        }
    }

    return worst * 100.0
}

private fun formatDate(
    epochSeconds: Long
): String {

    return SimpleDateFormat(
        "dd MMM yyyy",
        Locale.US
    ).format(Date(epochSeconds * 1000))
}

private fun money(
    value: Double,
    currency: String
): String {

    val prefix = if (currency == "INR") {
        "₹"
    } else {
        "$currency "
    }

    return "$prefix${String.format(Locale.US, "%,.2f", value)}"
}

private fun percent(value: Double): String {
    return String.format(Locale.US, "%.2f%%", value)
}
