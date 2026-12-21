package com.smartstock.analyzer.data

import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeParseException
import java.util.Locale

object CsvCandleParser {
    /** Expected columns: date,open,high,low,close,volume. Date may be yyyy-MM-dd or epoch seconds. */
    fun parse(input: InputStream): List<Candle> {
        val reader = BufferedReader(InputStreamReader(input))
        val lines = reader.readLines().filter { it.isNotBlank() }
        require(lines.size >= 2) { "CSV must contain a header and at least one data row." }
        val headers = lines.first().split(',').map { it.trim().trim('"').lowercase(Locale.US) }
        val dateIndex = headers.indexOfFirst { it in setOf("date", "timestamp", "time") }
        val openIndex = headers.indexOf("open")
        val highIndex = headers.indexOf("high")
        val lowIndex = headers.indexOf("low")
        val closeIndex = headers.indexOf("close")
        val volumeIndex = headers.indexOf("volume")
        require(listOf(dateIndex, openIndex, highIndex, lowIndex, closeIndex, volumeIndex).all { it >= 0 }) {
            "Required columns: date, open, high, low, close, volume."
        }
        val candles = lines.drop(1).mapIndexedNotNull { row, line ->
            val cells = line.split(',').map { it.trim().trim('"') }
            try {
                fun cell(index: Int) = cells.getOrElse(index) { error("Missing column") }
                val rawDate = cell(dateIndex)
                val timestamp = rawDate.toLongOrNull() ?: try {
                    LocalDate.parse(rawDate).atStartOfDay().toEpochSecond(ZoneOffset.UTC)
                } catch (_: DateTimeParseException) {
                    error("Invalid date '$rawDate' at CSV row ${row + 2}")
                }
                Candle(
                    timestamp = timestamp,
                    open = cell(openIndex).toDouble(),
                    high = cell(highIndex).toDouble(),
                    low = cell(lowIndex).toDouble(),
                    close = cell(closeIndex).toDouble(),
                    volume = cell(volumeIndex).toDouble().toLong()
                )
            } catch (e: Exception) {
                throw IllegalArgumentException("Could not parse CSV row ${row + 2}: ${e.message}", e)
            }
        }.sortedBy { it.timestamp }
        require(candles.size >= 100) { "Import at least 100 daily candles for reliable EMA/MACD warm-up. Found ${candles.size}." }
        return candles
    }
}
