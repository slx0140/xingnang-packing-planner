package com.xingnang.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class WeightUtil {

    private WeightUtil() {
    }

    public static BigDecimal scale2(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal multiply(BigDecimal unitWeight, Integer quantity) {
        if (unitWeight == null || quantity == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return unitWeight.multiply(BigDecimal.valueOf(quantity.longValue())).setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal nvl(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
