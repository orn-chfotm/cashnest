package com.cashnest.support;

import jakarta.servlet.http.HttpServletResponse;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** A parsed Set-Cookie response header. Attribute names are lower-cased; flag attributes have an empty value. */
public record SetCookie(String name, String value, Map<String, String> attributes) {

    public static List<SetCookie> all(HttpServletResponse response) {
        List<SetCookie> cookies = new ArrayList<>();
        for (String header : response.getHeaders("Set-Cookie")) {
            cookies.add(parse(header));
        }
        return cookies;
    }

    public static Optional<SetCookie> find(HttpServletResponse response, String name) {
        return all(response).stream().filter(cookie -> cookie.name().equals(name)).findFirst();
    }

    public static SetCookie parse(String header) {
        String[] parts = header.split(";");
        int eq = parts[0].indexOf('=');
        String name = parts[0].substring(0, eq).trim();
        String value = parts[0].substring(eq + 1).trim();
        Map<String, String> attributes = new LinkedHashMap<>();
        for (int i = 1; i < parts.length; i++) {
            String part = parts[i].trim();
            int idx = part.indexOf('=');
            if (idx < 0) {
                attributes.put(part.toLowerCase(), "");
            } else {
                attributes.put(part.substring(0, idx).trim().toLowerCase(), part.substring(idx + 1).trim());
            }
        }
        return new SetCookie(name, value, attributes);
    }

    public boolean has(String attribute) {
        return attributes.containsKey(attribute.toLowerCase());
    }

    public String attribute(String attribute) {
        return attributes.get(attribute.toLowerCase());
    }
}
