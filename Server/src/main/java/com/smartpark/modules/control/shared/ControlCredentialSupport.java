package com.smartpark.modules.control.shared;

import com.smartpark.common.api.ApiException;
import com.smartpark.common.api.ErrorCode;

import java.security.SecureRandom;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Shared validation and cryptographically strong temporary credential generation
 * for Control domain features. Never hardcodes passwords or OTP secrets.
 */
public final class ControlCredentialSupport {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final String UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final String LOWER = "abcdefghijkmnopqrstuvwxyz";
    private static final String DIGITS = "23456789";
    private static final String SYMBOLS = "@#$%&*!";
    private static final String ALL = UPPER + LOWER + DIGITS + SYMBOLS;
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Pattern PHONE_PATTERN = Pattern.compile("^\\+?[0-9]{9,15}$");

    private ControlCredentialSupport() {
    }

    public static String generateTemporaryPassword() {
        char[] chars = new char[16];
        chars[0] = UPPER.charAt(SECURE_RANDOM.nextInt(UPPER.length()));
        chars[1] = LOWER.charAt(SECURE_RANDOM.nextInt(LOWER.length()));
        chars[2] = DIGITS.charAt(SECURE_RANDOM.nextInt(DIGITS.length()));
        chars[3] = SYMBOLS.charAt(SECURE_RANDOM.nextInt(SYMBOLS.length()));
        for (int i = 4; i < chars.length; i++) {
            chars[i] = ALL.charAt(SECURE_RANDOM.nextInt(ALL.length()));
        }
        for (int i = chars.length - 1; i > 0; i--) {
            int swap = SECURE_RANDOM.nextInt(i + 1);
            char tmp = chars[i];
            chars[i] = chars[swap];
            chars[swap] = tmp;
        }
        return new String(chars);
    }

    public static String generateSmartId(String prefix) {
        int randomNum = 100000 + SECURE_RANDOM.nextInt(900000);
        return prefix + randomNum;
    }

    public static String requireValidEmail(String raw, String fieldLabel) {
        if (raw == null || raw.isBlank() || !EMAIL_PATTERN.matcher(raw.trim()).matches()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, fieldLabel + " không đúng định dạng email");
        }
        return raw.trim().toLowerCase(Locale.ROOT);
    }

    public static String requireValidPhone(String raw, String fieldLabel) {
        if (raw == null || raw.isBlank()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Vui lòng nhập " + fieldLabel + " hợp lệ (9–15 chữ số)");
        }
        String normalized = raw.trim().replaceAll("[\\s.-]", "");
        if (!PHONE_PATTERN.matcher(normalized).matches()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, fieldLabel + " phải gồm 9–15 chữ số hợp lệ");
        }
        return normalized;
    }

    public static String requireValidEnum(String raw, Set<String> allowed, String fieldLabel) {
        if (raw == null || raw.isBlank()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Thiếu thông tin " + fieldLabel);
        }
        String norm = raw.trim().toUpperCase(Locale.ROOT);
        if (!allowed.contains(norm)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, fieldLabel + " không hợp lệ: " + raw);
        }
        return norm;
    }

    public static String normalizeOptionalEnum(String raw, Set<String> allowed, String fallback, String fieldLabel) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        return requireValidEnum(raw, allowed, fieldLabel);
    }
}
