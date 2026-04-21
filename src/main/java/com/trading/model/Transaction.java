package com.trading.model;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Represents a buy/sell transaction in the trading system.
 */
public class Transaction {
    public enum Type { BUY, SELL }

    private String id;
    private String userId;
    private String symbol;
    private Type type;
    private int quantity;
    private double pricePerShare;
    private double totalAmount;
    private LocalDateTime timestamp;
    private static int counter = 0;

    public Transaction(String userId, String symbol, Type type, int quantity, double pricePerShare) {
        this.id = "TXN-" + (++counter);
        this.userId = userId;
        this.symbol = symbol;
        this.type = type;
        this.quantity = quantity;
        this.pricePerShare = pricePerShare;
        this.totalAmount = Math.round(quantity * pricePerShare * 100.0) / 100.0;
        this.timestamp = LocalDateTime.now();
    }

    public String toJson() {
        StringBuilder sb = new StringBuilder();
        sb.append("{");
        sb.append("\"id\":\"").append(id).append("\",");
        sb.append("\"userId\":\"").append(userId).append("\",");
        sb.append("\"symbol\":\"").append(symbol).append("\",");
        sb.append("\"type\":\"").append(type.name()).append("\",");
        sb.append("\"quantity\":").append(quantity).append(",");
        sb.append("\"pricePerShare\":").append(pricePerShare).append(",");
        sb.append("\"totalAmount\":").append(totalAmount).append(",");
        sb.append("\"timestamp\":\"").append(timestamp.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))).append("\"");
        sb.append("}");
        return sb.toString();
    }

    // Getters
    public String getId() { return id; }
    public String getUserId() { return userId; }
    public String getSymbol() { return symbol; }
    public Type getType() { return type; }
    public int getQuantity() { return quantity; }
    public double getPricePerShare() { return pricePerShare; }
    public double getTotalAmount() { return totalAmount; }
    public LocalDateTime getTimestamp() { return timestamp; }
}
