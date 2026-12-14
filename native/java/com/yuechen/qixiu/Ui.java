package com.yuechen.qixiu;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;

/** 颜色、圆角卡片、按钮、针脚标注等小工具 */
public final class Ui {
    public static final int NAVY = 0xFF0C2942;
    public static final int NAVY2 = 0xFF14415F;
    public static final int ACCENT = 0xFF1F6FB2;
    public static final int BG = 0xFFEDF1F6;
    public static final int TEXT = 0xFF16222E;
    public static final int SUB = 0xFF6B7C8C;
    public static final int LINE = 0xFFDCE6F0;
    public static final int RED = 0xFFC8102E;
    public static final int GREEN = 0xFF1B7F4B;
    public static final int CHIP_BG = 0xFFEEF6FD;
    public static final int CHIP_LINE = 0xFFD3E6F7;

    private Ui() {}

    public static int dp(Context c, float v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    public static GradientDrawable round(int fill, int radiusDp, int stroke, int strokeDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(radiusDp * 3f);
        if (strokeDp > 0) d.setStroke(strokeDp, stroke);
        return d;
    }

    public static GradientDrawable gradient(int top, int bottom) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{top, bottom});
        return d;
    }

    public static TextView label(Context c, String text, float size, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setLineSpacing(dp(c, 3), 1f);
        return t;
    }

    public static TextView chip(Context c, String text, float size) {
        TextView t = label(c, text, size, NAVY2, true);
        t.setBackground(round(CHIP_BG, 7, CHIP_LINE, 1));
        t.setPadding(dp(c, 8), dp(c, 3), dp(c, 8), dp(c, 3));
        return t;
    }

    public static TextView button(Context c, String text, int fill, int textColor, boolean stroke) {
        TextView t = label(c, text, 14f, textColor, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 10), dp(c, 12), dp(c, 10), dp(c, 12));
        if (stroke) {
            t.setBackground(round(Color.WHITE, 9, LINE, 1));
        } else {
            t.setBackground(round(fill, 9, fill, 0));
        }
        return t;
    }

    public static LinearLayout card(Context c) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(round(Color.WHITE, 14, 0, 0));
        int p = dp(c, 16);
        box.setPadding(p, p, p, p);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(c, 12);
        box.setLayoutParams(lp);
        return box;
    }

    public static LinearLayout row(Context c) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        return r;
    }

    public static LinearLayout.LayoutParams weight() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        return lp;
    }

    public static void margined(View v, Context c, int left, int top, int right, int bottom) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(c, left), dp(c, top), dp(c, right), dp(c, bottom));
        v.setLayoutParams(lp);
    }

    /** 把文本里的端子号就地标上定义名称 */
    public static CharSequence withPins(String text, Bank bank) {
        if (text == null) return "";
        SpannableStringBuilder b = new SpannableStringBuilder();
        Matcher m = Pins.RE.matcher(text);
        int last = 0;
        while (m.find()) {
            if (m.start() > last) b.append(text.substring(last, m.start()));
            String pin = m.group();
            int start = b.length();
            b.append(pin);
            b.setSpan(new StyleSpan(Typeface.BOLD), start, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            b.setSpan(new ForegroundColorSpan(NAVY2), start, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            b.setSpan(new BackgroundColorSpan(CHIP_BG), start, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            String name = bank.names.get(pin);
            if (name != null && name.length() > 0) {
                b.append(" ");
                int s2 = b.length();
                b.append(name);
                b.setSpan(new RelativeSizeSpan(0.84f), s2, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                b.setSpan(new ForegroundColorSpan(0xFF7B93A8), s2, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            last = m.end();
        }
        if (last < text.length()) b.append(text.substring(last));
        return b;
    }

    /** 答案区一行：粗体小标题 + 正文 */
    public static TextView field(Context c, String label, CharSequence body) {
        SpannableStringBuilder b = new SpannableStringBuilder();
        b.append(label);
        b.setSpan(new StyleSpan(Typeface.BOLD), 0, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        b.setSpan(new ForegroundColorSpan(NAVY), 0, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        b.append(body);
        TextView t = new TextView(c);
        t.setText(b);
        t.setTextSize(14f);
        t.setTextColor(TEXT);
        t.setLineSpacing(dp(c, 4), 1f);
        t.setPadding(0, dp(c, 5), 0, dp(c, 5));
        return t;
    }

    /** “涉及针脚”汇总：每行一个端子 + 名称 */
    public static LinearLayout pinList(Context c, List<String> pins, Bank bank) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(round(0xFFF8FBFF, 10, CHIP_LINE, 1));
        int p = dp(c, 10);
        box.setPadding(p, p, p, p);

        TextView head = label(c, "涉及针脚 · 共 " + pins.size() + " 个", 11.5f, 0xFF7F92A6, true);
        box.addView(head);

        for (String pin : pins) {
            LinearLayout row = row(c);
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rp.topMargin = dp(c, 6);
            row.setLayoutParams(rp);

            TextView code = chip(c, pin, 12f);
            row.addView(code);

            String name = bank.names.get(pin);
            TextView nm = label(c, name == null ? "未收录" : name, 12f,
                    name == null ? 0xFF9AA9B8 : 0xFF4E6A80, false);
            LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            np.leftMargin = dp(c, 8);
            nm.setLayoutParams(np);
            row.addView(nm);
            box.addView(row);
        }
        return box;
    }
}
