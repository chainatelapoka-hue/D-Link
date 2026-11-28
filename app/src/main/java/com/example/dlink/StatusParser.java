package com.example.dlink;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses the D-Link DIR-615 status.htm page.
 * Rows: <tr class=form_label_row><td class='form_label_col'>LABEL</td><td ...>VALUE</td></tr>
 * WAN table: header row of labels, then one <TR> with <b> values.
 */
public final class StatusParser {

    private static final Pattern LABEL_ROW = Pattern.compile(
            "<tr class=form_label_row>\\s*<td[^>]*>\\s*([^<]+?)\\s*</td>\\s*<td[^>]*>\\s*([^<]+?)\\s*</td>",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    private static final Pattern WAN_ROW = Pattern.compile(
            "<TR>\\s*<TD[^>]*><b>([^<]*)</b></TD>\\s*<TD[^>]*><b>([^<]*)</b></TD>\\s*"
            + "<TD[^>]*><b>([^<]*)</b></TD>\\s*<TD[^>]*><b>([^<]*)</b></TD>\\s*"
            + "<TD[^>]*><b>([^<]*)</b></TD>\\s*<TD[^>]*><b>([^<]*)</b></TD>\\s*"
            + "<TD[^>]*><b>([^<]*)</b></TD>\\s*</TR>",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    private StatusParser() {}

    public static List<String[]> rows(String html) {
        List<String[]> out = new ArrayList<>();
        Matcher m = LABEL_ROW.matcher(html);
        while (m.find()) {
            String label = clean(m.group(1));
            String value = clean(m.group(2));
            if (!label.isEmpty() && !value.isEmpty()) out.add(new String[]{label, value});
        }
        Matcher w = WAN_ROW.matcher(html);
        if (w.find()) {
            out.add(new String[]{"WAN Protocol", clean(w.group(2))});
            out.add(new String[]{"WAN IP", clean(w.group(3))});
            out.add(new String[]{"WAN Gateway", clean(w.group(4))});
            out.add(new String[]{"WAN DNS", clean(w.group(5)).replaceAll("\\s+", " ")});
            out.add(new String[]{"WAN MAC", clean(w.group(6))});
            out.add(new String[]{"WAN Status", clean(w.group(7))});
        }
        return out;
    }

    private static String clean(String s) {
        return s.replace("&nbsp;", " ").replaceAll("\\s+", " ").trim();
    }
}
