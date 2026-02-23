package com.stockpredictor;

import java.util.*;

/**
 * Prediction models for stock prices.
 * Implements:
 *   1. Simple Moving Average (SMA)
 *   2. Exponential Moving Average (EMA)
 *   3. Linear Regression (OLS on closing prices)
 */
public class Predictor {

    // -----------------------------------------------------------------------
    // Simple Moving Average
    // -----------------------------------------------------------------------

    /**
     * Returns SMA values for each data point (NaN for the first window-1 points).
     */
    public double[] sma(List<StockData> data, int window) {
        double[] closes = closes(data);
        double[] result = new double[closes.length];
        Arrays.fill(result, Double.NaN);

        double sum = 0;
        for (int i = 0; i < closes.length; i++) {
            sum += closes[i];
            if (i >= window) sum -= closes[i - window];
            if (i >= window - 1) result[i] = sum / window;
        }
        return result;
    }

    /**
     * Predicts next {@code horizon} SMA values by extending with predicted points.
     */
    public double[] smaForecast(List<StockData> data, int window, int horizon) {
        double[] closes = closes(data);
        List<Double> extended = new ArrayList<>();
        for (double c : closes) extended.add(c);

        // Last SMA value used as constant forecast
        double lastSma = 0;
        int count = 0;
        for (int i = closes.length - window; i < closes.length; i++) {
            lastSma += closes[i];
            count++;
        }
        lastSma /= count;

        double[] forecast = new double[horizon];
        for (int i = 0; i < horizon; i++) {
            forecast[i] = round(lastSma);
            extended.add(lastSma);
        }
        return forecast;
    }

    // -----------------------------------------------------------------------
    // Exponential Moving Average
    // -----------------------------------------------------------------------

    public double[] ema(List<StockData> data, int period) {
        double[] closes = closes(data);
        double[] result = new double[closes.length];
        double k = 2.0 / (period + 1);

        result[0] = closes[0];
        for (int i = 1; i < closes.length; i++) {
            result[i] = closes[i] * k + result[i - 1] * (1 - k);
        }
        return result;
    }

    public double[] emaForecast(List<StockData> data, int period, int horizon) {
        double[] ema = ema(data, period);
        double lastEma = ema[ema.length - 1];
        double[] closes = closes(data);
        double lastClose = closes[closes.length - 1];
        double k = 2.0 / (period + 1);

        double[] forecast = new double[horizon];
        double prev = lastEma;
        // EMA converges: each step the predicted value feeds back
        for (int i = 0; i < horizon; i++) {
            double next = prev * k + prev * (1 - k); // predicted == prev (stable)
            forecast[i] = round(prev);
            prev = next;
        }
        return forecast;
    }

    // -----------------------------------------------------------------------
    // Linear Regression
    // -----------------------------------------------------------------------

    /**
     * Fits OLS on (index, close) and returns fitted values.
     */
    public double[] linearFit(List<StockData> data) {
        double[] closes = closes(data);
        int n = closes.length;
        double sumX = 0, sumY = 0, sumXY = 0, sumX2 = 0;
        for (int i = 0; i < n; i++) {
            sumX  += i;
            sumY  += closes[i];
            sumXY += (double) i * closes[i];
            sumX2 += (double) i * i;
        }
        double denom = n * sumX2 - sumX * sumX;
        double slope     = (n * sumXY - sumX * sumY) / denom;
        double intercept = (sumY - slope * sumX) / n;

        double[] fitted = new double[n];
        for (int i = 0; i < n; i++) fitted[i] = round(slope * i + intercept);
        return fitted;
    }

    /**
     * Projects linear regression {@code horizon} days into the future.
     */
    public double[] linearForecast(List<StockData> data, int horizon) {
        double[] closes = closes(data);
        int n = closes.length;
        double sumX = 0, sumY = 0, sumXY = 0, sumX2 = 0;
        for (int i = 0; i < n; i++) {
            sumX  += i;
            sumY  += closes[i];
            sumXY += (double) i * closes[i];
            sumX2 += (double) i * i;
        }
        double denom     = n * sumX2 - sumX * sumX;
        double slope     = (n * sumXY - sumX * sumY) / denom;
        double intercept = (sumY - slope * sumX) / n;

        double[] forecast = new double[horizon];
        for (int i = 0; i < horizon; i++) {
            forecast[i] = round(slope * (n + i) + intercept);
        }
        return forecast;
    }

    /** Calculates R² of the linear fit. */
    public double rSquared(List<StockData> data) {
        double[] closes = closes(data);
        double[] fitted = linearFit(data);
        int n = closes.length;
        double mean = Arrays.stream(closes).average().orElse(0);
        double ssTot = 0, ssRes = 0;
        for (int i = 0; i < n; i++) {
            ssTot += Math.pow(closes[i] - mean, 2);
            ssRes += Math.pow(closes[i] - fitted[i], 2);
        }
        return 1 - ssRes / ssTot;
    }

    // -----------------------------------------------------------------------
    // Summary stats
    // -----------------------------------------------------------------------

    public double mean(List<StockData> data) {
        return round(Arrays.stream(closes(data)).average().orElse(0));
    }

    public double stdDev(List<StockData> data) {
        double[] c = closes(data);
        double m = Arrays.stream(c).average().orElse(0);
        double variance = Arrays.stream(c).map(v -> Math.pow(v - m, 2)).average().orElse(0);
        return round(Math.sqrt(variance));
    }

    public double percentChange(List<StockData> data) {
        double[] c = closes(data);
        if (c.length < 2) return 0;
        return round((c[c.length - 1] - c[0]) / c[0] * 100);
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    private double[] closes(List<StockData> data) {
        return data.stream().mapToDouble(StockData::getClose).toArray();
    }

    private double round(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
