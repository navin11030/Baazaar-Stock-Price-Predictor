# बाज़ार AI — Indian Stock Predictor

A full-stack Indian stock price prediction tool for NSE/BSE markets.

## Architecture

```
stock-predictor/
├── src/main/java/com/stockpredictor/
│   ├── StockData.java            # OHLCV data model
│   ├── DataFetcher.java          # Yahoo Finance CSV downloader + demo fallback
│   ├── Predictor.java            # SMA, EMA, Linear Regression models
│   └── StockPredictorServer.java # Built-in HTTP server (no frameworks needed)
├── frontend/
│   └── index.html                # Full UI (Chart.js, CSS, JS — single file)
└── run.sh                        # One-command build & run
```

## Quick Start

### Requirements
- Java 11+ (uses `com.sun.net.httpserver` which ships with the JDK)
- No Maven, no Gradle, no external JARs needed

### Run
```bash
chmod +x run.sh
./run.sh
```
Then open: http://localhost:8080

### Windows
```cmd
mkdir out
javac -d out src\main\java\com\stockpredictor\*.java
cd out && java com.stockpredictor.StockPredictorServer
```

## Features

| Feature | Details |
|---|---|
| **Data Source** | Yahoo Finance (free, no API key) via CSV endpoint |
| **Fallback** | Realistic demo data generated in Java when offline |
| **Models** | Simple Moving Average (SMA), Exponential Moving Average (EMA), Linear Regression (OLS) |
| **Forecast** | Configurable 7 / 15 / 30 day horizon |
| **Charts** | Interactive Chart.js with toggle between models |
| **History** | Configurable 30–365 day lookback |

## API Endpoints

```
GET /api/stock?symbol=RELIANCE.NS&days=90&horizon=15&smaWin=20&emaPer=20
```

Returns JSON:
```json
{
  "symbol": "RELIANCE.NS",
  "isDemo": false,
  "stats": { "mean": 2840.5, "stdDev": 120.3, "pctChange": 4.2, "r2": 0.87 },
  "historical": [
    { "date": "2024-11-01", "open": 2800, "high": 2850, "low": 2790, "close": 2835,
      "volume": 5200000, "sma": 2820.5, "ema": 2828.1, "linFit": 2811.3 },
    ...
  ],
  "forecast": [
    { "date": "2025-02-24", "sma": 2867.0, "ema": 2854.2, "linear": 2901.5 },
    ...
  ]
}
```

## Supported Symbols

Any NSE symbol with `.NS` suffix or BSE with `.BO`:
- `RELIANCE.NS` `TCS.NS` `HDFCBANK.NS` `INFY.NS` `WIPRO.NS`
- `ICICIBANK.NS` `SBIN.NS` `BAJFINANCE.NS` `TATAMOTORS.NS`
- `MARUTI.NS` `AXISBANK.NS` `HINDUNILVR.NS` `KOTAKBANK.NS`

## OOP Design

| Class | Responsibility |
|---|---|
| `StockData` | Immutable value object holding one day's OHLCV data |
| `DataFetcher` | HTTP download + CSV parsing + demo data generation |
| `Predictor` | Stateless model calculations (SMA, EMA, Linear Regression, R²) |
| `StockPredictorServer` | HTTP routing, JSON serialization, static file serving |

## Prediction Models

### Simple Moving Average (SMA)
Average of last N closing prices. Good for smoothing noise.
```
SMA_n = (P_1 + P_2 + ... + P_n) / n
```

### Exponential Moving Average (EMA)
Weighted average giving more importance to recent prices.
```
EMA_t = Price_t × k + EMA_{t-1} × (1 - k),   k = 2/(period+1)
```

### Linear Regression (OLS)
Fits a straight line to closing prices and projects forward.
```
y = slope × x + intercept
R² measures how well prices follow the trend (0 = no fit, 1 = perfect)
```

## Disclaimer

This tool is for educational purposes only. It does not constitute financial advice.
