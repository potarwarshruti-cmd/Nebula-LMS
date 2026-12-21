package com.lms.security.util;

import java.util.Locale;

public final class SecurityUtils {

    private SecurityUtils() {
    }

    public static String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }
}
