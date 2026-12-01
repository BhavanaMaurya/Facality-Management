package com.checkats.dto.request;

public final class ValidationPatterns {

    public static final String MOBILE = "^[6-9]\\d{9}$";
    public static final String MOBILE_MESSAGE = "Mobile number must be 10 digits and start with 6-9";

    public static final String STRONG_PASSWORD = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).{8,64}$";
    public static final String STRONG_PASSWORD_MESSAGE =
            "Password must be 8-64 characters with an uppercase letter, a lowercase letter, a number and a special character";

    private ValidationPatterns() {
    }
}
