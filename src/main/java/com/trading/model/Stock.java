package com.trading.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Represents a stock in the trading simulation system.
 * Supports real-time price updates from Yahoo Finance with tiny cosmetic jitter.
 */
public class Stock {
    private String symbol;
    private String name;
    private String sector;
    private double currentPrice;
    private double previousClose;
    private double dayHigh;
    private double dayLow;
    private double openPrice;
    private long volume;
    private double marketCap;
    private List<Double> priceHistory;
    private double volatility;
    private LocalDateTime lastUpdated;
    private boolean liveDataActive = false;
    private double liveBasePrice;
    private static final Random random = new Random();

    public Stock(String symbol, String name, String sector, double initialPrice, double volatility) {
        this.symbol = symbol;
        this.name = name;
        this.sector = sector;
        this.currentPrice = initialPrice;
        this.liveBasePrice = initialPrice;
        this.previousClose = initialPrice;
        this.dayHigh = initialPrice;
        this.dayLow = initialPrice;
        this.openPrice = initialPrice;
        this.volume = (long)(Math.random() * 10000000) + 1000000;
        this.marketCap = initialPrice * (Math.random() * 1000000000 + 100000000);
        this.volatility = volatility;
        this.priceHistory = new ArrayList<>();
        this.priceHistory.add(initialPrice);
        this.lastUpdated = LocalDateTime.now();
    }

    /**
     * Updates the stock with confirmed live data from Yahoo Finance.
     * Firmly sets the price and all market data fields.
     */
    public void updateFromLive(double livePrice, double prevClose, double high, double low, double open, long vol) {
        this.liveDataActive = true;
        this.liveBasePrice = livePrice;
        this.currentPrice = livePrice;
        if (prevClose > 0) this.previousClose = prevClose;
        if (open > 0) this.openPrice = open;
        if (high > 0) this.dayHigh = high;
        if (low > 0) this.dayLow = low;
        if (vol > 0) this.volume = vol;

        this.priceHistory.add(livePrice);
        if (priceHistory.size() > 100) priceHistory.remove(0);

        this.lastUpdated = LocalDateTime.now();
    }

    /**
     * Simple fallback: updates just the price from live data.
     */
    public void updatePrice(double newPrice) {
        this.liveDataActive = true;
        this.liveBasePrice = newPrice;
        this.previousClose = this.currentPrice;
        this.currentPrice = newPrice;

        if (newPrice > dayHigh) dayHigh = newPrice;
        if (newPrice < dayLow) dayLow = newPrice;

        this.priceHistory.add(newPrice);
        if (priceHistory.size() > 100) priceHistory.remove(0);

        this.lastUpdated = LocalDateTime.now();
    }

    /**
     * Applies a tiny cosmetic jitter for smooth UI animation.
     * If live data is active: jitter is 0.05% anchored to real price.
     * If no live data: uses full random walk simulation.
     */
    public void simulatePriceMovement() {
        if (liveDataActive) {
            // Tiny cosmetic jitter: ~0.05% max, always anchored to real live price
            double jitter = (random.nextGaussian() * 0.0005) * liveBasePrice;
            double newPrice = liveBasePrice + jitter;
            newPrice = Math.round(newPrice * 100.0) / 100.0;
            this.currentPrice = Math.max(0.01, newPrice);
            // Don't update previousClose, dayHigh, dayLow — those come from live data only
        } else {
            // Full simulation mode (fallback when no live data)
            double change = (random.nextGaussian() * volatility) * currentPrice;
            double newPrice = Math.max(0.01, currentPrice + change);
            newPrice = Math.round(newPrice * 100.0) / 100.0;

            this.previousClose = this.currentPrice;
            this.currentPrice = newPrice;

            if (newPrice > dayHigh) dayHigh = newPrice;
            if (newPrice < dayLow) dayLow = newPrice;

            this.volume += (long)(Math.random() * 100000);
            this.priceHistory.add(newPrice);
            if (priceHistory.size() > 100) priceHistory.remove(0);
        }

        this.lastUpdated = LocalDateTime.now();
    }

    public double getChangePercent() {
        if (previousClose == 0) return 0;
        return Math.round(((currentPrice - previousClose) / previousClose) * 10000.0) / 100.0;
    }

    public double getChange() {
        return Math.round((currentPrice - previousClose) * 100.0) / 100.0;
    }

    // Getters
    public String getSymbol() { return symbol; }
    public String getName() { return name; }
    public String getSector() { return sector; }
    public double getCurrentPrice() { return currentPrice; }
    public double getPreviousClose() { return previousClose; }
    public double getDayHigh() { return dayHigh; }
    public double getDayLow() { return dayLow; }
    public double getOpenPrice() { return openPrice; }
    public long getVolume() { return volume; }
    public double getMarketCap() { return marketCap; }
    public List<Double> getPriceHistory() { return new ArrayList<>(priceHistory); }
    public LocalDateTime getLastUpdated() { return lastUpdated; }
    public boolean isLiveDataActive() { return liveDataActive; }

    public String toJson() {
        StringBuilder sb = new StringBuilder();
        sb.append("{");
        sb.append("\"symbol\":\"").append(symbol).append("\",");
        sb.append("\"name\":\"").append(name).append("\",");
        sb.append("\"sector\":\"").append(sector).append("\",");
        sb.append("\"currentPrice\":").append(currentPrice).append(",");
        sb.append("\"previousClose\":").append(previousClose).append(",");
        sb.append("\"change\":").append(getChange()).append(",");
        sb.append("\"changePercent\":").append(getChangePercent()).append(",");
        sb.append("\"dayHigh\":").append(dayHigh).append(",");
        sb.append("\"dayLow\":").append(dayLow).append(",");
        sb.append("\"openPrice\":").append(openPrice).append(",");
        sb.append("\"volume\":").append(volume).append(",");
        sb.append("\"marketCap\":").append(String.format("%.0f", marketCap)).append(",");
        sb.append("\"live\":").append(liveDataActive).append(",");
        sb.append("\"priceHistory\":[");
        for (int i = 0; i < priceHistory.size(); i++) {
            sb.append(priceHistory.get(i));
            if (i < priceHistory.size() - 1) sb.append(",");
        }
        sb.append("]}");
        return sb.toString();
    }
}
