package com.trading.service;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/**
 * Utility for checking Indian Stock Market (NSE/BSE) hours.
 * Market Hours: 09:15 - 15:30 IST, Monday to Friday.
 */
public class MarketUtils {
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final LocalTime OPEN_TIME = LocalTime.of(9, 15);
    private static final LocalTime CLOSE_TIME = LocalTime.of(15, 30);

    /**
     * Checks if the market is currently open in IST.
     */
    public static boolean isMarketOpen() {
        ZonedDateTime now = ZonedDateTime.now(IST);
        
        // Check if weekend
        DayOfWeek day = now.getDayOfWeek();
        if (day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY) {
            return false;
        }

        LocalTime time = now.toLocalTime();
        return !time.isBefore(OPEN_TIME) && !time.isAfter(CLOSE_TIME);
    }

    /**
     * Returns a human-readable status message.
     */
    public static String getMarketStatusDescription() {
        if (isMarketOpen()) {
            return "Market Open";
        }
        
        ZonedDateTime now = ZonedDateTime.now(IST);
        DayOfWeek day = now.getDayOfWeek();
        LocalTime time = now.toLocalTime();

        if (day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY) {
            return "Market Closed (Weekend)";
        }
        
        if (time.isBefore(OPEN_TIME)) {
            return "Market Closed (Pre-market)";
        }
        
        return "Market Closed (Post-market)";
    }
}
