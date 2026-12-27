package io.github.rampakmayesha95.jarvis;

import android.content.Context;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Picks how Jarvis sounds: a British man first, then other men, then the rest. */
final class Voices {
    static final String ENGINE = "com.google.android.tts";

    /** Android doesn't say if a voice is a man or a woman, so this goes by the names Google and Samsung use. */
    static int score(String name, String country, int quality, boolean online) {
        String n = name.toLowerCase(Locale.ROOT);
        boolean man = n.matches(".*-x-(rjs|gbb|gbd|iom|iol|tpd|aub|aud|end|ene|idd|ide)-.*") || n.matches(".*smtm.*") || n.matches(".*(^|[^e])male.*");
        return (man ? 1000 : 0) + (country.equals("GB") || country.equals("GBR") ? 200 : 0) + (n.contains("-rjs-") ? 100 : 0) + quality / 10 - (online ? 20 : 0);
    }

    static List<Voice> all(TextToSpeech t, boolean id) {
        List<Voice> l = new ArrayList<>();
        try { for (Voice v : t.getVoices()) if (v.getLocale().getLanguage().matches(id ? "in|id|ind" : "en|eng") && !v.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)) l.add(v); } catch (RuntimeException e) { Log.add("Could not list the voices"); }
        l.sort((a, b) -> { int d = score(b) - score(a); return d != 0 ? d : a.getName().compareTo(b.getName()); });
        return l;
    }
    private static int score(Voice v) { return score(v.getName(), v.getLocale().getCountry(), v.getQuality(), v.isNetworkConnectionRequired()); }

    /** Common Indonesian words that are not English ones. */
    private static final java.util.regex.Pattern ID = java.util.regex.Pattern.compile("\\b(yang|dan|di|ke|dari|itu|ini|kamu|aku|saya|anda|kita|tidak|nggak|enggak|gak|bukan|ada|untuk|buat|dengan|sama|bos|sudah|udah|belum|bisa|mau|apa|siapa|kapan|kenapa|gimana|bagaimana|jadi|kalau|kalo|juga|lagi|aja|saja|ya|dong|sih|deh|nih|oke|baik|siap|selamat|tugas|hari|besok|sekarang|jangan|harus|biar|dulu|banget|terima|kasih|makasih)\\b");

    static boolean indonesian(String text) {
        java.util.regex.Matcher m = ID.matcher(text.toLowerCase(Locale.ROOT));
        int hits = 0; while (m.find()) hits++;
        return hits > 0 && hits * 6 >= text.trim().split("\\s+").length;
    }

    /** Reads Indonesian with an Indonesian voice and English with an English one. */
    static void fit(TextToSpeech t, Context c, String text) { use(t, c, indonesian(text)); }
    static Voice use(TextToSpeech t, Context c) { return use(t, c, false); }

    /** Uses the voice you chose, or the best one. */
    static Voice use(TextToSpeech t, Context c, boolean id) {
        String want = Mind.box(c).getString(id ? "voice_id" : "voice", "");
        List<Voice> l = all(t, id);
        Voice v = l.isEmpty() ? null : l.get(0);
        for (Voice x : l) if (x.getName().equals(want)) v = x;
        if (v != null) t.setVoice(v); else t.setLanguage(id ? new Locale("id", "ID") : Locale.UK);
        t.setPitch(.93f);
        return v;
    }

    /** Moves to the next voice and remembers it. */
    static Voice next(TextToSpeech t, Context c, boolean id) {
        List<Voice> l = all(t, id);
        if (l.isEmpty()) return null;
        String key = id ? "voice_id" : "voice", now = Mind.box(c).getString(key, l.get(0).getName());
        int i = 0; while (i < l.size() && !l.get(i).getName().equals(now)) i++;
        Voice v = l.get((i + 1) % l.size());
        Mind.box(c).edit().putString(key, v.getName()).apply();
        t.setVoice(v);
        return v;
    }
}
