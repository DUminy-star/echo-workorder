package com.echo.workorder.common;

import java.util.Arrays;
import java.util.List;

public final class Urgency {
    public static final String LOW = "LOW";
    public static final String NORMAL = "NORMAL";
    public static final String HIGH = "HIGH";
    public static final String CRITICAL = "CRITICAL";
    public static final List<String> ORDERED = Arrays.asList(LOW, NORMAL, HIGH, CRITICAL);

    private Urgency() {
    }

    public static boolean isValid(String value) {
        return ORDERED.contains(value);
    }

    public static int rank(String value) {
        return Math.max(0, ORDERED.indexOf(value));
    }
}
