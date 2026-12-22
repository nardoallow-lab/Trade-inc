# Trade Inc — Web Version

This folder contains a standalone, responsive website version of **Trade Inc** with zero build steps required.

## Included Features
- **Desk:** Live equity curve, simulated Market Watch sparklines, broker switcher, open position monitoring, Break-Even lock, and emergency Kill Switch.
- **Bots:** Create, toggle, and delete automated strategies (EMA Cross, RSI Reversion, Donchian Break, MACD Momentum).
- **Risk:** Daily drawdown gauge arc, floor-rounded Forex/CFD position size calculator, Fixed Pips or ATR volatility SL/TP, spread filter, consecutive loss limit, auto-halt circuit breaker test, and audit log.
- **Brokers:** IC Markets Raw default plus templates for Pepperstone Razor, OANDA v20, Eightcap, Interactive Brokers, and custom brokers.
- **Journal:** Closed trade log with Win Rate, Profit Factor, Net P&L, and All/Wins/Losses filters.

## Run Locally
Open `web/index.html` directly in any modern browser, or run:
```bash
python3 -m http.server 8000 --directory web
```
Then visit `http://localhost:8000`.

## Host Free on GitHub Pages
1. Push this project to GitHub using AI Studio's **GitHub** button.
2. In your GitHub repo, go to **Settings → Pages**.
3. Under **Build and deployment**, select **GitHub Actions** as the source.
4. The included **Deploy Trade Inc Web** workflow publishes the `web/` folder automatically on push to `main`/`master`.
