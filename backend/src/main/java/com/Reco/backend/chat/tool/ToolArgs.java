package com.Reco.backend.chat.tool;

import java.math.BigDecimal;
import java.util.Map;

/** Safe argument extraction; models can send anything, so never cast blindly. */
public final class ToolArgs {

    private ToolArgs() {
    }

    public static String text(Map<String, Object> args, String key) {
        Object value = args.get(key);
        return value == null ? "" : String.valueOf(value).trim();
    }

    public static Long id(Map<String, Object> args, String key) {
        Object value = args.get(key);
        if (value == null) {
            return null;
        }
        try {
            long parsed = Long.parseLong(String.valueOf(value).trim());
            return parsed > 0 ? parsed : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static int quantity(Map<String, Object> args) {
        Object value = args.get("quantity");
        if (value == null) {
            return 1;
        }
        try {
            return Math.max(1, Integer.parseInt(String.valueOf(value).trim()));
        } catch (NumberFormatException e) {
            return 1;
        }
    }

    public static BigDecimal price(Map<String, Object> args, String key) {
        Object value = args.get(key);
        if (value == null) {
            return null;
        }
        try {
            return new BigDecimal(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
