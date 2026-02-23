package com.stockpredictor;

import com.sun.net.httpserver.*;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * Lightweight HTTP server (no external dependencies).
 * Endpoints:
 *   GET  /               → serves index.html
 *   GET  /api/stock?symbol=RELIANCE.NS&days=90&horizon=15
 *                        → returns JSON with historical + predictions
 */
public class StockPredictorServer {

    private static final int PORT = 8080;
    private static final DataFetcher fetcher   = new DataFetcher();
    private static final Predictor   predictor = new Predictor();

    public static void main(String[] args) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(PORT), 0);
        server.createContext("/api/stock", StockPredictorServer::handleStock);
        server.createContext("/", StockPredictorServer::handleStatic);
        server.setExecutor(null);
        server.start();
        System.out.println("✅  Stock Predictor running → http://localhost:" + PORT);
        System.out.println("    Try: http://localhost:" + PORT + "/api/stock?symbol=RELIANCE.NS");
    }

    // ------------------------------------------------------------------
    // /api/stock handler
    // ------------------------------------------------------------------
    private static void handleStock(HttpExchange ex) throws IOException {
        if (!"GET".equals(ex.getRequestMethod())) {
            sendResponse(ex, 405, "text/plain", "Method Not Allowed");
            return;
        }

        Map<String, String> params = queryParams(ex.getRequestURI().getQuery());
        String symbol  = params.getOrDefault("symbol",  "RELIANCE.NS").toUpperCase().trim();
        int    days    = Integer.parseInt(params.getOrDefault("days",    "90"));
        int    horizon = Integer.parseInt(params.getOrDefault("horizon", "15"));
        int    smaWin  = Integer.parseInt(params.getOrDefault("smaWin",  "20"));
        int    emaPer  = Integer.parseInt(params.getOrDefault("emaPer",  "20"));

        days    = Math.min(Math.max(days,    10), 365);
        horizon = Math.min(Math.max(horizon,  1),  60);
        smaWin  = Math.min(Math.max(smaWin,   2),  50);
        emaPer  = Math.min(Math.max(emaPer,   2),  50);

        List<StockData> data;
        boolean isDemo = false;
        try {
            data = fetcher.fetch(symbol, days);
            if (data.isEmpty()) throw new Exception("Empty result");
        } catch (Exception e) {
            data   = fetcher.generateDemoData(symbol, days);
            isDemo = true;
        }

        double[] smaVals      = predictor.sma(data, smaWin);
        double[] emaVals      = predictor.ema(data, emaPer);
        double[] linFit       = predictor.linearFit(data);
        double[] smaForecast  = predictor.smaForecast(data, smaWin, horizon);
        double[] emaForecast  = predictor.emaForecast(data, emaPer, horizon);
        double[] linForecast  = predictor.linearForecast(data, horizon);
        double   r2           = predictor.rSquared(data);
        double   mean         = predictor.mean(data);
        double   stdDev       = predictor.stdDev(data);
        double   pctChange    = predictor.percentChange(data);

        // Build JSON manually (no external libs)
        StringBuilder sb = new StringBuilder();
        sb.append("{");
        sb.append("\"symbol\":").append(jsonStr(symbol)).append(",");
        sb.append("\"isDemo\":").append(isDemo).append(",");
        sb.append("\"stats\":{");
        sb.append("\"mean\":").append(mean).append(",");
        sb.append("\"stdDev\":").append(stdDev).append(",");
        sb.append("\"pctChange\":").append(pctChange).append(",");
        sb.append("\"r2\":").append(round2(r2));
        sb.append("},");
        sb.append("\"historical\":[");
        for (int i = 0; i < data.size(); i++) {
            StockData s = data.get(i);
            if (i > 0) sb.append(",");
            sb.append("{");
            sb.append("\"date\":").append(jsonStr(s.getDate().toString())).append(",");
            sb.append("\"open\":").append(s.getOpen()).append(",");
            sb.append("\"high\":").append(s.getHigh()).append(",");
            sb.append("\"low\":").append(s.getLow()).append(",");
            sb.append("\"close\":").append(s.getClose()).append(",");
            sb.append("\"volume\":").append(s.getVolume()).append(",");
            sb.append("\"sma\":").append(Double.isNaN(smaVals[i]) ? "null" : round2(smaVals[i])).append(",");
            sb.append("\"ema\":").append(round2(emaVals[i])).append(",");
            sb.append("\"linFit\":").append(round2(linFit[i]));
            sb.append("}");
        }
        sb.append("],");

        // Future dates
        java.time.LocalDate last = data.get(data.size() - 1).getDate();
        sb.append("\"forecast\":[");
        int added = 0;
        java.time.LocalDate next = last.plusDays(1);
        for (int i = 0; added < horizon; i++) {
            java.time.DayOfWeek dow = next.getDayOfWeek();
            if (dow != java.time.DayOfWeek.SATURDAY && dow != java.time.DayOfWeek.SUNDAY) {
                if (added > 0) sb.append(",");
                sb.append("{");
                sb.append("\"date\":").append(jsonStr(next.toString())).append(",");
                sb.append("\"sma\":").append(round2(smaForecast[added])).append(",");
                sb.append("\"ema\":").append(round2(emaForecast[added])).append(",");
                sb.append("\"linear\":").append(round2(linForecast[added]));
                sb.append("}");
                added++;
            }
            next = next.plusDays(1);
        }
        sb.append("]}");

        ex.getResponseHeaders().set("Content-Type", "application/json");
        ex.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        sendResponse(ex, 200, "application/json", sb.toString());
    }

    // ------------------------------------------------------------------
    // Static file handler
    // ------------------------------------------------------------------
    private static void handleStatic(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        if (path.equals("/")) path = "/index.html";

        // Look next to the jar / working directory
        File f = new File("frontend" + path);
        if (!f.exists()) f = new File("." + path);
        if (f.exists() && f.isFile()) {
            byte[] bytes = Files.readAllBytes(f.toPath());
            String mime = path.endsWith(".html") ? "text/html"
                        : path.endsWith(".css")  ? "text/css"
                        : path.endsWith(".js")   ? "application/javascript"
                        : "application/octet-stream";
            ex.getResponseHeaders().set("Content-Type", mime);
            ex.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = ex.getResponseBody()) { os.write(bytes); }
        } else {
            sendResponse(ex, 404, "text/plain", "Not Found");
        }
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------
    private static void sendResponse(HttpExchange ex, int code, String ct, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", ct + "; charset=utf-8");
        ex.sendResponseHeaders(code, bytes.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(bytes); }
    }

    private static Map<String, String> queryParams(String query) {
        Map<String, String> map = new HashMap<>();
        if (query == null || query.isEmpty()) return map;
        for (String pair : query.split("&")) {
            String[] kv = pair.split("=", 2);
            if (kv.length == 2) {
                try { map.put(URLDecoder.decode(kv[0], "UTF-8"), URLDecoder.decode(kv[1], "UTF-8")); }
                catch (Exception ignored) {}
            }
        }
        return map;
    }

    private static String jsonStr(String s) { return "\"" + s.replace("\"", "\\\"") + "\""; }
    private static double round2(double v)  { return Math.round(v * 100.0) / 100.0; }
}
