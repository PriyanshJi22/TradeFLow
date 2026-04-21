/**
 * TradeFlow — Stock Trading Simulation System
 * Frontend Application Logic
 */

// ============================================================
// STATE
// ============================================================
const state = {
    stocks: [],
    portfolio: null,
    transactions: [],
    marketSummary: null,
    marketStatus: { isOpen: false, description: "Loading..." },
    currentView: 'dashboard',
    selectedStock: null,
    sectorFilter: 'all',
    searchQuery: '',
    portfolioHistory: [],
    updateInterval: null
};

const API = '';

// ============================================================
// INITIALIZATION
// ============================================================
document.addEventListener('DOMContentLoaded', () => {
    // Hide loading screen after animation completes
    setTimeout(() => {
        document.getElementById('loading-screen').style.display = 'none';
        document.getElementById('app').classList.remove('hidden');
    }, 3000);

    setupNavigation();
    setupTradeForm();
    setupModal();
    setupFilters();
    setupSearch();

    // Initial data fetch
    fetchAllData();

    // Auto-refresh every 2 seconds
    state.updateInterval = setInterval(fetchAllData, 2000);
});

// ============================================================
// DATA FETCHING
// ============================================================
async function fetchAllData() {
    try {
        const [stocksRes, portfolioRes, summaryRes, txRes, statusRes] = await Promise.all([
            fetch(`${API}/api/stocks`),
            fetch(`${API}/api/portfolio`),
            fetch(`${API}/api/market-summary`),
            fetch(`${API}/api/transactions`),
            fetch(`${API}/api/market-status`)
        ]);

        state.stocks = await stocksRes.json();
        state.portfolio = await portfolioRes.json();
        state.marketSummary = await summaryRes.json();
        state.transactions = await txRes.json();
        state.marketStatus = await statusRes.json();

        // Track portfolio value history
        if (state.portfolio) {
            state.portfolioHistory.push(state.portfolio.totalValue);
            if (state.portfolioHistory.length > 100) state.portfolioHistory.shift();
        }

        renderCurrentView();
        renderMarketStatus();
    } catch (err) {
        console.error('Fetch error:', err);
    }
}

// ============================================================
// NAVIGATION
// ============================================================
function setupNavigation() {
    document.querySelectorAll('.nav-link').forEach(link => {
        link.addEventListener('click', () => {
            const view = link.dataset.view;
            switchView(view);
        });
    });
}

function switchView(viewName) {
    state.currentView = viewName;

    // Update nav
    document.querySelectorAll('.nav-link').forEach(l => l.classList.remove('active'));
    document.querySelector(`[data-view="${viewName}"]`).classList.add('active');

    // Update views
    document.querySelectorAll('.view').forEach(v => v.classList.remove('active'));
    const targetView = document.getElementById(`view-${viewName}`);
    targetView.classList.remove('active');
    // Trigger reflow for animation
    void targetView.offsetWidth;
    targetView.classList.add('active');

    renderCurrentView();
}

function renderCurrentView() {
    switch (state.currentView) {
        case 'dashboard': renderDashboard(); break;
        case 'market': renderMarket(); break;
        case 'portfolio': renderPortfolio(); break;
        case 'history': renderHistory(); break;
    }
}

// ============================================================
// MARKET STATUS RENDERING
// ============================================================
function renderMarketStatus() {
    const dot = document.getElementById('market-status-dot');
    const text = document.getElementById('market-status-text');
    
    if (!dot || !text || !state.marketStatus) return;

    dot.style.background = state.marketStatus.isOpen ? 'var(--emerald-500)' : 'var(--rose-500)';
    dot.style.boxShadow = state.marketStatus.isOpen ? '0 0 10px var(--emerald-500)' : '0 0 10px var(--rose-500)';
    text.textContent = state.marketStatus.description;
}

// ============================================================
// DASHBOARD RENDERING
// ============================================================
function renderDashboard() {
    if (!state.portfolio || !state.marketSummary) return;

    const p = state.portfolio;

    // Stat cards
    animateValue('portfolio-value', formatCurrency(p.totalValue));
    
    const pnlEl = document.getElementById('portfolio-pnl');
    pnlEl.textContent = `${p.profitLoss >= 0 ? '+' : ''}${formatCurrency(p.profitLoss)} (${p.profitLossPercent}%)`;
    pnlEl.style.color = p.profitLoss >= 0 ? 'var(--emerald-400)' : 'var(--rose-400)';

    animateValue('portfolio-cash', formatCurrency(p.cashBalance));
    document.getElementById('portfolio-holdings-count').textContent = `${p.holdings.length} stocks`;

    // Top gainers
    const gainersEl = document.getElementById('top-gainers-list');
    if (state.marketSummary.topGainers) {
        gainersEl.innerHTML = state.marketSummary.topGainers
            .slice(0, 5)
            .map((s, i) => createMoverItem(s, i + 1, 'gain'))
            .join('');
    }

    // Top losers
    const losersEl = document.getElementById('top-losers-list');
    if (state.marketSummary.topLosers) {
        losersEl.innerHTML = state.marketSummary.topLosers
            .slice(0, 5)
            .map((s, i) => createMoverItem(s, i + 1, 'loss'))
            .join('');
    }
}

function createMoverItem(stock, rank, type) {
    const changeClass = stock.changePercent >= 0 ? 'change-positive' : 'change-negative';
    const sign = stock.changePercent >= 0 ? '+' : '';
    const staggerClass = `stagger-${Math.min(rank, 5)}`;
    return `
        <div class="mover-item ${staggerClass}" onclick="openModal('${stock.symbol}')">
            <div class="mover-info">
                <div class="mover-rank ${type}">#${rank}</div>
                <div class="mover-details">
                    <span class="mover-symbol">${stock.symbol}</span>
                    <span class="mover-name">${stock.name}</span>
                </div>
            </div>
            <div class="mover-price-info">
                <div class="mover-price">${formatCurrency(stock.currentPrice)}</div>
                <span class="mover-change ${changeClass}">${sign}${stock.changePercent}%</span>
            </div>
        </div>
    `;
}

// ============================================================
// MARKET VIEW RENDERING
// ============================================================
let lastFilterKey = ''; // Track filter/search changes to know when to rebuild

function renderMarket() {
    if (!state.stocks || state.stocks.length === 0) return;

    let filtered = state.stocks;

    // Sector filter
    if (state.sectorFilter !== 'all') {
        filtered = filtered.filter(s => s.sector === state.sectorFilter);
    }

    // Search filter
    if (state.searchQuery) {
        const q = state.searchQuery.toLowerCase();
        filtered = filtered.filter(s =>
            s.symbol.toLowerCase().includes(q) ||
            s.name.toLowerCase().includes(q)
        );
    }

    const grid = document.getElementById('stocks-grid');
    const filterKey = state.sectorFilter + '|' + state.searchQuery + '|' + filtered.map(s => s.symbol).join(',');

    // Only rebuild the entire grid if filters/search changed or cards don't exist yet
    if (filterKey !== lastFilterKey) {
        lastFilterKey = filterKey;
        grid.innerHTML = filtered.map((stock, i) => createStockCard(stock, i)).join('');
    } else {
        // In-place update: only update the values that change (price, change%, volume, sparklines)
        filtered.forEach(stock => {
            const card = document.getElementById(`card-${stock.symbol}`);
            if (!card) return;

            const changeClass = stock.changePercent >= 0 ? 'change-positive' : 'change-negative';
            const sign = stock.changePercent >= 0 ? '+' : '';

            const priceEl = card.querySelector('.price');
            const newPrice = formatCurrency(stock.currentPrice);
            if (priceEl && priceEl.textContent !== newPrice) {
                const oldPrice = priceEl.textContent;
                priceEl.textContent = newPrice;
                // Flash green/red on price change
                card.classList.remove('price-up', 'price-down');
                void card.offsetWidth; // reflow
                card.classList.add(newPrice > oldPrice ? 'price-up' : 'price-down');
            }

            const changeEl = card.querySelector('.change');
            if (changeEl) {
                changeEl.textContent = `${sign}${stock.changePercent}%`;
                changeEl.className = `change ${changeClass}`;
            }

            const footerSpans = card.querySelectorAll('.stock-card-footer span');
            if (footerSpans[0]) footerSpans[0].textContent = `Vol: ${formatVolume(stock.volume)}`;
            if (footerSpans[1]) footerSpans[1].textContent = `H: ${formatCurrency(stock.dayHigh)} L: ${formatCurrency(stock.dayLow)}`;
        });
    }

    // Draw sparklines (lightweight canvas redraws are fine)
    filtered.forEach(stock => {
        drawSparkline(`sparkline-${stock.symbol}`, stock.priceHistory, stock.changePercent >= 0);
    });
}

function createStockCard(stock, index) {
    const changeClass = stock.changePercent >= 0 ? 'change-positive' : 'change-negative';
    const sign = stock.changePercent >= 0 ? '+' : '';
    const delay = (index % 12) * 0.05; // Cap delay to keep it fast

    return `
        <div class="stock-card" id="card-${stock.symbol}" onclick="openModal('${stock.symbol}')" style="animation-delay: ${delay}s">
            <div class="stock-card-header">
                <div>
                    <div class="stock-card-symbol">${stock.symbol}</div>
                    <div class="stock-card-name">${stock.name}</div>
                </div>
                <span class="stock-card-sector">${stock.sector}</span>
            </div>
            <div class="stock-card-price">
                <span class="price">${formatCurrency(stock.currentPrice)}</span>
                <span class="change ${changeClass}">${sign}${stock.changePercent}%</span>
            </div>
            <div class="stock-card-chart">
                <canvas class="sparkline-canvas" id="sparkline-${stock.symbol}"></canvas>
            </div>
            <div class="stock-card-footer">
                <span>Vol: ${formatVolume(stock.volume)}</span>
                <span>H: ${formatCurrency(stock.dayHigh)} L: ${formatCurrency(stock.dayLow)}</span>
            </div>
        </div>
    `;
}

function drawSparkline(canvasId, data, isPositive) {
    const canvas = document.getElementById(canvasId);
    if (!canvas || !data || data.length < 2) return;

    const ctx = canvas.getContext('2d');
    const rect = canvas.getBoundingClientRect();
    canvas.width = rect.width * 2;
    canvas.height = rect.height * 2;
    ctx.scale(2, 2);

    const w = rect.width;
    const h = rect.height;
    const padding = 4;

    const min = Math.min(...data);
    const max = Math.max(...data);
    const range = max - min || 1;

    ctx.clearRect(0, 0, w, h);

    // Gradient fill
    const gradient = ctx.createLinearGradient(0, 0, 0, h);
    if (isPositive) {
        gradient.addColorStop(0, 'rgba(16, 185, 129, 0.2)');
        gradient.addColorStop(1, 'rgba(16, 185, 129, 0)');
    } else {
        gradient.addColorStop(0, 'rgba(244, 63, 94, 0.2)');
        gradient.addColorStop(1, 'rgba(244, 63, 94, 0)');
    }

    // Draw filled area
    ctx.beginPath();
    ctx.moveTo(padding, h);

    for (let i = 0; i < data.length; i++) {
        const x = padding + (i / (data.length - 1)) * (w - padding * 2);
        const y = padding + (1 - (data[i] - min) / range) * (h - padding * 2);
        if (i === 0) ctx.lineTo(x, y);
        else ctx.lineTo(x, y);
    }

    ctx.lineTo(w - padding, h);
    ctx.closePath();
    ctx.fillStyle = gradient;
    ctx.fill();

    // Draw line
    ctx.beginPath();
    for (let i = 0; i < data.length; i++) {
        const x = padding + (i / (data.length - 1)) * (w - padding * 2);
        const y = padding + (1 - (data[i] - min) / range) * (h - padding * 2);
        if (i === 0) ctx.moveTo(x, y);
        else ctx.lineTo(x, y);
    }

    ctx.strokeStyle = isPositive ? '#10b981' : '#f43f5e';
    ctx.lineWidth = 1.5;
    ctx.stroke();

    // Draw end dot
    const lastX = w - padding;
    const lastY = padding + (1 - (data[data.length - 1] - min) / range) * (h - padding * 2);
    ctx.beginPath();
    ctx.arc(lastX, lastY, 3, 0, Math.PI * 2);
    ctx.fillStyle = isPositive ? '#10b981' : '#f43f5e';
    ctx.fill();
}

// ============================================================
// PORTFOLIO VIEW RENDERING
// ============================================================
function renderPortfolio() {
    if (!state.portfolio) return;

    const p = state.portfolio;

    // Stats
    document.getElementById('ps-total-value').textContent = formatCurrency(p.totalValue);
    document.getElementById('ps-cash').textContent = formatCurrency(p.cashBalance);

    const invested = p.totalValue - p.cashBalance;
    document.getElementById('ps-invested').textContent = formatCurrency(invested);

    const pnlEl = document.getElementById('ps-pnl');
    pnlEl.textContent = `${p.profitLoss >= 0 ? '+' : ''}${formatCurrency(p.profitLoss)}`;
    pnlEl.style.color = p.profitLoss >= 0 ? 'var(--emerald-400)' : 'var(--rose-400)';

    const pnlPctEl = document.getElementById('ps-pnl-pct');
    pnlPctEl.textContent = `${p.profitLossPercent >= 0 ? '+' : ''}${p.profitLossPercent}%`;
    pnlPctEl.style.color = p.profitLossPercent >= 0 ? 'var(--emerald-400)' : 'var(--rose-400)';

    // Portfolio chart
    drawPortfolioChart();

    // Holdings table
    const tbody = document.getElementById('holdings-tbody');
    const emptyState = document.getElementById('empty-holdings');

    if (p.holdings.length === 0) {
        tbody.innerHTML = '';
        emptyState.style.display = 'block';
        document.getElementById('holdings-table').style.display = 'none';
    } else {
        emptyState.style.display = 'none';
        document.getElementById('holdings-table').style.display = 'table';
        tbody.innerHTML = p.holdings.map(h => {
            const plClass = h.profitLoss >= 0 ? 'change-positive' : 'change-negative';
            const sign = h.profitLoss >= 0 ? '+' : '';
            return `
                <tr>
                    <td style="font-weight:700; color: var(--purple-300)">${h.symbol}</td>
                    <td>${h.quantity}</td>
                    <td>${formatCurrency(h.avgBuyPrice)}</td>
                    <td>${formatCurrency(h.currentPrice)}</td>
                    <td>${formatCurrency(h.totalValue)}</td>
                    <td><span class="${plClass}">${sign}${formatCurrency(h.profitLoss)} (${sign}${h.profitLossPercent}%)</span></td>
                    <td><button class="btn-sell-sm" onclick="quickSell('${h.symbol}', ${h.quantity})">Sell All</button></td>
                </tr>
            `;
        }).join('');
    }
}

function drawPortfolioChart() {
    const canvas = document.getElementById('portfolio-chart');
    if (!canvas || state.portfolioHistory.length < 2) return;

    const ctx = canvas.getContext('2d');
    const rect = canvas.getBoundingClientRect();
    canvas.width = rect.width * 2;
    canvas.height = 250 * 2;
    ctx.scale(2, 2);

    const w = rect.width;
    const h = 250;
    const padding = 40;
    const data = state.portfolioHistory;

    const min = Math.min(...data) * 0.999;
    const max = Math.max(...data) * 1.001;
    const range = max - min || 1;

    ctx.clearRect(0, 0, w, h);

    // Y-axis labels
    ctx.font = '10px JetBrains Mono, monospace';
    ctx.fillStyle = '#6b5e8a';
    ctx.textAlign = 'right';
    for (let i = 0; i <= 4; i++) {
        const val = min + (range * i / 4);
        const y = h - padding - (i / 4) * (h - padding * 2);
        ctx.fillText(formatCompact(val), padding - 8, y + 3);

        // Grid line
        ctx.beginPath();
        ctx.moveTo(padding, y);
        ctx.lineTo(w - padding, y);
        ctx.strokeStyle = 'rgba(139,92,246,0.06)';
        ctx.lineWidth = 1;
        ctx.stroke();
    }

    const isPositive = data[data.length - 1] >= data[0];

    // Gradient fill
    const gradient = ctx.createLinearGradient(0, padding, 0, h - padding);
    if (isPositive) {
        gradient.addColorStop(0, 'rgba(16, 185, 129, 0.15)');
        gradient.addColorStop(1, 'rgba(16, 185, 129, 0)');
    } else {
        gradient.addColorStop(0, 'rgba(244, 63, 94, 0.15)');
        gradient.addColorStop(1, 'rgba(244, 63, 94, 0)');
    }

    // Fill area
    ctx.beginPath();
    ctx.moveTo(padding, h - padding);
    for (let i = 0; i < data.length; i++) {
        const x = padding + (i / (data.length - 1)) * (w - padding * 2);
        const y = (h - padding) - ((data[i] - min) / range) * (h - padding * 2);
        ctx.lineTo(x, y);
    }
    ctx.lineTo(padding + (w - padding * 2), h - padding);
    ctx.closePath();
    ctx.fillStyle = gradient;
    ctx.fill();

    // Draw line
    ctx.beginPath();
    for (let i = 0; i < data.length; i++) {
        const x = padding + (i / (data.length - 1)) * (w - padding * 2);
        const y = (h - padding) - ((data[i] - min) / range) * (h - padding * 2);
        if (i === 0) ctx.moveTo(x, y);
        else ctx.lineTo(x, y);
    }
    ctx.strokeStyle = isPositive ? '#10b981' : '#f43f5e';
    ctx.lineWidth = 2;
    ctx.stroke();

    // Current value marker
    const lastX = padding + (w - padding * 2);
    const lastY = (h - padding) - ((data[data.length - 1] - min) / range) * (h - padding * 2);

    // Glow
    ctx.beginPath();
    ctx.arc(lastX, lastY, 8, 0, Math.PI * 2);
    ctx.fillStyle = isPositive ? 'rgba(16,185,129,0.2)' : 'rgba(244,63,94,0.2)';
    ctx.fill();

    // Dot
    ctx.beginPath();
    ctx.arc(lastX, lastY, 4, 0, Math.PI * 2);
    ctx.fillStyle = isPositive ? '#10b981' : '#f43f5e';
    ctx.fill();

    // Label
    ctx.font = 'bold 11px JetBrains Mono, monospace';
    ctx.fillStyle = isPositive ? '#34d399' : '#fb7185';
    ctx.textAlign = 'right';
    ctx.fillText(formatCurrency(data[data.length - 1]), lastX - 12, lastY - 12);
}

// ============================================================
// HISTORY VIEW RENDERING
// ============================================================
function renderHistory() {
    const tbody = document.getElementById('transactions-tbody');
    const emptyState = document.getElementById('empty-transactions');

    if (!state.transactions || state.transactions.length === 0) {
        tbody.innerHTML = '';
        emptyState.style.display = 'block';
        document.getElementById('transactions-table').style.display = 'none';
        return;
    }

    emptyState.style.display = 'none';
    document.getElementById('transactions-table').style.display = 'table';

    tbody.innerHTML = state.transactions.map(tx => {
        const isBuy = tx.type === 'BUY';
        const typeClass = isBuy ? 'change-positive' : 'change-negative';
        const typeIcon = isBuy ? '▲' : '▼';
        return `
            <tr class="tx-row-enter">
                <td style="color: var(--text-muted)">${tx.id}</td>
                <td><span class="${typeClass}">${typeIcon} ${tx.type}</span></td>
                <td style="font-weight:700; color: var(--purple-300)">${tx.symbol}</td>
                <td>${tx.quantity}</td>
                <td>${formatCurrency(tx.pricePerShare)}</td>
                <td style="font-weight:600">${formatCurrency(tx.totalAmount)}</td>
                <td style="color: var(--text-muted); font-size:0.75rem">${tx.timestamp}</td>
            </tr>
        `;
    }).join('');
}

// ============================================================
// TRADE FORM
// ============================================================
function setupTradeForm() {
    const symbolInput = document.getElementById('trade-symbol');
    const qtyInput = document.getElementById('trade-quantity');
    const suggestionsEl = document.getElementById('stock-suggestions');

    // Autocomplete suggestions
    symbolInput.addEventListener('input', () => {
        const val = symbolInput.value.toUpperCase();
        if (!val) {
            suggestionsEl.classList.remove('active');
            return;
        }

        const matches = state.stocks.filter(s =>
            s.symbol.includes(val) || s.name.toUpperCase().includes(val)
        ).slice(0, 6);

        if (matches.length > 0) {
            suggestionsEl.innerHTML = matches.map(s => `
                <div class="suggestion-item" onclick="selectSuggestion('${s.symbol}')">
                    <span class="sym">${s.symbol}</span>
                    <span class="name">${s.name} — ${formatCurrency(s.currentPrice)}</span>
                </div>
            `).join('');
            suggestionsEl.classList.add('active');
        } else {
            suggestionsEl.classList.remove('active');
        }

        updateEstimate();
    });

    qtyInput.addEventListener('input', updateEstimate);

    // Close suggestions on outside click
    document.addEventListener('click', e => {
        if (!e.target.closest('.trade-form-group')) {
            suggestionsEl.classList.remove('active');
        }
    });

    // Buy/Sell buttons
    document.getElementById('btn-buy').addEventListener('click', () => {
        executeTrade('buy');
    });

    document.getElementById('btn-sell').addEventListener('click', () => {
        executeTrade('sell');
    });
}

function selectSuggestion(symbol) {
    document.getElementById('trade-symbol').value = symbol;
    document.getElementById('stock-suggestions').classList.remove('active');
    updateEstimate();
}

function updateEstimate() {
    const symbol = document.getElementById('trade-symbol').value.toUpperCase();
    const qty = parseInt(document.getElementById('trade-quantity').value) || 0;
    const stock = state.stocks.find(s => s.symbol === symbol);

    const estimateEl = document.getElementById('trade-estimate');
    if (stock && qty > 0) {
        estimateEl.textContent = formatCurrency(stock.currentPrice * qty);
    } else {
        estimateEl.textContent = '—';
    }
}

async function executeTrade(type) {
    const symbol = document.getElementById('trade-symbol').value.trim().toUpperCase();
    const quantity = parseInt(document.getElementById('trade-quantity').value);

    if (!symbol) {
        showToast('error', 'Missing Symbol', 'Please enter a stock symbol');
        return;
    }
    if (!quantity || quantity <= 0) {
        showToast('error', 'Invalid Quantity', 'Please enter a valid quantity');
        return;
    }

    try {
        const res = await fetch(`${API}/api/${type}`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ symbol, quantity: String(quantity) })
        });
        const data = await res.json();

        if (data.success) {
            showToast('success', type === 'buy' ? '🟢 Buy Order Executed' : '🔴 Sell Order Executed', data.message);
            document.getElementById('trade-symbol').value = '';
            document.getElementById('trade-quantity').value = '1';
            document.getElementById('trade-estimate').textContent = '—';
            fetchAllData();
        } else {
            showToast('error', 'Trade Failed', data.message);
        }
    } catch (err) {
        showToast('error', 'Network Error', 'Could not execute trade. Please try again.');
    }
}

// ============================================================
// QUICK SELL FROM PORTFOLIO
// ============================================================
async function quickSell(symbol, quantity) {
    try {
        const res = await fetch(`${API}/api/sell`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ symbol, quantity: String(quantity) })
        });
        const data = await res.json();

        if (data.success) {
            showToast('success', '🔴 Position Closed', data.message);
            fetchAllData();
        } else {
            showToast('error', 'Sell Failed', data.message);
        }
    } catch (err) {
        showToast('error', 'Network Error', 'Could not execute sell order.');
    }
}

// ============================================================
// STOCK DETAIL MODAL
// ============================================================
function setupModal() {
    document.getElementById('modal-close').addEventListener('click', closeModal);
    document.getElementById('trade-modal-overlay').addEventListener('click', e => {
        if (e.target === document.getElementById('trade-modal-overlay')) closeModal();
    });

    document.getElementById('modal-buy').addEventListener('click', () => modalTrade('buy'));
    document.getElementById('modal-sell').addEventListener('click', () => modalTrade('sell'));

    document.getElementById('modal-quantity').addEventListener('input', updateModalEstimate);
}

function openModal(symbol) {
    const stock = state.stocks.find(s => s.symbol === symbol);
    if (!stock) return;

    state.selectedStock = stock;

    document.getElementById('modal-symbol').textContent = stock.symbol;
    document.getElementById('modal-title').textContent = stock.name;
    document.getElementById('modal-price').textContent = formatCurrency(stock.currentPrice);

    const changeEl = document.getElementById('modal-change');
    const sign = stock.changePercent >= 0 ? '+' : '';
    changeEl.textContent = `${sign}${stock.changePercent}%`;
    changeEl.className = `modal-change ${stock.changePercent >= 0 ? 'change-positive' : 'change-negative'}`;

    document.getElementById('modal-open').textContent = formatCurrency(stock.openPrice);
    document.getElementById('modal-high').textContent = formatCurrency(stock.dayHigh);
    document.getElementById('modal-low').textContent = formatCurrency(stock.dayLow);
    document.getElementById('modal-volume').textContent = formatVolume(stock.volume);
    document.getElementById('modal-mcap').textContent = formatMarketCap(stock.marketCap);
    document.getElementById('modal-sector').textContent = stock.sector;

    document.getElementById('modal-quantity').value = 1;
    updateModalEstimate();

    // Draw modal chart
    setTimeout(() => drawModalChart(stock), 50);

    document.getElementById('trade-modal-overlay').classList.add('active');
    document.body.style.overflow = 'hidden';
}

function closeModal() {
    document.getElementById('trade-modal-overlay').classList.remove('active');
    document.body.style.overflow = '';
    state.selectedStock = null;
}

function updateModalEstimate() {
    const qty = parseInt(document.getElementById('modal-quantity').value) || 0;
    const stock = state.selectedStock;
    const el = document.getElementById('modal-estimate');

    if (stock && qty > 0) {
        el.textContent = formatCurrency(stock.currentPrice * qty);
    } else {
        el.textContent = '—';
    }
}

async function modalTrade(type) {
    if (!state.selectedStock) return;

    const symbol = state.selectedStock.symbol;
    const quantity = parseInt(document.getElementById('modal-quantity').value);

    if (!quantity || quantity <= 0) {
        showToast('error', 'Invalid Quantity', 'Enter a valid number of shares');
        return;
    }

    try {
        const res = await fetch(`${API}/api/${type}`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ symbol, quantity: String(quantity) })
        });
        const data = await res.json();

        if (data.success) {
            showToast('success', type === 'buy' ? '🟢 Buy Executed' : '🔴 Sell Executed', data.message);
            closeModal();
            fetchAllData();
        } else {
            showToast('error', 'Trade Failed', data.message);
        }
    } catch (err) {
        showToast('error', 'Network Error', 'Trade failed. Please try again.');
    }
}

function drawModalChart(stock) {
    const canvas = document.getElementById('modal-chart');
    if (!canvas || !stock.priceHistory || stock.priceHistory.length < 2) return;

    const ctx = canvas.getContext('2d');
    const rect = canvas.getBoundingClientRect();
    canvas.width = rect.width * 2;
    canvas.height = 200 * 2;
    ctx.scale(2, 2);

    const w = rect.width;
    const h = 200;
    const p = 30;
    const data = stock.priceHistory;

    const min = Math.min(...data) * 0.999;
    const max = Math.max(...data) * 1.001;
    const range = max - min || 1;
    const isPositive = stock.changePercent >= 0;

    ctx.clearRect(0, 0, w, h);

    // Grid lines
    for (let i = 0; i <= 4; i++) {
        const y = p + (i / 4) * (h - p * 2);
        ctx.beginPath();
        ctx.moveTo(p, y);
        ctx.lineTo(w - p, y);
        ctx.strokeStyle = 'rgba(139,92,246,0.06)';
        ctx.lineWidth = 1;
        ctx.stroke();

        const val = max - (i / 4) * range;
        ctx.font = '9px JetBrains Mono, monospace';
        ctx.fillStyle = '#6b5e8a';
        ctx.textAlign = 'right';
        ctx.fillText(formatCompact(val), p - 6, y + 3);
    }

    // Gradient fill
    const gradient = ctx.createLinearGradient(0, p, 0, h - p);
    if (isPositive) {
        gradient.addColorStop(0, 'rgba(16, 185, 129, 0.2)');
        gradient.addColorStop(1, 'rgba(16, 185, 129, 0)');
    } else {
        gradient.addColorStop(0, 'rgba(244, 63, 94, 0.2)');
        gradient.addColorStop(1, 'rgba(244, 63, 94, 0)');
    }

    ctx.beginPath();
    ctx.moveTo(p, h - p);
    for (let i = 0; i < data.length; i++) {
        const x = p + (i / (data.length - 1)) * (w - p * 2);
        const y = p + (1 - (data[i] - min) / range) * (h - p * 2);
        ctx.lineTo(x, y);
    }
    ctx.lineTo(p + (w - p * 2), h - p);
    ctx.closePath();
    ctx.fillStyle = gradient;
    ctx.fill();

    // Line
    ctx.beginPath();
    for (let i = 0; i < data.length; i++) {
        const x = p + (i / (data.length - 1)) * (w - p * 2);
        const y = p + (1 - (data[i] - min) / range) * (h - p * 2);
        if (i === 0) ctx.moveTo(x, y);
        else ctx.lineTo(x, y);
    }
    ctx.strokeStyle = isPositive ? '#10b981' : '#f43f5e';
    ctx.lineWidth = 2;
    ctx.stroke();

    // End dot with glow
    const lastX = p + (w - p * 2);
    const lastY = p + (1 - (data[data.length - 1] - min) / range) * (h - p * 2);

    ctx.beginPath();
    ctx.arc(lastX, lastY, 8, 0, Math.PI * 2);
    ctx.fillStyle = isPositive ? 'rgba(16,185,129,0.2)' : 'rgba(244,63,94,0.2)';
    ctx.fill();

    ctx.beginPath();
    ctx.arc(lastX, lastY, 4, 0, Math.PI * 2);
    ctx.fillStyle = isPositive ? '#10b981' : '#f43f5e';
    ctx.fill();
}

// ============================================================
// FILTERS & SEARCH
// ============================================================
function setupFilters() {
    document.querySelectorAll('.filter-btn').forEach(btn => {
        btn.addEventListener('click', () => {
            document.querySelectorAll('.filter-btn').forEach(b => b.classList.remove('active'));
            btn.classList.add('active');
            state.sectorFilter = btn.dataset.sector;
            renderMarket();
        });
    });
}

function setupSearch() {
    document.getElementById('stock-search').addEventListener('input', e => {
        state.searchQuery = e.target.value;
        renderMarket();
    });
}

// ============================================================
// TOAST NOTIFICATIONS
// ============================================================
function showToast(type, title, message) {
    const container = document.getElementById('toast-container');
    const icons = {
        success: '✅',
        error: '❌',
        info: 'ℹ️'
    };

    const toast = document.createElement('div');
    toast.className = `toast toast-${type}`;
    toast.innerHTML = `
        <div class="toast-icon">${icons[type]}</div>
        <div class="toast-content">
            <div class="toast-title">${title}</div>
            <div class="toast-message">${message}</div>
        </div>
    `;

    container.appendChild(toast);

    // Auto-remove after 4 seconds
    setTimeout(() => {
        toast.classList.add('exiting');
        setTimeout(() => toast.remove(), 300);
    }, 4000);
}

// ============================================================
// FORMATTING UTILITIES
// ============================================================
function formatCurrency(value) {
    return '₹' + Number(value).toLocaleString('en-IN', {
        minimumFractionDigits: 2,
        maximumFractionDigits: 2
    });
}

function formatVolume(vol) {
    if (vol >= 1e7) return (vol / 1e7).toFixed(1) + 'Cr';
    if (vol >= 1e5) return (vol / 1e5).toFixed(1) + 'L';
    if (vol >= 1e3) return (vol / 1e3).toFixed(1) + 'K';
    return String(vol);
}

function formatMarketCap(cap) {
    if (cap >= 1e12) return '₹' + (cap / 1e7).toFixed(0) + ' Cr';
    if (cap >= 1e9) return '₹' + (cap / 1e7).toFixed(2) + ' Cr';
    if (cap >= 1e6) return '₹' + (cap / 1e5).toFixed(2) + ' L';
    return '₹' + Number(cap).toLocaleString('en-IN');
}

function formatCompact(val) {
    if (val >= 10000) return '₹' + (val / 1000).toFixed(1) + 'K';
    if (val >= 1000) return '₹' + (val / 1000).toFixed(2) + 'K';
    return '₹' + val.toFixed(2);
}

function animateValue(elementId, newValue) {
    const el = document.getElementById(elementId);
    if (el.textContent !== newValue) {
        el.textContent = newValue;
        el.classList.add('ticker-update');
        setTimeout(() => el.classList.remove('ticker-update'), 300);
    }
}
