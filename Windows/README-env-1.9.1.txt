Reimagined Winner 1.9.1 for Windows
==================================
1. Extract the entire ZIP into a folder.
2. Copy .env.example to .env and enter the values you use.
3. Install Node.js 18 or newer. In PowerShell, open the extracted folder and run
   node .\dhan-proxy.js
4. Open http://127.0.0.1:8765/ in your browser. Keep the terminal and browser open.
   Use Algo Config to edit the .env values.

Trade journal
Open Options Intel > Recent strikes. Confirmed live recommendations are saved in
this browser's local storage, up to 500 records. Export Excel-compatible CSV
from the journal. Records include display and signal times in IST, contract,
validity, reference ask, stop, target, option metrics and observed bid trace.
Target/stop observed means a sampled bid crossed that level. A gap or a window
ending can leave the outcome unknown. Actual fills, fees and realized P&L are
not tracked. Model-only ideas are excluded. Each browser keeps its own journal.

Voice
In Options Intel select Enable voice assistant. The browser speaks market
session and setup updates using installed speech voices. Keep live scanning
on and the page open. Windows desktop notifications can be enabled separately.

Google sign-in
Set GOOGLE_CLIENT_ID to your Google Web OAuth client ID and register the exact
browser origin (for example http://127.0.0.1:8765) in Google Cloud. The browser
can offer its signed-in Google accounts. This is a local profile, without sync.

Upstox login
Set UPSTOX_CLIENT_ID, UPSTOX_CLIENT_SECRET and UPSTOX_REDIRECT_URI in .env.
Register the exact redirect URI with your Upstox app. For the default local
address use http://127.0.0.1:8765/auth/upstox/callback if accepted by Upstox.
Connect Broker > Upstox > Log in with Upstox opens the official login and saves
the returned access token in .env. If you use localhost, a different port or a
different registered URI, the addresses must match. Existing analytics tokens
take precedence for market data. Access depends on your Upstox account and app.

The app is research software and does not establish actual executions or
guarantee a result. Do not publish .env or share tokens.

Market intelligence
Options Intel includes descriptive chain and candle-profile analytics and a read-aloud button. Rolling changes need 3 to 10 minutes of locally observed snapshots. Historical first-hour levels depend on available broker candles. These estimates do not change confirmation rules.

Advanced research
Open Options Intel and inspect Additional research. See Footprint-Format.txt
for optional observed trade-side imports and Release-Notes-1.9.1.txt for limits.

See Release-Notes-1.9.1.txt for the updated appearance.

Portfolio > Mutual funds: enter a fund name or AMFI scheme code, select the exact plan and option, then add the units and average cost. Refresh published NAVs from the same section.
News & Events is available in the main navigation. Voice can be enabled in Options Intel or News & Events.
See Release-Notes-1.9.1.txt for scope and limitations.

Portfolio > Mutual funds: enter a fund name or AMFI scheme code, select the exact plan and option, then add the units and average cost. Refresh published NAVs from the same section.
News & Events is available in the main navigation. Voice can be enabled in Options Intel or News & Events.
See Release-Notes-1.9.1.txt for scope and limitations.
