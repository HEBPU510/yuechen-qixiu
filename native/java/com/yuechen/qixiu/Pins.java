package com.yuechen.qixiu;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 端子号识别与小工具 */
public final class Pins {
    public static final Pattern RE = Pattern.compile("T\\d+[a-zA-Z]*/\\d+");

    public static List<String> scan(String text) {
        Set<String> set = new LinkedHashSet<String>();
        if (text != null) {
            Matcher m = RE.matcher(text);
            while (m.find()) set.add(m.group());
        }
        return new ArrayList<String>(set);
    }

    /** 按插头前缀、针号自然排序 */
    public static List<String> sorted(List<String> in) {
        List<String> out = new ArrayList<String>(in);
        java.util.Collections.sort(out, new java.util.Comparator<String>() {
            public int compare(String a, String b) {
                String pa = a.substring(0, a.indexOf('/'));
                String pb = b.substring(0, b.indexOf('/'));
                if (!pa.equals(pb)) {
                    int la = pa.length(), lb = pb.length();
                    if (la != lb) return la - lb;
                    int c = pa.compareTo(pb);
                    if (c != 0) return c;
                }
                int na = Integer.parseInt(a.substring(a.indexOf('/') + 1));
                int nb = Integer.parseInt(b.substring(b.indexOf('/') + 1));
                return na - nb;
            }
        });
        return out;
    }
}
