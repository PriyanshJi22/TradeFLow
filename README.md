# TradeFlow

A lightweight stock trading simulation built with Java.

TradeFlow provides:
- A Java backend server (`com.sun.net.httpserver.HttpServer`)
- REST-style APIs for stocks, portfolio, and transactions
- A static frontend served by the same backend

## Tech Stack

- Java (standard library HTTP server)
- HTML, CSS, JavaScript

## Project Structure

```text
src/
  main/
    java/com/trading/
      model/
      service/
      server/TradingServer.java
    resources/static/
      index.html
      css/style.css
      js/app.js
```

## Run Locally

From project root:

```bash
mkdir -p out
javac -d out $(find src/main/java -name "*.java")
java -cp out com.trading.server.TradingServer
```

Then open:
- http://localhost:8080

## API Endpoints

- `GET /api/stocks`
- `GET /api/stock/{symbol}`
- `GET /api/portfolio`
- `POST /api/buy`
- `POST /api/sell`
- `GET /api/transactions`
- `GET /api/market-summary`
- `GET /api/market-status`

## Git Commands

Commit and push changes:

```bash
git add .
git commit -m "Add README"
git push origin main
```
