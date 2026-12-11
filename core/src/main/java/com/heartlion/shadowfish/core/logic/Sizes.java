package com.heartlion.shadowfish.core.logic;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Random;

/** 钓获时的体长、体重（在均值附近随机），和卖鱼金额的取整。 */
public final class Sizes {
    private Sizes() {
    }

    /** 返回 {体长, 体重}：体长 = 均值 ×(1 ± 约 15%)，体重随体长三次方变化。 */
    public static double[] roll(double avgLength, double avgWeight, Random random) {
        double f = 1 + random.nextGaussian() * 0.15;
        f = Math.max(0.6, Math.min(1.5, f));
        double len = avgLength * f;
        double w = avgWeight * f * f * f * (1 + random.nextGaussian() * 0.05);
        return new double[]{round(len, 1), round(Math.max(0, w), 2)};
    }

    public static double round(double v, int digits) {
        return new BigDecimal(v).setScale(digits, RoundingMode.HALF_UP).doubleValue();
    }

    /**
     * 卖鱼金额：price × amount，按模式取整。mode：FLOOR（向下，默认）、ROUND（四舍五入）、CEIL、NONE（不取整）。
     */
    public static double sellAmount(double price, int amount, String mode, int digits) {
        BigDecimal v = BigDecimal.valueOf(price).multiply(BigDecimal.valueOf(amount));
        RoundingMode rm;
        if ("ROUND".equals(mode)) {
            rm = RoundingMode.HALF_UP;
        } else if ("CEIL".equals(mode)) {
            rm = RoundingMode.CEILING;
        } else if ("NONE".equals(mode)) {
            return v.doubleValue();
        } else {
            rm = RoundingMode.FLOOR;
        }
        return v.setScale(digits, rm).doubleValue();
    }

    /** 金额写成文字：整数不带小数点。 */
    public static String money(double v) {
        BigDecimal b = BigDecimal.valueOf(v).stripTrailingZeros();
        if (b.scale() < 0) {
            b = b.setScale(0);
        }
        return b.toPlainString();
    }
}
