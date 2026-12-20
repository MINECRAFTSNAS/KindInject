package com.kindinject.injector.process;

import java.util.regex.Pattern;

/** Removes session secrets from launcher command lines before they are shown or logged. */
public final class Redactor {
    private Redactor() {}

    private static final Pattern SECRET_ARG = Pattern.compile(
            "(--(?:accessToken|session|clientId|xuid|uuid|password)\\s+)(\"[^\"]*\"|\\S+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern SECRET_PROP = Pattern.compile("(-D[^=\\s]*(?:token|password|secret)[^=\\s]*=)(\\S+)", Pattern.CASE_INSENSITIVE);

    public static String redact(String s) {
        if (s == null) return null;
        String r = SECRET_ARG.matcher(s).replaceAll("$1<redacted>");
        return SECRET_PROP.matcher(r).replaceAll("$1<redacted>");
    }
}
