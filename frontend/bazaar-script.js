// ─── State ───────────────────────────────────────────────────
let chart = null;
let currentData = null;
let currentModel = 'all';
const API_BASE = 'http://localhost:8080/api/stock';

// ─── Quick load ───────────────────────────────────────────────
function quickLoad(sym) {
  document.getElementById('symInput').value = sym;
  fetchStock();
}

function setModel(model, el) {
  currentModel = model;
  document.querySelectorAll('.mtab').forEach(b => b.classList.remove('active'));
  el.classList.add('active');
  if (currentData) renderChart(currentData);
}

// ─── Main fetch ───────────────────────────────────────────────
async function fetchStock() {
  const symbol  = document.getElementById('symInput').value.trim().toUpperCase();
  const days    = document.getElementById('daysSelect').value;
  const horizon = document.getElementById('horizonSelect').value;

  if (!symbol) return;

  document.getElementById('fetchBtn').disabled = true;
  document.getElementById('empty-state').style.display = 'none';
  document.getElementById('loading-state').style.display = 'block';
  document.getElementById('results').style.display = 'none';
  hideStatus();

  try {
    const url = `${API_BASE}?symbol=${encodeURIComponent(symbol)}&days=${days}&horizon=${horizon}`;
    const res = await fetch(url);
    if (!res.ok) throw new Error('Server error ' + res.status);
    const data = await res.json();

    currentData = data;
    renderAll(data, parseInt(horizon));

    if (data.isDemo) {
      showStatus(`⚠ Demo data shown for ${symbol} — backend is serving simulated prices. Run the Java server for live Yahoo Finance data.`, 'demo');
    } else {
      showStatus(`✓ Live data fetched for ${symbol} · ${data.historical.length} trading days`, '');
    }
  } catch (e) {
    const data = generateClientDemo(symbol, parseInt(days), parseInt(horizon));
    currentData = data;
    renderAll(data, parseInt(horizon));
    showStatus(`⚠ Running in offline demo mode — Java backend not reachable. Data is simulated for ${symbol}.`, 'demo');
  } finally {
    document.getElementById('loading-state').style.display = 'none';
    document.getElementById('results').style.display = 'block';
    document.getElementById('fetchBtn').disabled = false;
  }
}

// ─── Render all ───────────────────────────────────────────────
function renderAll(data, horizon) {
  renderStats(data);
  renderChart(data);
  renderForecastTables(data, horizon);
  renderHistTable(data);
  document.getElementById('chartTitle').textContent = `${data.symbol} — Price History & Predictions`;
  document.getElementById('forecastBadge').textContent = `Next ${horizon} days`;
  document.getElementById('tableSubtitle').textContent = `${data.historical.length} trading days`;
}

// ─── Stats ────────────────────────────────────────────────────
function renderStats(data) {
  const h = data.historical;
  const last = h[h.length - 1];
  const prev = h.length > 1 ? h[h.length - 2] : last;
  const dayChange = last.close - prev.close;
  const dayPct    = (dayChange / prev.close * 100);
  const s = data.stats;

  const cards = [
    { label: 'Current Price', value: `₹${fmt(last.close)}`,  sub: last.date, cls: '' },
    { label: 'Day Change',    value: `${dayChange >= 0 ? '+' : ''}${fmt(dayChange)} (${dayPct.toFixed(2)}%)`,
      sub: 'vs previous close', cls: dayChange >= 0 ? 'up' : 'down' },
    { label: 'Period Return', value: `${s.pctChange >= 0 ? '+' : ''}${s.pctChange}%`,
      sub: `Over ${data.historical.length} days`, cls: s.pctChange >= 0 ? 'up' : 'down' },
    { label: 'Average Close', value: `₹${fmt(s.mean)}`,   sub: 'Mean close price',   cls: '' },
    { label: 'Std Deviation', value: `₹${fmt(s.stdDev)}`, sub: 'Volatility measure',  cls: '' },
    { label: 'Reg R²',        value: s.r2.toFixed(3),     sub: 'Linear fit quality',  cls: '' },
  ];

  document.getElementById('statsRow').innerHTML = cards.map((c, i) => `
    <div class="stat-card ${c.cls}" style="animation-delay:${i * 0.05}s">
      <div class="stat-label">${c.label}</div>
      <div class="stat-value ${c.cls}">${c.value}</div>
      <div class="stat-sub">${c.sub}</div>
    </div>
  `).join('');
}

// ─── Chart ────────────────────────────────────────────────────
function renderChart(data) {
  const h = data.historical;
  const f = data.forecast;

  const labels   = [...h.map(d => d.date), ...f.map(d => d.date)];
  const closes   = h.map(d => d.close);
  const smaPad   = [...h.map(d => d.sma),    ...f.map(d => d.sma)];
  const emaPad   = [...h.map(d => d.ema),    ...f.map(d => d.ema)];
  const lrPad    = [...h.map(d => d.linFit), ...f.map(d => d.linear)];
  const closePad = [...closes, ...new Array(f.length).fill(null)];

  const vertLine = {
    id: 'vertLine',
    afterDatasetsDraw(chart) {
      const { ctx, chartArea: { top, bottom }, scales: { x } } = chart;
      const splitIdx = h.length - 1;
      ctx.save();
      ctx.beginPath();
      ctx.moveTo(x.getPixelForValue(splitIdx), top);
      ctx.lineTo(x.getPixelForValue(splitIdx), bottom);
      ctx.setLineDash([4, 4]);
      ctx.strokeStyle = 'rgba(255,107,0,0.5)';
      ctx.lineWidth = 1.5;
      ctx.stroke();
      ctx.restore();
    }
  };

  const showSma = currentModel === 'all' || currentModel === 'sma';
  const showEma = currentModel === 'all' || currentModel === 'ema';
  const showLr  = currentModel === 'all' || currentModel === 'lr';

  const datasets = [
    {
      label: 'Close Price', data: closePad,
      borderColor: '#1a1a1a', borderWidth: 1.5, pointRadius: 0, tension: 0.3,
      fill: { target: 'origin', above: 'rgba(26,26,26,0.04)' },
    },
    showSma && {
      label: 'SMA-20', data: smaPad,
      borderColor: '#1a6fb5', borderWidth: 1.5, pointRadius: 0, tension: 0.3,
    },
    showEma && {
      label: 'EMA-20', data: emaPad,
      borderColor: '#9b2d8a', borderWidth: 1.5, pointRadius: 0, tension: 0.3,
    },
    showLr && {
      label: 'Linear Reg', data: lrPad,
      borderColor: '#1a7a4a', borderWidth: 1.5, pointRadius: 0, tension: 0.1, borderDash: [5, 3],
    },
  ].filter(Boolean);

  if (chart) chart.destroy();
  const ctx = document.getElementById('mainChart').getContext('2d');
  chart = new Chart(ctx, {
    type: 'line',
    data: { labels, datasets },
    options: {
      responsive: true, maintainAspectRatio: false,
      animation: { duration: 600 },
      interaction: { mode: 'index', intersect: false },
      plugins: {
        legend: { display: false },
        tooltip: {
          backgroundColor: '#0e0c09',
          titleFont: { family: 'DM Mono', size: 11 },
          bodyFont:  { family: 'DM Mono', size: 11 },
          callbacks: {
            label: ctx => ctx.parsed.y != null ? `${ctx.dataset.label}: ₹${fmt(ctx.parsed.y)}` : null
          }
        }
      },
      scales: {
        x: {
          ticks: { font: { family: 'DM Mono', size: 10 }, color: '#8a8070', maxTicksLimit: 10 },
          grid:  { color: 'rgba(0,0,0,0.05)' },
        },
        y: {
          ticks: {
            font: { family: 'DM Mono', size: 10 }, color: '#8a8070',
            callback: v => '₹' + v.toLocaleString('en-IN')
          },
          grid: { color: 'rgba(0,0,0,0.05)' },
        }
      }
    },
    plugins: [vertLine]
  });
}

// ─── Forecast tables ──────────────────────────────────────────
function renderForecastTables(data, horizon) {
  ['sma', 'ema', 'lr'].forEach(model => {
    const body = document.getElementById(`${model}ForecastBody`);
    body.innerHTML = data.forecast.map(row => {
      const key = model === 'lr' ? 'linear' : model;
      return `<tr><td>${row.date}</td><td>₹${fmt(row[key])}</td></tr>`;
    }).join('');
  });
}

// ─── Historical table ─────────────────────────────────────────
function renderHistTable(data) {
  const h = [...data.historical].reverse();
  document.getElementById('histBody').innerHTML = h.map((row, i) => {
    const prev   = data.historical[data.historical.length - 1 - i - 1];
    const change = prev ? ((row.close - prev.close) / prev.close * 100) : 0;
    const cls    = change >= 0 ? 'td-up' : 'td-down';
    return `<tr>
      <td>${row.date}</td>
      <td>₹${fmt(row.open)}</td>
      <td>₹${fmt(row.high)}</td>
      <td>₹${fmt(row.low)}</td>
      <td><strong>₹${fmt(row.close)}</strong></td>
      <td>${row.volume.toLocaleString('en-IN')}</td>
      <td>${row.sma != null ? '₹' + fmt(row.sma) : '—'}</td>
      <td>₹${fmt(row.ema)}</td>
      <td class="${cls}">${prev ? (change >= 0 ? '+' : '') + change.toFixed(2) + '%' : '—'}</td>
    </tr>`;
  }).join('');
}

// ─── Status bar ───────────────────────────────────────────────
function showStatus(msg, type) {
  const bar = document.getElementById('status-bar');
  bar.textContent = msg;
  bar.className   = type || '';
  bar.style.display = 'block';
}
function hideStatus() {
  document.getElementById('status-bar').style.display = 'none';
}

// ─── Client-side demo data ────────────────────────────────────
function generateClientDemo(symbol, days, horizon) {
  const basePrices = {
    'RELIANCE.NS': 2800, 'TCS.NS': 3600, 'HDFCBANK.NS': 1600,
    'INFY.NS': 1700, 'WIPRO.NS': 480, 'ICICIBANK.NS': 1050,
    'SBIN.NS': 750, 'BAJFINANCE.NS': 7000, 'TATAMOTORS.NS': 900,
    'MARUTI.NS': 10500, 'AXISBANK.NS': 1100, 'HINDUNILVR.NS': 2500,
  };
  let base  = basePrices[symbol] || (Math.abs(hashCode(symbol) % 8000) + 500);
  let price = base;
  const rng = mulberry32(Math.abs(hashCode(symbol)));

  const tradingDays = [];
  let d = new Date(); d.setDate(d.getDate() - days * 1.6);
  while (tradingDays.length < days) {
    if (d.getDay() !== 0 && d.getDay() !== 6) tradingDays.push(new Date(d));
    d.setDate(d.getDate() + 1);
  }

  let prevClose = price;
  const historical = tradingDays.map(date => {
    const change = (rng() - 0.48) * 0.025 * price;
    const open   = prevClose;
    price        = Math.max(price + change, base * 0.4);
    const close  = price;
    const high   = Math.max(open, close) * (1 + rng() * 0.012);
    const low    = Math.min(open, close) * (1 - rng() * 0.012);
    const volume = Math.floor(rng() * 5000000 + 500000);
    prevClose    = close;
    return { date: fmtDate(date), open: r(open), high: r(high), low: r(low), close: r(close), volume, sma: null, ema: 0, linFit: 0 };
  });

  // SMA-20
  const W = 20;
  for (let i = 0; i < historical.length; i++) {
    if (i >= W - 1) {
      let s = 0;
      for (let j = i - W + 1; j <= i; j++) s += historical[j].close;
      historical[i].sma = r(s / W);
    }
  }

  // EMA-20
  const k = 2 / (W + 1);
  historical[0].ema = historical[0].close;
  for (let i = 1; i < historical.length; i++) {
    historical[i].ema = r(historical[i].close * k + historical[i - 1].ema * (1 - k));
  }

  // Linear Regression
  const n = historical.length;
  let sumX = 0, sumY = 0, sumXY = 0, sumX2 = 0;
  historical.forEach((h, i) => { sumX += i; sumY += h.close; sumXY += i * h.close; sumX2 += i * i; });
  const denom     = n * sumX2 - sumX * sumX;
  const slope     = (n * sumXY - sumX * sumY) / denom;
  const intercept = (sumY - slope * sumX) / n;
  historical.forEach((h, i) => h.linFit = r(slope * i + intercept));

  // Stats
  const closes    = historical.map(h => h.close);
  const mean      = r(closes.reduce((a, b) => a + b, 0) / n);
  const stdDev    = r(Math.sqrt(closes.map(v => Math.pow(v - mean, 2)).reduce((a, b) => a + b, 0) / n));
  const pctChange = r((closes[n - 1] - closes[0]) / closes[0] * 100);
  const ssRes     = historical.reduce((s, h) => s + Math.pow(h.close - h.linFit, 2), 0);
  const ssTot     = closes.map(v => Math.pow(v - mean, 2)).reduce((a, b) => a + b, 0);
  const r2        = r(1 - ssRes / ssTot);

  // Forecast
  const lastSmaVal = historical.filter(h => h.sma != null).slice(-1)[0]?.sma || closes[n - 1];
  const lastEmaVal = historical[n - 1].ema;
  const forecast   = [];
  let fd = new Date(tradingDays[tradingDays.length - 1]);
  fd.setDate(fd.getDate() + 1);
  let fi = 0;
  while (fi < horizon) {
    if (fd.getDay() !== 0 && fd.getDay() !== 6) {
      forecast.push({
        date:   fmtDate(fd),
        sma:    r(lastSmaVal),
        ema:    r(lastEmaVal),
        linear: r(slope * (n + fi) + intercept)
      });
      fi++;
    }
    fd.setDate(fd.getDate() + 1);
  }

  return { symbol, isDemo: true, stats: { mean, stdDev, pctChange, r2 }, historical, forecast };
}

// ─── Helpers ──────────────────────────────────────────────────
function fmt(v) {
  if (v == null || isNaN(v)) return '—';
  return parseFloat(v).toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
}
function r(v)       { return Math.round(v * 100) / 100; }
function fmtDate(d) { return d.toISOString().slice(0, 10); }
function hashCode(s) {
  let h = 0;
  for (let i = 0; i < s.length; i++) h = Math.imul(31, h) + s.charCodeAt(i) | 0;
  return h;
}
function mulberry32(a) {
  return function () {
    a |= 0; a = a + 0x6D2B79F5 | 0;
    let t = Math.imul(a ^ a >>> 15, 1 | a);
    t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t;
    return ((t ^ t >>> 14) >>> 0) / 4294967296;
  };
}

// ─── Init ─────────────────────────────────────────────────────
window.addEventListener('load', () => fetchStock());
document.getElementById('symInput').addEventListener('keydown', e => {
  if (e.key === 'Enter') fetchStock();
});
