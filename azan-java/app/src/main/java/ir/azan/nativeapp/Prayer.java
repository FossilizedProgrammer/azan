package ir.azan.nativeapp;

/** The three prayers this app schedules, mirroring the original app. */
public enum Prayer {
    SOBH(0, "صبح", "ص", "sobh"),
    ZOHR(1, "ظهر", "ظ", "zohr"),
    MAGHREB(2, "مغرب", "م", "maghreb");

    public final int index;
    public final String persian;
    public final String letter;
    public final String key;

    Prayer(int index, String persian, String letter, String key) {
        this.index = index;
        this.persian = persian;
        this.letter = letter;
        this.key = key;
    }

    public static Prayer fromIndex(int index) {
        for (Prayer p : values()) {
            if (p.index == index) return p;
        }
        return SOBH;
    }

    public static Prayer fromKey(String key) {
        for (Prayer p : values()) {
            if (p.key.equals(key)) return p;
        }
        return SOBH;
    }
}
