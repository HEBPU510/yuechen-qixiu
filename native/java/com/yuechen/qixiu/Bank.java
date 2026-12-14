package com.yuechen.qixiu;

import android.content.res.AssetManager;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 题库、针脚名称（全部来自 assets/bank.json，离线可用） */
public final class Bank {

    public static final class Q {
        public String id = "", module = "", type = "", title = "", setup = "", restore = "";
        public String answer = "", tip = "", ref = "", first = "", std = "", basis = "", combo = "";
        public final List<String> symptoms = new ArrayList<String>();
        public int[] rList = null;

        /** 题面里出现过的全部端子号 */
        public List<String> pins() { return Pins.scan(title + " " + setup + " " + answer + " " + join(symptoms) + " " + tip); }

        private static String join(List<String> a) {
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < a.size(); i++) b.append(a.get(i)).append(' ');
            return b.toString();
        }
    }

    public final List<Q> list = new ArrayList<Q>();
    public final Map<String, String> names = new LinkedHashMap<String, String>();
    public int[] rList = new int[]{5, 10, 20, 50, 100, 200, 500, 1000};

    public static Bank load(AssetManager am) throws IOException {
        String text = readAsset(am, "bank.json");
        Map<String, Object> root = Json.obj(Json.parse(text));
        Bank b = new Bank();

        List<Object> arr = Json.arr(root.get("bank"));
        for (Object o : arr) {
            Map<String, Object> m = Json.obj(o);
            Q q = new Q();
            q.id = Json.str(m, "id");
            q.module = Json.str(m, "m");
            q.type = Json.str(m, "t");
            q.title = Json.str(m, "ti");
            q.setup = Json.str(m, "su");
            q.restore = Json.str(m, "rs");
            q.answer = Json.str(m, "an");
            q.tip = Json.str(m, "tp");
            q.ref = Json.str(m, "rf");
            q.first = Json.str(m, "f1");
            q.std = Json.str(m, "f2");
            q.basis = Json.str(m, "bs");
            q.combo = Json.str(m, "cb");
            for (Object s : Json.arr(m.get("sy"))) q.symptoms.add(String.valueOf(s));
            List<Object> rl = Json.arr(m.get("rl"));
            if (!rl.isEmpty()) {
                q.rList = new int[rl.size()];
                for (int i = 0; i < rl.size(); i++) q.rList[i] = (int) Double.parseDouble(String.valueOf(rl.get(i)));
            }
            b.list.add(q);
        }

        Map<String, Object> nm = Json.obj(root.get("names"));
        for (Map.Entry<String, Object> e : nm.entrySet()) b.names.put(e.getKey(), String.valueOf(e.getValue()));

        List<Object> r = Json.arr(root.get("r"));
        if (!r.isEmpty()) {
            b.rList = new int[r.size()];
            for (int i = 0; i < r.size(); i++) b.rList[i] = (int) Double.parseDouble(String.valueOf(r.get(i)));
        }
        return b;
    }

    private static String readAsset(AssetManager am, String path) throws IOException {
        InputStream in = am.open(path);
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        in.close();
        return new String(bo.toByteArray(), "UTF-8");
    }

    public int countByModule(String module) {
        int c = 0;
        for (Q q : list) if (q.module.equals(module)) c++;
        return c;
    }

    public List<String> modules() {
        List<String> out = new ArrayList<String>();
        for (Q q : list) if (!out.contains(q.module)) out.add(q.module);
        return out;
    }
}
