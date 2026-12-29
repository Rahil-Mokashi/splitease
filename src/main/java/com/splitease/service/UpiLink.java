package com.splitease.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

/**
 * Builds the upi://pay link that opens the payer's own UPI app with the details filled in.
 * SplitEase makes no payment and is never told whether one happened.
 */
public final class UpiLink {

    private static final Pattern UPI_ID = Pattern.compile("^[A-Za-z0-9._-]{2,60}@[A-Za-z][A-Za-z0-9]{1,30}$");

    private UpiLink() { }

    public static boolean isValidId(String upiId) {
        return upiId != null && UPI_ID.matcher(upiId).matches();
    }

    /** Returns null when the payee has no usable UPI ID. */
    public static String build(String upiId, String payeeName, BigDecimal amount, String note) {
        if (!isValidId(upiId)) {
            return null;
        }
        return "upi://pay?pa=" + upiId            // only safe characters, checked above
                + "&pn=" + encode(payeeName)
                + "&am=" + amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString()
                + "&cu=INR"
                + "&tn=" + encode(note.length() > 50 ? note.substring(0, 50) : note);
    }

    /** URLEncoder writes a space as "+", which UPI apps show literally; %20 is the URI form. */
    private static String encode(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
