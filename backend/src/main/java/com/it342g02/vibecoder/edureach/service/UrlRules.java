package com.it342g02.vibecoder.edureach.service;

import com.it342g02.vibecoder.edureach.exception.InvalidInputException;
import java.net.URI;
import java.net.URISyntaxException;

/**
 * Links that are shown to other users (lesson media, live session links) must be plain web addresses.
 * This blocks "javascript:" and "data:" links, which would run code in a learner's browser.
 */
public final class UrlRules {

    private static final int MAX_LENGTH = 1000;

    private UrlRules() {
    }

    /** Returns the trimmed link, null for a blank value, or throws if it is not an http(s) address. */
    public static String webUrl(String value, String fieldLabel) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String url = value.trim();
        if (url.length() > MAX_LENGTH) {
            throw new InvalidInputException(fieldLabel + " is too long (max " + MAX_LENGTH + " characters).");
        }
        try {
            URI uri = new URI(url);
            String scheme = uri.getScheme();
            if (scheme == null || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))
                    || uri.getHost() == null || uri.getHost().isBlank()) {
                throw new InvalidInputException(fieldLabel + " must be a web link starting with http:// or https://.");
            }
        } catch (URISyntaxException ex) {
            throw new InvalidInputException(fieldLabel + " is not a valid web link.");
        }
        return url;
    }
}
