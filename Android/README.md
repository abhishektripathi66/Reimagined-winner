# Reimagined Winner · Android native source

This is the full Java Android application. It does not load the Windows HTML or run Node.js.

## Build

- Android Studio (or Android Gradle Plugin 8.7.3)
- JDK 17
- Android SDK Platform 35

From this directory, run `gradlew.bat assembleDebug` on Windows or `./gradlew assembleDebug` on macOS/Linux. The first build may download Gradle and Android tooling. Debug signing is generated locally when the original workspace signing key is absent.

## Features

- Home, confirmed option signals, portfolio research, AI assistant, and settings screens.
- While the app is open, Android refreshes the three Upstox index prices every second. It uses Upstox V3's explicit previous-close field (or the documented absolute net change as a fallback) to calculate the daily percentage, and shows “Change unavailable” instead of a misleading 0% if the feed has no usable baseline. This is one-second HTTP polling, not millisecond exchange streaming; exchange ticks only change when Upstox publishes a new quote.
- Signals can scan all three India indices and retain one active confirmed setup per index. The latest scan reason stays visible. The chart layer uses completed OHLCV candles, structure / Wyckoff direction, weighted constituent charts and the 20-bar failed-breakout proxy. The option layer ranks live contracts with OI, traded volume, spread, delta and theta alongside strike distance. Amber watchlist rows show one-candle setups or near-qualified contracts; they are not confirmed trades and do not alert. Confirmed setups still require two aligned completed candles and the full option filters.
- The voice assistant announces the weekday India market session, confirmed setups, invalidations and expiry warnings. Android uses installed text-to-speech; enable or test it from Settings. The foreground monitor can announce while minimized when it remains active.
- Google sign-in through Android Credential Manager; identity is kept on-device and is not used to sync user data.
- US stocks, crypto and commodity futures daily-candle research, separate from the India F&O option-chain scanner.
- Colorful gradient panels, a dark / light switch, and index prices colored green on rises and red on falls.
- Portfolio BUY is green, SELL is red, and HOLD / REVIEW are orange. Signals and portfolio research do not submit orders.
- A foreground Android monitor checks NIFTY, BANK NIFTY and SENSEX during market hours and posts a local alert for a newly confirmed setup, including while the app is minimized. The persistent notification can be turned off in Settings. Android notification permission and an Upstox token are required.
- Signals includes a 30-day historical option replay button. It uses Upstox one-minute index and option candles where the broker still provides them, displays timestamped trades and P&L, and labels missing data and replay assumptions. It assumes one lot, 0 charges, a 15% stop, a 20% target, and stop-first when both are touched in one candle.
- Dark-mode spinner text uses explicit light foreground colors. The AI chat scroll area follows the keyboard/IME insets so the composer stays visible while typing.
- In-app environment editor with fixed, non-editable setting names and larger value fields. Secret values are masked until revealed; configuration is encrypted with Android Keystore.
- AI transcript is saved encrypted on the device, survives tab changes and app restarts, and includes provider errors. Gemini defaults to the current Flash-Lite model, retries transient overloads, then tries a fallback model.
- Groww `.xlsx` holdings statements and broker CSV imports, plus manual positions. The importer searches all worksheets and scans up to 100 rows for the actual holdings header, then reads Stock Name / ISIN / Quantity / Average buy price / Buy value / Closing price / Closing value / Unrealised P&L. It reports source rows, loaded positions and skipped rows; the statement fields remain visible separately from current daily-candle research.
- Daily Turtle Soup rule for portfolio research and a clearly labeled 20-bar intraday failed-breakout proxy for option signals. Scores are research ranks, not calibrated probabilities.
- Custom market turtle/candlestick launcher mark with adaptive and monochrome Android icon resources.
- No order placement. The monitor uses an Android foreground service while enabled. Android 15 and later cap `dataSync` foreground services at six hours in a 24-hour period; the app posts a pause notification and resumes monitoring when reopened. Market data, notification permission, and network access are required. Historical bid/ask spreads, old liquidity/Greeks, and past major-weight snapshots are not reconstructed by the Android replay.

Do not add `.env`, API credentials, local signing keys, or generated APKs to source control. Import your own configuration after installing a build.

## Version 1.4.0

Reimagined Winner 1.4.0 for Android
=================================
Install ReimaginedWinner-Android-Native-1.4.0.apk as a complete APK. Open it
from Files and allow installation from that source if Android asks. If updating
an earlier build with the same signing key, install over it. A different
signing key requires uninstalling first, which removes local app data.

Settings > Import .env / local.env or Edit configuration values. Configuration
is encrypted in app-private storage. Add Upstox market-data credentials and
allow notifications. Enable Background monitor for alerts when minimized.

Signals > Open trade journal shows recent confirmed recommendations and their
observed bid traces. Export Excel-compatible CSV using the Android file picker.
The journal keeps up to 500 records on this phone. Signal times and quotes are
in IST. A target or stop is reported when a sampled bid reaches that level.
Gaps or expiry can leave the outcome unknown. Actual fills, costs and realized
P&L are not tracked. Monitoring requires the app or its foreground monitor
to be running with data access. Android can pause the foreground service.

Settings > Voice announcements enables the installed Android text-to-speech
voice. Test it in Settings. It announces the market session and confirmed
setups and validity updates. The background monitor must remain active for
background announcements.

Google account
Set GOOGLE_CLIENT_ID to a Google Web OAuth client ID. Register the Android
package com.reimagined.winner and the APK signing certificate SHA-1 with Google
Cloud. Tap G in the app to use a device account. Previously authorized accounts
are tried first; Android may show an account chooser. This stores a local
profile and does not synchronize the journal or portfolio.

Upstox
Set UPSTOX_CLIENT_ID, UPSTOX_CLIENT_SECRET and UPSTOX_REDIRECT_URI to the values
registered for your Upstox app. In Settings tap Log in with Upstox. After the
browser redirects, copy its full callback URL and use Complete Upstox login
in Settings. The registered callback must be reachable and preserve the code
and state in the URL. The app saves the resulting access token. An existing
UPSTOX_ANALYTICS_TOKEN remains preferred for market data.

The app provides research and notifications. It does not place orders.

Build with JDK 17, Android SDK 35 and the included Gradle wrapper. A locally generated debug signing key is used unless the previous development key is available. To update an existing installation, sign with the same key.

## Version 1.5.0

Signals includes market intelligence for option-chain PCR, max pain, gamma concentration, IV skew, observed OI changes and price/OI clues. The panel also shows a candle-based time profile, initial balance, session transitions and available untouched prior first-hour levels. The read-aloud button uses the existing voice setting. These descriptive estimates do not alter trade confirmation. Rolling comparisons require 3 to 10 minutes of locally observed snapshots. Historical levels depend on available broker candles.

## Version 1.6.0

Signals includes Advanced market research and optional observed footprint import. See Release-Notes-1.6.0.txt and Footprint-Format.txt in the source archive. Full reference parity and live profitability have not been established. The APK is a complete debug-signed build. The local development signing key is not distributed.

## Version 1.9.0
Portfolio includes Indian stocks, US stocks, mutual funds and bonds. Select an AMFI scheme for published NAV and date updates. US stocks and bonds use manual prices. News uses Google News RSS. Index charts cover all three Indian indices. Speech pitch is lowered where supported.

## Version 1.9.1
Portfolio includes Indian stocks, US stocks, mutual funds and bonds. Select an AMFI scheme for published NAV and date updates. US stocks and bonds use manual prices. News uses Google News RSS. Index charts cover all three Indian indices. Speech pitch is lowered where supported.
