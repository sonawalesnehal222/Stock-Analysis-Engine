package com.smartstock.analyzer.domain.analysis

import com.smartstock.analyzer.data.Candle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StockAnalysisEngineTest {
    private val engine = StockAnalysisEngine()

    private fun risingCandles(count: Int = 140): List<Candle> =
        (0 until count).map { index ->
            val close = 100.0 + index * 0.45 + kotlin.math.sin(index / 5.0) * 1.2
            Candle(index.toLong(), close - 0.2, close + 1.0, close - 1.0, close, 100_000L + index * 100L)
        }

    @Test fun `calculates indicators for valid historical data`() {
        val result = engine.analyze("TCS", risingCandles())
        assertEquals("TCS", result.symbol)
        assertTrue(result.indicators.rsi14 in 0.0..100.0)
        assertTrue(result.indicators.ema20 > 0.0)
        assertTrue(result.indicators.ema50 > 0.0)
        assertTrue(result.indicators.macdHistogram.isFinite())
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects fewer than one hundred candles`() {
        engine.analyze("INFY", risingCandles(50))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects duplicate timestamps`() {
        val data = risingCandles().toMutableList()
        data[1] = data[0]
        engine.analyze("INFY", data)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects invalid high low range`() {
        val data = risingCandles().toMutableList()
        data[10] = data[10].copy(high = 1.0)
        engine.analyze("INFY", data)
    }

    @Test fun `returns known flat rsi for unchanged closes`() {
        val data = (0 until 120).map { index ->
            Candle(index.toLong(), 100.0, 101.0, 99.0, 100.0, 10_000L)
        }
        val result = engine.analyze("FLAT", data)
        assertEquals(50.0, result.indicators.rsi14, 0.0001)
    }
}
