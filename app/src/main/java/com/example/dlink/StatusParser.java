package com.example.dlink;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Extracts label/value rows from a D-Link status page. */
public final class StatusParser {

    private static final Pattern ROW = Pattern.compile(
            "<td[^>]*>\\s*([^<]{1,60}?)\\s*</td>\\s*<td[^>]*>\\s*([^<]{1,120}?)\\s*</td>",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    private StatusParser() {}

    public static List<String[]> rows(String html) {
        List<String[]> out = new ArrayList<>();
        Matcher m = ROW.matcher(html);
        while (m.find()) {
            String label = m.group(1).replace("&nbsp;", " ").trim();
            String value = m.group(2).replace("&nbsp;", " ").trim();
            if (!label.isEmpty() && !value.isEmpty()) out.add(new String[]{label, value});
        }
        return out;
    }
}
