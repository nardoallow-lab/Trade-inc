/* Trade Inc — Standalone Web Terminal (mirrors Android app logic & risk rules) */
(() => {
  const STORAGE_KEY = 'trade_inc_web_state_v4';
  const MIN_DEPOSIT_USD = 10.0;
  const MAX_MANUAL_LOT = 6000.0;
  const MAX_BOT_LOSS_USD = 0.01;
  const BOT_MICRO_LOT = 0.01;

  const FAMOUS_TRADERS = [
    { id: 'richard_dennis_turtle', trader: 'Richard Dennis', era: '1983', nick: 'Turtle Trading', name: 'Dennis Turtle Breakout', cat: 'TREND', type: 'Turtle 20-Bar', symbol: 'XAUUSD', tf: '4h', rr: 3.0, rule: '20-bar Donchian channel breakout with volatility-aware sizing and trend confirmation.', quote: 'Cut losses fast, follow mechanical breakouts, and ride big trends.' },
    { id: 'richard_donchian_channel', trader: 'Richard Donchian', era: '1960s', nick: 'Father of Trend', name: 'Donchian 4-Week Rule', cat: 'TREND', type: 'Donchian Break', symbol: 'EURUSD', tf: '1h', rr: 2.5, rule: 'Breaks above/below prior 12-bar channel high/low aligned with primary trend.', quote: 'Never predict tops or bottoms — react systematically to new extremes.' },
    { id: 'ed_seykota_ema', trader: 'Ed Seykota', era: '1970s', nick: 'EMA Trend Pioneer', name: 'Seykota EMA Cross', cat: 'TREND', type: 'EMA Cross', symbol: 'USDJPY', tf: '4h', rr: 3.0, rule: 'Computerized fast/slow EMA(5/15) crossover riding persistent directional swings.', quote: 'The trend is your friend except at the end where it bends.' },
    { id: 'paul_tudor_jones', trader: 'Paul Tudor Jones', era: '1987', nick: 'Macro Defense', name: 'PTJ Asymmetric 5:1', cat: 'MACRO', type: 'PTJ Asymmetric', symbol: 'US30', tf: '1h', rr: 4.0, rule: 'Enters trend-side pullback recovery targeting asymmetric 4:1+ reward over risk.', quote: 'Play great defense first; risk 1 to aim for 5 when trend aligns.' },
    { id: 'george_soros_druck', trader: 'Soros & Druckenmiller', era: '1992', nick: 'Reflexive Macro', name: 'Soros Reflexive MACD', cat: 'MACRO', type: 'MACD Momentum', symbol: 'XAUUSD', tf: '4h', rr: 3.5, rule: 'MACD zero-line thrust confirming self-reinforcing reflexive momentum loops.', quote: 'When momentum confirms a trend, press strength and exit fast if broken.' },
    { id: 'bruce_kovner_defense', trader: 'Bruce Kovner', era: '1980s', nick: 'Caxton Macro', name: 'Kovner Defense Guard', cat: 'MACRO', type: 'Kovner Defense', symbol: 'AUDUSD', tf: '1h', rr: 2.5, rule: 'Demands strong trend (>=50%) plus disciplined pullback entry with strict stops.', quote: 'Under-trade, respect correlations, and know your exit before entry.' },
    { id: 'jim_simons_medallion', trader: 'Jim Simons', era: '1988', nick: 'Quant Medallion', name: 'Simons Z-Score Quant', cat: 'QUANT', type: 'Simons Z-Score', symbol: 'EURUSD', tf: '5m', rr: 1.5, rule: 'Rolling 20-bar statistical Z-score catches short-term anomalies aligned with drift.', quote: 'Follow statistically repeatable edges without emotional narrative.' },
    { id: 'john_bollinger_squeeze', trader: 'John Bollinger', era: '1980s', nick: 'Volatility Bands', name: 'Bollinger Squeeze', cat: 'QUANT', type: 'Bollinger Squeeze', symbol: 'EURUSD', tf: '15m', rr: 2.5, rule: 'Spots tight 20-bar band contraction and fires on breakout beyond ±1.8–2 std dev.', quote: 'Low volatility cycles precede explosive directional expansion.' },
    { id: 'tom_basso_serenity', trader: 'Tom Basso', era: '1990s', nick: 'Mr. Serenity', name: 'Basso Vol Parity', cat: 'QUANT', type: 'Basso Vol Parity', symbol: 'USDJPY', tf: '1h', rr: 2.5, rule: 'Steady EMA slope filtered by volatility stability so noisy spikes are skipped.', quote: 'Treat each trade as one data point in a large, emotion-free sample.' },
    { id: 'van_tharp_expectancy', trader: 'Dr. Van Tharp', era: '1990s', nick: 'R-Multiple Master', name: 'Tharp R-Expectancy', cat: 'QUANT', type: 'Tharp R-Multiple', symbol: 'XAUUSD', tf: '1h', rr: 3.5, rule: 'Targets high-R trend continuation setups designed for positive expectancy.', quote: 'Position sizing and R-multiple expectancy matter more than win rate.' },
    { id: 'mark_minervini_vcp', trader: 'Mark Minervini', era: '1997', nick: 'SEPA Champion', name: 'Minervini VCP Break', cat: 'BREAKOUT', type: 'Minervini VCP', symbol: 'US30', tf: '1h', rr: 3.0, rule: 'Volatility Contraction Pattern: last 5 bars compress tightly before breakout.', quote: 'Wait for tight consolidation inside a confirmed trend before buying.' },
    { id: 'nicolas_darvas_box', trader: 'Nicolas Darvas', era: '1950s', nick: 'Box Theory', name: 'Darvas Box Breakout', cat: 'BREAKOUT', type: 'Darvas Box', symbol: 'USDJPY', tf: '1h', rr: 2.5, rule: 'Draws a tight consolidation box and enters strictly on a clean breakout.', quote: 'Only participate when price climbs from one box cleanly into the next.' },
    { id: 'william_oneil_canslim', trader: "William O'Neil", era: '1960s', nick: 'CAN SLIM Breakout', name: "O'Neil Handle Thrust", cat: 'BREAKOUT', type: "O'Neil Handle", symbol: 'US30', tf: '4h', rr: 3.0, rule: 'Detects tight upper-range handle near 15-bar highs/lows and enters thrust.', quote: 'Buy strength emerging from sound bases with tight downside protection.' },
    { id: 'stan_weinstein_stage', trader: 'Stan Weinstein', era: '1988', nick: 'Stage Analysis', name: 'Weinstein Stage 2/4', cat: 'BREAKOUT', type: 'Weinstein Stage', symbol: 'EURUSD', tf: '4h', rr: 3.0, rule: 'Captures price leaving flat basing into advancing Stage 2 or declining Stage 4.', quote: 'Never fight the stage cycle; trade Stage 2 longs and Stage 4 shorts.' },
    { id: 'marty_schwartz_ema10', trader: 'Marty Schwartz', era: '1980s', nick: 'Pitbull Day Trader', name: 'Schwartz 10-EMA', cat: 'MOMENTUM', type: 'Schwartz 10-EMA', symbol: 'GBPUSD', tf: '15m', rr: 2.0, rule: 'Strict 10-EMA filter: long only above 10-EMA, short only below on reclaim/reject.', quote: 'Separate ego from trading and respect the 10-period EMA red light.' },
    { id: 'alexander_elder_triple', trader: 'Alexander Elder', era: '1993', nick: 'Triple Screen', name: 'Elder Triple Screen', cat: 'MOMENTUM', type: 'Elder 3-Screen', symbol: 'GBPUSD', tf: '1h', rr: 2.5, rule: 'Screen 1 trend EMA, Screen 2 RSI pullback in trend, Screen 3 momentum hook.', quote: 'Align Mind, Method, and Money with strict 2% trade / 6% monthly rules.' },
    { id: 'larry_williams_wr', trader: 'Larry Williams', era: '1987', nick: 'Championship Swing', name: 'Williams %R Thrust', cat: 'MOMENTUM', type: 'Williams %R', symbol: 'XAUUSD', tf: '15m', rr: 2.5, rule: '14-bar Williams %R hooks out of pullback extreme inside the primary trend.', quote: 'Time short-term swing extremes with the broader cyclical thrust.' },
    { id: 'linda_raschke_grail', trader: 'Linda Raschke', era: '1990s', nick: 'Market Wizard', name: 'Raschke Holy Grail', cat: 'MOMENTUM', type: 'Holy Grail Pullback', symbol: 'AUDUSD', tf: '15m', rr: 2.0, rule: 'Strong trend pulls back to kiss the 20-EMA, then breaks the prior candle extreme.', quote: 'Execute repeatable high-probability pullbacks in strong trend legs.' },
    { id: 'jesse_livermore_pivot', trader: 'Jesse Livermore', era: '1920s', nick: 'Classic Tape Reader', name: 'Livermore Pivot Point', cat: 'SMART_MONEY', type: 'Livermore Pivot', symbol: 'US30', tf: '15m', rr: 3.0, rule: 'Waits for price to clear a key prior swing pivot point with momentum.', quote: 'Big money is made by sitting tight on the line of least resistance.' },
    { id: 'ict_huddleston_fvg', trader: 'ICT (M. Huddleston)', era: '2010s', nick: 'Smart Money Concepts', name: 'ICT Liquidity & FVG', cat: 'SMART_MONEY', type: 'ICT Sweep & FVG', symbol: 'GBPUSD', tf: '5m', rr: 2.5, rule: 'Detects swing liquidity sweep followed by displacement imbalance (FVG) in trend.', quote: 'Track liquidity sweeps, market structure shifts, and fair value gaps.' },
  ];
  const STARTER_PACK_IDS = new Set(['richard_dennis_turtle', 'ed_seykota_ema', 'jim_simons_medallion', 'alexander_elder_triple', 'ict_huddleston_fvg']);
  const LEGEND_CATEGORIES = [['ALL', 'All'], ['TREND', 'Trend'], ['MACRO', 'Macro'], ['QUANT', 'Quant'], ['BREAKOUT', 'Breakout'], ['MOMENTUM', 'Momentum'], ['SMART_MONEY', 'Smart Money']];
  const FUNDAMENTAL_NOTES = [
    { trader: 'Warren Buffett', style: 'Value Investing', note: 'Long-term economic moats & margin of safety — suited for multi-year stocks, not intraday FX bots.' },
    { trader: 'Peter Lynch', style: 'GARP (PEG <= 1)', note: 'Fundamental retail research & earnings growth — not a price-candle algorithm.' },
    { trader: 'Ray Dalio', style: 'All Weather Risk Parity', note: 'Balances portfolio risk across bonds, gold, commodities & equities over macro debt cycles.' },
  ];

  const BROKER_PRESETS = [
    { key: 'ic_markets', name: 'IC Markets MT5', subtitle: 'Trusted MT5 · Raw spreads from 0.0p (Free login)', protocol: 'MT5 Bridge REST', demoHost: 'https://icmarkets-mt5-demo.tradeinc.app/v1', liveHost: 'https://icmarkets-mt5-live.tradeinc.app/v1', leverage: 500, commission: 7.0, accent: '#089981', trustedFreeMt5: true },
    { key: 'just_markets', name: 'JustMarkets MT5', subtitle: 'Trusted MT5 · Low-spread FX & metals (Free login)', protocol: 'MT5 Bridge REST', demoHost: 'https://justmarkets-mt5-demo.tradeinc.app/v1', liveHost: 'https://justmarkets-mt5-live.tradeinc.app/v1', leverage: 500, commission: 6.0, accent: '#2962FF', trustedFreeMt5: true },
    { key: 'pepperstone', name: 'Pepperstone Razor', subtitle: 'Low-latency FX & CFDs · Paid Pro plan required', protocol: 'cTrader Open API', demoHost: 'demo.pepperstone.ctraderapi.com', liveHost: 'live.pepperstone.ctraderapi.com', leverage: 500, commission: 7.0, accent: '#22D3EE', trustedFreeMt5: false },
    { key: 'oanda', name: 'OANDA v20', subtitle: 'Direct REST v20 execution · Paid Pro plan required', protocol: 'OANDA v20 REST', demoHost: 'https://api-fxpractice.oanda.com', liveHost: 'https://api-fxtrade.oanda.com', leverage: 50, commission: 0.0, accent: '#818CF8', trustedFreeMt5: false },
    { key: 'eightcap', name: 'Eightcap', subtitle: 'MT5 REST Bridge · Paid Pro plan required', protocol: 'MT5 Bridge REST', demoHost: 'https://eightcap-demo-bridge.example.com/v1', liveHost: 'https://eightcap-live-bridge.example.com/v1', leverage: 500, commission: 7.0, accent: '#F59E0B', trustedFreeMt5: false },
    { key: 'ibkr', name: 'Interactive Brokers', subtitle: 'Client Portal API · Paid Pro plan required', protocol: 'IBKR Client Portal', demoHost: 'https://localhost:5000/v1/api', liveHost: 'https://api.ibkr.com/v1/api', leverage: 50, commission: 4.0, accent: '#F23645', trustedFreeMt5: false },
    { key: 'custom', name: 'Custom Broker', subtitle: 'Any REST / MT5 / webhook endpoint · Paid Pro plan required', protocol: 'Custom REST / Webhook', demoHost: 'https://api.your-broker.com/orders', liveHost: 'https://api.your-broker.com/orders', leverage: 100, commission: 6.0, accent: '#94A3B8', trustedFreeMt5: false },
  ];

  const INSTRUMENTS = [
    { symbol: 'EURUSD', basePrice: 1.08420, pipSize: 0.0001, pipVal: 10.0, spread: 0.2, atr: 11.5, digits: 5, contract: 100000, vol: 0.00018 },
    { symbol: 'GBPUSD', basePrice: 1.26840, pipSize: 0.0001, pipVal: 10.0, spread: 0.4, atr: 15.2, digits: 5, contract: 100000, vol: 0.00024 },
    { symbol: 'USDJPY', basePrice: 154.320, pipSize: 0.01, pipVal: 6.48, spread: 0.3, atr: 18.0, digits: 3, contract: 100000, vol: 0.025 },
    { symbol: 'AUDUSD', basePrice: 0.65480, pipSize: 0.0001, pipVal: 10.0, spread: 0.3, atr: 10.4, digits: 5, contract: 100000, vol: 0.00016 },
    { symbol: 'XAUUSD', basePrice: 2642.50, pipSize: 0.10, pipVal: 10.0, spread: 1.1, atr: 24.5, digits: 2, contract: 100, vol: 0.42 },
    { symbol: 'US30', basePrice: 43120.0, pipSize: 1.0, pipVal: 1.0, spread: 1.4, atr: 65.0, digits: 1, contract: 1, vol: 9.5 },
  ];

  const specFor = (sym) => INSTRUMENTS.find((s) => s.symbol === sym) || INSTRUMENTS[0];
  const roundTo = (v, d = 2) => Number(v.toFixed(d));
  const fmtMoney = (v) => `${v < 0 ? '-' : ''}$${Math.abs(v).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
  const fmtSigned = (v) => `${v > 0 ? '+' : v < 0 ? '-' : ''}$${Math.abs(v).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
  const fmtPrice = (sym, v) => v.toFixed(specFor(sym).digits);
  const uid = () => Math.random().toString(36).slice(2, 10);

  function defaultState() {
    return {
      theme: 'dark',
      tab: 'desk',
      legendCategory: 'ALL',
      precisionMode: 75,
      inspectedSymbol: 'EURUSD',
      journalFilter: 'ALL',
      chartSymbol: 'EURUSD',
      chartTf: '15m',
      chartStyle: 'candles',
      showEma: true,
      showEma21: false,
      showGrid: true,
      showVolume: true,
      showTradeLines: true,
      quickRiskPct: 1.0,
      useManualLots: false,
      manualLots: 1,
      calc: { symbol: 'EURUSD', direction: 'BUY', riskPct: 1.0, slMode: 'ATR', slPips: 18, atrMult: 1.5, rr: 2.0 },
      brokers: [
        {
          id: 'ic_markets_web',
          key: 'ic_markets',
          name: 'IC Markets MT5',
          protocol: 'MT5 Bridge REST',
          environment: 'PAPER_DEMO',
          serverHost: 'https://icmarkets-mt5-demo.tradeinc.app/v1',
          accountNumber: 'ICM-501928',
          balance: 10000,
          leverage: 500,
          commission: 7.0,
          connected: true,
          isDefault: true,
        },
        {
          id: 'just_markets_web',
          key: 'just_markets',
          name: 'JustMarkets MT5',
          protocol: 'MT5 Bridge REST',
          environment: 'PAPER_DEMO',
          serverHost: 'https://justmarkets-mt5-demo.tradeinc.app/v1',
          accountNumber: 'JM-318402',
          balance: 10000,
          leverage: 500,
          commission: 6.0,
          connected: true,
          isDefault: false,
        },
      ],
      strategies: [
        {
          id: 'starter_dennis_turtle',
          name: 'Dennis Turtle Breakout',
          brokerId: 'ic_markets_web',
          brokerName: 'IC Markets MT5',
          symbol: 'XAUUSD',
          type: 'Turtle 20-Bar',
          timeframe: '4h',
          active: false,
          riskPct: 0.5,
          slMode: 'ATR',
          slValue: 1.5,
          rr: 3.0,
          lastSignal: 'Richard Dennis · Trend guard + 0.01 lot / -$0.01 cap',
          pnl: 0,
        },
        {
          id: 'starter_seykota_ema',
          name: 'Seykota EMA Cross',
          brokerId: 'ic_markets_web',
          brokerName: 'IC Markets MT5',
          symbol: 'USDJPY',
          type: 'EMA Cross',
          timeframe: '4h',
          active: false,
          riskPct: 0.5,
          slMode: 'ATR',
          slValue: 1.5,
          rr: 3.0,
          lastSignal: 'Ed Seykota · Trend guard + 0.01 lot / -$0.01 cap',
          pnl: 0,
        },
        {
          id: 'starter_ict_fvg',
          name: 'ICT Liquidity & FVG',
          brokerId: 'just_markets_web',
          brokerName: 'JustMarkets MT5',
          symbol: 'GBPUSD',
          type: 'ICT Sweep & FVG',
          timeframe: '5m',
          active: false,
          riskPct: 0.5,
          slMode: 'ATR',
          slValue: 1.5,
          rr: 2.5,
          lastSignal: 'ICT Huddleston · Trend guard + 0.01 lot / -$0.01 cap',
          pnl: 0,
        },
      ],
      trades: [],
      risk: {
        autoTrading: false,
        defaultRiskPct: 1.0,
        maxDailyDrawdownPct: 3.0,
        maxDailyLossUsd: 300,
        maxOpenPositions: 4,
        maxConsecutiveLosses: 3,
        maxSpreadPips: 1.8,
        maxLot: MAX_MANUAL_LOT,
        flattenOnHalt: true,
        breakEven: true,
        trailing: true,
        halted: false,
        haltReason: '',
        startingDailyEquity: 10000,
        consecutiveLosses: 0,
      },
      events: [
        { id: uid(), type: 'SYSTEM', severity: 'INFO', title: 'Trade Inc Web Ready', detail: 'MT5 charts, Light/Dark mode, 1–6000 manual lots, and trend-guarded bots with -$0.01 simulated cap active.' },
      ],
      equityCurve: [10000, 10000],
    };
  }

  function loadState() {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      if (raw) {
        const parsed = JSON.parse(raw);
        return { ...defaultState(), ...parsed, risk: { ...defaultState().risk, ...(parsed.risk || {}) } };
      }
    } catch (_) { /* ignore storage errors */ }
    return defaultState();
  }

  let state = loadState();
  const saveState = () => {
    try { localStorage.setItem(STORAGE_KEY, JSON.stringify(state)); } catch (_) {}
  };

  function applyTheme() {
    const t = state.theme === 'light' ? 'light' : 'dark';
    document.documentElement.dataset.theme = t;
    const btn = document.getElementById('theme-toggle-btn');
    if (btn) {
      btn.textContent = t === 'dark' ? '☀' : '☾';
      btn.title = t === 'dark' ? 'Switch to Light Mode' : 'Switch to Dark Mode';
    }
  }

  // Simulated market quotes
  const quotes = {};
  INSTRUMENTS.forEach((s) => {
    const history = Array.from({ length: 28 }, (_, i) => roundTo(s.basePrice + (i - 14) * s.vol * 0.12 + (Math.random() - 0.5) * s.vol * 1.4, s.digits));
    const mid = history[history.length - 1];
    const half = (s.spread * s.pipSize) / 2;
    quotes[s.symbol] = {
      symbol: s.symbol,
      bid: roundTo(mid - half, s.digits),
      ask: roundTo(mid + half, s.digits),
      spread: s.spread,
      atr: s.atr,
      changePct: roundTo(((mid - s.basePrice) / s.basePrice) * 100, 2),
      history,
    };
  });

  const activeBroker = () => state.brokers.find((b) => b.isDefault) || state.brokers[0];
  const openTrades = () => state.trades.filter((t) => t.status === 'OPEN');
  const closedTrades = () => state.trades.filter((t) => t.status === 'CLOSED');
  const isBotTrade = (t) => t.strategyId && t.strategyId !== 'manual' && t.strategyId !== 'chart';
  const clampBotPnl = (pnl) => (pnl < -MAX_BOT_LOSS_USD ? -MAX_BOT_LOSS_USD : roundTo(pnl, 2));

  function emaSeries(values, period) {
    if (!values.length) return [];
    const k = 2 / (period + 1);
    let acc = values[0];
    return values.map((v, i) => {
      if (i > 0) acc = v * k + acc * (1 - k);
      return acc;
    });
  }

  function analyzeTrend(q) {
    const prices = q.history || [];
    if (prices.length < 10) return { direction: 'SIDEWAYS', strength: 0, summary: 'Warming up trend buffer' };
    const e7 = emaSeries(prices, 7);
    const e21 = emaSeries(prices, Math.min(21, prices.length));
    const fast = e7[e7.length - 1];
    const slow = e21[e21.length - 1];
    const prevFast = e7[Math.max(0, e7.length - 4)];
    const spreadRatio = (fast - slow) / Math.max(1e-6, slow);
    const slope = (fast - prevFast) / Math.max(1e-6, prevFast);
    const tail = prices.slice(-9);
    let up = 0, down = 0;
    for (let i = 1; i < tail.length; i++) {
      if (tail[i] > tail[i - 1]) up++;
      else if (tail[i] < tail[i - 1]) down++;
    }
    const dom = Math.abs(up - down) / Math.max(1, up + down);
    const strength = Math.min(100, Math.max(0, Math.round(dom * 65 + Math.min(45, Math.abs(spreadRatio) * 38000))));
    if (fast > slow && slope >= 0 && up >= down && strength >= 30) {
      return { direction: 'BULLISH', strength, summary: `Uptrend confirmed (${strength}% · EMA7>EMA21)` };
    }
    if (fast < slow && slope <= 0 && down >= up && strength >= 30) {
      return { direction: 'BEARISH', strength, summary: `Downtrend confirmed (${strength}% · EMA7<EMA21)` };
    }
    return { direction: 'SIDEWAYS', strength, summary: `Sideways/choppy (${strength}%) — bots holding` };
  }

  function calcRsi(values) {
    if (values.length < 2) return 50;
    let gains = 0, losses = 0;
    for (let i = 1; i < values.length; i++) {
      const d = values[i] - values[i - 1];
      if (d > 0) gains += d; else losses -= d;
    }
    if (losses === 0) return 100;
    return 100 - 100 / (1 + gains / losses);
  }

  function calcStd(values, mean) {
    if (!values.length) return 0;
    return Math.sqrt(values.reduce((acc, v) => acc + (v - mean) * (v - mean), 0) / values.length);
  }

  function scoreDirection(q, prices, dir, maxSpread) {
    const isBuy = dir === 'BUY';
    const last = prices[prices.length - 1];
    const prev = prices[prices.length - 2];
    const e7 = emaSeries(prices, 7);
    const e21 = emaSeries(prices, Math.min(21, prices.length));
    const fastNow = e7[e7.length - 1];
    const fastPrev = e7[Math.max(0, e7.length - 3)];
    const fastOlder = e7[Math.max(0, e7.length - 5)];
    const slowNow = e21[e21.length - 1];

    // 1. EMA Stack (20)
    const fullStack = isBuy ? (last > fastNow && fastNow > slowNow) : (last < fastNow && fastNow < slowNow);
    const partStack = isBuy ? fastNow > slowNow : fastNow < slowNow;
    const emaPts = fullStack ? 20 : partStack ? 12 : 0;

    // 2. Slope & Acceleration (18)
    const s1 = fastNow - fastPrev, s2 = fastPrev - fastOlder;
    const slopeAligned = isBuy ? s1 > 0 : s1 < 0;
    const accel = isBuy ? (s1 >= s2 && s1 > 0) : (s1 <= s2 && s1 < 0);
    const slopePts = accel ? 18 : slopeAligned ? 12 : 0;

    // 3. Market Structure HH/HL or LH/LL (18)
    const win14 = prices.slice(-14);
    const halfA = win14.slice(0, 7), halfB = win14.slice(7);
    const hh = Math.max(...halfB) >= Math.max(...halfA), hl = Math.min(...halfB) >= Math.min(...halfA);
    const lh = Math.max(...halfB) <= Math.max(...halfA), ll = Math.min(...halfB) <= Math.min(...halfA);
    const structPts = isBuy ? ((hh && hl) ? 18 : (hh || hl) ? 10 : 0) : ((lh && ll) ? 18 : (lh || ll) ? 10 : 0);

    // 4. Bar Conviction (16)
    const tail = prices.slice(-9);
    let aligned = 0, total = 0;
    for (let i = 1; i < tail.length; i++) {
      if (tail[i] !== tail[i - 1]) {
        total++;
        if ((isBuy && tail[i] > tail[i - 1]) || (!isBuy && tail[i] < tail[i - 1])) aligned++;
      }
    }
    const ratio = aligned / Math.max(1, total);
    const convPts = ratio >= 0.72 ? 16 : ratio >= 0.58 ? 11 : ratio >= 0.45 ? 6 : 0;

    // 5. RSI Sweet-Spot (14)
    const rsiVal = calcRsi(prices.slice(-15));
    const rsiPts = isBuy
      ? ((rsiVal >= 45 && rsiVal <= 69) ? 14 : (rsiVal >= 38 && rsiVal <= 76) ? 9 : rsiVal >= 80 ? 0 : 3)
      : ((rsiVal >= 31 && rsiVal <= 55) ? 14 : (rsiVal >= 24 && rsiVal <= 62) ? 9 : rsiVal <= 20 ? 0 : 3);

    // 6. Vol & Spread Efficiency (14)
    const rec = prices.slice(-10);
    const steps = rec.slice(1).map((v, i) => Math.abs(v - rec[i]));
    const avgStep = Math.max(1e-9, steps.reduce((a, b) => a + b, 0) / Math.max(1, steps.length));
    const cleanVol = Math.abs(last - prev) <= avgStep * 2.1;
    const spreadOk = q.spread <= maxSpread;
    const tightSpread = q.spread <= maxSpread * 0.85;
    const volPts = (cleanVol ? 8 : 2) + (tightSpread ? 6 : spreadOk ? 3 : 0);

    const factors = [
      { name: 'EMA Stack', passed: emaPts >= 12, score: emaPts, max: 20, detail: fullStack ? 'Price·EMA7·EMA21' : partStack ? 'EMA7/21 aligned' : 'Unaligned' },
      { name: 'Slope', passed: slopePts >= 12, score: slopePts, max: 18, detail: accel ? 'Accelerating' : slopeAligned ? 'Aligned' : 'Flat/opposed' },
      { name: 'Structure', passed: structPts >= 10, score: structPts, max: 18, detail: isBuy ? ((hh && hl) ? 'HH + HL' : 'Partial') : ((lh && ll) ? 'LH + LL' : 'Partial') },
      { name: 'Conviction', passed: convPts >= 11, score: convPts, max: 16, detail: `${Math.round(ratio * 100)}% aligned bars` },
      { name: 'RSI Zone', passed: rsiPts >= 9, score: rsiPts, max: 14, detail: `RSI ${rsiVal.toFixed(0)}` },
      { name: 'Vol/Spread', passed: volPts >= 11, score: volPts, max: 14, detail: `${q.spread.toFixed(1)}p · ${cleanVol ? 'Clean' : 'Spike'}` },
    ];
    return { score: emaPts + slopePts + structPts + convPts + rsiPts + volPts, factors, rsiVal };
  }

  function judgeMarket(q, maxSpread = state.risk.maxSpreadPips, minScore = state.precisionMode || 75) {
    const tr = analyzeTrend(q);
    const prices = q.history || [];
    if (prices.length < 14) {
      return { action: null, verdict: 'HOLD', score: 0, minScore, qualified: false, trend: tr, factors: [], blockReason: `Warming up (${prices.length}/14 ticks)` };
    }
    const b = scoreDirection(q, prices, 'BUY', maxSpread);
    const s = scoreDirection(q, prices, 'SELL', maxSpread);
    const bestDir = b.score >= s.score ? 'BUY' : 'SELL';
    const best = bestDir === 'BUY' ? b : s;
    const score = Math.min(100, Math.max(0, best.score));
    const slowEma = emaSeries(prices, Math.min(21, prices.length)).at(-1);
    const rec = prices.slice(-12);
    const steps = rec.slice(1).map((v, i) => Math.abs(v - rec[i]));
    const avgStep = Math.max(1e-9, steps.reduce((a, v) => a + v, 0) / Math.max(1, steps.length));
    const overextended = Math.abs(prices.at(-1) - slowEma) > avgStep * 9.5 && Math.abs(prices.at(-1) - prices.at(-2)) > avgStep * 2.1;

    let blockReason = null;
    if (tr.direction === 'SIDEWAYS') blockReason = 'Sideways/choppy regime';
    else if (q.spread > maxSpread) blockReason = `Spread ${q.spread.toFixed(1)}p > max ${maxSpread.toFixed(1)}p`;
    else if ((bestDir === 'BUY' && best.rsiVal >= 78) || (bestDir === 'SELL' && best.rsiVal <= 22)) blockReason = `RSI extreme (${best.rsiVal.toFixed(0)}) — avoiding chase`;
    else if (overextended) blockReason = 'Overextended from EMA21 — waiting for pullback';
    else if (score < minScore) blockReason = `Confluence ${score}% below ${minScore}% gate`;
    else if ((tr.direction === 'BULLISH' && bestDir !== 'BUY') || (tr.direction === 'BEARISH' && bestDir !== 'SELL')) blockReason = 'Conflicts with primary trend';

    const qualified = !blockReason;
    return { action: qualified ? bestDir : null, verdict: qualified ? bestDir : 'HOLD', score, minScore, qualified, trend: tr, factors: best.factors, blockReason };
  }

  function evaluateLegendStrategy(strat, q) {
    const prices = q.history || [];
    if (prices.length < 14) return null;
    const judgment = judgeMarket(q, state.risk.maxSpreadPips, state.precisionMode || 75);
    const tr = judgment.trend;
    if (!judgment.qualified || !judgment.action) return null;

    const last = prices[prices.length - 1];
    const prev = prices[prices.length - 2];
    const prev2 = prices[prices.length - 3];
    const avg = (arr) => arr.reduce((a, b) => a + b, 0) / Math.max(1, arr.length);
    let raw = null;

    if (strat.type === 'Turtle 20-Bar' || strat.type === 'Donchian Break') {
      const n = Math.min(prices.length - 1, strat.type === 'Turtle 20-Bar' ? 20 : 12);
      const win = prices.slice(-1 - n, -1);
      if (last > Math.max(...win)) raw = ['BUY', `${strat.type} high`];
      else if (last < Math.min(...win)) raw = ['SELL', `${strat.type} low`];
    } else if (strat.type === 'EMA Cross') {
      const f = emaSeries(prices, 5), s = emaSeries(prices, 15);
      if (f[f.length - 2] <= s[s.length - 2] && f[f.length - 1] > s[s.length - 1]) raw = ['BUY', 'EMA(5/15) bullish cross'];
      else if (f[f.length - 2] >= s[s.length - 2] && f[f.length - 1] < s[s.length - 1]) raw = ['SELL', 'EMA(5/15) bearish cross'];
    } else if (strat.type === 'MACD Momentum') {
      const mNow = emaSeries(prices, 6).at(-1) - emaSeries(prices, 13).at(-1);
      const mPrev = emaSeries(prices.slice(0, -1), 6).at(-1) - emaSeries(prices.slice(0, -1), 13).at(-1);
      if (mNow > 0 && mNow >= mPrev) raw = ['BUY', 'Reflexive MACD thrust up'];
      else if (mNow < 0 && mNow <= mPrev) raw = ['SELL', 'Reflexive MACD thrust down'];
    } else if (strat.type === 'RSI Reversion') {
      const rv = calcRsi(prices.slice(-15));
      if (rv <= 35) raw = ['BUY', `RSI pullback (${rv.toFixed(1)})`];
      else if (rv >= 65) raw = ['SELL', `RSI rally (${rv.toFixed(1)})`];
    } else if (strat.type === 'PTJ Asymmetric') {
      const slow = emaSeries(prices, Math.min(21, prices.length)).at(-1);
      if (tr.direction === 'BULLISH' && last > slow && prev <= prev2 && last > prev) raw = ['BUY', 'PTJ asymmetric rebound'];
      else if (tr.direction === 'BEARISH' && last < slow && prev >= prev2 && last < prev) raw = ['SELL', 'PTJ asymmetric reject'];
    } else if (strat.type === 'Schwartz 10-EMA') {
      const e10 = emaSeries(prices, 10);
      if (last > e10.at(-1) && prev <= e10.at(-2)) raw = ['BUY', 'Schwartz 10-EMA reclaim'];
      else if (last < e10.at(-1) && prev >= e10.at(-2)) raw = ['SELL', 'Schwartz 10-EMA reject'];
    } else if (strat.type === 'Bollinger Squeeze') {
      const win = prices.slice(-18), m = avg(win), sd = calcStd(win, m);
      if (last >= m + 1.8 * sd) raw = ['BUY', 'Bollinger squeeze break up'];
      else if (last <= m - 1.8 * sd) raw = ['SELL', 'Bollinger squeeze break down'];
    } else if (strat.type === 'Elder 3-Screen') {
      const rv = calcRsi(prices.slice(-14));
      if (tr.direction === 'BULLISH' && rv >= 32 && rv <= 58 && last > prev) raw = ['BUY', `Elder 3-Screen hook (${rv.toFixed(0)})`];
      else if (tr.direction === 'BEARISH' && rv >= 42 && rv <= 68 && last < prev) raw = ['SELL', `Elder 3-Screen hook (${rv.toFixed(0)})`];
    } else if (strat.type === 'Williams %R') {
      const wr = (arr) => { const hi = Math.max(...arr), lo = Math.min(...arr); return ((hi - arr.at(-1)) / Math.max(1e-9, hi - lo)) * -100; };
      const wNow = wr(prices.slice(-14)), wPrev = wr(prices.slice(-15, -1));
      if (wPrev <= -65 && wNow > wPrev) raw = ['BUY', `Williams %R hook (${wNow.toFixed(0)})`];
      else if (wPrev >= -35 && wNow < wPrev) raw = ['SELL', `Williams %R drop (${wNow.toFixed(0)})`];
    } else if (strat.type === 'Holy Grail Pullback') {
      const e20 = emaSeries(prices, Math.min(20, prices.length)).at(-1);
      const tol = (Math.max(...prices) - Math.min(...prices)) * 0.22;
      if (Math.abs(prev - e20) <= tol) {
        if (tr.direction === 'BULLISH' && last > prev) raw = ['BUY', 'Holy Grail 20-EMA bounce'];
        else if (tr.direction === 'BEARISH' && last < prev) raw = ['SELL', 'Holy Grail 20-EMA fade'];
      }
    } else if (strat.type === 'Minervini VCP' || strat.type === 'Darvas Box' || strat.type === "O'Neil Handle") {
      const tight = prices.slice(-6, -1), prior = prices.slice(-16, -6);
      const tSpan = Math.max(...tight) - Math.min(...tight);
      const pSpan = Math.max(1e-9, Math.max(...prior) - Math.min(...prior));
      if (tSpan <= pSpan * 0.78) {
        if (last > Math.max(...tight)) raw = ['BUY', `${strat.type} break up`];
        else if (last < Math.min(...tight)) raw = ['SELL', `${strat.type} break down`];
      }
    } else if (strat.type === 'Livermore Pivot' || strat.type === 'Weinstein Stage') {
      const win = prices.slice(-11, -1);
      if (last > Math.max(...win) && last > prev) raw = ['BUY', `${strat.type} breakout`];
      else if (last < Math.min(...win) && last < prev) raw = ['SELL', `${strat.type} breakdown`];
    } else if (strat.type === 'Simons Z-Score') {
      const win = prices.slice(-20), m = avg(win), sd = Math.max(1e-9, calcStd(win, m)), z = (last - m) / sd;
      if (z <= -1.25) raw = ['BUY', `Simons Z-score dip (${z.toFixed(2)})`];
      else if (z >= 1.25) raw = ['SELL', `Simons Z-score pop (+${z.toFixed(2)})`];
    } else if (strat.type === 'ICT Sweep & FVG') {
      const bullDisp = last > prev && prev > prev2;
      const bearDisp = last < prev && prev < prev2;
      const midAvg = avg(prices.slice(-13, -3));
      if (bullDisp && last > midAvg) raw = ['BUY', 'ICT bullish FVG displacement'];
      else if (bearDisp && last < midAvg) raw = ['SELL', 'ICT bearish FVG displacement'];
    } else if (strat.type === 'Kovner Defense' || strat.type === 'Tharp R-Multiple') {
      const minStr = strat.type === 'Kovner Defense' ? 50 : 45;
      if (tr.strength >= minStr) {
        if (tr.direction === 'BULLISH' && last > prev) raw = ['BUY', `${strat.type} entry`];
        else if (tr.direction === 'BEARISH' && last < prev) raw = ['SELL', `${strat.type} entry`];
      }
    } else if (strat.type === 'Basso Vol Parity') {
      const recent = prices.slice(-10);
      const steps = recent.slice(1).map((v, i) => Math.abs(v - recent[i]));
      const avgStep = Math.max(1e-9, avg(steps));
      if (Math.abs(last - prev) <= avgStep * 2.2) {
        raw = [tr.direction === 'BULLISH' ? 'BUY' : 'SELL', 'Basso steady-vol entry'];
      }
    }

    if (!raw) return null;
    if (raw[0] !== judgment.action) return null;
    return { direction: raw[0], summary: `${raw[1]} · Precision ${judgment.score}%`, trend: tr, judgment };
  }

  function floatingPnl(trade) {
    const q = quotes[trade.symbol];
    const s = specFor(trade.symbol);
    if (!q) return 0;
    const exit = trade.direction === 'BUY' ? q.bid : q.ask;
    const delta = trade.direction === 'BUY' ? exit - trade.entry : trade.entry - exit;
    return roundTo((delta / s.pipSize) * s.pipVal * trade.lots, 2);
  }

  function usedMargin() {
    const lev = (activeBroker()?.leverage || 500);
    return roundTo(openTrades().reduce((acc, t) => {
      const s = specFor(t.symbol);
      const notional = t.lots * s.contract * (s.symbol.startsWith('USD') ? 1 : t.entry);
      return acc + notional / lev;
    }, 0), 2);
  }

  function liveEquity() {
    const bal = activeBroker()?.balance ?? state.risk.startingDailyEquity;
    const flt = openTrades().reduce((sum, t) => sum + (isBotTrade(t) ? clampBotPnl(floatingPnl(t)) : floatingPnl(t)), 0);
    return roundTo(bal + flt, 2);
  }

  function drawdownStatus(eq = liveEquity()) {
    const start = Math.max(1, state.risk.startingDailyEquity);
    const ddUsd = roundTo(Math.max(0, start - eq), 2);
    const ddPct = roundTo((ddUsd / start) * 100, 2);
    const capUsd = Math.max(1, Math.min(start * (state.risk.maxDailyDrawdownPct / 100), state.risk.maxDailyLossUsd));
    const remaining = roundTo(Math.max(0, capUsd - ddUsd), 2);
    const ratio = Math.min(1, Math.max(0, ddUsd / capUsd));
    let reason = null;
    if (ddPct >= state.risk.maxDailyDrawdownPct) reason = `Daily drawdown ${ddPct.toFixed(2)}% hit ${state.risk.maxDailyDrawdownPct.toFixed(1)}% limit.`;
    else if (ddUsd >= state.risk.maxDailyLossUsd) reason = `Daily loss $${ddUsd.toFixed(2)} hit $${state.risk.maxDailyLossUsd.toFixed(0)} cap.`;
    else if (state.risk.consecutiveLosses >= state.risk.maxConsecutiveLosses) reason = `Consecutive loss streak (${state.risk.maxConsecutiveLosses}) reached.`;
    return { start, eq, ddUsd, ddPct, remaining, ratio, breached: Boolean(reason), reason };
  }

  function calculatePlan(opts = state.calc, broker = activeBroker(), overrideLots = null) {
    const q = quotes[opts.symbol];
    const s = specFor(opts.symbol);
    const eq = Math.max(0, broker?.balance ?? 10000);
    const targetRisk = eq * (opts.riskPct / 100);
    const slPips = roundTo(Math.max(4, opts.slMode === 'ATR' ? q.atr * opts.atrMult : opts.slPips), 1);
    const tpPips = roundTo(slPips * opts.rr, 1);
    const entry = opts.direction === 'BUY' ? q.ask : q.bid;
    const slPrice = roundTo(opts.direction === 'BUY' ? entry - slPips * s.pipSize : entry + slPips * s.pipSize, s.digits);
    const tpPrice = roundTo(opts.direction === 'BUY' ? entry + tpPips * s.pipSize : entry - tpPips * s.pipSize, s.digits);
    const riskPerLot = slPips * s.pipVal + (broker?.commission ?? 0);
    const rawLots = overrideLots != null ? Math.min(MAX_MANUAL_LOT, Math.max(0.01, Number(overrideLots) || 1)) : (targetRisk / Math.max(1e-6, riskPerLot));
    const floored = Math.floor(rawLots * 100) / 100;
    const maxCap = Math.min(MAX_MANUAL_LOT, Math.max(0.01, state.risk.maxLot || MAX_MANUAL_LOT));
    const lots = roundTo(Math.min(floored, maxCap), 2);
    const estLoss = roundTo(lots * riskPerLot, 2);
    const estProfit = roundTo(lots * Math.max(0, tpPips * s.pipVal - (broker?.commission ?? 0)), 2);
    const marginReq = roundTo((lots * s.contract * (s.symbol.startsWith('USD') ? 1 : entry)) / Math.max(1, broker?.leverage || 500), 2);
    let blockReason = null;
    if (state.risk.halted) blockReason = `Trading halted: ${state.risk.haltReason || 'Circuit breaker active.'}`;
    else if (!broker?.connected) blockReason = `${broker?.name || 'Broker'} is disabled.`;
    else if (eq < MIN_DEPOSIT_USD) blockReason = `Minimum $${MIN_DEPOSIT_USD.toFixed(2)} deposit required before trades can start (current: ${fmtMoney(eq)}).`;
    else if (openTrades().length >= state.risk.maxOpenPositions) blockReason = `Max open positions (${state.risk.maxOpenPositions}) reached.`;
    else if (q.spread > state.risk.maxSpreadPips) blockReason = `Spread ${q.spread.toFixed(1)}p exceeds max ${state.risk.maxSpreadPips.toFixed(1)}p.`;
    else if (lots < 0.01) blockReason = 'Risk/SL yields below 0.01 lot minimum.';
    else if (marginReq > eq - usedMargin()) blockReason = `Insufficient free margin (${fmtMoney(eq - usedMargin())} avail, ${fmtMoney(marginReq)} req).`;
    return { symbol: s.symbol, direction: opts.direction, lots: lots >= 0.01 ? lots : 0, entry, slPrice, tpPrice, slPips, tpPips, estLoss, estProfit, marginReq, allowed: !blockReason, blockReason };
  }

  function logEvent(type, severity, title, detail) {
    state.events.unshift({ id: uid(), type, severity, title, detail });
    state.events = state.events.slice(0, 30);
  }

  let toastTimer = null;
  function toast(msg) {
    const el = document.getElementById('toast');
    el.textContent = msg;
    el.classList.remove('hidden');
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => el.classList.add('hidden'), 3200);
  }

  function closeTrade(trade, reason) {
    if (trade.status === 'CLOSED') return;
    const q = quotes[trade.symbol];
    const rawPnl = floatingPnl(trade);
    const pnl = isBotTrade(trade) ? clampBotPnl(rawPnl) : rawPnl;
    trade.status = 'CLOSED';
    trade.exitPrice = trade.direction === 'BUY' ? q.bid : q.ask;
    trade.pnlUsd = pnl;
    trade.rMultiple = roundTo(pnl / Math.max(0.01, trade.riskUsd), 2);
    trade.closeReason = reason;
    const broker = state.brokers.find((b) => b.id === trade.brokerId) || activeBroker();
    if (broker) broker.balance = roundTo(Math.max(0, broker.balance + pnl), 2);
    state.risk.consecutiveLosses = pnl < 0 ? state.risk.consecutiveLosses + 1 : 0;
    const strat = state.strategies.find((s) => s.id === trade.strategyId);
    if (strat) strat.pnl = roundTo(strat.pnl + pnl, 2);
    saveState();
    toast(`Closed ${trade.symbol} (${fmtSigned(pnl)} · ${reason})`);
  }

  function triggerHalt(reason) {
    state.risk.halted = true;
    state.risk.autoTrading = false;
    state.risk.haltReason = reason;
    logEvent('DRAWDOWN_HALT', 'CRITICAL', 'Circuit Breaker Halt', reason);
    if (state.risk.flattenOnHalt) openTrades().forEach((t) => closeTrade(t, 'DD_HALT'));
    saveState();
    toast(`CIRCUIT BREAKER: ${reason}`);
  }

  function palette() {
    const light = state.theme === 'light';
    return light ? {
      bull: '#00A86B',
      bear: '#E11D48',
      cyan: '#0284C7',
      amber: '#D97706',
      grid: '#E2E8F0',
      axisInk: '#475569',
      badgeBullInk: '#FFFFFF',
      badgeBearInk: '#FFFFFF',
      track: '#E2E8F0',
    } : {
      bull: '#00FF9C',
      bear: '#FF2E54',
      cyan: '#00E5FF',
      amber: '#FFB020',
      grid: '#121F36',
      axisInk: '#8CA2C4',
      badgeBullInk: '#03140D',
      badgeBearInk: '#FFFFFF',
      track: '#15213A',
    };
  }

  function equitySvg(points, color) {
    if (points.length < 2) return '';
    const min = Math.min(...points), max = Math.max(...points), span = Math.max(1, max - min);
    const w = 640, h = 110;
    const coords = points.map((v, i) => `${((i / (points.length - 1)) * w).toFixed(1)},${(h - (((v - min) / span) * (h * 0.8) + h * 0.1)).toFixed(1)}`).join(' ');
    const area = `0,${h} ${coords} ${w},${h}`;
    return `<svg viewBox="0 0 ${w} ${h}" style="width:100%;height:110px;display:block">
      <defs><linearGradient id="eqGrad" x1="0" y1="0" x2="0" y2="1"><stop offset="0%" stop-color="${color}" stop-opacity="0.28"/><stop offset="100%" stop-color="${color}" stop-opacity="0"/></linearGradient></defs>
      <polygon points="${area}" fill="url(#eqGrad)"></polygon>
      <polyline points="${coords}" fill="none" stroke="${color}" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"></polyline>
    </svg>`;
  }

  function sparkSvg(points, color) {
    const min = Math.min(...points), max = Math.max(...points), span = Math.max(1e-6, max - min);
    const w = 72, h = 26;
    const coords = points.map((v, i) => `${((i / (points.length - 1)) * w).toFixed(1)},${(h - (((v - min) / span) * (h * 0.8) + h * 0.1)).toFixed(1)}`).join(' ');
    return `<svg viewBox="0 0 ${w} ${h}" width="${w}" height="${h}"><polyline points="${coords}" fill="none" stroke="${color}" stroke-width="1.8" stroke-linecap="round"/></svg>`;
  }

  function gaugeSvg(dd) {
    const p = palette();
    const color = dd.breached || dd.ratio >= 0.9 ? p.bear : dd.ratio >= 0.6 ? p.amber : p.bull;
    const r = 74, circ = Math.PI * r, offset = circ * (1 - dd.ratio);
    return `<div style="display:flex;flex-direction:column;align-items:center;padding:6px 0">
      <svg viewBox="0 0 180 105" width="210" height="122">
        <path d="M 16 94 A 74 74 0 0 1 164 94" fill="none" stroke="${p.track}" stroke-width="14" stroke-linecap="round"/>
        <path d="M 16 94 A 74 74 0 0 1 164 94" fill="none" stroke="${color}" stroke-width="14" stroke-linecap="round" stroke-dasharray="${circ}" stroke-dashoffset="${offset}"/>
        <text x="90" y="76" text-anchor="middle" fill="${color}" font-family="JetBrains Mono" font-size="24" font-weight="700">${dd.ddPct.toFixed(2)}%</text>
        <text x="90" y="95" text-anchor="middle" fill="${p.cyan}" font-family="JetBrains Mono" font-size="10">of ${state.risk.maxDailyDrawdownPct.toFixed(1)}% max</text>
      </svg>
    </div>`;
  }

  function candleSvg(quote, openSymTrades) {
    const pal = palette();
    const s = specFor(quote.symbol);
    const prices = quote.history;
    const candles = [];
    for (let i = 1; i < prices.length; i++) {
      const open = prices[i - 1];
      const close = i === prices.length - 1 ? quote.bid : prices[i];
      const seed = (Math.abs(Math.floor(open * 100000 + i * 37)) % 100) / 100;
      const wick = s.vol * 0.95;
      const high = Math.max(open, close) + wick * (0.35 + seed * 0.8);
      const low = Math.min(open, close) - wick * (0.35 + (1 - seed) * 0.8);
      const vol = (Math.max(s.pipSize * 0.2, high - low) / s.vol) * (35 + seed * 65);
      candles.push({ open, close, high, low, vol });
    }
    let lo = Math.min(...candles.map((c) => c.low));
    let hi = Math.max(...candles.map((c) => c.high));
    if (state.showTradeLines) {
      openSymTrades.forEach((t) => {
        lo = Math.min(lo, t.entry, t.sl, t.tp);
        hi = Math.max(hi, t.entry, t.sl, t.tp);
      });
    }
    const pad = Math.max(s.pipSize * 8, hi - lo) * 0.14;
    lo -= pad; hi += pad;
    const span = Math.max(s.pipSize, hi - lo);
    const W = 760, plotW = 682, H = 256, padY = 12;
    const plotH = state.showVolume ? (H - padY * 2) * 0.80 : (H - padY * 2);
    const yOf = (p) => padY + ((hi - p) / span) * plotH;
    const step = plotW / Math.max(1, candles.length);
    const bodyW = Math.max(4, Math.min(16, step * 0.62));
    const maxVol = Math.max(1, ...candles.map((c) => c.vol));
    const last = candles[candles.length - 1];
    const isBull = last.close >= last.open;
    const liveColor = isBull ? pal.bull : pal.bear;
    const liveBadgeInk = isBull ? pal.badgeBullInk : pal.badgeBearInk;

    let grid = '';
    for (let i = 0; i <= 4; i++) {
      const y = padY + (i / 4) * plotH;
      const p = hi - (i / 4) * span;
      if (state.showGrid) grid += `<line x1="0" y1="${y}" x2="${plotW}" y2="${y}" stroke="${pal.grid}" stroke-width="1"/>`;
      grid += `<text x="${W - 6}" y="${y + 3}" text-anchor="end" fill="${pal.axisInk}" font-family="JetBrains Mono" font-size="10">${fmtPrice(quote.symbol, p)}</text>`;
    }
    if (state.showGrid) {
      for (let i = 1; i < 5; i++) {
        const x = (i / 5) * plotW;
        grid += `<line x1="${x}" y1="${padY}" x2="${x}" y2="${H - padY}" stroke="${pal.grid}" stroke-width="1"/>`;
      }
    }

    const volBars = state.showVolume ? candles.map((c, i) => {
      const cx = i * step + step / 2;
      const col = c.close >= c.open ? pal.bull : pal.bear;
      const bh = Math.max(2, (c.vol / maxVol) * (H * 0.2));
      return `<rect x="${cx - bodyW / 2}" y="${H - padY - bh}" width="${bodyW}" height="${bh}" fill="${col}" opacity="0.26"/>`;
    }).join('') : '';

    let series = '';
    if (state.chartStyle === 'bars') {
      const tw = Math.max(3, Math.min(8, step * 0.34));
      series = candles.map((c, i) => {
        const cx = i * step + step / 2;
        const col = c.close >= c.open ? pal.bull : pal.bear;
        return `<line x1="${cx}" y1="${yOf(c.high)}" x2="${cx}" y2="${yOf(c.low)}" stroke="${col}" stroke-width="1.6"/>
          <line x1="${cx - tw}" y1="${yOf(c.open)}" x2="${cx}" y2="${yOf(c.open)}" stroke="${col}" stroke-width="1.6"/>
          <line x1="${cx}" y1="${yOf(c.close)}" x2="${cx + tw}" y2="${yOf(c.close)}" stroke="${col}" stroke-width="1.6"/>`;
      }).join('');
    } else if (state.chartStyle === 'line') {
      const pts = candles.map((c, i) => `${(i * step + step / 2).toFixed(1)},${yOf(c.close).toFixed(1)}`).join(' ');
      const area = `${(step / 2).toFixed(1)},${padY + plotH} ${pts} ${((candles.length - 1) * step + step / 2).toFixed(1)},${padY + plotH}`;
      series = `<defs><linearGradient id="lnGrad" x1="0" y1="0" x2="0" y2="1"><stop offset="0%" stop-color="${liveColor}" stop-opacity="0.26"/><stop offset="100%" stop-color="${liveColor}" stop-opacity="0"/></linearGradient></defs>
        <polygon points="${area}" fill="url(#lnGrad)"/>
        <polyline points="${pts}" fill="none" stroke="${liveColor}" stroke-width="2.2" stroke-linecap="round"/>`;
    } else {
      series = candles.map((c, i) => {
        const cx = i * step + step / 2;
        const col = c.close >= c.open ? pal.bull : pal.bear;
        const yTop = yOf(Math.max(c.open, c.close));
        const yBot = yOf(Math.min(c.open, c.close));
        return `<line x1="${cx}" y1="${yOf(c.high)}" x2="${cx}" y2="${yOf(c.low)}" stroke="${col}" stroke-width="1.4"/>
          <rect x="${cx - bodyW / 2}" y="${yTop}" width="${bodyW}" height="${Math.max(2, yBot - yTop)}" fill="${col}"/>`;
      }).join('');
    }

    const closes = candles.map((c) => c.close);
    let emaLine = '';
    if (state.showEma && closes.length > 1) {
      const e7 = emaSeries(closes, 7);
      const pts = e7.map((v, i) => `${(i * step + step / 2).toFixed(1)},${yOf(v).toFixed(1)}`).join(' ');
      emaLine += `<polyline points="${pts}" fill="none" stroke="${pal.cyan}" stroke-width="1.8" opacity="0.92"/>`;
    }
    if (state.showEma21 && closes.length > 1) {
      const e21 = emaSeries(closes, 21);
      const pts = e21.map((v, i) => `${(i * step + step / 2).toFixed(1)},${yOf(v).toFixed(1)}`).join(' ');
      emaLine += `<polyline points="${pts}" fill="none" stroke="${pal.amber}" stroke-width="1.7" opacity="0.92"/>`;
    }

    const overlays = state.showTradeLines ? openSymTrades.map((t) => `
      <line x1="0" y1="${yOf(t.entry)}" x2="${plotW}" y2="${yOf(t.entry)}" stroke="${pal.cyan}" stroke-width="1.3" stroke-dasharray="6 4"/>
      <line x1="0" y1="${yOf(t.sl)}" x2="${plotW}" y2="${yOf(t.sl)}" stroke="${pal.bear}" stroke-width="1.5"/>
      <line x1="0" y1="${yOf(t.tp)}" x2="${plotW}" y2="${yOf(t.tp)}" stroke="${pal.bull}" stroke-width="1.5"/>
    `).join('') : '';

    const ly = yOf(quote.bid);
    return `<div class="chart-shell">
      <div class="row-between chart-header">
        <div class="row"><strong class="mono">${quote.symbol} · ${state.chartTf}</strong>
          <span class="mono" style="font-size:10px;color:${liveColor}">O ${fmtPrice(quote.symbol, last.open)} H ${fmtPrice(quote.symbol, last.high)} L ${fmtPrice(quote.symbol, last.low)} C ${fmtPrice(quote.symbol, last.close)}</span>
        </div>
        <span class="pill pill-cyan">${state.chartStyle.toUpperCase()}</span>
      </div>
      <svg viewBox="0 0 ${W} ${H}" style="width:100%;height:264px;display:block">
        ${grid}${volBars}${series}${emaLine}${overlays}
        <line x1="0" y1="${ly}" x2="${plotW}" y2="${ly}" stroke="${liveColor}" stroke-width="1.2" stroke-dasharray="5 4"/>
        <rect x="${plotW + 4}" y="${Math.max(2, Math.min(H - 20, ly - 9))}" width="${W - plotW - 6}" height="18" rx="4" fill="${liveColor}"/>
        <text x="${W - 7}" y="${Math.max(14, Math.min(H - 8, ly + 4))}" text-anchor="end" fill="${liveBadgeInk}" font-family="JetBrains Mono" font-size="10" font-weight="700">${fmtPrice(quote.symbol, quote.bid)}</text>
      </svg>
    </div>`;
  }

  function renderDesk() {
    const pal = palette();
    const b = activeBroker();
    const eq = liveEquity();
    const flt = openTrades().reduce((s, t) => s + (isBotTrade(t) ? clampBotPnl(floatingPnl(t)) : floatingPnl(t)), 0);
    const dd = drawdownStatus(eq);
    const pnlColor = flt >= 0 ? pal.bull : pal.bear;
    const q = quotes[state.chartSymbol] || quotes.EURUSD;
    const symTrades = openTrades().filter((t) => t.symbol === q.symbol);
    const quickPlan = calculatePlan(
      { ...state.calc, symbol: q.symbol, riskPct: state.quickRiskPct },
      b,
      state.useManualLots ? state.manualLots : null,
    );

    const belowMinDeposit = Math.min(b?.balance ?? 0, eq) < MIN_DEPOSIT_USD;
    return `
      ${belowMinDeposit ? `
      <div class="card" style="border-color:var(--amber);padding:12px 16px">
        <div class="row-between">
          <div>
            <strong class="text-amber">Deposit Required ($10.00 Min)</strong>
            <div class="muted-xs">Trades will not start until your active broker has at least $10.00 deposited.</div>
          </div>
          <button class="btn btn-outline btn-sm" data-goto="brokers" type="button">Brokers</button>
        </div>
      </div>` : ''}
      <div class="card" style="padding:12px 16px">
        <div class="grid-4">
          <div><div class="metric-label">Equity (${b?.name || 'No Broker'})</div><div class="metric-val" style="font-size:15px">${fmtMoney(eq)}</div></div>
          <div><div class="metric-label">Open P&amp;L</div><div class="metric-val ${flt >= 0 ? 'text-emerald' : 'text-crimson'}" style="font-size:15px">${fmtSigned(flt)}</div></div>
          <div><div class="metric-label">Daily DD Guard</div><div class="metric-val ${dd.ratio >= 0.7 ? 'text-amber' : 'text-emerald'}" style="font-size:15px">${dd.ddPct.toFixed(2)}% / ${state.risk.maxDailyDrawdownPct.toFixed(1)}%</div></div>
          <div><div class="metric-label">Used Margin</div><div class="metric-val" style="font-size:15px">${fmtMoney(usedMargin())}</div></div>
        </div>
      </div>

      <div class="stack" style="gap:8px">
        <div class="row-between">
          <div class="row">
            ${INSTRUMENTS.map((s) => `<button class="chip ${state.chartSymbol === s.symbol ? 'active' : ''}" data-chart-sym="${s.symbol}" type="button">${s.symbol}</button>`).join('')}
          </div>
          <div class="row">
            ${['1m', '5m', '15m', '30m', '1h', '4h', '1d'].map((tf) => `<button class="chip ${state.chartTf === tf ? 'active' : ''}" style="padding:4px 8px;font-size:11px" data-chart-tf="${tf}" type="button">${tf}</button>`).join('')}
          </div>
        </div>
        <div class="row-between">
          <div class="row">
            ${[['candles', 'Candles'], ['bars', 'Bars'], ['line', 'Line']].map(([k, lbl]) => `<button class="chip ${state.chartStyle === k ? 'active' : ''}" style="padding:4px 10px;font-size:11px" data-chart-style="${k}" type="button">${lbl}</button>`).join('')}
          </div>
          <div class="row">
            <button class="chip ${state.showEma ? 'active' : ''}" style="padding:4px 9px;font-size:11px" id="toggle-ema-btn" type="button">EMA 7</button>
            <button class="chip amber ${state.showEma21 ? 'active' : ''}" style="padding:4px 9px;font-size:11px" id="toggle-ema21-btn" type="button">EMA 21</button>
            <button class="chip ${state.showGrid ? 'active' : ''}" style="padding:4px 9px;font-size:11px" id="toggle-grid-btn" type="button">Grid</button>
            <button class="chip ${state.showVolume ? 'active' : ''}" style="padding:4px 9px;font-size:11px" id="toggle-vol-btn" type="button">Vol</button>
            <button class="chip ${state.showTradeLines ? 'active' : ''}" style="padding:4px 9px;font-size:11px" id="toggle-lines-btn" type="button">SL/TP</button>
          </div>
        </div>
      </div>

      ${candleSvg(q, symTrades)}

      <div class="card stack" style="padding:12px">
        <div class="row-between">
          <div class="row">
            <button class="chip ${!state.useManualLots ? 'active' : ''}" id="mode-auto-btn" type="button">AUTO RISK</button>
            <button class="chip amber ${state.useManualLots ? 'active' : ''}" id="mode-lots-btn" type="button">LOTS 1–6000</button>
          </div>
          <span class="mono ${quickPlan.allowed ? 'text-amber' : 'text-crimson'}" style="font-size:11px;font-weight:700">${(state.useManualLots ? state.manualLots : quickPlan.lots).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })} LOTS</span>
        </div>

        ${!state.useManualLots ? `
          <div class="row">
            <span class="muted-xs" style="font-weight:700">RISK</span>
            ${[0.5, 1.0, 2.0].map((r) => `<button class="chip ${Math.abs(state.quickRiskPct - r) < 0.05 ? 'active' : ''}" style="padding:4px 9px;font-size:11px" data-qrisk="${r}" type="button">${r}%</button>`).join('')}
          </div>
        ` : `
          <div class="stack" style="gap:8px">
            <div class="row">
              ${[1, 10, 100, 500, 1000, 3000, 6000].map((lot) => `<button class="chip amber ${Math.abs(state.manualLots - lot) < 0.5 ? 'active' : ''}" style="padding:4px 9px;font-size:11px" data-lot-preset="${lot}" type="button">${lot}</button>`).join('')}
            </div>
            <div class="row" style="flex-wrap:nowrap">
              <button class="btn btn-outline btn-sm" id="lot-minus-btn" type="button">−</button>
              <div class="field" style="flex:1">
                <input id="manual-lot-input" type="number" min="1" max="6000" step="1" value="${state.manualLots}" aria-label="Manual lots">
              </div>
              <button class="btn btn-outline btn-sm" id="lot-plus-btn" type="button">+</button>
            </div>
            <div class="field">
              <input id="manual-lot-slider" type="range" min="1" max="6000" step="1" value="${state.manualLots}" style="accent-color:var(--amber)">
            </div>
          </div>
        `}

        ${!quickPlan.allowed && quickPlan.blockReason ? `<div class="muted-xs text-crimson">⚠ ${quickPlan.blockReason}</div>` : ''}

        <div class="row">
          <button id="quick-sell-btn" class="btn btn-crimson" style="flex:1;flex-direction:column;padding:8px" ${quickPlan.allowed ? '' : 'disabled'} type="button">
            <small style="opacity:.85;font-size:10px">SELL</small><span class="mono" style="font-size:16px">${fmtPrice(q.symbol, q.bid)}</span>
          </button>
          <div class="spread-box">
            <div class="muted-xs" style="font-size:9px">SPD</div><div class="mono" style="font-weight:700;font-size:12px">${q.spread.toFixed(1)}</div>
          </div>
          <button id="quick-buy-btn" class="btn btn-emerald" style="flex:1;flex-direction:column;padding:8px" ${quickPlan.allowed ? '' : 'disabled'} type="button">
            <small style="opacity:.85;font-size:10px">BUY</small><span class="mono" style="font-size:16px">${fmtPrice(q.symbol, q.ask)}</span>
          </button>
        </div>
      </div>

      <div class="card">
        <div class="row-between">
          <div>
            <h3 class="section-title ${state.risk.autoTrading ? 'text-emerald' : ''}">${state.risk.autoTrading ? 'Auto-Trading Armed' : 'Auto-Trading Standby'}</h3>
            <p class="section-sub">${state.strategies.filter((s) => s.active).length} active bot(s) · ${b?.name || 'No Broker'} · Trend + -$0.01 shield</p>
          </div>
          <div class="row">
            <label class="switch"><input id="auto-trading-toggle" type="checkbox" ${state.risk.autoTrading ? 'checked' : ''} ${state.risk.halted ? 'disabled' : ''}><span class="slider"></span></label>
            <button id="kill-switch-btn" class="btn btn-crimson-soft btn-sm" ${state.risk.halted ? 'disabled' : ''} type="button">Kill Switch</button>
          </div>
        </div>
        <div class="row" style="margin-top:10px">
          ${state.brokers.map((br) => `<button class="chip ${br.isDefault ? 'active' : ''}" data-select-broker="${br.id}" type="button">${br.name}</button>`).join('')}
          <button class="btn btn-outline btn-sm" data-goto="brokers" type="button">+ Brokers</button>
        </div>
      </div>

      <div class="row-between">
        <div><h3 class="section-title">Positions (${openTrades().length}/${state.risk.maxOpenPositions})</h3><p class="section-sub">Open bot trades auto-close at -$0.01 in demo mode</p></div>
        ${openTrades().length ? `<button id="flatten-all-btn" class="btn btn-crimson-soft btn-sm" type="button">Close All</button>` : ''}
      </div>

      ${openTrades().length === 0 ? `<div class="card"><p class="section-sub">No open positions right now. Tap <strong>SELL</strong> or <strong>BUY</strong> above with Auto Risk or 1–6000 manual lots.</p></div>`
        : openTrades().map((t) => {
          const raw = floatingPnl(t);
          const p = isBotTrade(t) ? clampBotPnl(raw) : raw;
          return `<div class="card ${p >= 0 ? 'card-emerald' : 'card-crimson'}" style="padding:12px">
            <div class="row-between">
              <div class="row">
                <span class="pill ${t.direction === 'BUY' ? 'pill-emerald' : 'pill-crimson'}">${t.direction}</span>
                <div>
                  <div class="row"><strong class="mono">${t.symbol} · ${t.lots.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })} lots</strong>${isBotTrade(t) ? '<span class="pill pill-amber">-$0.01 CAP</span>' : ''}</div>
                  <div class="muted-xs">Entry ${fmtPrice(t.symbol, t.entry)} · SL ${fmtPrice(t.symbol, t.sl)} · TP ${fmtPrice(t.symbol, t.tp)}</div>
                </div>
              </div>
              <div class="mono ${p >= 0 ? 'text-emerald' : 'text-crimson'}" style="font-weight:700;font-size:15px">${fmtSigned(p)}</div>
            </div>
            <div class="row" style="margin-top:8px">
              <button class="btn btn-outline btn-sm" style="flex:1" data-be-trade="${t.id}" ${t.beTriggered ? 'disabled' : ''} type="button">${t.beTriggered ? 'BE Locked' : 'Break-Even'}</button>
              <button class="btn btn-crimson-soft btn-sm" style="flex:1" data-close-trade="${t.id}" type="button">Close</button>
            </div>
          </div>`;
        }).join('')}

      <div class="card" style="padding:12px">
        <div class="row-between" style="margin-bottom:6px"><strong style="font-size:13px">Session Equity Curve</strong><span class="muted-xs text-emerald">Buffer ${fmtMoney(dd.remaining)}</span></div>
        ${equitySvg(state.equityCurve, pnlColor)}
      </div>

      <div><h3 class="section-title">Quotes (Simulated Feed)</h3></div>
      <div class="stack">
        ${INSTRUMENTS.map((s) => {
          const qq = quotes[s.symbol];
          const c = qq.changePct >= 0 ? pal.bull : pal.bear;
          return `<div class="quote-row" style="cursor:pointer;${state.chartSymbol === s.symbol ? 'border-color:var(--cyan)' : ''}" data-chart-sym="${qq.symbol}">
            <div><div class="mono" style="font-weight:700">${qq.symbol}</div><div class="muted-xs">SPD ${qq.spread.toFixed(1)} · ATR ${qq.atr.toFixed(1)}p</div></div>
            ${sparkSvg(qq.history, c)}
            <div style="text-align:right"><div class="mono" style="font-weight:700">${fmtPrice(qq.symbol, qq.bid)}</div><div class="mono" style="font-size:11px;color:${c}">${qq.changePct >= 0 ? '+' : ''}${qq.changePct.toFixed(2)}%</div></div>
          </div>`;
        }).join('')}
      </div>
    `;
  }

  function renderBots() {
    const minScore = state.precisionMode || 75;
    const inspSym = state.inspectedSymbol || 'EURUSD';
    const inspQ = quotes[inspSym] || quotes.EURUSD;
    const inspJ = judgeMarket(inspQ, state.risk.maxSpreadPips, minScore);
    return `
      <div class="row-between">
        <div><h3 class="section-title">Automated Bots (${state.strategies.length})</h3><p class="section-sub">6-pillar precision judgment · 0.01 micro-lot &amp; -$0.01 cap</p></div>
        <button id="open-bot-modal-btn" class="btn btn-emerald" type="button">+ New Bot</button>
      </div>
      <div class="card" style="border-color:var(--cyan);padding:12px 14px">
        <div class="row" style="margin-bottom:6px">
          <span class="pill pill-cyan"><span class="dot"></span>6-PILLAR CONFLUENCE</span>
          <span class="pill pill-emerald">SMART EXIT</span>
          <span class="pill pill-amber">0.01 LOT / -$0.01 CAP</span>
        </div>
        <div class="muted-xs" style="margin-bottom:8px">Before any bot buys or sells, it scores 6 confirmations (EMA Stack, Slope, HH/HL Structure, Bar Conviction, RSI Zone, Vol/Spread), blocks overextended chases, and exits early on opposite reversals (TREND_FLIP). Multi-factor filtering reduces false entries, though no algorithm can guarantee 100% accuracy in live markets.</div>
        <div class="muted-xs" style="font-weight:700;margin-bottom:6px">Judgment Precision Gate</div>
        <div class="row" style="margin-bottom:8px">
          ${[[65, 'Balanced 65%'], [75, 'Pinpoint 75%'], [85, 'Sniper 85%']].map(([v, lbl]) => `<button class="chip ${minScore === v ? 'active' : ''}" data-precision-mode="${v}" type="button">${lbl}</button>`).join('')}
        </div>
        <div class="row" style="margin-bottom:8px">
          ${INSTRUMENTS.map((s) => {
            const j = judgeMarket(quotes[s.symbol], state.risk.maxSpreadPips, minScore);
            const cls = j.qualified && j.verdict === 'BUY' ? 'pill-emerald' : j.qualified && j.verdict === 'SELL' ? 'pill-crimson' : 'pill-muted';
            return `<button class="chip ${inspSym === s.symbol ? 'active' : ''}" data-inspect-sym="${s.symbol}" type="button" style="padding:4px 8px;font-size:11px"><span class="pill ${cls}" style="border:none;padding:0;background:transparent">${s.symbol} ${j.verdict} ${j.score}%</span></button>`;
          }).join('')}
        </div>
        <div class="code-bar stack" style="gap:4px">
          <div class="row-between"><strong class="${inspJ.qualified ? 'text-emerald' : 'text-amber'}">${inspSym} Verdict: ${inspJ.verdict} (${inspJ.score}% / ${minScore}%)</strong><span class="muted-xs">${inspJ.blockReason || 'Qualified for bot entry'}</span></div>
          ${inspJ.factors.map((f) => `<div class="row-between" style="font-size:11px"><span style="color:${f.passed ? 'var(--ink)' : 'var(--ink-2)'}">${f.passed ? '✓' : '○'} ${f.name} (${f.detail})</span><span class="${f.passed ? 'text-emerald' : 'text-amber'}">${f.score}/${f.max}</span></div>`).join('')}
        </div>
      </div>
      ${state.strategies.map((s) => {
        const j = judgeMarket(quotes[s.symbol], state.risk.maxSpreadPips, minScore);
        const cls = j.qualified && j.verdict === 'BUY' ? 'pill-emerald' : j.qualified && j.verdict === 'SELL' ? 'pill-crimson' : 'pill-muted';
        return `
        <div class="card ${s.active ? 'card-emerald' : ''}">
          <div class="row-between">
            <div>
              <div class="row" style="margin-bottom:6px">
                <span class="pill pill-cyan">${s.symbol}</span>
                <span class="pill ${cls}">${j.verdict} ${j.score}%</span>
                <span class="pill ${s.active ? 'pill-emerald' : 'pill-muted'}">${s.active ? 'ARMED' : 'PAUSED'}</span>
                <span class="pill pill-amber">-$0.01 CAP</span>
              </div>
              <div style="font-weight:700;font-size:16px">${s.name}</div>
              <div class="muted-xs">${s.type} · ${s.timeframe} · ${s.brokerName}</div>
            </div>
            <label class="switch"><input type="checkbox" data-toggle-bot="${s.id}" ${s.active ? 'checked' : ''}><span class="slider"></span></label>
          </div>
          <div class="grid-4" style="margin:12px 0">
            <div><div class="metric-label">Bot Lot</div><div class="metric-val">0.01 fixed</div></div>
            <div><div class="metric-label">Loss Cap</div><div class="metric-val text-amber">$0.01 max</div></div>
            <div><div class="metric-label">R : R</div><div class="metric-val">1:${s.rr.toFixed(1)}</div></div>
            <div><div class="metric-label">Net P&amp;L</div><div class="metric-val ${s.pnl >= 0 ? 'text-emerald' : 'text-crimson'}">${fmtSigned(s.pnl)}</div></div>
          </div>
          <div class="row-between">
            <div class="code-bar" style="flex:1">${s.lastSignal}</div>
            <button class="icon-btn" data-delete-bot="${s.id}" title="Delete bot" type="button">🗑</button>
          </div>
        </div>`;
      }).join('')}

      <div class="row-between" style="margin-top:8px">
        <div>
          <h3 class="section-title">Famous Traders Bots (${FAMOUS_TRADERS.length})</h3>
          <p class="section-sub">Researched systematic rules guarded by trend &amp; -$0.01 cap</p>
        </div>
        <button id="deploy-top5-btn" class="btn btn-cyan-soft btn-sm" type="button">★ Top 5 Pack</button>
      </div>
      <div class="row">
        ${LEGEND_CATEGORIES.map(([key, label]) => `<button class="chip ${state.legendCategory === key ? 'active' : ''}" data-legend-cat="${key}" type="button">${label}</button>`).join('')}
      </div>
      <div class="grid-2">
        ${FAMOUS_TRADERS.filter((f) => state.legendCategory === 'ALL' || f.cat === state.legendCategory).map((f) => {
          const deployed = state.strategies.some((st) => st.name.toLowerCase() === f.name.toLowerCase());
          return `
            <div class="card ${deployed ? 'card-emerald' : ''}" style="padding:12px 14px">
              <div class="row-between" style="align-items:flex-start">
                <div style="flex:1;min-width:0">
                  <div class="row" style="margin-bottom:5px">
                    <span class="pill pill-cyan">${f.cat.replace('_', ' ')}</span>
                    <span class="pill pill-emerald">${f.symbol}</span>
                    <span class="pill pill-amber">${f.tf}</span>
                    <span class="pill pill-muted">1:${f.rr.toFixed(1)}</span>
                  </div>
                  <div style="font-weight:700">${f.trader} · ${f.era}</div>
                  <div class="mono text-cyan" style="font-size:11px">${f.name} — ${f.nick}</div>
                </div>
                ${deployed
                  ? '<span class="pill pill-emerald"><span class="dot"></span>DEPLOYED</span>'
                  : `<button class="btn btn-emerald btn-sm" data-deploy-legend="${f.id}" type="button">Deploy</button>`}
              </div>
              <div class="muted-xs" style="margin-top:7px">${f.rule}</div>
              <div class="muted-xs" style="margin-top:4px;font-style:italic">&ldquo;${f.quote}&rdquo;</div>
            </div>`;
        }).join('')}
      </div>

      <div class="card" style="padding:12px 14px">
        <strong>Long-Term Fundamental Legends (Reference)</strong>
        <div class="muted-xs" style="margin:4px 0 8px">These investors use multi-year fundamentals or cross-asset macro allocation rather than short-term FX chart bots:</div>
        <div class="stack" style="gap:6px">
          ${FUNDAMENTAL_NOTES.map((n) => `<div class="row" style="align-items:flex-start"><span class="pill pill-cyan">${n.style}</span><div class="muted-xs" style="flex:1"><strong>${n.trader}:</strong> ${n.note}</div></div>`).join('')}
        </div>
      </div>
    `;
  }

  function renderRisk() {
    const dd = drawdownStatus();
    const plan = calculatePlan();
    return `
      <div class="card ${state.risk.halted ? 'card-crimson' : ''}">
        <h3 class="section-title">Daily Drawdown Circuit Breaker</h3>
        <p class="section-sub">Bots also enforce trend guard &amp; -$0.01 simulated loss shield</p>
        ${gaugeSvg(dd)}
        <div class="grid-4" style="margin-bottom:14px">
          <div><div class="metric-label">Start Equity</div><div class="metric-val">${fmtMoney(dd.start)}</div></div>
          <div><div class="metric-label">Current</div><div class="metric-val">${fmtMoney(dd.eq)}</div></div>
          <div><div class="metric-label">Loss Buffer</div><div class="metric-val ${dd.remaining > 0 ? 'text-emerald' : 'text-crimson'}">${fmtMoney(dd.remaining)}</div></div>
          <div><div class="metric-label">Streak</div><div class="metric-val text-cyan">${state.risk.consecutiveLosses}/${state.risk.maxConsecutiveLosses}</div></div>
        </div>
        <div class="row">
          <button id="sim-breach-btn" class="btn btn-outline" style="flex:1" ${state.risk.halted ? 'disabled' : ''} type="button">Test Auto-Halt</button>
          <button id="reset-baseline-btn" class="btn btn-cyan-soft" style="flex:1" type="button">Reset Baseline</button>
        </div>
      </div>

      <div class="card card-cyan stack">
        <div><h3 class="section-title">Auto Position Size &amp; SL/TP</h3><p class="section-sub">Manual Desk supports 1–6000 lots · Bots capped at 0.01 lot / -$0.01</p></div>
        <div class="row">
          ${INSTRUMENTS.map((s) => `<button class="chip ${state.calc.symbol === s.symbol ? 'active' : ''}" data-calc-sym="${s.symbol}" type="button">${s.symbol}</button>`).join('')}
        </div>
        <div class="row">
          <button class="btn ${state.calc.direction === 'BUY' ? 'btn-emerald' : 'btn-outline'}" style="flex:1" data-calc-dir="BUY" type="button">BUY (Long)</button>
          <button class="btn ${state.calc.direction === 'SELL' ? 'btn-crimson' : 'btn-outline'}" style="flex:1" data-calc-dir="SELL" type="button">SELL (Short)</button>
        </div>
        <div class="grid-2">
          <div class="field"><label>Risk Per Trade (${state.calc.riskPct.toFixed(2)}%)</label><input id="calc-risk" type="range" min="0.25" max="5" step="0.25" value="${state.calc.riskPct}"></div>
          <div class="field"><label>Risk : Reward (1:${state.calc.rr.toFixed(1)})</label><input id="calc-rr" type="range" min="1" max="5" step="0.1" value="${state.calc.rr}"></div>
        </div>
        <div class="row">
          <button class="chip ${state.calc.slMode === 'ATR' ? 'active' : ''}" data-calc-slmode="ATR" type="button">ATR Volatility SL</button>
          <button class="chip ${state.calc.slMode === 'FIXED' ? 'active' : ''}" data-calc-slmode="FIXED" type="button">Fixed Pips SL</button>
        </div>
        <div class="field">
          ${state.calc.slMode === 'ATR'
            ? `<label>ATR Multiplier (${state.calc.atrMult.toFixed(1)}x)</label><input id="calc-atr" type="range" min="0.5" max="4" step="0.1" value="${state.calc.atrMult}">`
            : `<label>Stop-Loss Distance (${state.calc.slPips} pips)</label><input id="calc-slpips" type="range" min="5" max="120" step="1" value="${state.calc.slPips}">`}
        </div>
        <div class="plan-box ${plan.allowed ? '' : 'blocked'} stack">
          <div class="row-between">
            <div><div class="metric-label">CALCULATED LOT SIZE</div><div class="mono text-cyan" style="font-size:24px;font-weight:700">${plan.lots.toFixed(2)} lots</div></div>
            <span class="pill ${plan.allowed ? 'pill-emerald' : 'pill-crimson'}">${plan.allowed ? 'RISK APPROVED' : 'BLOCKED'}</span>
          </div>
          <div class="grid-4">
            <div><div class="metric-label">Entry</div><div class="metric-val">${fmtPrice(plan.symbol, plan.entry)}</div></div>
            <div><div class="metric-label">SL (${plan.slPips}p)</div><div class="metric-val text-crimson">${fmtPrice(plan.symbol, plan.slPrice)}</div></div>
            <div><div class="metric-label">TP (${plan.tpPips}p)</div><div class="metric-val text-emerald">${fmtPrice(plan.symbol, plan.tpPrice)}</div></div>
            <div><div class="metric-label">Risk @ SL</div><div class="metric-val text-crimson">${fmtMoney(plan.estLoss)}</div></div>
          </div>
          ${plan.blockReason ? `<div class="text-crimson" style="font-size:12px">⚠ ${plan.blockReason}</div>` : ''}
        </div>
        <button id="place-order-btn" class="btn ${plan.direction === 'BUY' ? 'btn-emerald' : 'btn-crimson'}" ${plan.allowed ? '' : 'disabled'} type="button">
          ${plan.allowed ? `Place ${plan.direction} ${plan.lots.toFixed(2)} ${plan.symbol}` : 'Blocked by Risk Guard'}
        </button>
      </div>

      <div class="card stack">
        <div><h3 class="section-title">Global Risk Rules</h3><p class="section-sub">Applied automatically across all brokers &amp; bots</p></div>
        <div class="grid-2">
          <div class="field"><label>Max Daily Drawdown (%)</label><input id="rule-dd" type="number" step="0.5" min="0.5" max="20" value="${state.risk.maxDailyDrawdownPct}"></div>
          <div class="field"><label>Max Daily Loss Cap ($)</label><input id="rule-loss" type="number" step="50" min="50" max="50000" value="${state.risk.maxDailyLossUsd}"></div>
          <div class="field"><label>Max Open Positions</label><input id="rule-pos" type="number" min="1" max="20" value="${state.risk.maxOpenPositions}"></div>
          <div class="field"><label>Max Consecutive Losses</label><input id="rule-streak" type="number" min="1" max="15" value="${state.risk.maxConsecutiveLosses}"></div>
          <div class="field"><label>Max Spread Filter (pips)</label><input id="rule-spread" type="number" step="0.1" min="0.2" max="10" value="${state.risk.maxSpreadPips}"></div>
          <div class="field"><label>Max Lot Per Trade (1–6000)</label><input id="rule-lot" type="number" step="1" min="1" max="6000" value="${state.risk.maxLot}"></div>
        </div>
        <button id="save-rules-btn" class="btn btn-emerald" type="button">Save Risk Rules</button>
      </div>

      <div><h3 class="section-title">Risk Audit Log (${state.events.length})</h3></div>
      <div class="stack">
        ${state.events.slice(0, 10).map((e) => {
          const p = e.severity === 'CRITICAL' ? 'pill-crimson' : e.severity === 'WARNING' ? 'pill-amber' : 'pill-cyan';
          return `<div class="card" style="padding:12px 14px"><div class="row-between"><strong>${e.title}</strong><span class="pill ${p}">${e.type}</span></div><div class="muted-xs" style="margin-top:4px">${e.detail}</div></div>`;
        }).join('')}
      </div>
    `;
  }

  function renderBrokers() {
    return `
      <div class="row-between">
        <div><h3 class="section-title">Connected Brokers (${state.brokers.length})</h3><p class="section-sub">IC Markets MT5 &amp; JustMarkets MT5 are free · $10.00 min deposit to trade</p></div>
        <button class="btn btn-outline" id="open-pro-plan-btn" type="button">🔒 Pro Plan</button>
      </div>
      <div class="card" style="border-color:var(--amber);padding:12px 14px">
        <div class="row-between">
          <div>
            <div class="row" style="margin-bottom:6px">
              <span class="pill pill-emerald"><span class="dot"></span>FREE TIER</span>
              <span class="pill pill-amber">MIN $10 DEPOSIT</span>
            </div>
            <div class="muted-xs">IC Markets MT5 &amp; JustMarkets MT5 are the only free trusted MT5 logins. Adding any other broker requires Multi-Broker Pro ($19/mo or $149/yr). Trades won&rsquo;t start below $10.00.</div>
          </div>
          <button class="btn btn-outline btn-sm" id="open-pro-plan-btn-2" type="button">Upgrade</button>
        </div>
      </div>
      ${state.brokers.map((b) => `
        <div class="card ${b.isDefault ? 'card-cyan' : ''}">
          <div class="row-between">
            <div>
              <div class="row"><strong>${b.name}</strong>${b.isDefault ? '<span class="pill pill-cyan">ACTIVE</span>' : ''}</div>
              <div class="muted-xs">${b.protocol} · ${b.accountNumber}</div>
            </div>
            <span class="pill ${b.environment === 'PAPER_DEMO' ? 'pill-amber' : 'pill-emerald'}">${b.environment === 'PAPER_DEMO' ? 'SIMULATION' : 'LIVE API'}</span>
          </div>
          <div class="code-bar" style="margin:10px 0">${b.serverHost}</div>
          <div class="grid-4" style="margin-bottom:10px">
            <div><div class="metric-label">Balance</div><div class="metric-val ${b.balance < MIN_DEPOSIT_USD ? 'text-amber' : ''}">${fmtMoney(b.balance)}</div></div>
            <div><div class="metric-label">Leverage</div><div class="metric-val">1:${b.leverage}</div></div>
            <div><div class="metric-label">Comm / Lot</div><div class="metric-val">${fmtMoney(b.commission)}</div></div>
            <div><div class="metric-label">Status</div><div class="metric-val ${b.connected ? 'text-emerald' : 'text-amber'}">${b.connected ? 'Enabled' : 'Disabled'}</div></div>
          </div>
          ${b.balance < MIN_DEPOSIT_USD ? `<div class="muted-xs text-amber" style="margin-bottom:8px">⚠ Minimum $10.00 deposit required before trades can start.</div>` : ''}
          <div class="row">
            ${!b.isDefault ? `<button class="btn btn-cyan-soft btn-sm" data-select-broker="${b.id}" type="button">Set Active</button>` : ''}
            <button class="btn btn-outline btn-sm" data-toggle-broker="${b.id}" type="button">${b.connected ? 'Disable' : 'Enable'}</button>
            ${state.brokers.length > 1 ? `<button class="btn btn-crimson-soft btn-sm" data-delete-broker="${b.id}" type="button">Remove</button>` : ''}
          </div>
        </div>
      `).join('')}

      <div style="margin-top:6px"><h3 class="section-title">Add Another Broker</h3><p class="section-sub">IC Markets &amp; JustMarkets are free trusted MT5 logins · All others require Pro</p></div>
      <div class="grid-2">
        ${BROKER_PRESETS.map((p) => `
          <div class="card" style="cursor:pointer;${p.trustedFreeMt5 ? 'border-color:var(--emerald)' : 'opacity:0.84'}" data-open-broker="${p.key}">
            <div class="row-between">
              <div><strong style="color:${p.trustedFreeMt5 ? p.accent : 'var(--ink-2)'}">${p.name}</strong><div class="muted-xs" style="margin-top:3px">${p.subtitle}</div></div>
              <span class="pill ${p.trustedFreeMt5 ? 'pill-emerald' : 'pill-amber'}">${p.trustedFreeMt5 ? 'TRUSTED MT5 · FREE' : '🔒 PRO · PAID'}</span>
            </div>
          </div>
        `).join('')}
      </div>
    `;
  }

  function renderJournal() {
    const all = closedTrades();
    const list = all.filter((t) => state.journalFilter === 'ALL' ? true : state.journalFilter === 'WINS' ? t.pnlUsd >= 0 : t.pnlUsd < 0);
    const net = all.reduce((s, t) => s + t.pnlUsd, 0);
    const wins = all.filter((t) => t.pnlUsd >= 0).length;
    const wr = all.length ? (wins / all.length) * 100 : 0;
    const gw = all.filter((t) => t.pnlUsd > 0).reduce((s, t) => s + t.pnlUsd, 0);
    const gl = Math.abs(all.filter((t) => t.pnlUsd < 0).reduce((s, t) => s + t.pnlUsd, 0));
    const pf = gl > 0 ? gw / gl : gw > 0 ? 9.99 : 0;
    return `
      <div class="card">
        <h3 class="section-title">Trade History</h3>
        <p class="section-sub">Saved locally in your browser across all brokers</p>
        <div class="grid-4" style="margin-top:12px">
          <div><div class="metric-label">Net P&amp;L</div><div class="metric-val ${net >= 0 ? 'text-emerald' : 'text-crimson'}">${fmtSigned(net)}</div></div>
          <div><div class="metric-label">Win Rate</div><div class="metric-val text-cyan">${wr.toFixed(1)}%</div></div>
          <div><div class="metric-label">Profit Factor</div><div class="metric-val">${pf.toFixed(2)}</div></div>
          <div><div class="metric-label">Trades</div><div class="metric-val">${all.length}</div></div>
        </div>
      </div>
      <div class="row">
        ${['ALL', 'WINS', 'LOSSES'].map((f) => `<button class="chip ${state.journalFilter === f ? 'active' : ''}" data-jfilter="${f}" type="button">${f[0] + f.slice(1).toLowerCase()}</button>`).join('')}
      </div>
      ${list.length === 0 ? `<div class="card"><p class="section-sub">No closed trades matching this filter yet.</p></div>`
        : list.map((t) => `
          <div class="card ${t.pnlUsd >= 0 ? 'card-emerald' : 'card-crimson'}">
            <div class="row-between">
              <div class="row"><span class="pill ${t.direction === 'BUY' ? 'pill-emerald' : 'pill-crimson'}">${t.direction}</span><div><strong class="mono">${t.symbol} · ${t.lots.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })} lots</strong><div class="muted-xs">${t.brokerName} · ${t.closeReason}</div></div></div>
              <div style="text-align:right"><div class="mono ${t.pnlUsd >= 0 ? 'text-emerald' : 'text-crimson'}" style="font-weight:700">${fmtSigned(t.pnlUsd)}</div><div class="muted-xs">${t.rMultiple >= 0 ? '+' : ''}${t.rMultiple.toFixed(2)}R</div></div>
            </div>
          </div>`).join('')}
    `;
  }

  function openModal(title, html, onSubmit) {
    document.getElementById('modal-title').textContent = title;
    document.getElementById('modal-body').innerHTML = html;
    document.getElementById('modal-backdrop').classList.remove('hidden');
    const form = document.getElementById('modal-body').querySelector('form');
    if (form) form.onsubmit = (e) => { e.preventDefault(); onSubmit(new FormData(form)); closeModal(); };
  }
  const closeModal = () => document.getElementById('modal-backdrop').classList.add('hidden');
  document.getElementById('modal-close').onclick = closeModal;
  document.getElementById('modal-backdrop').onclick = (e) => { if (e.target.id === 'modal-backdrop') closeModal(); };

  function showProUpgradeModal(preset) {
    openModal('Multi-Broker Pro Required', `
      <div class="stack">
        <p class="section-sub">${preset ? `<strong>${preset.name}</strong> is a paid broker connection.` : ''} Only <strong>IC Markets MT5</strong> and <strong>JustMarkets MT5</strong> are free trusted logins.</p>
        <div class="card" style="border-color:var(--emerald);padding:12px">
          <span class="pill pill-emerald">FREE TIER · $0</span>
          <div class="muted-xs" style="margin-top:6px">• IC Markets MT5 (Trusted login)<br>• JustMarkets MT5 (Trusted login)<br>• Risk guard &amp; $10.00 min deposit gate</div>
        </div>
        <div class="card" style="border-color:var(--amber);padding:12px">
          <span class="pill pill-amber">MULTI-BROKER PRO · $19/MO OR $149/YR</span>
          <div class="muted-xs" style="margin-top:6px">• Pepperstone Razor, OANDA v20 &amp; Eightcap<br>• Interactive Brokers Client Portal API<br>• Custom REST / MT5 / webhook brokers</div>
          <div class="muted-xs text-amber" style="margin-top:8px">Live payment checkout (Stripe / Google Play Billing) is not connected in this demo build yet, so paid brokers stay locked.</div>
        </div>
        <div class="row">
          <button class="btn btn-emerald" id="modal-add-icm" style="flex:1" type="button">Add IC Markets Free</button>
          <button class="btn btn-cyan-soft" id="modal-add-jm" style="flex:1" type="button">Add JustMarkets Free</button>
        </div>
      </div>
    `);
    const icm = document.getElementById('modal-add-icm');
    if (icm) icm.onclick = () => showAddBrokerModal('ic_markets');
    const jm = document.getElementById('modal-add-jm');
    if (jm) jm.onclick = () => showAddBrokerModal('just_markets');
  }

  function showAddBrokerModal(key) {
    const p = BROKER_PRESETS.find((x) => x.key === key) || BROKER_PRESETS[BROKER_PRESETS.length - 1];
    if (!p.trustedFreeMt5) { showProUpgradeModal(p); return; }
    openModal(`Add ${p.name} (Free Trusted MT5)`, `
      <form class="stack">
        <div class="field"><label>Broker Name</label><input name="name" value="${p.name}" required></div>
        <div class="field"><label>Protocol</label><select name="protocol"><option selected>MT5 Bridge REST</option></select></div>
        <div class="field"><label>Server Host / Endpoint</label><input name="host" value="${p.demoHost}" required></div>
        <div class="grid-2">
          <div class="field"><label>Account ID</label><input name="account" placeholder="e.g. ACCT-4812"></div>
          <div class="field"><label>Deposit ($ · Min $10)</label><input name="balance" type="number" min="0" step="0.01" value="10000"></div>
        </div>
        <div class="muted-xs text-amber">Deposits below $10.00 cannot start trading.</div>
        <div class="grid-2">
          <div class="field"><label>Leverage (1:X)</label><input name="leverage" type="number" min="1" max="1000" value="${p.leverage}"></div>
          <div class="field"><label>Comm / Lot ($)</label><input name="commission" type="number" step="0.5" min="0" value="${p.commission}"></div>
        </div>
        <button class="btn btn-emerald" type="submit">Save Trusted MT5 Connection</button>
      </form>`, (fd) => {
      state.brokers.forEach((b) => { b.isDefault = false; });
      const bal = Math.max(0, Number(fd.get('balance')) || 0);
      state.brokers.unshift({
        id: uid(), key: p.key, name: (fd.get('name') || p.name).toString().trim(),
        protocol: 'MT5 Bridge REST', environment: 'PAPER_DEMO',
        serverHost: fd.get('host').toString().trim(),
        accountNumber: (fd.get('account') || `ACCT-${Math.floor(1000 + Math.random() * 9000)}`).toString().trim(),
        balance: bal, leverage: Math.max(1, Number(fd.get('leverage')) || p.leverage),
        commission: Math.max(0, Number(fd.get('commission')) || p.commission),
        connected: true, isDefault: true,
      });
      logEvent('BROKER_EVENT', 'INFO', `Broker Added: ${state.brokers[0].name}`, state.brokers[0].serverHost);
      saveState(); render();
      toast(bal < MIN_DEPOSIT_USD ? `Added ${state.brokers[0].name} — deposit $10.00 min before trading.` : `Added ${state.brokers[0].name}`);
    });
  }

  function showAddBotModal() {
    openModal('Create Trend-Guarded Bot', `
      <form class="stack">
        <div class="muted-xs text-amber">Locked to 0.01 micro-lots with strict -$0.01 demo loss shield and mandatory trend check.</div>
        <div class="field"><label>Bot Name</label><input name="name" value="GBPUSD Trend Guard" required></div>
        <div class="grid-2">
          <div class="field"><label>Broker</label><select name="brokerId">${state.brokers.map((b) => `<option value="${b.id}">${b.name}</option>`).join('')}</select></div>
          <div class="field"><label>Symbol</label><select name="symbol">${INSTRUMENTS.map((s) => `<option>${s.symbol}</option>`).join('')}</select></div>
        </div>
        <div class="grid-2">
          <div class="field"><label>Signal Engine</label><select name="type">${['EMA Cross', 'RSI Reversion', 'Donchian Break', 'MACD Momentum', 'Turtle 20-Bar', 'PTJ Asymmetric', 'Schwartz 10-EMA', 'Bollinger Squeeze', 'Elder 3-Screen', 'Williams %R', 'Holy Grail Pullback', 'Minervini VCP', 'Darvas Box', 'Livermore Pivot', 'Weinstein Stage', 'Simons Z-Score', 'ICT Sweep & FVG', 'Kovner Defense', 'Basso Vol Parity', "O'Neil Handle", 'Tharp R-Multiple'].map((t) => `<option>${t}</option>`).join('')}</select></div>
          <div class="field"><label>Risk : Reward</label><input name="rr" type="number" step="0.5" min="1.5" max="5" value="2.0"></div>
        </div>
        <button class="btn btn-emerald" type="submit">Deploy Trend-Guarded Bot</button>
      </form>`, (fd) => {
      const b = state.brokers.find((x) => x.id === fd.get('brokerId')) || activeBroker();
      state.strategies.unshift({
        id: uid(), name: fd.get('name').toString().trim(),
        brokerId: b.id, brokerName: b.name, symbol: fd.get('symbol').toString(),
        type: fd.get('type').toString(), timeframe: '15m', active: true,
        riskPct: 0.01, slMode: 'ATR', slValue: 1.5, rr: Math.min(5, Math.max(1.5, Number(fd.get('rr')) || 2.0)),
        lastSignal: `Trend guard armed on ${b.name} (0.01 lot / -$0.01 cap)`, pnl: 0,
      });
      saveState(); render(); toast(`Deployed ${state.strategies[0].name}`);
    });
  }

  function render() {
    applyTheme();
    const titles = { desk: 'Desk Terminal', bots: 'Bots Terminal', risk: 'Risk Terminal', brokers: 'Brokers Terminal', journal: 'History Terminal' };
    document.getElementById('page-title').textContent = titles[state.tab];
    const ab = activeBroker();
    document.getElementById('active-broker-label').textContent = `${ab?.name || 'No Broker'} · Paper Demo`;
    const guardPill = document.getElementById('guard-pill');
    guardPill.className = `pill ${state.risk.halted ? 'pill-crimson' : 'pill-emerald'}`;
    guardPill.innerHTML = `<span class="dot"></span>${state.risk.halted ? 'HALTED' : 'GUARD ON'}`;
    document.getElementById('halt-banner').classList.toggle('hidden', !state.risk.halted);
    document.getElementById('halt-reason').textContent = state.risk.haltReason || 'Daily drawdown limit exceeded.';

    document.querySelectorAll('.nav-btn').forEach((btn) => btn.classList.toggle('active', btn.dataset.tab === state.tab));
    const view = document.getElementById('view-container');
    view.innerHTML = state.tab === 'desk' ? renderDesk()
      : state.tab === 'bots' ? renderBots()
      : state.tab === 'risk' ? renderRisk()
      : state.tab === 'brokers' ? renderBrokers()
      : renderJournal();

    bindEvents();
  }

  function bindEvents() {
    document.querySelectorAll('[data-goto]').forEach((el) => el.onclick = () => { state.tab = el.dataset.goto; saveState(); render(); });
    document.querySelectorAll('[data-chart-sym]').forEach((el) => el.onclick = () => { state.chartSymbol = el.dataset.chartSym; saveState(); render(); });
    document.querySelectorAll('[data-chart-tf]').forEach((el) => el.onclick = () => { state.chartTf = el.dataset.chartTf; saveState(); render(); });
    document.querySelectorAll('[data-chart-style]').forEach((el) => el.onclick = () => { state.chartStyle = el.dataset.chartStyle; saveState(); render(); });
    document.querySelectorAll('[data-qrisk]').forEach((el) => el.onclick = () => { state.quickRiskPct = Number(el.dataset.qrisk); saveState(); render(); });
    document.querySelectorAll('[data-lot-preset]').forEach((el) => el.onclick = () => { state.manualLots = Number(el.dataset.lotPreset); saveState(); render(); });

    const emaBtn = document.getElementById('toggle-ema-btn'); if (emaBtn) emaBtn.onclick = () => { state.showEma = !state.showEma; saveState(); render(); };
    const ema21Btn = document.getElementById('toggle-ema21-btn'); if (ema21Btn) ema21Btn.onclick = () => { state.showEma21 = !state.showEma21; saveState(); render(); };
    const gridBtn = document.getElementById('toggle-grid-btn'); if (gridBtn) gridBtn.onclick = () => { state.showGrid = !state.showGrid; saveState(); render(); };
    const volBtn = document.getElementById('toggle-vol-btn'); if (volBtn) volBtn.onclick = () => { state.showVolume = !state.showVolume; saveState(); render(); };
    const linesBtn = document.getElementById('toggle-lines-btn'); if (linesBtn) linesBtn.onclick = () => { state.showTradeLines = !state.showTradeLines; saveState(); render(); };

    const mAuto = document.getElementById('mode-auto-btn'); if (mAuto) mAuto.onclick = () => { state.useManualLots = false; saveState(); render(); };
    const mLots = document.getElementById('mode-lots-btn'); if (mLots) mLots.onclick = () => { state.useManualLots = true; saveState(); render(); };
    const lotMinus = document.getElementById('lot-minus-btn'); if (lotMinus) lotMinus.onclick = () => { state.manualLots = Math.max(1, state.manualLots - (state.manualLots > 100 ? 50 : state.manualLots > 10 ? 10 : 1)); saveState(); render(); };
    const lotPlus = document.getElementById('lot-plus-btn'); if (lotPlus) lotPlus.onclick = () => { state.manualLots = Math.min(6000, state.manualLots + (state.manualLots >= 100 ? 50 : state.manualLots >= 10 ? 10 : 1)); saveState(); render(); };
    const lotInput = document.getElementById('manual-lot-input'); if (lotInput) lotInput.onchange = () => { state.manualLots = Math.min(6000, Math.max(1, Math.round(Number(lotInput.value) || 1))); saveState(); render(); };
    const lotSlider = document.getElementById('manual-lot-slider'); if (lotSlider) lotSlider.oninput = () => { state.manualLots = Math.min(6000, Math.max(1, Math.round(Number(lotSlider.value) || 1))); render(); };

    const placeQuick = (dir) => {
      const plan = calculatePlan(
        { ...state.calc, symbol: state.chartSymbol, direction: dir, riskPct: state.quickRiskPct },
        activeBroker(),
        state.useManualLots ? state.manualLots : null,
      );
      const b = activeBroker();
      if (!plan.allowed || !b) return;
      state.trades.unshift({
        id: uid(), brokerId: b.id, brokerName: b.name, strategyId: 'chart', strategyName: 'Chart Desk',
        symbol: plan.symbol, direction: plan.direction, lots: plan.lots, entry: plan.entry,
        sl: plan.slPrice, tp: plan.tpPrice, riskUsd: plan.estLoss, status: 'OPEN', pnlUsd: 0, rMultiple: 0, beTriggered: false,
      });
      saveState(); render(); toast(`Placed ${plan.direction} ${plan.lots.toFixed(2)} ${plan.symbol}`);
    };
    const qsBtn = document.getElementById('quick-sell-btn'); if (qsBtn) qsBtn.onclick = () => placeQuick('SELL');
    const qbBtn = document.getElementById('quick-buy-btn'); if (qbBtn) qbBtn.onclick = () => placeQuick('BUY');
    document.querySelectorAll('[data-select-broker]').forEach((el) => el.onclick = () => {
      state.brokers.forEach((b) => { b.isDefault = b.id === el.dataset.selectBroker; });
      saveState(); render(); toast(`Switched to ${activeBroker()?.name}`);
    });
    document.querySelectorAll('[data-toggle-broker]').forEach((el) => el.onclick = () => {
      const b = state.brokers.find((x) => x.id === el.dataset.toggleBroker);
      if (b) b.connected = !b.connected;
      saveState(); render();
    });
    document.querySelectorAll('[data-delete-broker]').forEach((el) => el.onclick = () => {
      if (state.brokers.length <= 1) return;
      state.brokers = state.brokers.filter((x) => x.id !== el.dataset.deleteBroker);
      if (!state.brokers.some((b) => b.isDefault)) state.brokers[0].isDefault = true;
      saveState(); render();
    });
    document.querySelectorAll('[data-open-broker]').forEach((el) => el.onclick = () => showAddBrokerModal(el.dataset.openBroker));
    const proBtn1 = document.getElementById('open-pro-plan-btn'); if (proBtn1) proBtn1.onclick = () => showProUpgradeModal(null);
    const proBtn2 = document.getElementById('open-pro-plan-btn-2'); if (proBtn2) proBtn2.onclick = () => showProUpgradeModal(null);

    const autoToggle = document.getElementById('auto-trading-toggle');
    if (autoToggle) autoToggle.onchange = () => {
      const avail = Math.min(activeBroker()?.balance ?? 0, liveEquity());
      if (autoToggle.checked && avail < MIN_DEPOSIT_USD) {
        autoToggle.checked = false;
        toast('Minimum $10.00 deposit required before trades can start.');
        return;
      }
      state.risk.autoTrading = autoToggle.checked; saveState(); render(); toast(autoToggle.checked ? 'Auto-trading armed with trend & -$0.01 shield.' : 'Auto-trading paused.');
    };
    const killBtn = document.getElementById('kill-switch-btn');
    if (killBtn) killBtn.onclick = () => { triggerHalt('Manual emergency kill switch activated.'); render(); };
    const flatBtn = document.getElementById('flatten-all-btn');
    if (flatBtn) flatBtn.onclick = () => { openTrades().forEach((t) => closeTrade(t, 'FLATTEN_ALL')); render(); };
    document.querySelectorAll('[data-close-trade]').forEach((el) => el.onclick = () => {
      const t = state.trades.find((x) => x.id === el.dataset.closeTrade);
      if (t) closeTrade(t, 'MANUAL_CLOSE');
      render();
    });
    document.querySelectorAll('[data-be-trade]').forEach((el) => el.onclick = () => {
      const t = state.trades.find((x) => x.id === el.dataset.beTrade);
      if (t) {
        const s = specFor(t.symbol);
        t.sl = roundTo(t.direction === 'BUY' ? t.entry + s.pipSize : t.entry - s.pipSize, s.digits);
        t.beTriggered = true;
        logEvent('BREAK_EVEN_SET', 'INFO', `Break-Even (${t.symbol})`, `SL moved to ${t.sl}`);
        saveState(); render(); toast(`${t.symbol} SL moved to Break-Even.`);
      }
    });

    const botModalBtn = document.getElementById('open-bot-modal-btn'); if (botModalBtn) botModalBtn.onclick = showAddBotModal;
    const top5Btn = document.getElementById('deploy-top5-btn');
    if (top5Btn) top5Btn.onclick = () => {
      const ab = activeBroker();
      if (!ab) return;
      let added = 0;
      FAMOUS_TRADERS.filter((f) => STARTER_PACK_IDS.has(f.id)).forEach((f) => {
        if (!state.strategies.some((st) => st.name.toLowerCase() === f.name.toLowerCase())) {
          state.strategies.unshift({
            id: uid(), name: f.name, brokerId: ab.id, brokerName: ab.name, symbol: f.symbol,
            type: f.type, timeframe: f.tf, active: true, riskPct: 0.5, slMode: 'ATR', slValue: 1.5,
            rr: f.rr, lastSignal: `${f.trader} armed · Trend guard + 0.01 lot / -$0.01 cap`, pnl: 0,
          });
          added++;
        }
      });
      saveState(); render();
      toast(added ? `Deployed ${added} famous trader bot(s) with -$0.01 shield.` : 'All 5 starter legend bots are already deployed.');
    };
    document.querySelectorAll('[data-legend-cat]').forEach((el) => el.onclick = () => { state.legendCategory = el.dataset.legendCat; saveState(); render(); });
    document.querySelectorAll('[data-precision-mode]').forEach((el) => el.onclick = () => {
      state.precisionMode = Number(el.dataset.precisionMode) || 75;
      saveState(); render();
      toast(`Bot Judgment set to ${state.precisionMode}% minimum confluence.`);
    });
    document.querySelectorAll('[data-inspect-sym]').forEach((el) => el.onclick = () => { state.inspectedSymbol = el.dataset.inspectSym; render(); });
    document.querySelectorAll('[data-deploy-legend]').forEach((el) => el.onclick = () => {
      const f = FAMOUS_TRADERS.find((x) => x.id === el.dataset.deployLegend);
      const ab = activeBroker();
      if (!f || !ab) return;
      if (state.strategies.some((st) => st.name.toLowerCase() === f.name.toLowerCase())) return;
      state.strategies.unshift({
        id: uid(), name: f.name, brokerId: ab.id, brokerName: ab.name, symbol: f.symbol,
        type: f.type, timeframe: f.tf, active: true, riskPct: 0.5, slMode: 'ATR', slValue: 1.5,
        rr: f.rr, lastSignal: `${f.trader} armed · Trend guard + 0.01 lot / -$0.01 cap`, pnl: 0,
      });
      saveState(); render();
      toast(`Deployed ${f.trader} (${f.name})`);
    });
    document.querySelectorAll('[data-toggle-bot]').forEach((el) => el.onchange = () => {
      const s = state.strategies.find((x) => x.id === el.dataset.toggleBot);
      if (s) s.active = el.checked;
      saveState(); render();
    });
    document.querySelectorAll('[data-delete-bot]').forEach((el) => el.onclick = () => {
      state.strategies = state.strategies.filter((x) => x.id !== el.dataset.deleteBot);
      saveState(); render();
    });

    document.querySelectorAll('[data-calc-sym]').forEach((el) => el.onclick = () => { state.calc.symbol = el.dataset.calcSym; render(); });
    document.querySelectorAll('[data-calc-dir]').forEach((el) => el.onclick = () => { state.calc.direction = el.dataset.calcDir; render(); });
    document.querySelectorAll('[data-calc-slmode]').forEach((el) => el.onclick = () => { state.calc.slMode = el.dataset.calcSlmode; render(); });
    const cRisk = document.getElementById('calc-risk'); if (cRisk) cRisk.oninput = () => { state.calc.riskPct = Number(cRisk.value); render(); };
    const cRr = document.getElementById('calc-rr'); if (cRr) cRr.oninput = () => { state.calc.rr = Number(cRr.value); render(); };
    const cAtr = document.getElementById('calc-atr'); if (cAtr) cAtr.oninput = () => { state.calc.atrMult = Number(cAtr.value); render(); };
    const cPips = document.getElementById('calc-slpips'); if (cPips) cPips.oninput = () => { state.calc.slPips = Number(cPips.value); render(); };

    const placeBtn = document.getElementById('place-order-btn');
    if (placeBtn) placeBtn.onclick = () => {
      const plan = calculatePlan();
      const b = activeBroker();
      if (!plan.allowed || !b) return;
      state.trades.unshift({
        id: uid(), brokerId: b.id, brokerName: b.name, strategyId: 'manual', strategyName: 'Risk Desk',
        symbol: plan.symbol, direction: plan.direction, lots: plan.lots, entry: plan.entry,
        sl: plan.slPrice, tp: plan.tpPrice, riskUsd: plan.estLoss, status: 'OPEN', pnlUsd: 0, rMultiple: 0, beTriggered: false,
      });
      saveState(); render(); toast(`Placed ${plan.direction} ${plan.lots.toFixed(2)} ${plan.symbol}`);
    };

    const simBtn = document.getElementById('sim-breach-btn');
    if (simBtn) simBtn.onclick = () => {
      const b = activeBroker();
      if (!b) return;
      const loss = roundTo(state.risk.startingDailyEquity * ((state.risk.maxDailyDrawdownPct + 0.4) / 100), 2);
      b.balance = Math.max(0, roundTo(b.balance - loss, 2));
      triggerHalt(`Simulated breach: hit ${(state.risk.maxDailyDrawdownPct + 0.4).toFixed(1)}% daily drawdown.`);
      render();
    };
    const resetBase = () => {
      state.risk.halted = false;
      state.risk.haltReason = '';
      state.risk.startingDailyEquity = Math.max(100, liveEquity());
      state.risk.consecutiveLosses = 0;
      logEvent('BREAKER_RESET', 'INFO', 'Circuit Breaker Reset', `New equity baseline ${fmtMoney(state.risk.startingDailyEquity)}.`);
      saveState(); render(); toast('Circuit breaker reset.');
    };
    const rbBtn = document.getElementById('reset-baseline-btn'); if (rbBtn) rbBtn.onclick = resetBase;
    document.getElementById('banner-reset-btn').onclick = resetBase;

    const saveRules = document.getElementById('save-rules-btn');
    if (saveRules) saveRules.onclick = () => {
      state.risk.maxDailyDrawdownPct = Number(document.getElementById('rule-dd').value) || 3;
      state.risk.maxDailyLossUsd = Number(document.getElementById('rule-loss').value) || 300;
      state.risk.maxOpenPositions = Number(document.getElementById('rule-pos').value) || 4;
      state.risk.maxConsecutiveLosses = Number(document.getElementById('rule-streak').value) || 3;
      state.risk.maxSpreadPips = Number(document.getElementById('rule-spread').value) || 1.8;
      state.risk.maxLot = Math.min(6000, Math.max(1, Number(document.getElementById('rule-lot').value) || 6000));
      saveState(); render(); toast('Risk rules saved.');
    };

    document.querySelectorAll('[data-jfilter]').forEach((el) => el.onclick = () => { state.journalFilter = el.dataset.jfilter; render(); });
  }

  const themeBtn = document.getElementById('theme-toggle-btn');
  if (themeBtn) themeBtn.onclick = () => {
    state.theme = state.theme === 'dark' ? 'light' : 'dark';
    saveState(); render();
  };
  document.querySelectorAll('.nav-btn').forEach((btn) => btn.onclick = () => { state.tab = btn.dataset.tab; saveState(); render(); });
  document.getElementById('reset-demo-btn').onclick = () => { state = defaultState(); saveState(); render(); toast('Demo data reset.'); };

  // Real-time simulated market tick, trend-guarded bots & -$0.01 loss shield
  const lastBotTick = {};
  setInterval(() => {
    INSTRUMENTS.forEach((s) => {
      const q = quotes[s.symbol];
      const mid = (q.bid + q.ask) / 2;
      const next = roundTo(Math.max(s.pipSize * 10, mid + (Math.random() - 0.495) * s.vol), s.digits);
      const half = (s.spread * s.pipSize) / 2;
      q.bid = roundTo(next - half, s.digits);
      q.ask = roundTo(next + half, s.digits);
      q.changePct = roundTo(((next - s.basePrice) / s.basePrice) * 100, 2);
      q.history = [...q.history.slice(-31), next];
    });

    const eq = liveEquity();
    state.equityCurve = [...state.equityCurve.slice(-31), eq];

    if (!state.risk.halted) {
      const dd = drawdownStatus(eq);
      if (dd.breached) triggerHalt(dd.reason);

      openTrades().forEach((t) => {
        const q = quotes[t.symbol];
        const check = t.direction === 'BUY' ? q.bid : q.ask;
        const bot = isBotTrade(t);
        const rawPnl = floatingPnl(t);
        if (bot && rawPnl <= -MAX_BOT_LOSS_USD) {
          closeTrade(t, 'BOT_CAP_0.01');
          logEvent('ORDER_BLOCKED', 'WARNING', `Bot $0.01 Shield (${t.symbol})`, `Auto-closed ${t.strategyName} at -$0.01 simulated cap.`);
        } else if (bot) {
          const liveJ = judgeMarket(q, state.risk.maxSpreadPips, state.precisionMode || 75);
          if (liveJ.qualified && liveJ.action && liveJ.action !== t.direction) {
            closeTrade(t, 'TREND_FLIP');
            logEvent('SYSTEM', 'INFO', `Smart Reversal Exit (${t.symbol})`, `Closed ${t.strategyName} on ${liveJ.score}% opposite confluence.`);
            return;
          }
          if ((t.direction === 'BUY' && check <= t.sl) || (t.direction === 'SELL' && check >= t.sl)) {
            closeTrade(t, 'BOT_CAP_0.01');
          } else if ((t.direction === 'BUY' && check >= t.tp) || (t.direction === 'SELL' && check <= t.tp)) {
            closeTrade(t, 'TP_HIT');
          }
        } else if ((t.direction === 'BUY' && check <= t.sl) || (t.direction === 'SELL' && check >= t.sl)) {
          closeTrade(t, t.beTriggered ? 'BE_STOP' : 'SL_HIT');
        } else if ((t.direction === 'BUY' && check >= t.tp) || (t.direction === 'SELL' && check <= t.tp)) {
          closeTrade(t, 'TP_HIT');
        } else if (state.risk.breakEven && !t.beTriggered && rawPnl >= t.riskUsd && t.riskUsd > 0) {
          const s = specFor(t.symbol);
          t.sl = roundTo(t.direction === 'BUY' ? t.entry + s.pipSize : t.entry - s.pipSize, s.digits);
          t.beTriggered = true;
          logEvent('BREAK_EVEN_SET', 'INFO', `Break-Even Locked (${t.symbol})`, `SL moved to ${t.sl} at +1R.`);
        }
      });

      // Evaluate armed bots strictly WITH 6-pillar pinpoint judgment using 0.01 micro-lot & -$0.01 cap
      const ab = activeBroker();
      if (state.risk.autoTrading && ab && ab.connected && ab.balance >= MIN_DEPOSIT_USD) {
        const now = Date.now();
        const minScore = state.precisionMode || 75;
        state.strategies.filter((s) => s.active).forEach((s) => {
          const q = quotes[s.symbol];
          if (!q) return;
          const j = judgeMarket(q, state.risk.maxSpreadPips, minScore);
          const sig = evaluateLegendStrategy(s, q);
          if (!sig) {
            s.lastSignal = `HOLD ${j.score}%/${minScore}% — ${j.blockReason || `Waiting for ${s.type} trigger`}`;
            return;
          }
          if (now - (lastBotTick[s.id] || 0) < 12000) return;
          if (openTrades().length >= state.risk.maxOpenPositions) return;
          if (q.spread > state.risk.maxSpreadPips) {
            s.lastSignal = `Held: spread ${q.spread.toFixed(1)}p > ${state.risk.maxSpreadPips.toFixed(1)}p`;
            return;
          }
          lastBotTick[s.id] = now;
          const dir = sig.direction;
          const spec = specFor(s.symbol);
          const entry = dir === 'BUY' ? q.ask : q.bid;
          const slPips = roundTo(Math.min(4, Math.max(0.2, MAX_BOT_LOSS_USD / Math.max(0.001, spec.pipVal * BOT_MICRO_LOT))), 1);
          const tpPips = roundTo(Math.max(2, slPips * s.rr), 1);
          const sl = roundTo(dir === 'BUY' ? entry - slPips * spec.pipSize : entry + slPips * spec.pipSize, spec.digits);
          const tp = roundTo(dir === 'BUY' ? entry + tpPips * spec.pipSize : entry - tpPips * spec.pipSize, spec.digits);
          state.trades.unshift({
            id: uid(), brokerId: ab.id, brokerName: ab.name, strategyId: s.id, strategyName: s.name,
            symbol: s.symbol, direction: dir, lots: BOT_MICRO_LOT, entry, sl, tp, riskUsd: MAX_BOT_LOSS_USD,
            status: 'OPEN', pnlUsd: 0, rMultiple: 0, beTriggered: false,
          });
          s.lastSignal = `${sig.summary} → ${dir} 0.01 lot (-$0.01 cap)`;
          saveState();
          toast(`${s.name}: ${dir} 0.01 ${s.symbol}`);
        });
      }
    }

    const active = document.activeElement;
    if (!active || !['INPUT', 'SELECT', 'TEXTAREA'].includes(active.tagName)) {
      if (state.tab === 'desk' || state.tab === 'bots') render();
    }
  }, 1900);

  render();
})();
