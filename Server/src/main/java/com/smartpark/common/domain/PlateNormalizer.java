package com.smartpark.common.domain;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Normalizes and validates Vietnamese license plates (SRS FR-M2-01).
 */
public final class PlateNormalizer {

    private static final Pattern NON_ALNUM = Pattern.compile("[^A-Z0-9]");
    private static final Pattern VALID_NORMALIZED = Pattern.compile("^[0-9A-Z]{5,15}$");

    private PlateNormalizer() {
    }

    public static String normalize(String rawPlate) {
        if (rawPlate == null || rawPlate.isBlank()) {
            throw new IllegalArgumentException("Biển số không được để trống");
        }
        String normalized = NON_ALNUM.matcher(rawPlate.trim().toUpperCase(Locale.ROOT)).replaceAll("");
        if (!VALID_NORMALIZED.matcher(normalized).matches()) {
            throw new IllegalArgumentException("Định dạng biển số không hợp lệ");
        }
        return normalized;
    }
}
