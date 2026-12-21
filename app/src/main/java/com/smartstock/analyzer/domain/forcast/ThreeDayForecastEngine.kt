package com.smartstock.analyzer.domain.forcast



import com.smartstock.analyzer.data.Candle
import kotlin.math.abs
import kotlin.math.exp

enum class ForecastDirection {
    UP,
    DOWN,
    SIDEWAYS,
    NO_CLEAR_DIRECTION
}

data class ThreeDayForecast(
    val direction: ForecastDirection,
    val upProbability: Double,
    val downProbability: Double,
    val sidewaysProbability: Double,
    val confidence: String,
    val score: Double,
    val reasons: List<String>,
    val warning: String =
        "Experimental technical outlook. Not a guaranteed prediction."
)

class ThreeDayForecastEngine {

    fun predict(candles: List<Candle>): ThreeDayForecast {

        require(candles.size >= 60) {
            "At least 60 daily candles are required for forecasting."
        }

        val prices = candles.map { it.close }
        val volumes = candles.map { it.volume.toDouble() }

        require(prices.all { it.isFinite() && it > 0.0 }) {
            "Invalid closing prices."
        }

        val score = calculateScore(prices, volumes)
        val reasons = mutableListOf<String>()

        val ema9 = calculateEma(prices, 9)
        val ema20 = calculateEma(prices, 20)
        val ema50 = calculateEma(prices, 50)

        val rsi = calculateRsi(prices, 14)

        val return3 = percentageChange(prices, 3)
        val return5 = percentageChange(prices, 5)
        val return10 = percentageChange(prices, 10)

        val volumeRatio = calculateVolumeRatio(volumes)

        if (ema9 > ema20) {
            reasons.add("Short-term EMA 9 is above EMA 20.")
        } else {
            reasons.add("Short-term EMA 9 is below EMA 20.")
        }

        if (ema20 > ema50) {
            reasons.add("Medium-term trend is positive.")
        } else {
            reasons.add("Medium-term trend is negative.")
        }

        reasons.add(
            "14-day RSI: %.2f".format(rsi)
        )

        reasons.add(
            "3-day historical return: %.2f%%".format(return3)
        )

        reasons.add(
            "5-day historical return: %.2f%%".format(return5)
        )

        reasons.add(
            "10-day historical return: %.2f%%".format(return10)
        )

        reasons.add(
            "Recent volume ratio: %.2f".format(volumeRatio)
        )

        val probabilities = calculateProbabilities(score)

        val direction = when {
            probabilities.first >= 45.0 &&
                    probabilities.first - probabilities.second >= 10.0 ->
                ForecastDirection.UP

            probabilities.second >= 45.0 &&
                    probabilities.second - probabilities.first >= 10.0 ->
                ForecastDirection.DOWN

            abs(score) < 12.0 ->
                ForecastDirection.SIDEWAYS

            else ->
                ForecastDirection.NO_CLEAR_DIRECTION
        }

        val confidence = when {
            abs(score) >= 45 -> "Higher signal strength"
            abs(score) >= 25 -> "Moderate signal strength"
            else -> "Low signal strength"
        }

        return ThreeDayForecast(
            direction = direction,
            upProbability = probabilities.first,
            downProbability = probabilities.second,
            sidewaysProbability = probabilities.third,
            confidence = confidence,
            score = score,
            reasons = reasons
        )
    }

    private fun calculateScore(
        prices: List<Double>,
        volumes: List<Double>
    ): Double {

        val ema9 = calculateEma(prices, 9)
        val ema20 = calculateEma(prices, 20)
        val ema50 = calculateEma(prices, 50)

        val rsi = calculateRsi(prices, 14)

        val return3 = percentageChange(prices, 3)
        val return5 = percentageChange(prices, 5)
        val return10 = percentageChange(prices, 10)

        val volumeRatio = calculateVolumeRatio(volumes)

        var score = 0.0

        // Short-term trend
        if (ema9 > ema20) score += 15.0
        else score -= 15.0

        // Medium-term trend
        if (ema20 > ema50) score += 20.0
        else score -= 20.0

        // Current price relative to EMA 20
        if (prices.last() > ema20) score += 10.0
        else score -= 10.0

        // RSI momentum
        when {
            rsi in 50.0..65.0 -> score += 15.0
            rsi in 35.0..49.99 -> score -= 10.0
            rsi > 75.0 -> score -= 10.0
            rsi < 25.0 -> score += 5.0
        }

        // Recent momentum
        score += return3.coerceIn(-5.0, 5.0) * 2.0
        score += return5.coerceIn(-5.0, 5.0) * 1.5
        score += return10.coerceIn(-5.0, 5.0)

        // Volume confirmation
        when {
            volumeRatio > 1.2 && return5 > 0 -> score += 10.0
            volumeRatio > 1.2 && return5 < 0 -> score -= 10.0
        }

        return score.coerceIn(-100.0, 100.0)
    }

    private fun calculateProbabilities(
        score: Double
    ): Triple<Double, Double, Double> {

        // These are heuristic model weights, not calibrated
        // statistical probabilities of future returns.

        val up = exp(score / 40.0)
        val down = exp(-score / 40.0)
        val sideways = exp(-abs(score) / 40.0)

        val total = up + down + sideways

        return Triple(
            up / total * 100.0,
            down / total * 100.0,
            sideways / total * 100.0
        )
    }

    private fun calculateEma(
        prices: List<Double>,
        period: Int
    ): Double {

        val multiplier = 2.0 / (period + 1)

        var ema = prices.take(period).average()

        for (i in period until prices.size) {
            ema = (prices[i] * multiplier) +
                    (ema * (1.0 - multiplier))
        }

        return ema
    }

    private fun calculateRsi(
        prices: List<Double>,
        period: Int
    ): Double {

        var gains = 0.0
        var losses = 0.0

        for (i in prices.size - period until prices.size - 1) {
            val difference = prices[i + 1] - prices[i]

            if (difference > 0) {
                gains += difference
            } else {
                losses += abs(difference)
            }
        }

        val averageGain = gains / period
        val averageLoss = losses / period

        if (averageLoss == 0.0) return 100.0

        val rs = averageGain / averageLoss

        return 100.0 - (100.0 / (1.0 + rs))
    }

    private fun percentageChange(
        prices: List<Double>,
        days: Int
    ): Double {

        val previous = prices[prices.size - days - 1]
        val current = prices.last()

        return ((current - previous) / previous) * 100.0
    }

    private fun calculateVolumeRatio(
        volumes: List<Double>
    ): Double {

        val recent = volumes.takeLast(5).average()
        val previous = volumes.dropLast(5).takeLast(20).average()

        if (previous <= 0.0) return 1.0

        return recent / previous
    }
}
