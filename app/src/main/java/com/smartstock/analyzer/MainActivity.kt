package com.smartstock.analyzer

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.smartstock.analyzer.data.CsvCandleParser
import com.smartstock.analyzer.domain.analysis.StockAnalysis
import com.smartstock.analyzer.domain.analysis.StockAnalysisEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import androidx.compose.runtime.Composable

class MainActivity : ComponentActivity() {
    private val engine = StockAnalysisEngine()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var tab by remember { mutableStateOf(0) }
            var symbol by remember { mutableStateOf("RELIANCE") }
            var analysis by remember { mutableStateOf<StockAnalysis?>(null) }
            var status by remember { mutableStateOf("Import a CSV containing at least 100 daily candles to analyse a stock.") }
            var loading by remember { mutableStateOf(false) }

            val csvPicker = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri: Uri? ->
                if (uri != null) {
                    loading = true
                    status = "Reading historical data…"
                    lifecycleScope.launch {
                        try {
                            val parsed = withContext(Dispatchers.IO) {
                                contentResolver.openInputStream(uri)?.use { CsvCandleParser.parse(it) }
                                    ?: error("Unable to open the selected file.")
                            }
                            val result = withContext(Dispatchers.Default) {
                                engine.analyze(symbol, parsed)
                            }
                            analysis = result
                            status = "Analysed ${result.candlesAnalyzed} daily candles successfully."
                        } catch (e: Exception) {
                            status = e.message ?: "Unable to analyse this file."
                            analysis = null
                        } finally {
                            loading = false
                        }
                    }
                }
            }

            MaterialTheme(colorScheme = darkColorScheme(
                primary = Color(0xFF62D6A5),
                secondary = Color(0xFF8DB8FF),
                background = Color(0xFF0B1220),
                surface = Color(0xFF152238),
                onSurface = Color(0xFFF2F5FA)
            )) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Scaffold(
                        bottomBar = {
                            NavigationBar {
                                NavigationBarItem(selected = tab == 0, onClick = { tab = 0 }, icon = { Text("⌂") }, label = { Text("Home") })
                                NavigationBarItem(selected = tab == 1, onClick = { tab = 1 }, icon = { Text("↗") }, label = { Text("Analyze") })
                                NavigationBarItem(selected = tab == 2, onClick = { tab = 2 }, icon = { Text("▤") }, label = { Text("Portfolio") })
                            }
                        }
                    ) { padding ->
                        when (tab) {
                            0 -> HomeScreen(Modifier.padding(padding), onAnalyze = { tab = 1 })
                            1 -> AnalyzeScreen(
                                modifier = Modifier.padding(padding),
                                symbol = symbol,
                                onSymbolChange = { symbol = it.uppercase(Locale.US).filter { ch -> ch.isLetterOrDigit() || ch == '-' || ch == '&' } },
                                onImport = { csvPicker.launch(arrayOf("text/*", "text/csv", "application/vnd.ms-excel")) },
                                analysis = analysis,
                                status = status,
                                loading = loading
                            )
                            else -> PortfolioScreen(Modifier.padding(padding))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(modifier: Modifier = Modifier, onAnalyze: () -> Unit) {
    LazyColumn(modifier = modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Text("SMART STOCK ANALYZER", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text("Invest with research, not guesses.", style = MaterialTheme.typography.headlineMedium)
            Text("Indian equities • Long-term research", color = Color.LightGray)
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(18.dp)) {
                    Text("Monthly investment budget", color = Color.LightGray)
                    Text("₹5,000", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary)
                    Text("Annual contribution target: ₹60,000")
                }
            }
        }
        item { Text("Watchlist", style = MaterialTheme.typography.titleLarge) }
        items(listOf("RELIANCE" to "Reliance Industries", "TCS" to "Tata Consultancy Services", "INFY" to "Infosys", "HDFCBANK" to "HDFC Bank", "ICICIBANK" to "ICICI Bank")) { stock ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(Modifier.fillMaxWidth().padding(15.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text(stock.first, style = MaterialTheme.typography.titleMedium)
                        Text(stock.second, color = Color.LightGray)
                    }
                    Text("Import data to analyse", color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        item {
            Button(onClick = onAnalyze, modifier = Modifier.fillMaxWidth()) { Text("Analyse a stock") }
        }
        item { Text("Market prices are not connected in this version. No live or delayed quote is displayed.", color = Color.LightGray, style = MaterialTheme.typography.bodySmall) }
    }
}

@Composable
private fun AnalyzeScreen(
    modifier: Modifier,
    symbol: String,
    onSymbolChange: (String) -> Unit,
    onImport: () -> Unit,
    analysis: StockAnalysis?,
    status: String,
    loading: Boolean
) {
    LazyColumn(modifier = modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("Stock analysis", style = MaterialTheme.typography.headlineMedium)
            Text("Import historical daily OHLCV data as CSV. At least 100 sessions are required.", color = Color.LightGray)
        }
        item {
            OutlinedTextField(
                value = symbol,
                onValueChange = onSymbolChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("NSE/BSE symbol") },
                singleLine = true
            )
        }
        item {
            Button(onClick = onImport, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
                Text(if (loading) "Analysing…" else "Choose historical CSV")
            }
        }
        item { Text(status, color = MaterialTheme.colorScheme.secondary) }
        if (analysis != null) {
            item { AnalysisContent(analysis) }
        }
        item {
            Text("CSV columns: date,open,high,low,close,volume", style = MaterialTheme.typography.labelMedium)
            Text("Date format: YYYY-MM-DD or Unix epoch seconds. Use daily candles sorted oldest to newest. Corporate actions and adjusted prices can affect indicators.", color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun AnalysisContent(result: StockAnalysis) {
    val i = result.indicators
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text(result.symbol, style = MaterialTheme.typography.titleLarge)
            Text("₹${money(i.latestClose)}", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
            Text("Technical research: ${result.signal.name.replace('_', ' ')} • Score ${result.score}")
            Text("Volatility risk: ${result.volatilityRisk.name}", color = Color.LightGray)
            HorizontalMetric("SMA 20", i.sma20)
            HorizontalMetric("EMA 20", i.ema20)
            HorizontalMetric("EMA 50", i.ema50)
            HorizontalMetric("RSI 14", i.rsi14)
            HorizontalMetric("MACD", i.macd)
            HorizontalMetric("MACD signal", i.macdSignal)
            HorizontalMetric("MACD histogram", i.macdHistogram)
            HorizontalMetric("20-session average volume", i.averageVolume20)
            Text("Why this result", style = MaterialTheme.typography.titleMedium)
            result.explanations.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
            Text("Technical screening only; this is not a personal buy/sell recommendation.", color = Color(0xFFFFD28A), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun HorizontalMetric(label: String, value: Double) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Color.LightGray)
        Text(String.format(Locale.US, "%.2f", value))
    }
}

@Composable
private fun PortfolioScreen(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Portfolio", style = MaterialTheme.typography.headlineMedium)
        Text("Monthly investing budget", color = Color.LightGray)
        Text("₹5,000", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary)
        Text("Your Groww holdings are not connected. This version does not request your Groww password, PIN, OTP or API credentials.")
        Text("Portfolio entry, dividend tracking and Groww integration are planned for a later release.", color = Color.LightGray)
    }
}

private fun money(value: Double): String = String.format(Locale.US, "%,.2f", value)
