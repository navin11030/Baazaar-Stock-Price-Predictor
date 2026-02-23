#!/bin/bash
# ─────────────────────────────────────────────────────────────
#  Bazaar AI — Indian Stock Predictor
#  Build & Run Script
# ─────────────────────────────────────────────────────────────

set -e
cd "$(dirname "$0")"

SRC=src/main/java/com/stockpredictor
OUT=out
MAIN=com.stockpredictor.StockPredictorServer

echo ""
echo "  बाज़ार AI — Indian Stock Predictor"
echo "  ======================================"
echo ""

# ── Compile ──────────────────────────────────────────────────
echo "  [1/2] Compiling Java sources..."
mkdir -p $OUT
javac -d $OUT $(find $SRC -name "*.java")
echo "        ✓ Compiled successfully"

# ── Run ──────────────────────────────────────────────────────
echo "  [2/2] Starting server on port 8080..."
echo ""
echo "  Open your browser: http://localhost:8080"
echo "  API endpoint:      http://localhost:8080/api/stock?symbol=RELIANCE.NS"
echo ""
echo "  Press Ctrl+C to stop."
echo ""

cd out && java -cp . $MAIN
