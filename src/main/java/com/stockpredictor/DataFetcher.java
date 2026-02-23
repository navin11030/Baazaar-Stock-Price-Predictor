package com.stockpredictor;

import java.io.*;
import java.net.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Fetches historical stock data from Yahoo Finance (free, no API key required).
 * Falls back to generated demo data if network is unavailable.
 */
public class DataFetcher {

    private static final DateTimeFormatter YF_DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    /**
     * Fetches up to {@code days} trading days of history for the given symbol.
     * Symbol examples: RELIANCE.NS, TCS.NS, HDFCBANK.NS, INFY.NS
     */
    public List<StockData> fetch(String symbol, int days) throws IOException {
        long period2 = Instant.now().getEpochSecond();
        long period1 = Instant.now().minus(Duration.ofDays((long)(days * 1.5))).getEpochSecond();

        String urlStr = String.format(
                "https://query1.finance.yahoo.com/v7/finance/download/%s" +
                "?period1=%d&period2=%d&interval=1d&events=history",
                URLEncoder.encode(symbol, "UTF-8"), period1, period2);

        try {
            URL url = new URL(urlStr);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestProperty("User-Agent",
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36");
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(8000);

            if (conn.getResponseCode() == 200) {
                List<StockData> result = parseYahooCsv(conn.getInputStream());
                conn.disconnect();
                // Return only the requested number of days (most recent)
                if (result.size() > days) {
                    return result.subList(result.size() - days, result.size());
                }
                return result;
            }
            conn.disconnect();
        } catch (Exception e) {
            System.err.println("Network fetch failed, using demo data: " + e.getMessage());
        }

        return generateDemoData(symbol, days);
    }

    private List<StockData> parseYahooCsv(InputStream is) throws IOException {
        List<StockData> list = new ArrayList<>();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(is))) {
            String line;
            boolean header = true;
            while ((line = br.readLine()) != null) {
                if (header) { header = false; continue; }
                String[] parts = line.split(",");
                if (parts.length < 6) continue;
                try {
                    LocalDate date   = LocalDate.parse(parts[0].trim(), YF_DATE_FMT);
                    double   open    = Double.parseDouble(parts[1].trim());
                    double   high    = Double.parseDouble(parts[2].trim());
                    double   low     = Double.parseDouble(parts[3].trim());
                    double   close   = Double.parseDouble(parts[4].trim());
                    long     volume  = (long) Double.parseDouble(parts[6].trim());
                    list.add(new StockData(date, open, high, low, close, volume));
                } catch (NumberFormatException | ArrayIndexOutOfBoundsException ignored) { /* skip bad rows */ }
            }
        }
        list.sort(Comparator.comparing(StockData::getDate));
        return list;
    }

    /**
     * Generates realistic-looking demo data when network is unavailable.
     * Base price is seeded from the symbol name so each symbol looks different.
     */
    public List<StockData> generateDemoData(String symbol, int days) {
        List<StockData> list = new ArrayList<>();
        Random rng = new Random(symbol.hashCode());

        // Assign a realistic base price for well-known NSE symbols
        double base = symbolBasePrice(symbol);
        double price = base;

        LocalDate today = LocalDate.now();
        // go back 'days' trading days
        List<LocalDate> tradingDays = new ArrayList<>();
        LocalDate d = today.minusDays(days * 2L);
        while (tradingDays.size() < days) {
            DayOfWeek dow = d.getDayOfWeek();
            if (dow != DayOfWeek.SATURDAY && dow != DayOfWeek.SUNDAY) {
                tradingDays.add(d);
            }
            d = d.plusDays(1);
        }

        double trend = (rng.nextDouble() - 0.45) * 0.001; // slight upward bias

        for (LocalDate date : tradingDays) {
            double change = (rng.nextGaussian() * 0.018 + trend) * price;
            double open   = price;
            price = Math.max(price + change, base * 0.4);
            double close  = price;
            double high   = Math.max(open, close) * (1 + rng.nextDouble() * 0.012);
            double low    = Math.min(open, close) * (1 - rng.nextDouble() * 0.012);
            long   volume = (long)(rng.nextDouble() * 5_000_000 + 500_000);
            list.add(new StockData(date, round(open), round(high), round(low), round(close), volume));
        }
        return list;
    }

    private double symbolBasePrice(String symbol) {
        String s = symbol.toUpperCase();
        if (s.contains("RELIANCE"))   return 2800;
        if (s.contains("TCS"))        return 3600;
        if (s.contains("HDFCBANK"))   return 1600;
        if (s.contains("INFY"))       return 1700;
        if (s.contains("WIPRO"))      return 480;
        if (s.contains("ICICIBANK"))  return 1050;
        if (s.contains("SBIN"))       return 750;
        if (s.contains("BAJFINANCE")) return 7000;
        if (s.contains("HINDUNILVR")) return 2500;
        if (s.contains("KOTAKBANK"))  return 1800;
        if (s.contains("MARUTI"))     return 10500;
        if (s.contains("AXISBANK"))   return 1100;
        if (s.contains("SUNPHARMA"))  return 1600;
        if (s.contains("TATAMOTORS")) return 900;
        if (s.contains("ULTRACEMCO")) return 9800;
        // fallback: hash-based
        int hash = Math.abs(symbol.hashCode() % 10000);
        return 500 + hash;
    }

    private double round(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
