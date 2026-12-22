/* Trade Inc — Standalone Web Terminal (mirrors Android app logic & risk rules) */
(() => {
  const STORAGE_KEY = 'trade_inc_web_state_v2';
  const MIN_DEPOSIT_USD = 10.0;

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
      tab: 'desk',
      journalFilter: 'ALL',
      chartSymbol: 'EURUSD',
      chartTf: '15m',
      showEma: true,
      quickRiskPct: 1.0,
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
          id: 'strat_eurusd',
          name: 'EURUSD London Guard',
          brokerId: 'ic_markets_web',
          brokerName: 'IC Markets MT5',
          symbol: 'EURUSD',
          type: 'EMA Cross',
          timeframe: '15m',
          active: false,
          riskPct: 1.0,
          slMode: 'ATR',
          slValue: 1.5,
          rr: 2.0,
          lastSignal: 'Standby — 1.0% risk & ATR stop armed',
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
        maxLot: 5.0,
        flattenOnHalt: true,
        breakEven: true,
        trailing: true,
        halted: false,
        haltReason: '',
        startingDailyEquity: 10000,
        consecutiveLosses: 0,
      },
      events: [
        { id: uid(), type: 'SYSTEM', severity: 'INFO', title: 'Trade Inc Web Ready', detail: 'IC Markets MT5 & JustMarkets MT5 free desks active. Other brokers require Pro; $10.00 min deposit to trade.' },
      ],
      equityCurve: [10000, 10000],
    };
  }

  function loadState() {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      if (raw) return { ...defaultState(), ...JSON.parse(raw) };
    } catch (_) { /* ignore storage errors */ }
    return defaultState();
  }

  let state = loadState();
  const saveState = () => {
    try { localStorage.setItem(STORAGE_KEY, JSON.stringify(state)); } catch (_) {}
  };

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
    const flt = openTrades().reduce((sum, t) => sum + floatingPnl(t), 0);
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

  function calculatePlan(opts = state.calc, broker = activeBroker()) {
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
    const floored = Math.floor((targetRisk / Math.max(1e-6, riskPerLot)) * 100) / 100;
    const lots = roundTo(Math.min(floored, state.risk.maxLot), 2);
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
    else if (marginReq > eq - usedMargin()) blockReason = 'Insufficient free margin.';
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
    const pnl = floatingPnl(trade);
    trade.status = 'CLOSED';
    trade.exitPrice = trade.direction === 'BUY' ? q.bid : q.ask;
    trade.pnlUsd = pnl;
    trade.rMultiple = roundTo(pnl / Math.max(1, trade.riskUsd), 2);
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

  function equitySvg(points, color) {
    if (points.length < 2) return '';
    const min = Math.min(...points), max = Math.max(...points), span = Math.max(1, max - min);
    const w = 640, h = 110;
    const coords = points.map((v, i) => `${((i / (points.length - 1)) * w).toFixed(1)},${(h - (((v - min) / span) * (h * 0.8) + h * 0.1)).toFixed(1)}`).join(' ');
    const area = `0,${h} ${coords} ${w},${h}`;
    return `<svg viewBox="0 0 ${w} ${h}" style="width:100%;height:110px;display:block">
      <defs><linearGradient id="eqGrad" x1="0" y1="0" x2="0" y2="1"><stop offset="0%" stop-color="${color}" stop-opacity="0.32"/><stop offset="100%" stop-color="${color}" stop-opacity="0"/></linearGradient></defs>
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
    const color = dd.breached || dd.ratio >= 0.9 ? '#F43F5E' : dd.ratio >= 0.6 ? '#F59E0B' : '#00D084';
    const r = 74, circ = Math.PI * r, offset = circ * (1 - dd.ratio);
    return `<div style="display:flex;flex-direction:column;align-items:center;padding:6px 0">
      <svg viewBox="0 0 180 105" width="210" height="122">
        <path d="M 16 94 A 74 74 0 0 1 164 94" fill="none" stroke="#1B2532" stroke-width="14" stroke-linecap="round"/>
        <path d="M 16 94 A 74 74 0 0 1 164 94" fill="none" stroke="${color}" stroke-width="14" stroke-linecap="round" stroke-dasharray="${circ}" stroke-dashoffset="${offset}"/>
        <text x="90" y="76" text-anchor="middle" fill="${color}" font-family="JetBrains Mono" font-size="24" font-weight="700">${dd.ddPct.toFixed(2)}%</text>
        <text x="90" y="95" text-anchor="middle" fill="#22D3EE" font-family="JetBrains Mono" font-size="10">of ${state.risk.maxDailyDrawdownPct.toFixed(1)}% max</text>
      </svg>
    </div>`;
  }

  function candleSvg(quote, openSymTrades) {
    const s = specFor(quote.symbol);
    const prices = quote.history;
    const candles = [];
    for (let i = 1; i < prices.length; i++) {
      const open = prices[i - 1];
      const close = i === prices.length - 1 ? quote.bid : prices[i];
      const seed = (Math.abs(Math.floor(open * 100000 + i * 37)) % 100) / 100;
      const wick = s.vol * 0.95;
      candles.push({
        open,
        close,
        high: Math.max(open, close) + wick * (0.35 + seed * 0.8),
        low: Math.min(open, close) - wick * (0.35 + (1 - seed) * 0.8),
      });
    }
    let lo = Math.min(...candles.map((c) => c.low));
    let hi = Math.max(...candles.map((c) => c.high));
    openSymTrades.forEach((t) => {
      lo = Math.min(lo, t.entry, t.sl, t.tp);
      hi = Math.max(hi, t.entry, t.sl, t.tp);
    });
    const pad = Math.max(s.pipSize * 8, hi - lo) * 0.14;
    lo -= pad; hi += pad;
    const span = Math.max(s.pipSize, hi - lo);
    const W = 760, plotW = 682, H = 248, padY = 12;
    const yOf = (p) => padY + ((hi - p) / span) * (H - padY * 2);
    const step = plotW / Math.max(1, candles.length);
    const bodyW = Math.max(4, Math.min(16, step * 0.62));
    const last = candles[candles.length - 1];
    const liveColor = last.close >= last.open ? '#00FF9C' : '#FF2E54';
    const liveBadgeInk = last.close >= last.open ? '#03140D' : '#FFFFFF';

    let grid = '';
    for (let i = 0; i <= 4; i++) {
      const y = padY + (i / 4) * (H - padY * 2);
      const p = hi - (i / 4) * span;
      grid += `<line x1="0" y1="${y}" x2="${plotW}" y2="${y}" stroke="#121F36" stroke-width="1"/>`;
      grid += `<text x="${W - 6}" y="${y + 3}" text-anchor="end" fill="#8CA2C4" font-family="JetBrains Mono" font-size="10">${fmtPrice(quote.symbol, p)}</text>`;
    }
    const bars = candles.map((c, i) => {
      const cx = i * step + step / 2;
      const col = c.close >= c.open ? '#00FF9C' : '#FF2E54';
      const yTop = yOf(Math.max(c.open, c.close));
      const yBot = yOf(Math.min(c.open, c.close));
      return `<line x1="${cx}" y1="${yOf(c.high)}" x2="${cx}" y2="${yOf(c.low)}" stroke="${col}" stroke-width="1.4"/>
        <rect x="${cx - bodyW / 2}" y="${yTop}" width="${bodyW}" height="${Math.max(2, yBot - yTop)}" fill="${col}"/>`;
    }).join('');

    let emaLine = '';
    if (state.showEma && candles.length > 1) {
      const k = 2 / 8;
      let acc = candles[0].close;
      const pts = candles.map((c, i) => {
        if (i > 0) acc = c.close * k + acc * (1 - k);
        return `${(i * step + step / 2).toFixed(1)},${yOf(acc).toFixed(1)}`;
      }).join(' ');
      emaLine = `<polyline points="${pts}" fill="none" stroke="#00E5FF" stroke-width="1.9" opacity="0.92"/>`;
    }

    const overlays = openSymTrades.map((t) => `
      <line x1="0" y1="${yOf(t.entry)}" x2="${plotW}" y2="${yOf(t.entry)}" stroke="#00E5FF" stroke-width="1.3" stroke-dasharray="6 4"/>
      <line x1="0" y1="${yOf(t.sl)}" x2="${plotW}" y2="${yOf(t.sl)}" stroke="#FF2E54" stroke-width="1.5"/>
      <line x1="0" y1="${yOf(t.tp)}" x2="${plotW}" y2="${yOf(t.tp)}" stroke="#00FF9C" stroke-width="1.5"/>
    `).join('');

    const ly = yOf(quote.bid);
    return `<div style="background:#050811;border:1px solid #1E3254;border-radius:12px;overflow:hidden;box-shadow:0 0 24px rgba(0,229,255,0.06)">
      <div class="row-between" style="background:#090E1A;padding:8px 12px;border-bottom:1px solid #1E3254">
        <div class="row"><strong class="mono">${quote.symbol} · ${state.chartTf}</strong>
          <span class="mono" style="font-size:10px;color:${liveColor}">O ${fmtPrice(quote.symbol, last.open)} H ${fmtPrice(quote.symbol, last.high)} L ${fmtPrice(quote.symbol, last.low)} C ${fmtPrice(quote.symbol, last.close)}</span>
        </div>
        <button id="toggle-ema-btn" class="chip ${state.showEma ? 'active' : ''}" style="padding:3px 9px;font-size:10px" type="button">EMA 7</button>
      </div>
      <svg viewBox="0 0 ${W} ${H}" style="width:100%;height:260px;display:block">
        ${grid}${bars}${emaLine}${overlays}
        <line x1="0" y1="${ly}" x2="${plotW}" y2="${ly}" stroke="${liveColor}" stroke-width="1.2" stroke-dasharray="5 4"/>
        <rect x="${plotW + 4}" y="${Math.max(2, Math.min(H - 20, ly - 9))}" width="${W - plotW - 6}" height="18" rx="4" fill="${liveColor}"/>
        <text x="${W - 7}" y="${Math.max(14, Math.min(H - 8, ly + 4))}" text-anchor="end" fill="${liveBadgeInk}" font-family="JetBrains Mono" font-size="10" font-weight="700">${fmtPrice(quote.symbol, quote.bid)}</text>
      </svg>
    </div>`;
  }

  function renderDesk() {
    const b = activeBroker();
    const eq = liveEquity();
    const flt = openTrades().reduce((s, t) => s + floatingPnl(t), 0);
    const dd = drawdownStatus(eq);
    const pnlColor = flt >= 0 ? '#00FF9C' : '#FF2E54';
    const q = quotes[state.chartSymbol] || quotes.EURUSD;
    const symTrades = openTrades().filter((t) => t.symbol === q.symbol);
    const quickPlan = calculatePlan({ ...state.calc, symbol: q.symbol, riskPct: state.quickRiskPct });

    const belowMinDeposit = Math.min(b?.balance ?? 0, eq) < MIN_DEPOSIT_USD;
    return `
      ${belowMinDeposit ? `
      <div class="card" style="border-color:rgba(245,158,11,0.7);padding:12px 16px">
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

      <div class="row-between">
        <div class="row">
          ${INSTRUMENTS.map((s) => `<button class="chip ${state.chartSymbol === s.symbol ? 'active' : ''}" data-chart-sym="${s.symbol}" type="button">${s.symbol}</button>`).join('')}
        </div>
        <div class="row">
          ${['1m', '5m', '15m', '1h', '4h'].map((tf) => `<button class="chip ${state.chartTf === tf ? 'active' : ''}" style="padding:4px 9px;font-size:11px" data-chart-tf="${tf}" type="button">${tf}</button>`).join('')}
        </div>
      </div>

      ${candleSvg(q, symTrades)}

      <div class="card stack" style="padding:12px">
        <div class="row-between">
          <div class="row">
            <span class="muted-xs" style="font-weight:700">RISK</span>
            ${[0.5, 1.0, 2.0].map((r) => `<button class="chip ${Math.abs(state.quickRiskPct - r) < 0.05 ? 'active' : ''}" style="padding:4px 9px;font-size:11px" data-qrisk="${r}" type="button">${r}%</button>`).join('')}
          </div>
          <span class="mono ${quickPlan.allowed ? 'text-amber' : 'text-crimson'}" style="font-size:11px;font-weight:700">AUTO ${quickPlan.lots.toFixed(2)} LOTS</span>
        </div>
        <div class="row">
          <button id="quick-sell-btn" class="btn btn-crimson" style="flex:1;flex-direction:column;padding:8px" ${quickPlan.allowed ? '' : 'disabled'} type="button">
            <small style="opacity:.85;font-size:10px">SELL</small><span class="mono" style="font-size:16px">${fmtPrice(q.symbol, q.bid)}</span>
          </button>
          <div style="background:#050811;border:1px solid #1E3254;border-radius:8px;padding:8px 10px;text-align:center">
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
            <p class="section-sub">${state.strategies.filter((s) => s.active).length} active bot(s) · ${b?.name || 'No Broker'}</p>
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
        <div><h3 class="section-title">Positions (${openTrades().length}/${state.risk.maxOpenPositions})</h3><p class="section-sub">Tap a symbol below to load its chart</p></div>
        ${openTrades().length ? `<button id="flatten-all-btn" class="btn btn-crimson-soft btn-sm" type="button">Close All</button>` : ''}
      </div>

      ${openTrades().length === 0 ? `<div class="card"><p class="section-sub">No open positions right now. Tap <strong>SELL</strong> or <strong>BUY</strong> under the chart to place a risk-sized trade.</p></div>`
        : openTrades().map((t) => {
          const p = floatingPnl(t);
          return `<div class="card ${p >= 0 ? 'card-emerald' : 'card-crimson'}" style="padding:12px">
            <div class="row-between">
              <div class="row">
                <span class="pill ${t.direction === 'BUY' ? 'pill-emerald' : 'pill-crimson'}">${t.direction}</span>
                <div><div class="mono" style="font-weight:700">${t.symbol} · ${t.lots.toFixed(2)} lots</div><div class="muted-xs">Entry ${fmtPrice(t.symbol, t.entry)} · SL ${fmtPrice(t.symbol, t.sl)} · TP ${fmtPrice(t.symbol, t.tp)}</div></div>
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

      <div><h3 class="section-title">Watchlist (Simulated Feed)</h3></div>
      <div class="stack">
        ${INSTRUMENTS.map((s) => {
          const qq = quotes[s.symbol];
          const c = qq.changePct >= 0 ? '#00FF9C' : '#FF2E54';
          return `<div class="quote-row" style="cursor:pointer;${state.chartSymbol === s.symbol ? 'border-color:#00E5FF;box-shadow:0 0 16px rgba(0,229,255,0.14)' : ''}" data-chart-sym="${qq.symbol}">
            <div><div class="mono" style="font-weight:700">${qq.symbol}</div><div class="muted-xs">SPD ${qq.spread.toFixed(1)} · ATR ${qq.atr.toFixed(1)}p</div></div>
            ${sparkSvg(qq.history, c)}
            <div style="text-align:right"><div class="mono" style="font-weight:700">${fmtPrice(qq.symbol, qq.bid)}</div><div class="mono" style="font-size:11px;color:${c}">${qq.changePct >= 0 ? '+' : ''}${qq.changePct.toFixed(2)}%</div></div>
          </div>`;
        }).join('')}
      </div>
    `;
  }

  function renderBots() {
    return `
      <div class="row-between">
        <div><h3 class="section-title">Automated Bots (${state.strategies.length})</h3><p class="section-sub">Every signal passes through the Risk Engine</p></div>
        <button id="open-bot-modal-btn" class="btn btn-emerald" type="button">+ New Bot</button>
      </div>
      ${state.strategies.map((s) => `
        <div class="card ${s.active ? 'card-emerald' : ''}">
          <div class="row-between">
            <div>
              <div class="row" style="margin-bottom:6px">
                <span class="pill pill-cyan">${s.symbol}</span>
                <span class="pill pill-muted">${s.timeframe}</span>
                <span class="pill ${s.active ? 'pill-emerald' : 'pill-muted'}">${s.active ? 'ARMED' : 'PAUSED'}</span>
              </div>
              <div style="font-weight:700;font-size:16px">${s.name}</div>
              <div class="muted-xs">${s.type} · ${s.brokerName}</div>
            </div>
            <label class="switch"><input type="checkbox" data-toggle-bot="${s.id}" ${s.active ? 'checked' : ''}><span class="slider"></span></label>
          </div>
          <div class="grid-4" style="margin:12px 0">
            <div><div class="metric-label">Risk / Trade</div><div class="metric-val">${s.riskPct.toFixed(2)}%</div></div>
            <div><div class="metric-label">Stop Loss</div><div class="metric-val">${s.slMode === 'ATR' ? `${s.slValue}x ATR` : `${s.slValue}p`}</div></div>
            <div><div class="metric-label">R : R</div><div class="metric-val">1:${s.rr.toFixed(1)}</div></div>
            <div><div class="metric-label">Net P&amp;L</div><div class="metric-val ${s.pnl >= 0 ? 'text-emerald' : 'text-crimson'}">${fmtSigned(s.pnl)}</div></div>
          </div>
          <div class="row-between">
            <div class="code-bar" style="flex:1">${s.lastSignal}</div>
            <button class="icon-btn" data-delete-bot="${s.id}" title="Delete bot" type="button">🗑</button>
          </div>
        </div>
      `).join('')}
    `;
  }

  function renderRisk() {
    const dd = drawdownStatus();
    const plan = calculatePlan();
    return `
      <div class="card ${state.risk.halted ? 'card-crimson' : ''}">
        <h3 class="section-title">Daily Drawdown Circuit Breaker</h3>
        <p class="section-sub">Auto-halts bots &amp; blocks orders when limits breach</p>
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
        <div><h3 class="section-title">Auto Position Size &amp; SL/TP</h3><p class="section-sub">Lots floor-rounded so risk never exceeds target</p></div>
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
          <div class="field"><label>Max Lot Per Trade</label><input id="rule-lot" type="number" step="0.1" min="0.1" max="50" value="${state.risk.maxLot}"></div>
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
      <div class="card" style="border-color:rgba(245,158,11,0.5);padding:12px 14px">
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
          <div class="card" style="cursor:pointer;${p.trustedFreeMt5 ? 'border-color:rgba(8,153,129,0.5)' : 'opacity:0.82'}" data-open-broker="${p.key}">
            <div class="row-between">
              <div><strong style="color:${p.trustedFreeMt5 ? p.accent : '#94A3B8'}">${p.name}</strong><div class="muted-xs" style="margin-top:3px">${p.subtitle}</div></div>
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
        <h3 class="section-title">Execution Journal</h3>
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
              <div class="row"><span class="pill ${t.direction === 'BUY' ? 'pill-emerald' : 'pill-crimson'}">${t.direction}</span><div><strong class="mono">${t.symbol} · ${t.lots.toFixed(2)} lots</strong><div class="muted-xs">${t.brokerName} · ${t.closeReason}</div></div></div>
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
        <div class="card" style="border-color:rgba(8,153,129,0.5);padding:12px">
          <span class="pill pill-emerald">FREE TIER · $0</span>
          <div class="muted-xs" style="margin-top:6px">• IC Markets MT5 (Trusted login)<br>• JustMarkets MT5 (Trusted login)<br>• Risk guard &amp; $10.00 min deposit gate</div>
        </div>
        <div class="card" style="border-color:rgba(245,158,11,0.55);padding:12px">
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
    if (!p.trustedFreeMt5) {
      showProUpgradeModal(p);
      return;
    }
    openModal(`Add ${p.name} (Free Trusted MT5)`, `
      <form class="stack">
        <div class="field"><label>Broker Name</label><input name="name" value="${p.name}" required></div>
        <div class="field"><label>Protocol</label><select name="protocol">
          <option selected>MT5 Bridge REST</option>
        </select></div>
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
        id: uid(),
        key: p.key,
        name: (fd.get('name') || p.name).toString().trim(),
        protocol: 'MT5 Bridge REST',
        environment: 'PAPER_DEMO',
        serverHost: fd.get('host').toString().trim(),
        accountNumber: (fd.get('account') || `ACCT-${Math.floor(1000 + Math.random() * 9000)}`).toString().trim(),
        balance: bal,
        leverage: Math.max(1, Number(fd.get('leverage')) || p.leverage),
        commission: Math.max(0, Number(fd.get('commission')) || p.commission),
        connected: true,
        isDefault: true,
      });
      logEvent('BROKER_EVENT', 'INFO', `Broker Added: ${state.brokers[0].name}`, state.brokers[0].serverHost);
      saveState(); render();
      toast(bal < MIN_DEPOSIT_USD ? `Added ${state.brokers[0].name} — deposit $10.00 min before trading.` : `Added ${state.brokers[0].name}`);
    });
  }

  function showAddBotModal() {
    openModal('Create Automated Bot', `
      <form class="stack">
        <div class="field"><label>Bot Name</label><input name="name" value="GBPUSD Momentum Guard" required></div>
        <div class="grid-2">
          <div class="field"><label>Broker</label><select name="brokerId">${state.brokers.map((b) => `<option value="${b.id}">${b.name}</option>`).join('')}</select></div>
          <div class="field"><label>Symbol</label><select name="symbol">${INSTRUMENTS.map((s) => `<option>${s.symbol}</option>`).join('')}</select></div>
        </div>
        <div class="grid-2">
          <div class="field"><label>Signal Engine</label><select name="type"><option>EMA Cross</option><option>RSI Reversion</option><option>Donchian Break</option><option>MACD Momentum</option></select></div>
          <div class="field"><label>Risk Per Trade (%)</label><input name="riskPct" type="number" step="0.25" min="0.25" max="3" value="1.0"></div>
        </div>
        <button class="btn btn-emerald" type="submit">Deploy Strategy Bot</button>
      </form>`, (fd) => {
      const b = state.brokers.find((x) => x.id === fd.get('brokerId')) || activeBroker();
      state.strategies.unshift({
        id: uid(),
        name: fd.get('name').toString().trim(),
        brokerId: b.id,
        brokerName: b.name,
        symbol: fd.get('symbol').toString(),
        type: fd.get('type').toString(),
        timeframe: '15m',
        active: true,
        riskPct: Math.min(3, Math.max(0.25, Number(fd.get('riskPct')) || 1.0)),
        slMode: 'ATR',
        slValue: 1.5,
        rr: 2.0,
        lastSignal: `Armed on ${b.name}`,
        pnl: 0,
      });
      saveState(); render(); toast(`Deployed ${state.strategies[0].name}`);
    });
  }

  function render() {
    const titles = { desk: 'Desk Terminal', bots: 'Bots Terminal', risk: 'Risk Terminal', brokers: 'Brokers Terminal', journal: 'Journal Terminal' };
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
    document.querySelectorAll('[data-qrisk]').forEach((el) => el.onclick = () => { state.quickRiskPct = Number(el.dataset.qrisk); saveState(); render(); });
    const emaBtn = document.getElementById('toggle-ema-btn');
    if (emaBtn) emaBtn.onclick = () => { state.showEma = !state.showEma; saveState(); render(); };
    const placeQuick = (dir) => {
      const plan = calculatePlan({ ...state.calc, symbol: state.chartSymbol, direction: dir, riskPct: state.quickRiskPct });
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
      state.risk.autoTrading = autoToggle.checked; saveState(); render(); toast(autoToggle.checked ? 'Auto-trading armed.' : 'Auto-trading paused.');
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

    const botModalBtn = document.getElementById('open-bot-modal-btn');
    if (botModalBtn) botModalBtn.onclick = showAddBotModal;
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
        id: uid(),
        brokerId: b.id,
        brokerName: b.name,
        strategyId: 'manual',
        strategyName: 'Risk Desk',
        symbol: plan.symbol,
        direction: plan.direction,
        lots: plan.lots,
        entry: plan.entry,
        sl: plan.slPrice,
        tp: plan.tpPrice,
        riskUsd: plan.estLoss,
        status: 'OPEN',
        pnlUsd: 0,
        rMultiple: 0,
        beTriggered: false,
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
      state.risk.maxLot = Number(document.getElementById('rule-lot').value) || 5;
      saveState(); render(); toast('Risk rules saved.');
    };

    document.querySelectorAll('[data-jfilter]').forEach((el) => el.onclick = () => { state.journalFilter = el.dataset.jfilter; render(); });
  }

  document.querySelectorAll('.nav-btn').forEach((btn) => btn.onclick = () => { state.tab = btn.dataset.tab; saveState(); render(); });
  document.getElementById('reset-demo-btn').onclick = () => { state = defaultState(); saveState(); render(); toast('Demo data reset.'); };

  // Real-time simulated market tick & automated risk monitor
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
        if ((t.direction === 'BUY' && check <= t.sl) || (t.direction === 'SELL' && check >= t.sl)) {
          closeTrade(t, t.beTriggered ? 'BE_STOP' : 'SL_HIT');
        } else if ((t.direction === 'BUY' && check >= t.tp) || (t.direction === 'SELL' && check <= t.tp)) {
          closeTrade(t, 'TP_HIT');
        } else if (state.risk.breakEven && !t.beTriggered && floatingPnl(t) >= t.riskUsd && t.riskUsd > 0) {
          const s = specFor(t.symbol);
          t.sl = roundTo(t.direction === 'BUY' ? t.entry + s.pipSize : t.entry - s.pipSize, s.digits);
          t.beTriggered = true;
          logEvent('BREAK_EVEN_SET', 'INFO', `Break-Even Locked (${t.symbol})`, `SL moved to ${t.sl} at +1R.`);
        }
      });
    }

    // Avoid wiping active user focus inside inputs/modals
    const active = document.activeElement;
    if (!active || !['INPUT', 'SELECT', 'TEXTAREA'].includes(active.tagName)) {
      if (state.tab === 'desk') render();
    }
  }, 1900);

  render();
})();
