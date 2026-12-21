package com.smartstock.analyzer.data



import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.net.URL

data class StockSearchResult(
    val symbol: String,
    val name: String,
    val exchange: String,
    val quoteType: String
)

data class StockHistory(
    val symbol: String,
    val name: String,
    val exchange: String,
    val currency: String,
    val candles: List<Candle>,
    val firstAdjustedClose: Double,
    val lastAdjustedClose: Double,
    val dataSource: String = "Yahoo Finance (unofficial endpoint)"
)

class YahooFinanceClient {

    fun search(query: String): List<StockSearchResult> {
        require(query.isNotBlank()) {
            "Enter a company name or stock symbol."
        }

        val encoded = URLEncoder.encode(query.trim(), "UTF-8")

        val json = getJson(
            "https://query1.finance.yahoo.com/v1/finance/search?q=$encoded&quotesCount=12&newsCount=0"
        )

        val quotes = json.optJSONArray("quotes") ?: return emptyList()

        val results = mutableListOf<StockSearchResult>()

        for (i in 0 until quotes.length()) {
            val item = quotes.optJSONObject(i) ?: continue

            val symbol = item.optString("symbol")
            val type = item.optString("quoteType")

            if (symbol.isBlank() || type != "EQUITY") continue

            val exchange = item.optString(
                "exchange",
                item.optString("exchDisp", "")
            )

            if (!symbol.endsWith(".NS") &&
                !symbol.endsWith(".BO")
            ) continue

            results += StockSearchResult(
                symbol = symbol,
                name = item.optString(
                    "longname",
                    item.optString("shortname", symbol)
                ),
                exchange = exchange,
                quoteType = type
            )
        }

        return results.distinctBy { it.symbol }.take(8)
    }

    fun loadFiveYears(
        result: StockSearchResult
    ): StockHistory {

        val encoded = URLEncoder.encode(result.symbol, "UTF-8")

        val url =
            "https://query1.finance.yahoo.com/v8/finance/chart/$encoded?range=5y&interval=1d&events=div%2Csplits"

        val root = getJson(url)

        val chart = root.optJSONObject("chart")
            ?: error("Invalid market-data response.")

        val chartError = chart.optJSONObject("error")

        if (chartError != null &&
            !chartError.isNull("description")
        ) {
            error(
                chartError.optString(
                    "description",
                    "Market-data provider returned an error."
                )
            )
        }

        val resultArray = chart.optJSONArray("result")
            ?: error("No history found for ${result.symbol}.")

        val item = resultArray.optJSONObject(0)
            ?: error("No history found for ${result.symbol}.")

        val meta = item.optJSONObject("meta") ?: JSONObject()

        val timestamps = item.optJSONArray("timestamp")
            ?: error("No daily prices returned.")

        val indicators = item.optJSONObject("indicators")
            ?: error("No price indicators returned.")

        val quote = indicators.optJSONArray("quote")
            ?.optJSONObject(0)
            ?: error("No OHLC prices returned.")

        val adjusted = indicators.optJSONArray("adjclose")
            ?.optJSONObject(0)
            ?.optJSONArray("adjclose")

        val opens = quote.optJSONArray("open")
        val highs = quote.optJSONArray("high")
        val lows = quote.optJSONArray("low")
        val closes = quote.optJSONArray("close")
        val volumes = quote.optJSONArray("volume")

        val candles = mutableListOf<Candle>()
        val adjustedCloses = mutableListOf<Double>()

        for (i in 0 until timestamps.length()) {

            val rawClose =
                closes?.optDouble(i, Double.NaN) ?: Double.NaN

            val adjClose =
                adjusted?.optDouble(i, rawClose) ?: rawClose

            val open =
                opens?.optDouble(i, Double.NaN) ?: Double.NaN

            val high =
                highs?.optDouble(i, Double.NaN) ?: Double.NaN

            val low =
                lows?.optDouble(i, Double.NaN) ?: Double.NaN

            val volume =
                volumes?.optLong(i, 0L) ?: 0L

            if (!rawClose.isFinite() ||
                rawClose <= 0.0 ||
                !adjClose.isFinite() ||
                adjClose <= 0.0 ||
                !open.isFinite() ||
                !high.isFinite() ||
                !low.isFinite()
            ) continue

            val factor = adjClose / rawClose

            candles += Candle(
                timestamp = timestamps.getLong(i),
                open = open * factor,
                high = high * factor,
                low = low * factor,
                close = adjClose,
                volume = volume
            )

            adjustedCloses += adjClose
        }

        require(candles.size >= 100) {
            "Only ${candles.size} valid daily sessions were returned. At least 100 are required."
        }

        val sortedCandles = candles.sortedBy { it.timestamp }

        return StockHistory(
            symbol = result.symbol,
            name = result.name,
            exchange = result.exchange,
            currency = meta.optString("currency", "INR"),
            candles = sortedCandles,
            firstAdjustedClose = sortedCandles.first().close,
            lastAdjustedClose = sortedCandles.last().close
        )
    }

    private fun getJson(address: String): JSONObject {

        val connection =
            (URL(address).openConnection() as HttpURLConnection).apply {

                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 20_000

                setRequestProperty(
                    "User-Agent",
                    "Mozilla/5.0 SmartStockAnalyzer/1.0"
                )

                setRequestProperty(
                    "Accept",
                    "application/json"
                )
            }

        try {
            val code = connection.responseCode

            val stream =
                if (code in 200..299) {
                    connection.inputStream
                } else {
                    connection.errorStream
                }

            val body = stream?.bufferedReader()
                ?.use { it.readText() }
                .orEmpty()

            if (code !in 200..299) {
                error(
                    "Market-data request failed (HTTP $code). Try again later."
                )
            }

            return JSONObject(body)

        } finally {
            connection.disconnect()
        }
    }
}
