package io.github.rampakmayesha95.jarvis;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Turns what you said into one simple action. This test version uses fixed phrases and no AI. */
final class Command {
    enum Kind { CALL, VIDEO, OPEN, TAP, READ, MORE, BACK, HOME, DOWN, UP, LEFT, RIGHT, STOP, HELP, UNKNOWN }
    static final String THIS = "\u0000this";
    private static final Pattern CALL = Pattern.compile("^(?:open whats ?app and )?(video call|voice call|call|ring|phone|telepon|telpon|telfon|hubungi)\\s+(.+?)(?:\\s+(?:on|in|using|with|through|via|di|lewat|pakai|pake) (?:whats ?app|wa))?$");
    private static final Pattern OPEN = Pattern.compile("^(?:open|launch|start|go to|buka)\\s+(?:the |my )?(.+?)(?: app)?$"), TAP = Pattern.compile("^(?:tap|press|click|touch|pencet|tekan|klik)(?: on)?\\s+(?:the )?(.+?)(?: button)?$");
    private static final Pattern RISKY = Pattern.compile("\\b(send|delete|remove|pay|buy|order|confirm|transfer|submit|post|call|reply|share|sign out|log ?out|uninstall|erase|clear|kirim|hapus|bayar|beli|pesan sekarang|telepon|panggil|panggilan|bagikan|balas|keluar)\\b");
    private static final Pattern PRIVATE = Pattern.compile("bank|maybank|maya\\b|cimb|rhb|hsbc|ocbc|uob|bsn|ambank|bimb|muamalat|touchngo|tngd|ewallet|wallet|boost|bigpay|paypal|wise|gxs|aeon|openai|authenticator|1password|bitwarden|lastpass");
    final Kind kind;
    final String what;

    final boolean allTheWay;
    Command(Kind kind, String what) { this(kind, what, false); }
    Command(Kind kind, String what, boolean allTheWay) { this.kind = kind; this.what = what; this.allTheWay = allTheWay; }

    static String clean(String s) {
        return s.toLowerCase(Locale.ENGLISH).replaceAll("[.,!?]", " ").replaceAll("\\s+", " ").trim()
            .replaceFirst("^(?:hey |hi |ok |okay )?jarvis ", "").replaceFirst("^(?:please |can you |could you |would you |now )+", "").replaceFirst(" (?:please|for me|now)$", "").trim();
    }

    static Command parse(String said) {
        String s = clean(said);
        Matcher m;
        if (s.matches("(ok |okay )?W( it| that| for| for now)?( W)?( jarvis)?".replace("W", "(stop|cancel|never ?mind|nothing|no thanks|go away|that'?s all|that is all|that'?s it|i'?m done|bye|goodbye|thanks|thank you|makasih|terima ?kasih|sudah|udah|cukup|berhenti|batal|(ng)?gak? jadi|tidak jadi)"))) return new Command(Kind.STOP, "");
        if (s.matches("(go )?back|kembali")) return new Command(Kind.BACK, "");
        if (s.matches("(go )?(to )?(the )?home( screen)?")) return new Command(Kind.HOME, "");
        Command go = scroll(s);
        if (go != null) return go;
        if (s.matches("(what('s| is| do you see)|read|look at)( on)? ?(my|the|this)? ?screen|what do you see|what is this|what's this|(ada )?apa( yang ada)? di layar( ?ku| saya| aku| ini)?|baca layar( ?ku| saya| ini)?")) return new Command(Kind.READ, "");
        if (s.matches("(what|give me|tell me|show me)?( more| the| some| all the)* ?details( (of|on|about) (my|the|this) screen)?|describe (my|the|this) screen|read (everything|it all)( on (my|the) screen)?|what else is on (my|the) screen")) return new Command(Kind.MORE, "");
        if (s.matches("(tell me )?more|what else|(which|what)( video| page| one)( is (it|this|that))?|yang mana|apa lagi|detailnya( apa)?")) return new Command(Kind.MORE, s);
        if (s.matches("(help|what can you do|what do you do)")) return new Command(Kind.HELP, "");
        if ((m = CALL.matcher(s)).matches()) {
            String who = m.group(2).trim();
            if (who.matches("(this|that) (guy|girl|person|man|woman|contact|one|chat)|him|her|them|it")) who = THIS;
            return new Command(m.group(1).startsWith("video") ? Kind.VIDEO : Kind.CALL, who);
        }
        if ((m = TAP.matcher(s)).matches()) return new Command(Kind.TAP, m.group(1).trim());
        if ((m = OPEN.matcher(s)).matches()) return new Command(Kind.OPEN, m.group(1).trim());
        return new Command(Kind.UNKNOWN, s);
    }

    private static final Pattern SCROLL = Pattern.compile("^(?:(?:go|move|page|keep going) (?=(?:all the way )?(?:down|up)\\b)|(?:keep )?(?:scroll(?:ing)?|swip(?:e|ing)|geser)\\b ?)(.*)$");

    /** Works out which way, how far, and which part of the screen. The part is empty when you didn't say. */
    private static Command scroll(String s) {
        if (s.matches("(up|down|keep going|ke atas|ke bawah)")) return new Command(s.matches("up|ke atas") ? Kind.UP : Kind.DOWN, "");
        Matcher m = SCROLL.matcher(s);
        if (!m.matches()) return null;
        String r = " " + m.group(1) + " ";
        boolean side = r.matches(".* (left|right|top|bottom|kiri|kanan)( hand)? (side|part|list|column|one|panel|half) .*") || r.matches(".* (on|in|di) (the )?(left|right|kiri|kanan) .*");
        boolean end = r.matches(".* (all the way|paling) .*") || r.matches(".* to (the )?(very )?(top|bottom|end|start|beginning) .*");
        Kind k = r.matches(".* (up|back up|ke atas|atas) .*") || end && r.matches(".* (top|start|beginning) .*") ? Kind.UP : !side && r.matches(".* (right|kanan) .*") && !r.contains(" down ") ? Kind.RIGHT : !side && r.matches(".* (left|kiri) .*") && !r.contains(" down ") ? Kind.LEFT : Kind.DOWN;
        if (end) r = r.replaceAll(" to (the )?(very )?(top|bottom|end|start|beginning) ", " ");
        String where = r.replaceAll("\\b(all the way|a (little|tiny)? ?(bit|little)|more|again|further|back|up|down|to|the|this|that|it|my|on|in|of|for me|now|some|please|ke|paling|di|yang|lagi|sedikit|dikit" + (side ? "|side|part|list|column|one|panel|half|hand" : "|right|left|kanan|kiri|bawah|atas") + ")\\b", " ").replaceAll("\\s+", " ").trim();
        return new Command(k, where, end);
    }

    static boolean yes(String said) { return clean(said).matches("(yes|yeah|yep|yup|ya|sure|ok|okay|correct|right|go|do it|go ahead|confirm|call|iya|yoi|oke|okey|boleh|lanjut|betul|benar|silakan)( .*)?") && !no(said); }
    static boolean no(String said) { return clean(said).matches("(.* )?(no|nope|don't|do not|stop|cancel|wrong|wait|never ?mind|tidak|tak|(e?ng)?gak?|ndak|jangan|batal|bukan|salah|tunggu|berhenti)( .*)?"); }
    /** Things that are hard to undo, so Jarvis asks first. */
    static boolean risky(String label) { return RISKY.matcher(label.toLowerCase(Locale.ENGLISH)).find(); }
    /** Banking, wallets, passwords and ChatGPT. Jarvis never reads or taps there. */
    static boolean offLimits(CharSequence pkg) { return pkg == null || PRIVATE.matcher(pkg.toString().toLowerCase(Locale.ENGLISH)).find(); }

    /** The names that fit best. More than one means Jarvis has to ask which. */
    static List<Integer> match(String wanted, List<String> names) {
        String w = plain(wanted);
        List<Integer> best = new ArrayList<>();
        int top = 0;
        if (w.isEmpty()) return best;
        for (int i = 0; i < names.size(); i++) {
            int s = score(w, plain(names.get(i)));
            if (s > top) { top = s; best.clear(); }
            if (s == top && s > 0) best.add(i);
        }
        return best;
    }

    static String plain(String s) { return java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).toLowerCase(Locale.ENGLISH).replaceAll("\\p{M}", "").replaceAll("[^\\p{L}\\p{N}]+", " ").trim(); }

    private static int score(String w, String n) {
        if (n.isEmpty()) return 0;
        if (n.equals(w)) return 5;
        if (n.replace(" ", "").equals(w.replace(" ", ""))) return 4;
        if ((" " + n + " ").contains(" " + w + " ")) return 3;
        if (w.length() >= 3 && (" " + n).contains(" " + w)) return 2;
        String[] a = w.split(" "), b = n.split(" "); // names are often heard slightly wrong
        for (String x : a) { boolean ok = false; for (String y : b) if (x.length() >= 4 && y.length() >= 4 && far(x, y) <= (x.length() >= 7 ? 2 : 1)) ok = true; if (!ok) return 0; }
        return 1;
    }

    private static int far(String a, String b) {
        int[] d = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) d[j] = j;
        for (int i = 1; i <= a.length(); i++) { int p = d[0]; d[0] = i; for (int j = 1; j <= b.length(); j++) { int t = d[j]; d[j] = Math.min(Math.min(d[j], d[j - 1]) + 1, p + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1)); p = t; } }
        return d[b.length()];
    }
}
