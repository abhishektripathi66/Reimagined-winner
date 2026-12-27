# Integration status 1.6.0

The reference archive was reviewed previously in MarketIntelligence-File-Review.csv
and .md. This release adapts selected analytics into the existing Windows and
Android applications. It is not a complete port of the reference application.

| Reference area | Status in 1.6.0 |
|---|---|
| Chain, PCR, max pain, OI migration | Existing chain and local rolling snapshots retained. OI concentration, writer-bias proxy, large OI changes and 15-minute observed straddle MA added. A session-open baseline requires continuous observations. |
| Greeks, GEX and basis | Black-Scholes higher Greeks, signed gamma proxy, zero crossing and hedge sensitivity added. Futures basis uses the matching observed future and ATM synthetic. Public OI cannot determine dealer inventory. |
| Market profile | Existing candle time profile retained. Added 30-minute framing, initial balance, two-bracket acceptance and estimated prior-value opening classification. Candle volume distribution and VWAP are estimates. Full exchange TPO and volume data are unavailable. |
| Order flow and DOM | Upstox top-of-book depth and microprice when supplied. Optional imported observed futures trade-side bars support delta, absorption, divergence and footprint POC. Continuous tick ingestion, 20/200-level depth and reference footprint storage remain unavailable. |
| Price memory | Prior-session and untouched historical first-hour levels, persisted event state, sweep/break/retest proxy and spot/futures basis adjustment. The reference full weekly/monthly mitigation lifecycle and Protocol A/B/C execution gates remain incomplete. |
| Scanner and quant | Existing chart, constituent, Turtle Soup and liquidity checks remain. Adapted six-pillar score runs only with all required inputs. A score below 45 or opposing 30-minute framing can exclude candidates. OI/Greek anomaly labels are descriptive. The reference exact OBAC, stock limiter and archetype rules are not fully reproduced. |
| Journals and replay | Observed bid tracking, T1/T2, stop, breakeven and dynamic DTE/VIX timeout. Actual fills are unknown. Existing historical replay does not reconstruct historical footprint, depth or the full six-pillar score. |
| SENSEX | Direct index data and matching futures when available. Reference synthetic basket microprice remains unimplemented. |
| Voice, login and UI | Existing voice announcements, local Google profile, Upstox login, alerts and configuration retained. Reference timeline audio recap and full tape co-pilot remain incomplete. |
| Infrastructure | Existing Node and native Android architecture retained. Reference Python services, database, Redis, Docker, scheduled workers and frontend are not installed. |

These calculations have fixture tests and the Android debug build compiles.
No live broker account, actual fills, Android device run or profitability
validation was available for this release.
