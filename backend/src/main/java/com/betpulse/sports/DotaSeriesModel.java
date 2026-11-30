package com.betpulse.sports;

import java.math.*;
import java.util.*;
import com.betpulse.markets.OddsEngine.Quote;

/** Elo de series completas; no confundir con Elo de mapas. */
public final class DotaSeriesModel {
    private DotaSeriesModel() {}
    public static double probability(double home, double away) {
        return 1.0 / (1.0 + Math.pow(10, (away - home) / 400));
    }
    public static double change(double home, double away, boolean won) {
        return 32 * ((won ? 1 : 0) - probability(home, away));
    }
    public static List<Quote> quotes(double home, double away, BigDecimal margin) {
        BigDecimal p = BigDecimal.valueOf(Math.clamp(probability(home, away), .08, .92)).setScale(8, RoundingMode.HALF_UP);
        return List.of(quote("HOME", p, margin), quote("AWAY", BigDecimal.ONE.subtract(p), margin));
    }
    private static Quote quote(String key, BigDecimal p, BigDecimal margin) {
        return new Quote(key, p, BigDecimal.ONE.divide(p.multiply(BigDecimal.ONE.add(margin)), 3, RoundingMode.HALF_UP).max(new BigDecimal("1.001")));
    }
}
