package com.smartpark.common.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Exact integer VND monetary helper with overflow guards (SRS BE-08, BR-V3-05).
 * Wallet/electronic payments deduct exact VND; cash payments round up to lot's rounding step.
 */
public final class MoneyVnd {

    private MoneyVnd() {
    }

    public static long requireNonNegative(long amountVnd, String fieldName) {
        if (amountVnd < 0) {
            throw new IllegalArgumentException(fieldName + " must be >= 0");
        }
        return amountVnd;
    }

    public static long addExact(long a, long b) {
        return Math.addExact(a, b);
    }

    public static long subtractExactNonNegative(long balance, long debit) {
        requireNonNegative(balance, "balance");
        requireNonNegative(debit, "debit");
        long result = Math.subtractExact(balance, debit);
        if (result < 0) {
            throw new IllegalArgumentException("Insufficient balance for debit");
        }
        return result;
    }

    /**
     * Rounds cash fee UP to the nearest positive rounding step (e.g. 1000 VND).
     * Wallet/online payments NEVER call this; they charge exact VND (SRS FR-M6-08).
     */
    public static long roundUpCash(long exactAmountVnd, int roundingStepVnd) {
        requireNonNegative(exactAmountVnd, "exactAmountVnd");
        if (roundingStepVnd <= 0) {
            throw new IllegalArgumentException("roundingStepVnd must be > 0");
        }
        if (exactAmountVnd == 0 || roundingStepVnd == 1) {
            return exactAmountVnd;
        }
        long remainder = exactAmountVnd % roundingStepVnd;
        if (remainder == 0) {
            return exactAmountVnd;
        }
        return Math.addExact(exactAmountVnd, roundingStepVnd - remainder);
    }

    /**
     * Computes percentage fee (e.g. commission) using BigDecimal, never float/double (SRS BE-08).
     */
    public static long calculatePercentageHalfUp(long grossAmountVnd, BigDecimal ratePercent) {
        requireNonNegative(grossAmountVnd, "grossAmountVnd");
        if (ratePercent == null || ratePercent.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("ratePercent must be >= 0");
        }
        return BigDecimal.valueOf(grossAmountVnd)
                .multiply(ratePercent)
                .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP)
                .longValueExact();
    }
}
