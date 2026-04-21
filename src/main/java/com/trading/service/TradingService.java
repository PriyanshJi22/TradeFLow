package com.trading.service;

import com.trading.model.Portfolio;
import com.trading.model.Stock;
import com.trading.model.Transaction;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Core trading service with Yahoo Finance real-time data integration.
 * Hybrid model: Live sync every 30s + tiny cosmetic jitter every 2s.
 */
public class TradingService {
    private final Map<String, Stock> stocks = new ConcurrentHashMap<>();
    private final Map<String, Portfolio> portfolios = new ConcurrentHashMap<>();
    private final List<Transaction> transactions = Collections.synchronizedList(new ArrayList<>());
    private final ScheduledExecutorService scheduler;
    private final HttpClient httpClient;

    private static final double INITIAL_BALANCE = 1000000.00;

    // Regex patterns to extract data from Yahoo Finance JSON
    private static final Pattern PRICE_PAT = Pattern.compile("\"regularMarketPrice\":\\s*([0-9.]+)");
    private static final Pattern PREV_PAT  = Pattern.compile("\"chartPreviousClose\":\\s*([0-9.]+)");
    private static final Pattern HIGH_PAT  = Pattern.compile("\"regularMarketDayHigh\":\\s*([0-9.]+)");
    private static final Pattern LOW_PAT   = Pattern.compile("\"regularMarketDayLow\":\\s*([0-9.]+)");
    private static final Pattern OPEN_PAT  = Pattern.compile("\"open\":\\s*\\[([0-9.]+)\\]");
    private static final Pattern VOL_PAT   = Pattern.compile("\"regularMarketVolume\":\\s*([0-9]+)");

    public TradingService() {
        initializeStocks();
        portfolios.put("default", new Portfolio("default", INITIAL_BALANCE));

        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();

        this.scheduler = Executors.newScheduledThreadPool(2);

        // Task 1: Tiny cosmetic jitter every 2s for smooth UI
        scheduler.scheduleAtFixedRate(this::applyMarketJitter, 2, 2, TimeUnit.SECONDS);

        // Task 2: Real-time sync from Yahoo Finance every 30 seconds
        // We sync if market is open, OR every 30 mins even if closed to keep data fresh
        scheduler.scheduleAtFixedRate(this::syncAllLivePrices, 0, 30, TimeUnit.SECONDS);
    }

    private void initializeStocks() {
        // --- IT SECTOR ---
        addStock("TCS", "Tata Consultancy Services", "IT", 3842.50);
        addStock("INFY", "Infosys Ltd.", "IT", 1485.30);
        addStock("WIPRO", "Wipro Ltd.", "IT", 452.75);
        addStock("HCLTECH", "HCL Technologies", "IT", 1352.80);
        addStock("TECHM", "Tech Mahindra", "IT", 1278.60);

        // --- BANKING & FINANCE ---
        addStock("HDFCBANK", "HDFC Bank Ltd.", "Banking", 1628.45);
        addStock("ICICIBANK", "ICICI Bank Ltd.", "Banking", 1095.20);
        addStock("SBIN", "State Bank of India", "Banking", 782.35);
        addStock("KOTAKBANK", "Kotak Mahindra Bank", "Banking", 1745.90);
        addStock("AXISBANK", "Axis Bank Ltd.", "Banking", 1082.15);
        addStock("BAJFINANCE", "Bajaj Finance", "Finance", 6850.10);
        addStock("BAJAJFINSV", "Bajaj Finserv", "Finance", 1580.40);
        addStock("SHRIRAMFIN", "Shriram Finance", "Finance", 2450.00);
        addStock("JIOFIN", "Jio Financial Services", "Finance", 355.00);
        addStock("HDFCLIFE", "HDFC Life Insurance", "Insurance", 580.30);
        addStock("SBILIFE", "SBI Life Insurance", "Insurance", 1420.70);

        // --- ENERGY & UTILITIES ---
        addStock("RELIANCE", "Reliance Industries", "Conglomerate", 2945.70);
        addStock("ONGC", "Oil & Natural Gas Corp", "Energy", 265.80);
        addStock("POWERGRID", "Power Grid Corp", "Energy", 312.45);
        addStock("NTPC", "NTPC Ltd.", "Energy", 355.20);
        addStock("BPCL", "Bharat Petroleum", "Energy", 590.15);
        addStock("COALINDIA", "Coal India Ltd.", "Energy", 445.60);

        // --- AUTO ---
        addStock("TATAMOTORS", "Tata Motors Ltd.", "Auto", 962.40);
        addStock("MARUTI", "Maruti Suzuki India", "Auto", 12450.60);
        addStock("M&M", "Mahindra & Mahindra", "Auto", 2685.30);
        addStock("BAJAJ-AUTO", "Bajaj Auto", "Auto", 8950.00);
        addStock("EICHERMOT", "Eicher Motors", "Auto", 4550.80);
        addStock("HEROMOTOCO", "Hero MotoCorp", "Auto", 4620.15);

        // --- CONSUMER & FMCG ---
        addStock("HINDUNILVR", "Hindustan Unilever", "FMCG", 2365.40);
        addStock("ITC", "ITC Ltd.", "FMCG", 438.75);
        addStock("NESTLEIND", "Nestle India Ltd.", "FMCG", 2480.90);
        addStock("TATACONSUM", "Tata Consumer Products", "FMCG", 1120.40);
        addStock("ASIANPAINT", "Asian Paints", "Consumer Goods", 2850.60);
        addStock("TITAN", "Titan Company", "Consumer Goods", 3620.10);
        addStock("MCDOWELL-N", "United Spirits Ltd.", "Consumer Goods", 1150.00);

        // --- INDUSTRIAL, METALS & MINING ---
        addStock("LT", "Larsen & Toubro", "Industrial", 3520.80);
        addStock("TATASTEEL", "Tata Steel Ltd.", "Industrial", 145.60);
        addStock("JSWSTEEL", "JSW Steel", "Industrial", 850.30);
        addStock("HINDALCO", "Hindalco Industries", "Metals", 610.20);
        addStock("ULTRACEMCO", "UltraTech Cement", "Industrial", 9850.40);
        addStock("GRASIM", "Grasim Industries", "Industrial", 2250.70);
        addStock("ADANIENT", "Adani Enterprises", "Conglomerate", 2680.50);
        addStock("ADANIPORTS", "Adani Ports & SEZ", "Infrastructure", 1320.40);

        // --- PHARMA & HEALTHCARE ---
        addStock("SUNPHARMA", "Sun Pharma Industries", "Pharma", 1542.30);
        addStock("DRREDDY", "Dr. Reddys Labs", "Pharma", 5680.25);
        addStock("CIPLA", "Cipla Ltd.", "Pharma", 1425.80);
        addStock("APOLLOHOSP", "Apollo Hospitals", "Healthcare", 6250.30);

        // --- TELECOM, AVIATION & OTHERS ---
        addStock("BHARTIARTL", "Bharti Airtel", "Telecom", 1210.85);
        addStock("INDIGO", "InterGlobe Aviation", "Aviation", 3850.00);
        addStock("BEL", "Bharat Electronics", "Electronics", 210.50);
        addStock("UPL", "UPL Ltd.", "Chemicals", 480.20);
    }

    private void addStock(String sym, String name, String sector, double basePrice) {
        stocks.put(sym, new Stock(sym, name, sector, basePrice, 0.015));
    }

    private void applyMarketJitter() {
        if (!MarketUtils.isMarketOpen()) {
            return; // No jitter when market is closed
        }
        for (Stock stock : stocks.values()) {
            stock.simulatePriceMovement();
        }
    }

    // ===== YAHOO FINANCE REAL-TIME SYNC =====

    private void syncAllLivePrices() {
        boolean isMarketOpen = MarketUtils.isMarketOpen();
        
        // Skip sync if market is closed to avoid unnecessary API calls
        // (Except maybe a force sync once an hour, but 30s is too frequent for closed market)
        if (!isMarketOpen) {
            // Optional: Print only occasionally when closed
            return;
        }

        System.out.println("[SYNC] Fetching live prices from Yahoo Finance...");
        List<CompletableFuture<Void>> futures = new ArrayList<>();
        int[] successCount = {0};

        for (String symbol : stocks.keySet()) {
            String yahooSymbol = symbol + ".NS";
            if (symbol.equals("M&M")) yahooSymbol = "M%26M.NS";

            String sym = symbol;
            String ySymbol = yahooSymbol;

            futures.add(fetchFullData(ySymbol).thenAccept(data -> {
                if (data != null && data[0] > 0) {
                    Stock s = stocks.get(sym);
                    if (s != null) {
                        s.updateFromLive(data[0], data[1], data[2], data[3], data[4], (long) data[5]);
                        successCount[0]++;
                    }
                }
            }));
        }

        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]))
                .thenRun(() -> System.out.println("[SYNC] ✅ Done — " + successCount[0] + "/" + stocks.size() + " stocks updated with live data."))
                .exceptionally(ex -> {
                    System.err.println("[SYNC] ❌ Error: " + ex.getMessage());
                    return null;
                });
    }

    private CompletableFuture<double[]> fetchFullData(String yahooSymbol) {
        String url = "https://query2.finance.yahoo.com/v8/finance/chart/" + yahooSymbol + "?interval=1d&range=1d";
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                .timeout(Duration.ofSeconds(10))
                .build();

        return httpClient.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .thenApply(response -> {
                    if (response.statusCode() == 200) {
                        return parseFullResponse(response.body());
                    }
                    return null;
                })
                .exceptionally(ex -> null);
    }

    /**
     * Parses Yahoo Finance JSON response using regex.
     * Returns: [price, previousClose, dayHigh, dayLow, open, volume]
     */
    private double[] parseFullResponse(String json) {
        double price = extract(PRICE_PAT, json);
        if (price <= 0) return null;

        double prev = extract(PREV_PAT, json);
        double high = extract(HIGH_PAT, json);
        double low  = extract(LOW_PAT, json);
        double open = extract(OPEN_PAT, json);
        double vol  = extract(VOL_PAT, json);

        return new double[]{price, prev, high, low, open, vol};
    }

    private double extract(Pattern pattern, String json) {
        Matcher m = pattern.matcher(json);
        if (m.find()) {
            try { return Double.parseDouble(m.group(1)); }
            catch (NumberFormatException e) { return -1; }
        }
        return -1;
    }

    // ===== PUBLIC API METHODS =====

    public Map<String, Double> getCurrentPrices() {
        Map<String, Double> prices = new HashMap<>();
        for (Map.Entry<String, Stock> entry : stocks.entrySet()) {
            prices.put(entry.getKey(), entry.getValue().getCurrentPrice());
        }
        return prices;
    }

    public String getAllStocks() {
        StringBuilder sb = new StringBuilder("[");
        int i = 0;
        for (Stock stock : stocks.values()) {
            if (i > 0) sb.append(",");
            sb.append(stock.toJson());
            i++;
        }
        sb.append("]");
        return sb.toString();
    }

    public String getStock(String symbol) {
        Stock stock = stocks.get(symbol.toUpperCase());
        if (stock == null) return "{\"error\":\"Stock not found\"}";
        return stock.toJson();
    }

    public String getPortfolio() {
        Portfolio portfolio = portfolios.get("default");
        return portfolio.toJson(getCurrentPrices());
    }

    public String buyStock(String symbol, int quantity) {
        symbol = symbol.toUpperCase();
        Stock stock = stocks.get(symbol);
        if (stock == null) {
            return "{\"success\":false,\"message\":\"Stock '" + symbol + "' not found\"}";
        }
        if (quantity <= 0) {
            return "{\"success\":false,\"message\":\"Quantity must be positive\"}";
        }

        Portfolio portfolio = portfolios.get("default");
        double price = stock.getCurrentPrice();
        double totalCost = price * quantity;

        if (totalCost > portfolio.getCashBalance()) {
            return "{\"success\":false,\"message\":\"Insufficient funds. Need ₹" +
                   String.format("%.2f", totalCost) + " but only have ₹" +
                   String.format("%.2f", portfolio.getCashBalance()) + "\"}";
        }

        boolean success = portfolio.buyStock(symbol, quantity, price);
        if (success) {
            Transaction txn = new Transaction("default", symbol, Transaction.Type.BUY, quantity, price);
            transactions.add(txn);
            return "{\"success\":true,\"message\":\"Bought " + quantity + " shares of " + symbol +
                   " at ₹" + String.format("%.2f", price) + " for ₹" + String.format("%.2f", totalCost) +
                   "\",\"transaction\":" + txn.toJson() + "}";
        }
        return "{\"success\":false,\"message\":\"Transaction failed\"}";
    }

    public String sellStock(String symbol, int quantity) {
        symbol = symbol.toUpperCase();
        Stock stock = stocks.get(symbol);
        if (stock == null) {
            return "{\"success\":false,\"message\":\"Stock '" + symbol + "' not found\"}";
        }
        if (quantity <= 0) {
            return "{\"success\":false,\"message\":\"Quantity must be positive\"}";
        }

        Portfolio portfolio = portfolios.get("default");
        int owned = portfolio.getHoldings().getOrDefault(symbol, 0);

        if (owned < quantity) {
            return "{\"success\":false,\"message\":\"Insufficient shares. Own " + owned + " but trying to sell " + quantity + "\"}";
        }

        double price = stock.getCurrentPrice();
        boolean success = portfolio.sellStock(symbol, quantity, price);

        if (success) {
            Transaction txn = new Transaction("default", symbol, Transaction.Type.SELL, quantity, price);
            transactions.add(txn);
            return "{\"success\":true,\"message\":\"Sold " + quantity + " shares of " + symbol +
                   " at ₹" + String.format("%.2f", price) + " for ₹" + String.format("%.2f", price * quantity) +
                   "\",\"transaction\":" + txn.toJson() + "}";
        }
        return "{\"success\":false,\"message\":\"Transaction failed\"}";
    }

    public String getTransactions() {
        StringBuilder sb = new StringBuilder("[");
        for (int i = transactions.size() - 1; i >= 0; i--) {
            if (i < transactions.size() - 1) sb.append(",");
            sb.append(transactions.get(i).toJson());
        }
        sb.append("]");
        return sb.toString();
    }

    public String getMarketSummary() {
        int gainers = 0, losers = 0, unchanged = 0;
        double totalVolume = 0;

        for (Stock stock : stocks.values()) {
            double change = stock.getChangePercent();
            if (change > 0) gainers++;
            else if (change < 0) losers++;
            else unchanged++;
            totalVolume += stock.getVolume();
        }

        StringBuilder topGainers = new StringBuilder("[");
        StringBuilder topLosers = new StringBuilder("[");

        List<Stock> sorted = new ArrayList<>(stocks.values());
        sorted.sort((a, b) -> Double.compare(b.getChangePercent(), a.getChangePercent()));

        for (int i = 0; i < Math.min(5, sorted.size()); i++) {
            if (i > 0) topGainers.append(",");
            topGainers.append(sorted.get(i).toJson());
        }
        topGainers.append("]");

        for (int i = sorted.size() - 1; i >= Math.max(0, sorted.size() - 5); i--) {
            if (i < sorted.size() - 1) topLosers.append(",");
            topLosers.append(sorted.get(i).toJson());
        }
        topLosers.append("]");

        return "{\"gainers\":" + gainers + ",\"losers\":" + losers +
               ",\"unchanged\":" + unchanged + ",\"totalVolume\":" + (long)totalVolume +
               ",\"topGainers\":" + topGainers + ",\"topLosers\":" + topLosers + "}";
    }

    public String getMarketStatus() {
        boolean isOpen = MarketUtils.isMarketOpen();
        String description = MarketUtils.getMarketStatusDescription();
        return "{\"isOpen\":" + isOpen + ",\"description\":\"" + description + "\"}";
    }

    public void shutdown() {
        scheduler.shutdown();
    }
}
