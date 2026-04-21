package com.trading.model;

import java.util.HashMap;
import java.util.Map;

/**
 * Represents a user's portfolio containing stock holdings and cash balance.
 */
public class Portfolio {
    private String userId;
    private double cashBalance;
    private double initialBalance;
    private Map<String, Integer> holdings; // symbol -> quantity
    private Map<String, Double> avgBuyPrice; // symbol -> average buy price

    public Portfolio(String userId, double initialBalance) {
        this.userId = userId;
        this.cashBalance = initialBalance;
        this.initialBalance = initialBalance;
        this.holdings = new HashMap<>();
        this.avgBuyPrice = new HashMap<>();
    }

    /**
     * Buy shares of a stock.
     * @return true if purchase was successful
     */
    public boolean buyStock(String symbol, int quantity, double pricePerShare) {
        double totalCost = quantity * pricePerShare;
        if (totalCost > cashBalance) {
            return false;
        }

        cashBalance -= totalCost;

        int currentQty = holdings.getOrDefault(symbol, 0);
        double currentAvg = avgBuyPrice.getOrDefault(symbol, 0.0);
        double newAvg = ((currentAvg * currentQty) + totalCost) / (currentQty + quantity);

        holdings.put(symbol, currentQty + quantity);
        avgBuyPrice.put(symbol, Math.round(newAvg * 100.0) / 100.0);

        return true;
    }

    /**
     * Sell shares of a stock.
     * @return true if sale was successful
     */
    public boolean sellStock(String symbol, int quantity, double pricePerShare) {
        int currentQty = holdings.getOrDefault(symbol, 0);
        if (currentQty < quantity) {
            return false;
        }

        double totalRevenue = quantity * pricePerShare;
        cashBalance += totalRevenue;

        int newQty = currentQty - quantity;
        if (newQty == 0) {
            holdings.remove(symbol);
            avgBuyPrice.remove(symbol);
        } else {
            holdings.put(symbol, newQty);
        }

        return true;
    }

    public double getTotalValue(Map<String, Double> currentPrices) {
        double totalStockValue = 0;
        for (Map.Entry<String, Integer> entry : holdings.entrySet()) {
            Double price = currentPrices.get(entry.getKey());
            if (price != null) {
                totalStockValue += price * entry.getValue();
            }
        }
        return Math.round((cashBalance + totalStockValue) * 100.0) / 100.0;
    }

    public double getProfitLoss(Map<String, Double> currentPrices) {
        return Math.round((getTotalValue(currentPrices) - initialBalance) * 100.0) / 100.0;
    }

    public double getProfitLossPercent(Map<String, Double> currentPrices) {
        if (initialBalance == 0) return 0;
        return Math.round(((getTotalValue(currentPrices) - initialBalance) / initialBalance) * 10000.0) / 100.0;
    }

    // Getters
    public String getUserId() { return userId; }
    public double getCashBalance() { return Math.round(cashBalance * 100.0) / 100.0; }
    public double getInitialBalance() { return initialBalance; }
    public Map<String, Integer> getHoldings() { return new HashMap<>(holdings); }
    public Map<String, Double> getAvgBuyPrice() { return new HashMap<>(avgBuyPrice); }

    public String toJson(Map<String, Double> currentPrices) {
        StringBuilder sb = new StringBuilder();
        sb.append("{");
        sb.append("\"userId\":\"").append(userId).append("\",");
        sb.append("\"cashBalance\":").append(getCashBalance()).append(",");
        sb.append("\"initialBalance\":").append(initialBalance).append(",");
        sb.append("\"totalValue\":").append(getTotalValue(currentPrices)).append(",");
        sb.append("\"profitLoss\":").append(getProfitLoss(currentPrices)).append(",");
        sb.append("\"profitLossPercent\":").append(getProfitLossPercent(currentPrices)).append(",");
        sb.append("\"holdings\":[");

        int i = 0;
        for (Map.Entry<String, Integer> entry : holdings.entrySet()) {
            if (i > 0) sb.append(",");
            String sym = entry.getKey();
            int qty = entry.getValue();
            double avg = avgBuyPrice.getOrDefault(sym, 0.0);
            double current = currentPrices.getOrDefault(sym, 0.0);
            double pl = Math.round((current - avg) * qty * 100.0) / 100.0;
            double plPercent = avg > 0 ? Math.round(((current - avg) / avg) * 10000.0) / 100.0 : 0;

            sb.append("{");
            sb.append("\"symbol\":\"").append(sym).append("\",");
            sb.append("\"quantity\":").append(qty).append(",");
            sb.append("\"avgBuyPrice\":").append(avg).append(",");
            sb.append("\"currentPrice\":").append(current).append(",");
            sb.append("\"totalValue\":").append(Math.round(current * qty * 100.0) / 100.0).append(",");
            sb.append("\"profitLoss\":").append(pl).append(",");
            sb.append("\"profitLossPercent\":").append(plPercent);
            sb.append("}");
            i++;
        }

        sb.append("]}");
        return sb.toString();
    }
}
