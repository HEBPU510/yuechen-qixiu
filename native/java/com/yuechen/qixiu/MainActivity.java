package com.yuechen.qixiu;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** 玥辰汽修 · 迈腾B8L 故障检修训练（原生 Java 版） */
public class MainActivity extends Activity {

    /* ================= 数据 ================= */
    private Bank bank;
    private Bank.Q current;
    private int no = 0, answered = 0, correct = 0, errors = 0;
    private final List<String> history = new ArrayList<String>();
    private String filterModule = "全部";
    private String query = "";

    private CountDownTimer timer;
    private long leftMs = 900000L;
    private boolean timerRunning = false;

    private boolean paperMode = false;
    private final List<Bank.Q> paper = new ArrayList<Bank.Q>();
    private int paperIdx = 0;

    /* ================= 视图 ================= */
    private LinearLayout content, chipsRow, answerBox, pinBox, historyBox, questionCard, answerWrap;
    private TextView tvNo, tvModule, tvType, tvCombo, tvScore, tvSym, tvAccent, tvEmptyHint;
    private TextView tvTimer, tvErr, tvCount;
    private TextView btnReveal, btnAsk, btnPaper;
    private TextView tvStatAsked, tvStatAns, tvStatRight, tvStatRate;
    private ProgressBar timerBar;
    private EditText etSearch;

    private SharedPreferences sp;
    private static final int REQ_EXPORT = 1001, REQ_IMPORT = 1002;
    private static final int TOTAL_MS = 900000;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        sp = getSharedPreferences("yuechen", MODE_PRIVATE);
        try {
            bank = Bank.load(getAssets());
        } catch (Exception e) {
            Toast.makeText(this, "题库载入失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        no = sp.getInt("no", 0);
        answered = sp.getInt("answered", 0);
        correct = sp.getInt("correct", 0);
        String h = sp.getString("history", "");
        if (h.length() > 0) {
            for (String line : h.split("\n")) if (line.trim().length() > 0) history.add(line);
        }
        buildUi();
        renderStats();
        renderHistory();
        updateTimerText();
    }

    /* ================= 界面搭建 ================= */
    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);

        root.addView(header());

        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 13);
        content.setPadding(p, p, p, Ui.dp(this, 20));
        sv.addView(content);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        root.addView(sv, slp);

        content.addView(askCard());
        content.addView(chipsBar());
        renderChips();
        content.addView(questionCard());
        content.addView(timerCard());
        content.addView(statsCard());
        content.addView(historyCard());
        content.addView(backupCard());

        root.addView(bottomBar());
        setContentView(root);
    }

    private View header() {
        LinearLayout h = new LinearLayout(this);
        h.setOrientation(LinearLayout.VERTICAL);
        h.setBackground(Ui.gradient(Ui.NAVY, Ui.NAVY2));
        int ph = Ui.dp(this, 16);
        h.setPadding(ph, Ui.dp(this, 18), ph, Ui.dp(this, 16));

        TextView caps = Ui.label(this, "YUECHEN AUTO SERVICE · MAGOTAN B8L · MODULE B", 9.5f, 0xFF8FB6D2, true);
        caps.setLetterSpacing(0.16f);
        h.addView(caps);

        TextView title = Ui.label(this, "玥辰汽修 汽车故障检修训练", 20f, Color.WHITE, true);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tp.topMargin = Ui.dp(this, 6);
        h.addView(title, tp);

        String sub = bank.list.size() + " 题在库 · " + bank.modules().size() + " 个系统 · 单题 15 分钟 · 零权限离线";
        TextView s = Ui.label(this, sub, 11.5f, 0xFFA8C6DC, false);
        LinearLayout.LayoutParams sp2 = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        sp2.topMargin = Ui.dp(this, 5);
        h.addView(s, sp2);
        return h;
    }

    private View askCard() {
        LinearLayout card = Ui.card(this);

        LinearLayout r1 = Ui.row(this);
        btnAsk = Ui.button(this, "随机出一题", Ui.ACCENT, Color.WHITE, false);
        btnAsk.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { paperMode = false; ask(); }
        });
        btnPaper = Ui.button(this, "六题套卷", Color.WHITE, Ui.NAVY, true);
        btnPaper.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { startPaper(); }
        });
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.6f);
        lp1.rightMargin = Ui.dp(this, 8);
        r1.addView(btnAsk, lp1);
        r1.addView(btnPaper, Ui.weight());
        card.addView(r1);

        LinearLayout r2 = Ui.row(this);
        TextView btnBank = Ui.button(this, "翻题库", Color.WHITE, Ui.NAVY, true);
        btnBank.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { showBankList(); }
        });
        TextView btnReset = Ui.button(this, "重置筛选", Color.WHITE, 0xFF7A8B9B, true);
        btnReset.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                filterModule = "全部";
                query = "";
                if (etSearch != null) etSearch.setText("");
                renderChips();
                ask();
            }
        });
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp2.rightMargin = Ui.dp(this, 8);
        r2.addView(btnBank, lp2);
        r2.addView(btnReset, Ui.weight());
        LinearLayout.LayoutParams r2p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        r2p.topMargin = Ui.dp(this, 8);
        card.addView(r2, r2p);

        etSearch = new EditText(this);
        etSearch.setHint("搜端子号或名称：唤醒 / 舒适总线 / T40/26");
        etSearch.setTextSize(13f);
        etSearch.setSingleLine(true);
        etSearch.setInputType(InputType.TYPE_CLASS_TEXT);
        etSearch.setHintTextColor(0xFF9DACBA);
        etSearch.setTextColor(Ui.TEXT);
        etSearch.setBackground(Ui.round(0xFFF6F9FC, 9, Ui.LINE, 1));
        etSearch.setPadding(Ui.dp(this, 12), Ui.dp(this, 9), Ui.dp(this, 12), Ui.dp(this, 9));
        etSearch.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable e) {
                query = e.toString().trim();
                updateCount();
            }
        });
        LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ep.topMargin = Ui.dp(this, 8);
        card.addView(etSearch, ep);

        tvCount = Ui.label(this, "", 11.5f, Ui.SUB, false);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cp.topMargin = Ui.dp(this, 7);
        card.addView(tvCount, cp);
        updateCount();
        return card;
    }

    private View chipsBar() {
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        chipsRow = new LinearLayout(this);
        chipsRow.setOrientation(LinearLayout.HORIZONTAL);
        int p = Ui.dp(this, 2);
        chipsRow.setPadding(p, 0, p, 0);
        hs.addView(chipsRow);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 12);
        hs.setLayoutParams(lp);
        return hs;
    }

    private void renderChips() {
        chipsRow.removeAllViews();
        final List<String> mods = new ArrayList<String>();
        mods.add("全部");
        mods.addAll(bank.modules());
        for (int i = 0; i < mods.size(); i++) {
            final String m = mods.get(i);
            boolean on = m.equals(filterModule);
            TextView t = Ui.label(this, m, 12.5f, on ? Color.WHITE : 0xFF42586B, on);
            t.setBackground(on ? Ui.round(Ui.NAVY, 8, Ui.NAVY, 0) : Ui.round(Color.WHITE, 8, Ui.LINE, 1));
            t.setPadding(Ui.dp(this, 12), Ui.dp(this, 7), Ui.dp(this, 12), Ui.dp(this, 7));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = Ui.dp(this, 7);
            t.setLayoutParams(lp);
            t.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    filterModule = m;
                    renderChips();
                    updateCount();
                }
            });
            chipsRow.addView(t);
        }
    }

    private View questionCard() {
        questionCard = Ui.card(this);

        LinearLayout tags = Ui.row(this);
        tvNo = Ui.chip(this, "#0", 12f);
        tvModule = Ui.chip(this, "—", 12f);
        tvType = Ui.chip(this, "—", 12f);
        tvCombo = Ui.chip(this, "—", 12f);
        tvScore = Ui.label(this, "10分", 12f, 0xFF1B7F4B, true);
        tvScore.setBackground(Ui.round(0xFFEAF7F0, 7, 0xFFCBE7DA, 1));
        tvScore.setPadding(Ui.dp(this, 8), Ui.dp(this, 3), Ui.dp(this, 8), Ui.dp(this, 3));

        int gap = Ui.dp(this, 6);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cp.rightMargin = gap;
        tvNo.setLayoutParams(cp);
        tvModule.setLayoutParams(new LinearLayout.LayoutParams(cp));
        tvType.setLayoutParams(new LinearLayout.LayoutParams(cp));
        tvCombo.setLayoutParams(new LinearLayout.LayoutParams(cp));

        tags.addView(tvNo);
        tags.addView(tvModule);
        tags.addView(tvType);
        tags.addView(tvCombo);
        View spacer = new View(this);
        tags.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));
        tags.addView(tvScore);
        questionCard.addView(tags);

        tvAccent = Ui.label(this, "故障现象", 10.5f, Ui.SUB, true);
        tvAccent.setLetterSpacing(0.14f);
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ap.topMargin = Ui.dp(this, 14);
        questionCard.addView(tvAccent, ap);

        tvSym = Ui.label(this, "", 15.5f, Ui.TEXT, false);
        tvSym.setLineSpacing(Ui.dp(this, 6), 1f);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        sp.topMargin = Ui.dp(this, 6);
        questionCard.addView(tvSym, sp);

        tvEmptyHint = Ui.label(this, "点「随机出一题」开始。平台只给故障现象，故障点、首测点与机理藏在「显示答案」里。",
                13f, Ui.SUB, false);
        tvEmptyHint.setLineSpacing(Ui.dp(this, 5), 1f);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        hp.topMargin = Ui.dp(this, 8);
        questionCard.addView(tvEmptyHint, hp);

        answerWrap = new LinearLayout(this);
        answerWrap.setOrientation(LinearLayout.VERTICAL);
        answerWrap.setVisibility(View.GONE);
        questionCard.addView(answerWrap);

        answerBox = new LinearLayout(this);
        answerBox.setOrientation(LinearLayout.VERTICAL);
        answerBox.setBackground(Ui.round(0xFFFCFDFE, 12, 0xFFF0DFC8, 1));
        int ip = Ui.dp(this, 13);
        answerBox.setPadding(ip, ip, ip, ip);
        LinearLayout.LayoutParams abp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        abp.topMargin = Ui.dp(this, 12);
        answerWrap.addView(answerBox, abp);

        pinBox = new LinearLayout(this);
        pinBox.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams pbp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        pbp.topMargin = Ui.dp(this, 10);
        answerWrap.addView(pinBox, pbp);

        return questionCard;
    }

    private View timerCard() {
        LinearLayout card = Ui.card(this);

        tvTimer = Ui.label(this, "15:00", 34f, Ui.NAVY, true);
        tvTimer.setGravity(Gravity.CENTER);
        card.addView(tvTimer);

        LinearLayout bar = Ui.row(this);
        timerBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        timerBar.setMax(TOTAL_MS / 1000);
        timerBar.setProgress(TOTAL_MS / 1000);
        timerBar.setProgressTintList(ColorStateList.valueOf(Ui.ACCENT));
        timerBar.setProgressBackgroundTintList(ColorStateList.valueOf(0xFFE4EDF6));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 5));
        bar.addView(timerBar, bp);
        LinearLayout.LayoutParams barp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        barp.topMargin = Ui.dp(this, 6);
        card.addView(bar, barp);

        LinearLayout r = Ui.row(this);
        TextView b1 = Ui.button(this, "开始", Color.WHITE, Ui.NAVY, true);
        b1.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { toggleTimer(); }
        });
        TextView b2 = Ui.button(this, "暂停", Color.WHITE, Ui.NAVY, true);
        b2.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { pauseTimer(); }
        });
        TextView b3 = Ui.button(this, "重置", Color.WHITE, Ui.NAVY, true);
        b3.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { resetTimer(); }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.rightMargin = Ui.dp(this, 7);
        r.addView(b1, lp);
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp2.rightMargin = Ui.dp(this, 7);
        r.addView(b2, lp2);
        r.addView(b3, Ui.weight());
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rp.topMargin = Ui.dp(this, 10);
        card.addView(r, rp);

        tvErr = Ui.label(this, "报错机会：●●●", 12f, Ui.SUB, false);
        tvErr.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ep.topMargin = Ui.dp(this, 8);
        card.addView(tvErr, ep);
        return card;
    }

    private View statsCard() {
        LinearLayout card = Ui.card(this);
        card.addView(Ui.label(this, "统计", 13f, Ui.NAVY, true));

        LinearLayout r1 = Ui.row(this);
        LinearLayout c1 = statCell("已出题", 0);
        LinearLayout c2 = statCell("已评分", 1);
        r1.addView(c1, Ui.weight());
        r1.addView(c2, Ui.weight());
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rp.topMargin = Ui.dp(this, 8);
        card.addView(r1, rp);

        LinearLayout r2 = Ui.row(this);
        LinearLayout c3 = statCell("答对", 2);
        LinearLayout c4 = statCell("正确率", 3);
        r2.addView(c3, Ui.weight());
        r2.addView(c4, Ui.weight());
        card.addView(r2);
        return card;
    }

    private LinearLayout statCell(String name, int which) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        TextView v = Ui.label(this, "0", 20f, Ui.NAVY, true);
        TextView k = Ui.label(this, name, 11.5f, Ui.SUB, false);
        box.addView(v);
        box.addView(k);
        if (which == 0) tvStatAsked = v;
        if (which == 1) tvStatAns = v;
        if (which == 2) tvStatRight = v;
        if (which == 3) tvStatRate = v;
        return box;
    }

    private View historyCard() {
        LinearLayout card = Ui.card(this);
        card.addView(Ui.label(this, "历史记录", 13f, Ui.NAVY, true));
        historyBox = new LinearLayout(this);
        historyBox.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        hp.topMargin = Ui.dp(this, 6);
        card.addView(historyBox, hp);
        return card;
    }

    private View backupCard() {
        LinearLayout card = Ui.card(this);
        card.addView(Ui.label(this, "数据备份", 13f, Ui.NAVY, true));

        LinearLayout r = Ui.row(this);
        TextView b1 = Ui.button(this, "导出备份", Color.WHITE, Ui.NAVY, true);
        b1.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { doExport(); }
        });
        TextView b2 = Ui.button(this, "导入恢复", Color.WHITE, Ui.NAVY, true);
        b2.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { doImport(); }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.rightMargin = Ui.dp(this, 7);
        r.addView(b1, lp);
        r.addView(b2, Ui.weight());
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rp.topMargin = Ui.dp(this, 8);
        card.addView(r, rp);

        TextView note = Ui.label(this, "数据只存本机、不联网。换机或清缓存前，先「导出备份」存成 json，新机再「导入恢复」。",
                11.5f, Ui.SUB, false);
        note.setLineSpacing(Ui.dp(this, 4), 1f);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        np.topMargin = Ui.dp(this, 9);
        card.addView(note, np);
        return card;
    }

    private View bottomBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(Color.WHITE);
        bar.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));

        TextView b1 = Ui.button(this, "随机出题", Ui.NAVY, Color.WHITE, false);
        b1.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { paperMode = false; ask(); }
        });
        btnReveal = Ui.button(this, "显示答案", Color.WHITE, Ui.NAVY, true);
        btnReveal.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { toggleAnswer(); }
        });
        TextView b3 = Ui.button(this, "下一题", Color.WHITE, Ui.NAVY, true);
        b3.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { next(); }
        });
        TextView b4 = Ui.button(this, "报错 0/3", Color.WHITE, Ui.RED, true);
        b4.setTextColor(Ui.RED);
        b4.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { onError(); }
        });
        this.btnErrView = b4;

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.rightMargin = Ui.dp(this, 6);
        bar.addView(b1, lp);
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp2.rightMargin = Ui.dp(this, 6);
        bar.addView(btnReveal, lp2);
        LinearLayout.LayoutParams lp3 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp3.rightMargin = Ui.dp(this, 6);
        bar.addView(b3, lp3);
        bar.addView(b4, Ui.weight());
        return bar;
    }

    private TextView btnErrView;

    /* ================= 出题 ================= */
    private List<Bank.Q> pool() {
        List<Bank.Q> out = new ArrayList<Bank.Q>();
        String q = query.toLowerCase(Locale.CHINA);
        for (Bank.Q item : bank.list) {
            if (!"全部".equals(filterModule) && !item.module.equals(filterModule)) continue;
            if (q.length() > 0 && !matches(item, q)) continue;
            out.add(item);
        }
        return out;
    }

    private boolean matches(Bank.Q item, String q) {
        StringBuilder b = new StringBuilder();
        b.append(item.title).append(' ').append(item.setup).append(' ').append(item.answer)
                .append(' ').append(item.tip).append(' ').append(item.module).append(' ').append(item.type);
        for (String s : item.symptoms) b.append(' ').append(s);
        for (String pin : item.pins()) {
            b.append(' ').append(pin);
            String nm = bank.names.get(pin);
            if (nm != null) b.append(' ').append(nm);
        }
        return b.toString().toLowerCase(Locale.CHINA).contains(q);
    }

    private void updateCount() {
        if (tvCount == null) return;
        int n = pool().size();
        tvCount.setText("当前筛选：匹配 " + n + " 题 / 共 " + bank.list.size() + " 题");
    }

    private void ask() {
        List<Bank.Q> p = pool();
        if (p.isEmpty()) {
            Toast.makeText(this, "该条件下没有题目，换个关键词或重置筛选", Toast.LENGTH_SHORT).show();
            return;
        }
        Bank.Q pick = p.get((int) (Math.random() * p.size()));
        if (p.size() > 1 && pick == current) pick = p.get((p.indexOf(current) + 1) % p.size());
        show(pick);
    }

    private void startPaper() {
        List<Bank.Q> p = pool();
        if (p.size() < 6) {
            Toast.makeText(this, "当前筛选不足 6 题", Toast.LENGTH_SHORT).show();
            return;
        }
        paper.clear();
        List<Bank.Q> copy = new ArrayList<Bank.Q>(p);
        for (int i = 0; i < 6; i++) {
            int k = (int) (Math.random() * copy.size());
            paper.add(copy.remove(k));
        }
        paperMode = true;
        paperIdx = 0;
        show(paper.get(0));
        Toast.makeText(this, "已生成 6 题套卷，答完一题点「下一题」继续", Toast.LENGTH_SHORT).show();
    }

    private void next() {
        if (paperMode && paperIdx < paper.size() - 1) {
            paperIdx++;
            show(paper.get(paperIdx));
        } else if (paperMode) {
            Toast.makeText(this, "套卷已完成，开始新的一题", Toast.LENGTH_SHORT).show();
            paperMode = false;
            ask();
        } else {
            ask();
        }
    }

    private void show(Bank.Q q) {
        current = q;
        no++;
        errors = 0;
        updateErrText();
        tvNo.setText("#" + no);
        tvModule.setText(q.module);
        tvType.setText(q.type);
        tvCombo.setText(q.combo);
        if (paperMode) tvCombo.setText("套卷 " + (paperIdx + 1) + "/6");
        tvScore.setText("10分");
        tvScore.setTextColor(0xFF1B7F4B);
        tvScore.setBackground(Ui.round(0xFFEAF7F0, 7, 0xFFCBE7DA, 1));

        StringBuilder sb = new StringBuilder();
        for (String s : q.symptoms) sb.append("· ").append(s).append('\n');
        tvSym.setText(sb.toString().trim());
        tvEmptyHint.setVisibility(View.GONE);

        answerWrap.setVisibility(View.GONE);
        btnReveal.setText("显示答案");

        buildAnswer(q);
        resetTimer();
        renderStats();
        save();
        scrollTop();
    }

    private void buildAnswer(Bank.Q q) {
        answerBox.removeAllViews();
        answerBox.addView(Ui.field(this, "故障点：", Ui.withPins(q.title, bank)));
        answerBox.addView(Ui.field(this, "首测点：", Ui.withPins(q.first, bank)));
        answerBox.addView(Ui.field(this, "判据：", Ui.withPins(q.std, bank)));
        answerBox.addView(Ui.field(this, "设置方法：", Ui.withPins(q.setup, bank)));
        answerBox.addView(Ui.field(this, "恢复方法：", Ui.withPins(q.restore.length() > 0 ? q.restore : "恢复原状", bank)));
        answerBox.addView(Ui.field(this, "机理 / 答案：", Ui.withPins(q.answer, bank)));
        answerBox.addView(Ui.field(this, "电路依据：", Ui.withPins(q.basis, bank)));
        answerBox.addView(Ui.field(this, "易错点：", Ui.withPins(q.tip.length() > 0 ? q.tip : "—", bank)));

        judgeButtons(answerBox);

        pinBox.removeAllViews();
        List<String> pins = Pins.sorted(q.pins());
        if (!pins.isEmpty()) pinBox.addView(Ui.pinList(this, pins, bank));
    }

    private void toggleAnswer() {
        if (current == null) {
            ask();
            return;
        }
        if (answerWrap.getVisibility() == View.VISIBLE) {
            answerWrap.setVisibility(View.GONE);
            btnReveal.setText("显示答案");
        } else {
            answerWrap.setVisibility(View.VISIBLE);
            btnReveal.setText("收起答案");
        }
    }

    private void onError() {
        if (current == null) {
            Toast.makeText(this, "先出一题", Toast.LENGTH_SHORT).show();
            return;
        }
        if (errors >= 3) {
            Toast.makeText(this, "本题报错机会已用完", Toast.LENGTH_SHORT).show();
            return;
        }
        errors++;
        updateErrText();
        int score = Math.max(0, 10 - errors * 3);
        tvScore.setText(score + "分");
        tvScore.setTextColor(Ui.RED);
        tvScore.setBackground(Ui.round(0xFFFDECEF, 7, 0xFFF5C9D2, 1));
        if (errors >= 3) Toast.makeText(this, "本题 3 次报错已用完", Toast.LENGTH_SHORT).show();
    }

    private void updateErrText() {
        StringBuilder b = new StringBuilder("报错机会：");
        for (int i = 0; i < 3; i++) b.append(i < 3 - errors ? "●" : "○");
        if (tvErr != null) tvErr.setText(b.toString());
        if (btnErrView != null) btnErrView.setText("报错 " + errors + "/3");
    }

    private void judge(boolean ok) {
        if (current == null) {
            Toast.makeText(this, "先出一题", Toast.LENGTH_SHORT).show();
            return;
        }
        answered++;
        if (ok) correct++;
        String tag = paperMode ? "（套卷" + (paperIdx + 1) + "）" : "";
        history.add("#" + no + " " + shortTitle(current.title) + tag + " · " + (ok ? "正确" : "错误"));
        while (history.size() > 40) history.remove(0);
        renderStats();
        renderHistory();
        save();
        Toast.makeText(this, ok ? "记一次正确" : "记一次错误", Toast.LENGTH_SHORT).show();
    }

    private void judgeButtons(LinearLayout parent) {
        // 答案区底部提供判分按钮
        LinearLayout r = Ui.row(this);
        TextView ok = Ui.button(this, "答对", 0xFFEAF7F0, Ui.GREEN, true);
        ok.setTextColor(Ui.GREEN);
        ok.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { judge(true); toggleAnswer(); }
        });
        TextView bad = Ui.button(this, "答错", 0xFFFDECEF, Ui.RED, true);
        bad.setTextColor(Ui.RED);
        bad.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { judge(false); toggleAnswer(); }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.rightMargin = Ui.dp(this, 7);
        r.addView(ok, lp);
        r.addView(bad, Ui.weight());
        parent.addView(r);
    }

    private String shortTitle(String t) {
        return t.length() > 22 ? t.substring(0, 22) + "…" : t;
    }

    private void scrollTop() {
        View v = content;
        while (v != null && !(v instanceof ScrollView)) {
            if (!(v.getParent() instanceof View)) return;
            v = (View) v.getParent();
        }
        if (v != null) ((ScrollView) v).smoothScrollTo(0, 0);
    }

    /* ================= 计时 ================= */
    private void resetTimer() {
        pauseTimer();
        leftMs = TOTAL_MS;
        updateTimerText();
    }

    private void toggleTimer() {
        if (timerRunning) {
            pauseTimer();
        } else {
            startTimer(leftMs);
        }
    }

    private void startTimer(long from) {
        pauseTimer();
        leftMs = from;
        timerRunning = true;
        timer = new CountDownTimer(from, 200) {
            public void onTick(long ms) {
                leftMs = ms;
                updateTimerText();
            }

            public void onFinish() {
                leftMs = 0;
                timerRunning = false;
                updateTimerText();
                Toast.makeText(MainActivity.this, "15 分钟到，停表", Toast.LENGTH_LONG).show();
            }
        }.start();
    }

    private void pauseTimer() {
        if (timer != null) timer.cancel();
        timer = null;
        timerRunning = false;
    }

    private void updateTimerText() {
        long s = Math.max(0, leftMs / 1000);
        if (tvTimer != null) {
            tvTimer.setText(String.format(Locale.CHINA, "%02d:%02d", s / 60, s % 60));
            tvTimer.setTextColor(s <= 60 ? Ui.RED : Ui.NAVY);
        }
        if (timerBar != null) timerBar.setProgress((int) s);
    }

    /* ================= 统计 / 历史 ================= */
    private void renderStats() {
        if (tvStatAsked == null) return;
        tvStatAsked.setText(String.valueOf(no));
        tvStatAns.setText(String.valueOf(answered));
        tvStatRight.setText(String.valueOf(correct));
        int rate = answered == 0 ? 0 : (int) Math.round(correct * 100.0 / answered);
        tvStatRate.setText(rate + "%");
    }

    private void renderHistory() {
        if (historyBox == null) return;
        historyBox.removeAllViews();
        if (history.isEmpty()) {
            historyBox.addView(Ui.label(this, "暂无记录", 12.5f, 0xFFA8B6C4, false));
            return;
        }
        int from = Math.max(0, history.size() - 8);
        for (int i = history.size() - 1; i >= from; i--) {
            TextView t = Ui.label(this, history.get(i), 12.5f,
                    history.get(i).endsWith("正确") ? 0xFF1B7F4B : 0xFF7A5A5A, false);
            t.setPadding(0, Ui.dp(this, 3), 0, Ui.dp(this, 3));
            historyBox.addView(t);
        }
    }

    private void save() {
        StringBuilder h = new StringBuilder();
        for (String s : history) h.append(s).append('\n');
        sp.edit().putInt("no", no).putInt("answered", answered).putInt("correct", correct)
                .putString("history", h.toString()).apply();
    }

    /* ================= 备份 ================= */
    private void doExport() {
        String name = "yuechen-backup-" + new SimpleDateFormat("yyyyMMdd-HHmm", Locale.CHINA).format(new Date()) + ".json";
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/json");
        i.putExtra(Intent.EXTRA_TITLE, name);
        try {
            startActivityForResult(i, REQ_EXPORT);
        } catch (Exception e) {
            Toast.makeText(this, "此设备没有文件保存器：" + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void doImport() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        try {
            startActivityForResult(i, REQ_IMPORT);
        } catch (Exception e) {
            Toast.makeText(this, "此设备没有文件选择器：" + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (req == REQ_EXPORT) {
            try {
                OutputStream os = getContentResolver().openOutputStream(uri);
                os.write(exportJson().getBytes("UTF-8"));
                os.flush();
                os.close();
                Toast.makeText(this, "备份已保存", Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Toast.makeText(this, "保存失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        } else if (req == REQ_IMPORT) {
            try {
                InputStream in = getContentResolver().openInputStream(uri);
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                in.close();
                importJson(new String(bo.toByteArray(), "UTF-8"));
                Toast.makeText(this, "已恢复备份", Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Toast.makeText(this, "读取失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        }
    }

    private String exportJson() {
        StringBuilder b = new StringBuilder();
        b.append("{\"app\":\"玥辰汽修\",\"version\":2,\"exported\":")
                .append(Json.quote(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA).format(new Date())))
                .append(",\"no\":").append(no)
                .append(",\"answered\":").append(answered)
                .append(",\"correct\":").append(correct)
                .append(",\"history\":[");
        for (int i = 0; i < history.size(); i++) {
            if (i > 0) b.append(',');
            b.append(Json.quote(history.get(i)));
        }
        b.append("]}");
        return b.toString();
    }

    private void importJson(String text) {
        Object root = Json.parse(text);
        if (!(root instanceof java.util.Map)) throw new IllegalArgumentException("不是本 App 的备份文件");
        java.util.Map<String, Object> m = Json.obj(root);
        no = (int) Double.parseDouble(Json.str(m, "no").isEmpty() ? "0" : Json.str(m, "no"));
        answered = (int) Double.parseDouble(Json.str(m, "answered").isEmpty() ? "0" : Json.str(m, "answered"));
        correct = (int) Double.parseDouble(Json.str(m, "correct").isEmpty() ? "0" : Json.str(m, "correct"));
        history.clear();
        for (Object o : Json.arr(m.get("history"))) history.add(String.valueOf(o));
        renderStats();
        renderHistory();
        save();
    }

    /* ================= 题库列表 ================= */
    private void showBankList() {
        final List<Bank.Q> p = pool();
        if (p.isEmpty()) {
            Toast.makeText(this, "当前筛选没有题目", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] items = new String[p.size()];
        for (int i = 0; i < p.size(); i++) {
            Bank.Q q = p.get(i);
            items[i] = q.module + " · " + q.title;
        }
        new AlertDialog.Builder(this)
                .setTitle("题库（" + p.size() + " 题）")
                .setItems(items, new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int which) {
                        paperMode = false;
                        show(p.get(which));
                    }
                })
                .setNegativeButton("关闭", null)
                .show();
    }
}
