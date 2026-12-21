package com.smartstock.analyzer.domain.analysis

import com.smartstock.analyzer.data.Candle
import kotlin.math.max
import kotlin.math.sqrt

enum class ResearchSignal { POSITIVE_SETUP, WATCH, NEUTRAL, WEAK_SETUP }
enum class VolatilityRisk { LOW, MEDIUM, HIGH }

data class IndicatorSnapshot(
    val latestClose: Double,
    val sma20: Double,
    val ema20: Double,
    val ema50: Double,
    val rsi14: Double,
    val macd: Double,
    val macdSignal: Double,
    val macdHistogram: Double,
    val averageVolume20: Double,
    val latestVolume: Long,
    val annualizedVolatilityPercent: Double
)

data class StockAnalysis(
    val symbol: String,
    val candlesAnalyzed: Int,
    val indicators: IndicatorSnapshot,
    val score: Int,
    val signal: ResearchSignal,
    val volatilityRisk: VolatilityRisk,
    val explanations: List<String>
)

class StockAnalysisEngine {
    fun analyze(symbol: String, input: List<Candle>): StockAnalysis {
        require(symbol.isNotBlank()) { "Enter a stock symbol." }
        require(input.size >= MIN_CANDLES) { "At least $MIN_CANDLES daily candles are required; received ${input.size}." }
        val candles = input.sortedBy { it.timestamp }
        require(candles.map { it.timestamp }.distinct().size == candles.size) { "Duplicate candle dates found." }
        validate(candles)

        val closes = candles.map { it.close }
        val volumes = candles.map { it.volume.toDouble() }
        val macd = calculateMacd(closes)
        val returns = closes.zipWithNext { a, b -> (b / a) - 1.0 }
        val dailyStdDev = standardDeviation(returns.takeLast(60))
        val annualizedVolatility = dailyStdDev * sqrt(252.0) * 100.0

        val indicators = IndicatorSnapshot(
            latestClose = closes.last(),
            sma20 = closes.takeLast(20).average(),
            ema20 = ema(closes, 20),
            ema50 = ema(closes, 50),
            rsi14 = rsi(closes, 14),
            macd = macd.first,
            macdSignal = macd.second,
            macdHistogram = macd.third,
            averageVolume20 = volumes.takeLast(20).average(),
            latestVolume = candles.last().volume,
            annualizedVolatilityPercent = annualizedVolatility
        )
        val explanations = mutableListOf<String>()
        val score = score(indicators, explanations)
        val signal = when {
            score >= 3 -> ResearchSignal.POSITIVE_SETUP
            score >= 1 -> ResearchSignal.WATCH
            score <= -3 -> ResearchSignal.WEAK_SETUP
            else -> ResearchSignal.NEUTRAL
        }
        val risk = when {
            annualizedVolatility >= 45.0 -> VolatilityRisk.HIGH
            annualizedVolatility >= 25.0 -> VolatilityRisk.MEDIUM
            else -> VolatilityRisk.LOW
        }
        explanations += "Annualized historical volatility is ${"%.1f".format(annualizedVolatility)}%; this is a price-fluctuation measure, not a prediction."
        explanations += "This score uses technical indicators only. Review business quality, valuation, debt, governance and your own risk tolerance before investing."
        return StockAnalysis(symbol.trim().uppercase(), candles.size, indicators, score, signal, risk, explanations)
    }

    private fun validate(candles: List<Candle>) {
        candles.forEachIndexed { index, c ->
            require(c.open > 0 && c.high > 0 && c.low > 0 && c.close > 0) { "Prices must be positive (row ${index + 1})." }
            require(c.high >= max(c.open, max(c.close, c.low)) && c.low <= minOf(c.open, c.close)) { "Invalid OHLC values (row ${index + 1})." }
            require(c.volume >= 0) { "Volume cannot be negative (row ${index + 1})." }
        }
    }

    private fun ema(values: List<Double>, period: Int): Double {
        require(values.size >= period)
        val multiplier = 2.0 / (period + 1)
        var result = values.take(period).average()
        for (i in period until values.size) result += (values[i] - result) * multiplier
        return result
    }

    private fun emaSeries(values: List<Double>, period: Int): List<Double?> {
        val output = MutableList<Double?>(values.size) { null }
        if (values.size < period) return output
        val multiplier = 2.0 / (period + 1)
        var current = values.take(period).average()
        output[period - 1] = current
        for (i in period until values.size) {
            current += (values[i] - current) * multiplier
            output[i] = current
        }
        return output
    }

    private fun rsi(values: List<Double>, period: Int): Double {
        var gains = 0.0
        var losses = 0.0
        for (i in 1..period) {
            val change = values[i] - values[i - 1]
            if (change > 0) gains += change else losses -= change
        }
        var avgGain = gains / period
        var avgLoss = losses / period
        for (i in period + 1 until values.size) {
            val change = values[i] - values[i - 1]
            avgGain = (avgGain * (period - 1) + max(change, 0.0)) / period
            avgLoss = (avgLoss * (period - 1) + max(-change, 0.0)) / period
        }
        return when {
            avgLoss == 0.0 && avgGain == 0.0 -> 50.0
            avgLoss == 0.0 -> 100.0
            else -> 100.0 - (100.0 / (1.0 + avgGain / avgLoss))
        }
    }

    private fun calculateMacd(values: List<Double>): Triple<Double, Double, Double> {
        val fast = emaSeries(values, 12)
        val slow = emaSeries(values, 26)
        val macdValues = values.indices.mapNotNull { i ->
            val f = fast[i]; val s = slow[i]
            if (f != null && s != null) f - s else null
        }
        val signalSeries = emaSeries(macdValues, 9)
        val macd = macdValues.last()
        val signal = signalSeries.last() ?: error("Not enough observations to calculate MACD signal.")
        return Triple(macd, signal, macd - signal)
    }

    private fun score(i: IndicatorSnapshot, notes: MutableList<String>): Int {
        var score = 0
        if (i.latestClose > i.ema20 && i.ema20 > i.ema50) {
            score += 2; notes += "Trend is constructive: close > EMA20 > EMA50."
        } else if (i.latestClose < i.ema20 && i.ema20 < i.ema50) {
            score -= 2; notes += "Trend is weak: close < EMA20 < EMA50."
        } else {
            notes += "Moving averages do not show a fully aligned trend."
        }
        when {
            i.rsi14 in 50.0..65.0 -> { score++; notes += "RSI is in a positive-momentum range (50–65)." }
            i.rsi14 > 70.0 -> { score--; notes += "RSI is above 70; momentum may be stretched." }
            i.rsi14 < 30.0 -> notes += "RSI is below 30; this can indicate weakness or an oversold condition, not an automatic buy."
            else -> notes += "RSI does not currently confirm strong positive momentum."
        }
        when {
            i.macdHistogram > 0 -> { score++; notes += "MACD histogram is positive." }
            i.macdHistogram < 0 -> { score--; notes += "MACD histogram is negative." }
            else -> notes += "MACD histogram is near zero."
        }
        if (i.latestClose > i.sma20 && i.latestVolume > i.averageVolume20 * 1.2) {
            score++; notes += "Latest volume is more than 20% above its 20-session average while price is above SMA20."
        }
        return score
    }

    private fun standardDeviation(values: List<Double>): Double {
        if (values.size < 2) return 0.0
        val mean = values.average()
        return sqrt(values.sumOf { (it - mean) * (it - mean) } / (values.size - 1))
    }

    companion object { const val MIN_CANDLES = 100 }
}
