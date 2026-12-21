# Smart Stock Analyzer (Android MVP)

A Kotlin + Jetpack Compose Android application for long-term Indian equity research. It currently performs offline technical analysis on historical OHLCV CSV files. It does **not** show live prices, connect to Groww, or place trades.

## Included in this version

- Dashboard with ₹5,000 monthly budget and starter watchlist.
- CSV import using Android's document picker.
- Validation of OHLCV candles and duplicate timestamps.
- SMA 20, EMA 20, EMA 50, RSI 14, MACD (12, 26, 9), 20-session average volume.
- Annualized historical volatility estimate.
- Explainable technical screening score and research label (positive setup / watch / neutral / weak setup).
- Portfolio placeholder that clearly states Groww is not connected.
- Unit tests for calculation and data validation.

## Important limitations

1. Market prices are not fetched automatically. Import daily historical candles from a data source whose terms permit your use.
2. The included `demo_sample_data.csv` is synthetic demonstration data, **not a real stock history**. Do not use it to make investment decisions.
3. Technical indicators are screening tools, not personalized investment advice or guaranteed buy/sell signals. The score does not evaluate valuation, financial statements, governance, corporate actions or suitability.
4. Groww login, password, PIN, OTP and API credentials are not requested or stored. This release does not integrate with Groww or submit orders.
5. CSV should contain columns `date,open,high,low,close,volume`, with date as `YYYY-MM-DD` or Unix epoch seconds. At least 100 daily candles are required. Data should be sorted oldest to newest; parser sorts by timestamp.
6. Use split/dividend-adjusted prices consistently where available. Bad or unadjusted data can distort indicators.

## Build a debug APK

### Option A: Android Studio

1. Install Android Studio and Android SDK Platform 35.
2. Open the `SmartStockAnalyzer` folder.
3. Use JDK 17 and Gradle 8.13. The included `gradlew` bootstrap script downloads Gradle 8.13 on first run (requires internet and `curl` + `unzip` on macOS/Linux; PowerShell on Windows).
4. Sync the project.
5. Run the unit tests: `./gradlew testDebugUnitTest` (Windows: `gradlew.bat testDebugUnitTest`).
6. Build the APK: `./gradlew assembleDebug`.
7. APK output: `app/build/outputs/apk/debug/app-debug.apk`.

### Option B: GitHub Actions

1. Create a private GitHub repository and upload this project.
2. Push the project to the `main` branch.
3. Open **Actions → Android debug build → Run workflow** (or push to `main`).
4. Download the `SmartStockAnalyzer-debug-apk` artifact from the completed workflow run. It contains `app-debug.apk`.

## Install on Android

Copy `app-debug.apk` to your phone, open it, and allow installation from that source if Android asks. This is a debug build, not a Play Store release. Keep the APK private because debug builds are intended for testing.

## CSV example

See `demo_sample_data.csv` for the exact format. The rows in that file are synthetic only.

## Configuration

- Package: `com.smartstock.analyzer`
- App name: Smart Stock Analyzer
- Min SDK: 24
- Compile/Target SDK: 35
- Kotlin: 2.0.21
- Android Gradle Plugin: 8.11.2
- Gradle: 8.13
