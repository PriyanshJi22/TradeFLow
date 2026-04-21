package com.trading.server;

import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpExchange;
import com.trading.service.TradingService;

import java.io.*;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;

/**
 * Lightweight embedded HTTP server for the Stock Trading Simulation System.
 * Serves both static files (frontend) and REST API endpoints.
 */
public class TradingServer {
    private final HttpServer server;
    private final TradingService tradingService;
    private final String staticDir;
    private static final int PORT = 8080;

    // MIME types for static file serving
    private static final Map<String, String> MIME_TYPES = new HashMap<>();
    static {
        MIME_TYPES.put(".html", "text/html");
        MIME_TYPES.put(".css", "text/css");
        MIME_TYPES.put(".js", "application/javascript");
        MIME_TYPES.put(".json", "application/json");
        MIME_TYPES.put(".png", "image/png");
        MIME_TYPES.put(".jpg", "image/jpeg");
        MIME_TYPES.put(".svg", "image/svg+xml");
        MIME_TYPES.put(".ico", "image/x-icon");
        MIME_TYPES.put(".woff2", "font/woff2");
    }

    public TradingServer(String staticDir) throws IOException {
        this.staticDir = staticDir;
        this.tradingService = new TradingService();
        this.server = HttpServer.create(new InetSocketAddress(PORT), 0);

        // API Routes
        server.createContext("/api/stocks", this::handleStocks);
        server.createContext("/api/stock/", this::handleSingleStock);
        server.createContext("/api/portfolio", this::handlePortfolio);
        server.createContext("/api/buy", this::handleBuy);
        server.createContext("/api/sell", this::handleSell);
        server.createContext("/api/transactions", this::handleTransactions);
        server.createContext("/api/market-summary", this::handleMarketSummary);
        server.createContext("/api/market-status", this::handleMarketStatus);

        // Static file serving (catch-all)
        server.createContext("/", this::handleStaticFiles);
    }

    public void start() {
        server.start();
        System.out.println("╔══════════════════════════════════════════════════╗");
        System.out.println("║   🚀 Stock Trading Simulation System Started    ║");
        System.out.println("║                                                  ║");
        System.out.println("║   Server: http://localhost:" + PORT + "                 ║");
        System.out.println("║   API:    http://localhost:" + PORT + "/api              ║");
        System.out.println("║                                                  ║");
        System.out.println("║   Press Ctrl+C to stop the server               ║");
        System.out.println("╚══════════════════════════════════════════════════╝");
    }

    // ===== API Handlers =====

    private void handleStocks(HttpExchange exchange) throws IOException {
        if (!"GET".equals(exchange.getRequestMethod())) {
            sendResponse(exchange, 405, "{\"error\":\"Method not allowed\"}");
            return;
        }
        sendJsonResponse(exchange, 200, tradingService.getAllStocks());
    }

    private void handleSingleStock(HttpExchange exchange) throws IOException {
        if (!"GET".equals(exchange.getRequestMethod())) {
            sendResponse(exchange, 405, "{\"error\":\"Method not allowed\"}");
            return;
        }
        String path = exchange.getRequestURI().getPath();
        String symbol = path.substring("/api/stock/".length());
        sendJsonResponse(exchange, 200, tradingService.getStock(symbol));
    }

    private void handlePortfolio(HttpExchange exchange) throws IOException {
        if (!"GET".equals(exchange.getRequestMethod())) {
            sendResponse(exchange, 405, "{\"error\":\"Method not allowed\"}");
            return;
        }
        sendJsonResponse(exchange, 200, tradingService.getPortfolio());
    }

    private void handleBuy(HttpExchange exchange) throws IOException {
        if (!"POST".equals(exchange.getRequestMethod())) {
            sendResponse(exchange, 405, "{\"error\":\"Method not allowed\"}");
            return;
        }
        Map<String, String> params = parseRequestBody(exchange);
        String symbol = params.getOrDefault("symbol", "");
        int quantity;
        try {
            quantity = Integer.parseInt(params.getOrDefault("quantity", "0"));
        } catch (NumberFormatException e) {
            sendJsonResponse(exchange, 400, "{\"success\":false,\"message\":\"Invalid quantity\"}");
            return;
        }
        sendJsonResponse(exchange, 200, tradingService.buyStock(symbol, quantity));
    }

    private void handleSell(HttpExchange exchange) throws IOException {
        if (!"POST".equals(exchange.getRequestMethod())) {
            sendResponse(exchange, 405, "{\"error\":\"Method not allowed\"}");
            return;
        }
        Map<String, String> params = parseRequestBody(exchange);
        String symbol = params.getOrDefault("symbol", "");
        int quantity;
        try {
            quantity = Integer.parseInt(params.getOrDefault("quantity", "0"));
        } catch (NumberFormatException e) {
            sendJsonResponse(exchange, 400, "{\"success\":false,\"message\":\"Invalid quantity\"}");
            return;
        }
        sendJsonResponse(exchange, 200, tradingService.sellStock(symbol, quantity));
    }

    private void handleTransactions(HttpExchange exchange) throws IOException {
        if (!"GET".equals(exchange.getRequestMethod())) {
            sendResponse(exchange, 405, "{\"error\":\"Method not allowed\"}");
            return;
        }
        sendJsonResponse(exchange, 200, tradingService.getTransactions());
    }

    private void handleMarketSummary(HttpExchange exchange) throws IOException {
        if (!"GET".equals(exchange.getRequestMethod())) {
            sendResponse(exchange, 405, "{\"error\":\"Method not allowed\"}");
            return;
        }
        sendJsonResponse(exchange, 200, tradingService.getMarketSummary());
    }

    private void handleMarketStatus(HttpExchange exchange) throws IOException {
        if (!"GET".equals(exchange.getRequestMethod())) {
            sendResponse(exchange, 405, "{\"error\":\"Method not allowed\"}");
            return;
        }
        sendJsonResponse(exchange, 200, tradingService.getMarketStatus());
    }

    // ===== Static File Handler =====

    private void handleStaticFiles(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        if (path.equals("/")) path = "/index.html";

        // Don't serve API routes as files
        if (path.startsWith("/api/")) return;

        Path filePath = Paths.get(staticDir, path);
        if (!Files.exists(filePath) || Files.isDirectory(filePath)) {
            // SPA fallback - serve index.html for unknown routes
            filePath = Paths.get(staticDir, "index.html");
        }

        if (!Files.exists(filePath)) {
            sendResponse(exchange, 404, "404 Not Found");
            return;
        }

        String extension = path.substring(path.lastIndexOf('.'));
        String mimeType = MIME_TYPES.getOrDefault(extension, "text/plain");

        byte[] fileBytes = Files.readAllBytes(filePath);
        exchange.getResponseHeaders().set("Content-Type", mimeType);
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.sendResponseHeaders(200, fileBytes.length);
        OutputStream os = exchange.getResponseBody();
        os.write(fileBytes);
        os.close();
    }

    // ===== Utility Methods =====

    private void sendJsonResponse(HttpExchange exchange, int statusCode, String json) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        exchange.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type");
        byte[] bytes = json.getBytes();
        exchange.sendResponseHeaders(statusCode, bytes.length);
        OutputStream os = exchange.getResponseBody();
        os.write(bytes);
        os.close();
    }

    private void sendResponse(HttpExchange exchange, int statusCode, String body) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", "text/plain");
        byte[] bytes = body.getBytes();
        exchange.sendResponseHeaders(statusCode, bytes.length);
        OutputStream os = exchange.getResponseBody();
        os.write(bytes);
        os.close();
    }

    private Map<String, String> parseRequestBody(HttpExchange exchange) throws IOException {
        Map<String, String> params = new HashMap<>();
        InputStream is = exchange.getRequestBody();
        String body = new String(is.readAllBytes());

        // Simple JSON parser for {"key":"value"} format
        body = body.trim();
        if (body.startsWith("{") && body.endsWith("}")) {
            body = body.substring(1, body.length() - 1);
            String[] pairs = body.split(",");
            for (String pair : pairs) {
                String[] kv = pair.split(":", 2);
                if (kv.length == 2) {
                    String key = kv[0].trim().replaceAll("\"", "");
                    String value = kv[1].trim().replaceAll("\"", "");
                    params.put(key, value);
                }
            }
        }
        return params;
    }

    // ===== Main Entry Point =====

    public static void main(String[] args) throws IOException {
        String staticDir = "src/main/resources/static";
        if (args.length > 0) {
            staticDir = args[0];
        }

        TradingServer server = new TradingServer(staticDir);
        server.start();

        // Shutdown hook
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("\n Shutting down server...");
            server.tradingService.shutdown();
            server.server.stop(0);
            System.out.println(" Server stopped. Goodbye! 👋");
        }));
    }
}
