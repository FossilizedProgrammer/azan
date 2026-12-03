package ir.azan.nativeapp;

import android.content.Context;
import android.util.Log;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Offline search over all Iranian cities and villages (official divisions, v3.0).
 * Coordinates come from the national village point layer where available; otherwise the
 * county centre is used and the entry is marked approximate.
 */
public final class Cities {

    private static final String ASSET = "iran_locations.tsv";
    private static final int MAX_RESULTS = 40;

    private Cities() {}

    public static final class City {
        public final String name;
        public final String province;
        public final String county;
        public final double latitude;
        public final double longitude;
        public final boolean village;
        public final boolean approximate;
        final String normalized;

        City(String name, String province, String county, double latitude,
             double longitude, boolean village, boolean approximate) {
            this.name = name;
            this.province = province;
            this.county = county;
            this.latitude = latitude;
            this.longitude = longitude;
            this.village = village;
            this.approximate = approximate;
            this.normalized = normalize(name);
        }

        public String displayName() {
            return name;
        }

        public String subtitle() {
            String kind = village ? "روستا" : "شهر";
            String text = kind + " • " + county + "، " + province;
            if (approximate) text += " • مختصات تقریبی";
            return text;
        }
    }

    private static final String[] POPULAR = {
            "تهران", "مشهد", "اصفهان", "کرج", "شیراز", "تبریز",
            "اهواز", "قم", "بجنورد", "رشت", "یزد", "کرمان"
    };

    private static volatile List<City> all;
    private static volatile List<City> popularCache;
    private static final Object LOCK = new Object();

    public static List<City> search(Context context, String query, int limit) {
        List<City> data = all(context);
        if (data.isEmpty()) return Collections.emptyList();

        String q = normalize(query);
        if (q.isEmpty()) {
            List<City> cache = popularCache;
            if (cache == null) {
                cache = popular(data);
                popularCache = cache;
            }
            return new ArrayList<>(cache.subList(0, Math.min(limit, cache.size())));
        }

        String[] tokens = q.split(" ");
        List<City> matches = new ArrayList<>();
        for (City city : data) {
            boolean ok = true;
            for (String token : tokens) {
                if (!city.normalized.contains(token)) {
                    ok = false;
                    break;
                }
            }
            if (ok) matches.add(city);
        }

        Collections.sort(matches, (a, b) -> {
            String an = a.normalized;
            String bn = b.normalized;
            int as = score(an, q);
            int bs = score(bn, q);
            if (a.village != b.village) return a.village ? 1 : -1;
            if (as != bs) return Integer.compare(as, bs);
            if (a.approximate != b.approximate) return a.approximate ? 1 : -1;
            int cmp = Integer.compare(an.length(), bn.length());
            if (cmp != 0) return cmp;
            return an.compareTo(bn);
        });

        if (matches.size() > limit) return new ArrayList<>(matches.subList(0, limit));
        return matches;
    }

    private static int score(String name, String query) {
        if (name.equals(query)) return 0;
        if (name.startsWith(query)) return 1;
        return 2;
    }

    private static List<City> popular(List<City> data) {
        List<City> result = new ArrayList<>();
        for (String name : POPULAR) {
            for (City city : data) {
                if (!city.village && city.name.equals(name)) {
                    result.add(city);
                    break;
                }
            }
        }
        return result;
    }

    private static List<City> all(Context context) {
        List<City> loaded = all;
        if (loaded != null) return loaded;
        synchronized (LOCK) {
            loaded = all;
            if (loaded != null) return loaded;
            loaded = load(context.getApplicationContext());
            all = loaded;
            return loaded;
        }
    }

    private static List<City> load(Context context) {
        List<City> result = new ArrayList<>(95000);
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                context.getAssets().open(ASSET), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String[] parts = line.split("\t", -1);
                if (parts.length < 7) continue;
                try {
                    result.add(new City(
                            parts[0], parts[1], parts[2],
                            Double.parseDouble(parts[3]),
                            Double.parseDouble(parts[4]),
                            "village".equals(parts[5]),
                            "1".equals(parts[6])));
                } catch (NumberFormatException ignored) {
                    // Skip malformed rows.
                }
            }
        } catch (Exception e) {
            Log.e("Cities", "Could not load " + ASSET, e);
        }
        Log.i("Cities", "Loaded " + result.size() + " locations");
        return result;
    }

    /** Light Persian normalisation for searches (Arabic yeh/kaf, ZWNJ and diacritics). */
    static String normalize(String value) {
        if (value == null) return "";
        StringBuilder out = new StringBuilder(value.length());
        boolean pendingSpace = false;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == 'ي') c = 'ی';
            else if (c == 'ك') c = 'ک';
            else if (c == 'ۀ' || c == 'ة') c = 'ه';
            else if (c == 'أ' || c == 'إ' || c == 'آ') c = 'ا';

            if (c == '\u200c' || c == '\u200f' || c == '\u200e') {
                pendingSpace = out.length() > 0;
                continue;
            }
            if ((c >= '\u064B' && c <= '\u065F')
                    || c == '\u0670' || c == '\u0640') {
                continue;
            }

            if (Character.isWhitespace(c) || c == '(' || c == ')' || c == '[' || c == ']'
                    || c == '{' || c == '}' || c == '«' || c == '»' || c == '"'
                    || c == '\'' || c == '\\' || c == '/' || c == ',' || c == '.'
                    || c == ':' || c == ';' || c == '؛') {
                pendingSpace = out.length() > 0;
                continue;
            }

            if (pendingSpace) {
                out.append(' ');
                pendingSpace = false;
            }
            out.append(c);
        }
        return out.toString().trim().toLowerCase(Locale.ROOT);
    }
}
