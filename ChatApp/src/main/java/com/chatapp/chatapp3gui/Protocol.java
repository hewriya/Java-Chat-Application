package com.chatapp.chatapp3gui;

import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.net.URLEncoder;

/**
 * Helpers for the text protocol.
 *
 * Every message is  COMMAND:field:field:...  and every free-text field
 * (usernames, message text, file names ...) is URL-encoded first. That way a
 * ':' , '|' or ',' typed by a user can never break the message format.
 * (The server has an identical copy of this class.)
 */
final class Protocol {
    private Protocol() {
    }

    static String enc(String s) {
        try {
            return URLEncoder.encode(s == null ? "" : s, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e); // UTF-8 always exists
        }
    }

    static String dec(String s) {
        try {
            return URLDecoder.decode(s, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Splits into exactly n fields (decoded), or returns null if there are fewer. */
    static String[] fields(String data, int n) {
        String[] raw = data.split(":", n);
        if (raw.length != n) return null;
        for (int i = 0; i < n; i++) raw[i] = dec(raw[i]);
        return raw;
    }

    /** Encodes each field and joins them with ':' (no command name). */
    static String join(Object... fields) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < fields.length; i++) {
            if (i > 0) sb.append(':');
            sb.append(enc(String.valueOf(fields[i])));
        }
        return sb.toString();
    }

    /** COMMAND:field:field... with every field encoded. */
    static String build(String command, Object... fields) {
        return fields.length == 0 ? command : command + ":" + join(fields);
    }
}
