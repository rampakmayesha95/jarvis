package io.github.rampakmayesha95.jarvis;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Turns what you said into one simple action. This test version uses fixed phrases and no AI. */
final class Command {
    enum Kind { CALL, VIDEO, OPEN, TAP, READ, MORE, BACK, HOME, DOWN, UP, LEFT, RIGHT, TYPE, SEARCH, REFRESH, HOLD, DEVICE, TOOL, TAKEOVER, RELEASE, AGAIN, WAIT, STOP, HELP, UNKNOWN }
    static final String THIS = "\u0000this";
    private static final Pattern CALL = Pattern.compile("^(?:open whats ?app and )?(video call|voice call|call|ring|phone|telepon|telpon|telfon|hubungi)\\s+(.+?)(?:\\s+(?:on|in|using|with|through|via|di|lewat|pakai|pake) (?:whats ?app|wa))?$");
    private static final Pattern OPEN = Pattern.compile("^(?:open|launch|start|go to|buka)\\s+(?:the |my )?(.+?)(?: app)?$"), TAP = Pattern.compile("^(?:tap|press|click|touch|pencet|tekan|klik)(?: on)?\\s+(?:the )?(.+?)(?: button)?$");
    private static final Pattern RISKY = Pattern.compile("\\b(send|delete|remove|pay|buy|order|confirm|transfer|submit|post|call|reply|share|sign out|log ?out|reset|factory|force stop|disable|unlock|allow|permission|uninstall|erase|clear|kirim|hapus|bayar|beli|pesan sekarang|telepon|panggil|panggilan|bagikan|balas|keluar)\\b");
    private static final Pattern PRIVATE = Pattern.compile("bank|maybank|maya\\b|cimb|rhb|hsbc|ocbc|uob|bsn|ambank|bimb|muamalat|touchngo|tngd|ewallet|wallet|boost|bigpay|paypal|wise|gxs|aeon|openai|authenticator|1password|bitwarden|lastpass");
    final Kind kind;
    final String what;

    final boolean allTheWay;
    Command(Kind kind, String what) { this(kind, what, false); }
    Command(Kind kind, String what, boolean allTheWay) { this.kind = kind; this.what = what; this.allTheWay = allTheWay; }

    static String clean(String s) {
        return s.toLowerCase(Locale.ENGLISH).replaceAll("[.,!?]", " ").replaceAll("\\s+", " ").trim()
            .replaceFirst("^(?:(?:hey |hi |hello |ok |okay |yo )?(?:jarvis|service|travis) )+(?=\\S)", "").replaceFirst("^(?:please |can you |could you |would you |now )+", "").replaceFirst(" (?:please|for me|now)$", "").trim();
    }

    static Command parse(String said) {
        String s = clean(said);
        Matcher m;
        if (s.matches("(ok |okay )?W( it| that| for| for now)?( W)?( jarvis)?".replace("W", "(stop|cancel|never ?mind|nothing|no thanks|go away|that'?s all|that is all|that'?s it|i'?m done|bye|goodbye|thanks|thank you|makasih|terima ?kasih|sudah|udah|cukup|berhenti|batal|(ng)?gak? jadi|tidak jadi|shut up|be quiet|quiet|silence|stop talking|stop scrolling|diam|makasih ya|udah cukup)"))) return new Command(Kind.STOP, "");
        if (s.matches("(hold on|hang on|wait|one|just|give me|tunggu|bentar|sebentar)( (a|one|for a))?( (sec|second|moment|minute|min|dulu|sebentar|bentar|ya))*( (let me think|i'?m thinking))?") && !s.matches("one|just|give me")) return new Command(Kind.WAIT, "");
        if (s.matches("(and |do (it|that) |one more |once |a bit |a little |a little bit |some )?(again|more|once more|one more time|do it again|do that again)( please)?|one more( time)?|lagi|sekali lagi|(turun|naik|geser|scroll) lagi")) return new Command(Kind.AGAIN, s);
        if (s.matches("(go )?back|kembali|(close|exit|leave|tutup|keluar dari) (the |this |that )?(video|page|photo|picture|chat|post|article|halaman|foto|videonya?)( ini| itu)?")) return new Command(Kind.BACK, "");
        if (s.matches("(go )?(to )?(the )?home( screen)?")) return new Command(Kind.HOME, "");
        if ((m = TAKE.matcher(s)).matches()) return new Command(Kind.TAKEOVER, m.group(1) == null ? "" : m.group(1).trim());
        if (s.matches("(turn|switch) off take ?over|take ?over off|matikan take ?over")) return new Command(Kind.RELEASE, "");
        if (s.matches("hands? off|i('ll| will)? (take|got|have) it( from here)?|let go|lepas(kan)?")) return new Command(Kind.STOP, "");
        if (s.matches("(send|kirim)( it| that| this| the message)?")) return new Command(Kind.TAP, "send");
        if (s.matches("(refresh|reload|muat ulang|segarkan)( (it|this|the|my|again|page|this page|the page|feed|the feed|youtube|screen|the screen|halaman( ini)?))*")) return new Command(Kind.REFRESH, "");
        Command job = tool(s, said);
        if (job != null) return job;
        for (String[] d : DEVICE) if (s.matches(d[1])) return new Command(Kind.DEVICE, d[0]);
        if ((m = LOOK.matcher(s)).matches() && !s.matches(".*\\b(on|in|di) (youtube|google|maps|the web|the internet)$|.*\\b(youtube|google|maps|the web)\\b.* for .*")) return new Command(Kind.SEARCH, m.group(1).trim());
        if ((m = HOLD.matcher(s)).matches()) return new Command(Kind.HOLD, m.group(1).trim());
        Command text = typing(said);
        if (text != null) return text;
        Command go = scroll(s);
        if (go != null) return go;
        if (s.matches("(what('s| is| do you see)|read|look at)( on)? ?(my|the|this)? ?screen|what do you see|what is this|what's this|(ada )?apa( yang ada)? di layar( ?ku| saya| aku| ini)?|baca layar( ?ku| saya| ini)?")) return new Command(Kind.READ, "");
        if (s.matches("(what|give me|tell me|show me)?( more| the| some| all the)* ?details( (of|on|about) (my|the|this) screen)?|describe (my|the|this) screen|read (everything|it all)( on (my|the) screen)?|what else is on (my|the) screen")) return new Command(Kind.MORE, "");
        if (s.matches("(tell me )?more|what else|(which|what)( video| page| one)( is (it|this|that))?|yang mana|apa lagi|detailnya( apa)?")) return new Command(Kind.MORE, s);
        if (s.matches("(help|what can you do|what do you do)")) return new Command(Kind.HELP, "");
        if ((m = CALL.matcher(s)).matches()) {
            String who = m.group(2).trim();
            if (who.matches("(this|that) (guy|girl|person|man|woman|contact|one|chat)|him|her|them|it|back|again|now|dia|balik|(him|her|them) back")) who = THIS;
            return new Command(m.group(1).startsWith("video") ? Kind.VIDEO : Kind.CALL, who);
        }
        if ((m = TAP.matcher(s)).matches()) return new Command(Kind.TAP, m.group(1).trim());
        if ((m = OPEN.matcher(s)).matches()) return new Command(Kind.OPEN, m.group(1).trim());
        return new Command(Kind.UNKNOWN, s);
    }

    private static final Pattern LOOK = Pattern.compile("^(?:search(?: for)?|cari(?:kan)?)\\s+(.+)$"), HOLD = Pattern.compile("^(?:hold(?: down)?|long press|select|tahan|pilih)(?: on(?: to)?)?\\s+(?:the )?(?!all$|everything$|semua$)(.+)$");
    /* ---------- jobs that are clear enough to do without Gemini, using the same tools it has ---------- */

    org.json.JSONObject with = new org.json.JSONObject();
    private static Command tool(String name, Object... pairs) { Command c = new Command(Kind.TOOL, name); try { for (int i = 0; i < pairs.length; i += 2) c.with.put((String) pairs[i], pairs[i + 1]); } catch (org.json.JSONException e) { return null; } return c; }

    private static final String NUMBER = "(\\d+|an?|one|two|three|four|five|six|seven|eight|nine|ten|fifteen|twenty|thirty|forty five|forty|sixty|half an|satu|dua|tiga|lima|sepuluh)", UNIT = "(second|minute|hour|detik|menit|jam)s?";
    private static final Pattern TIMER = Pattern.compile("^(?:(?:set|start|make|pasang|buat) )?(?:me )?(?:an? )?(?:(?:timer|countdown)(?: (?:for|of|untuk|selama))? " + NUMBER + " ?" + UNIT + "|" + NUMBER + " ?" + UNIT + " (?:timer|countdown))$"),
        ALARM = Pattern.compile("^(?:(?:set|make|pasang|buat) )?(?:me )?(?:an? |the )?(?:alarm(?: (?:for|at|to|jam))?|wake me up at|bangunkan (?:aku|saya) jam) (\\d{1,2})(?:[: ]?(\\d{2}))?(?: ?(a ?m|p ?m|in the morning|in the evening|at night|pagi|malam|sore))?$"),
        ON = Pattern.compile("^(?:search(?: for)?|look up|find|look for|show me|cari(?:kan)?) (.+) (?:on|in|di) (youtube|google|(?:google )?maps|the web|the internet)$"), FOR = Pattern.compile("^(?:search |look on |cari di )?(youtube|google|maps) (?:for |untuk )?(.+)$"), WAY = Pattern.compile("^(?:navigate|directions?|take me|show me the way|how do i get|arah) (?:to|ke) (.+)$"),
        PLAY = Pattern.compile("^(?:play|put on|putar(?:kan)?|mainkan|setel) (.+?)(?: (?:on|in|with|di|pakai) (spotify|youtube music|youtube|yt music|[\\w ]*music))$"), SITE = Pattern.compile("^(?:.*\\bjarvis[, ]+)?(?:please )?(?:open|go to|visit|buka) (?:the )?(?:website )?((?:[a-z0-9-]+(?:\\.| dot ))+(?:com|org|net|edu|gov|my|id|io|dev|ai|app|co|so|me|tv|uk|sg|info|xyz)(?:\\.[a-z]{2})?(?:/\\S*)?)$"),
        PAGE = Pattern.compile("^(?:open |show |go to |buka )(?:the |my )?(wi ?-?fi|bluetooth|brightness|display|sounds?|battery|storage|apps?|location|hotspot|airplane mode|do not disturb|dark mode|date|accessibility)(?: settings?| page)$");

    private static Command tool(String s, String said) {
        Matcher m;
        if (s.matches("(play|pause|resume|continue)( (the )?(music|song|video|it))?|(stop|jeda)(kan)? (the )?(music|song|video|musik|lagu)( nya)?|lanjut(kan)?")) return tool("music", "action", s.startsWith("play") || s.startsWith("resume") || s.startsWith("continue") || s.startsWith("lanjut") ? "play" : "pause");
        if (s.matches("(play )?(the )?(next|skip)( (the |this )?(song|track|video|one|lagu))?|skip (this|it)|lagu (berikutnya|selanjutnya)")) return tool("music", "action", "next");
        if (s.matches("(play )?(the )?(previous|last)( (song|track|video))|lagu sebelumnya")) return tool("music", "action", "previous");
        if ((m = TIMER.matcher(s)).matches()) { int n = number(m.group(1) != null ? m.group(1) : m.group(3)); String u = m.group(2) != null ? m.group(2) : m.group(4); int per = u.matches("second|detik") ? 1 : u.matches("minute|menit") ? 60 : 3600; return n == 0 ? null : n < 0 ? tool("set_timer", "seconds", per / 2) : tool("set_timer", "seconds", n * per); }
        if ((m = ALARM.matcher(s)).matches()) {
            int h = Integer.parseInt(m.group(1)), min = m.group(2) == null ? 0 : Integer.parseInt(m.group(2)); String x = m.group(3) == null ? "" : m.group(3).replace(" ", "");
            boolean late = x.matches("pm|intheevening|atnight|malam|sore"), early = x.matches("am|inthemorning|pagi");
            if (h > 23 || min > 59 || !late && !early && h < 13 && m.group(2) == null && h != 0) return h > 23 || min > 59 ? null : tool("set_alarm", "hour", h, "minute", min);
            return tool("set_alarm", "hour", late && h < 12 ? h + 12 : early && h == 12 ? 0 : h, "minute", min);
        }
        if ((m = ON.matcher(s)).matches()) return tool("search", "query", m.group(1), "where", where(m.group(2)));
        if ((m = FOR.matcher(s)).matches()) return m.group(2).matches("(music|maps?|kids|drive|docs|sheets|photos|chrome|play.*|calendar|settings|app|home|search)") ? null : tool("search", "query", m.group(2), "where", where(m.group(1)));
        if ((m = WAY.matcher(s)).matches()) { Command w = tool("search", "query", m.group(1), "where", "maps"); if (s.startsWith("take me")) try { w.with.put("maybe", m.group(1).replaceAll("^(my|the) | (app|page|tab|screen)$", "").trim()); } catch (org.json.JSONException ignored) { } return w; }
        if ((m = PLAY.matcher(s)).matches()) return m.group(1).matches("(this|that|it|something|some|me|with|yang)( .*)?|(the |my |a )?(first|second|third|last|next|top|new|latest|game) .*|.*\\b(video|game|episode)|(the |that |this )?(one|video|clip|episode|movie)s? .*") ? null : tool("play", "query", m.group(1), "app", m.group(2) == null ? "" : m.group(2));
        if ((m = SITE.matcher(said.toLowerCase(Locale.ENGLISH).trim().replaceAll("[.!?]+$", ""))).matches()) return tool("website", "address", m.group(1).replace(" dot ", ".").replace(" ", ""));
        if ((m = PAGE.matcher(s)).matches()) return tool("settings", "page", m.group(1).replaceAll("[ -]", "").replaceAll("^(sound|app)s$", "$1"));
        return null;
    }
    private static String where(String w) { return w.contains("maps") ? "maps" : w.contains("youtube") ? "youtube" : "web"; }
    private static int number(String n) {
        if (n.matches("\\d+")) return n.length() > 5 ? 0 : Integer.parseInt(n);
        String[] w = {"half an", "", "a", "an", "one", "satu", "two", "dua", "three", "tiga", "four", "five", "lima", "six", "seven", "eight", "nine", "ten", "sepuluh", "fifteen", "twenty", "thirty", "forty", "forty five", "sixty"}; int[] v = {-1, 0, 1, 1, 1, 1, 2, 2, 3, 3, 4, 5, 5, 6, 7, 8, 9, 10, 10, 15, 20, 30, 40, 45, 60};
        for (int i = 0; i < w.length; i++) if (w[i].equals(n)) return v[i];
        return 0;
    }

    /** Things the tablet itself does. */
    private static final String[][] DEVICE = {
        {"screenshot", "((take|get|grab|make|do) )?(a |me a )?(screen ?shot|screen ?capture)( (this|it|the screen|my screen|of (this|it|the screen|my screen)))?|(capture|screenshot) (this|the screen|my screen)|(ambil |tangkap )?(screenshot|layar|tangkapan layar)|ss"},
        {"recent_apps", "(show |open )?(the |my )?recent( apps?)?|(show |open )?(my )?open apps"},
        {"notifications", "(show |open |pull down |check )?(the |my )?(notifications?|notification (bar|panel|shade))|notifikasi"},
        {"quick_settings", "(show |open |pull down )?(the |my )?quick (settings|panel)"},
        {"lock_screen", "lock( (the |my )?(screen|tablet))?|kunci layar"},
        {"volume_up", "turn (the )?volume up|turn up the volume|turn it up|volume up|louder|kerasin|besarkan suara"},
        {"volume_down", "turn (the )?volume down|turn down the volume|turn it down|volume down|quieter|kecilkan suara|pelanin"},
        {"unmute", "unmute( (it|the tablet|the sound|the volume))?|sound on|turn the sound (back )?on"},
        {"mute", "mute( (it|the tablet|the sound|the volume))?|volume off"}};
    /** Only its name, once or more, with nothing asked yet. */
    static boolean onlyName(String said) { return plain(said).matches("((hey|hi|hello|ok|okay|yo|um|uh) )*(jarvis|jarvis s)( (hey|hi|jarvis|um|uh))*|um+|uh+|hmm+|er+"); }
    /** Whether you seem to be in the middle of a sentence. */
    static boolean unfinished(String said) { return plain(said).matches("(.* )?(and|then|to|the|a|an|my|on|in|at|for|with|of|or|but|so|because|if|that|like|um+|uh+|hmm+|from|about|is|are|can you|could you|i want|i need|please|open|play|search|type|send|call|dan|terus|lalu|yang|di|ke|untuk|dengan|atau|tapi|karena|kalau|eh|anu|apa ya|tolong)"); }
    /** Whether a name is what you said, and not just something like it. */
    static boolean same(String a, String b) { return score(plain(a), plain(b)) >= 4; }
    /** Whether this can wait for more words: "type" and "search for" may still be going on. */
    boolean open() { return kind == Kind.TYPE || kind == Kind.SEARCH || kind == Kind.TOOL && !what.equals("music") || kind == Kind.UNKNOWN || kind == Kind.HELP || kind == Kind.TAKEOVER || kind == Kind.CALL || kind == Kind.VIDEO; }
    /** How a word sounds, roughly, so light and lite are the same. */
    private static String sound(String w) {
        w = w.replace("ght", "t").replace("ph", "f").replace("ck", "k"); StringBuilder b = new StringBuilder();
        for (int i = 0; i < w.length(); i++) { b.append(w.charAt(i)); if (i + 1 < w.length() && w.charAt(i + 1) == w.charAt(i)) i++; }
        return b.length() > 2 && b.charAt(b.length() - 1) == 'e' ? b.substring(0, b.length() - 1) : b.toString();
    }
    private static final java.util.regex.Pattern FRIEND = java.util.regex.Pattern.compile("(?:(?:send|write|kirim) (?:a |an )?(?:text|message|whatsapp|wa|dm|pesan)(?: to| ke| buat)?|text|message|whatsapp|dm|wa) (?:to |ke )?(?:my (?:friend |friends |group |mate |classmate |lecturer |boss )?|the |temen ?ku |teman ?ku )?((?:\\S+)(?: \\S+)?)(?: on whatsapp| di whatsapp)?");
    /** The person in "text Rani", when that is all you said. */
    static String friend(String said) {
        Matcher m = FRIEND.matcher(clean(said));
        if (!m.matches()) return null;
        String who = m.group(1);
        return who.matches("(?:.* )?(me|him|her|them|it|this|that|back|everyone|someone|something|size|box|app|web|again|here|chat|group|messages?|settings|dia|mereka|ini|itu|lagi|saying|about|hi|hello)(?: .*)?") ? null : who;
    }

    private static final Pattern LETTER = Pattern.compile("(?i)^\\s*(?:(?:please|can you|could you|tolong|jarvis)[, ]+)*(?:text|message|whatsapp|wa|dm|send (?:a )?(?:text|message|whatsapp) to|kirim (?:pesan )?(?:ke|buat)|chat)\\s+(.+)$");
    /** "text Rani see you there" split into who and what, when it starts with a name you really have. Null when it isn't that clear. */
    static String[] letter(String said, List<String> names) {
        Matcher m = LETTER.matcher(said); if (!m.matches()) return null;
        String[] w = m.group(1).trim().split("\\s+"); List<String> clean = new ArrayList<>(); for (String x : names) clean.add(plain(x));
        for (int n = Math.min(5, w.length - 1); n > 0; n--) {
            String who = plain(String.join(" ", java.util.Arrays.copyOf(w, n))), rest = String.join(" ", java.util.Arrays.copyOfRange(w, n, w.length));
            if (who.length() < 2) continue;
            for (String x : clean) if (x.equals(who) || (x + " ").startsWith(who + " ") && who.length() > 2) {
                rest = rest.replaceFirst("(?i)^(?:and )?(?:saying|say|bilang)[:,]?\\s+", "");
                return plain(rest).matches("(that|to|if|whether|about|and|then|kalau|supaya|agar|untuk|tentang)( .*)?") ? null : new String[]{String.join(" ", java.util.Arrays.copyOf(w, n)), rest}; // those have to be put in other words first
            }
        }
        return null;
    }

    /** Which of the names you were just asked about you mean, or -1. */
    static int choose(String said, List<String> names) {
        String s = plain(said); int last = names.size() - 1;
        List<Integer> m = match(s, names); if (m.size() == 1) return m.get(0);
        java.util.Set<String> all = new java.util.HashSet<>(java.util.Arrays.asList(s.split(" "))); int best = -1, top = 0; boolean tie = false; List<String> clean = new ArrayList<>(); for (String x : names) clean.add(plain(x));
        for (int i = 0; i <= last; i++) { // the word that only one of them has
            int v = 0; for (String x : clean.get(i).split(" ")) { int in = 0; for (String y : clean) if ((" " + y + " ").contains(" " + x + " ")) in++; boolean said1 = all.contains(x); if (!said1 && x.length() > 3) for (String a : all) said1 |= near(a, x); if (said1 && in == 1) v++; }
            if (v > top) { top = v; best = i; tie = false; } else if (v == top && v > 0) tie = true;
        }
        if (best >= 0 && !tie) return best;
        String[] order = {"first|pertama|1|satu", "second|kedua|2|dua", "third|ketiga|3|tiga", "fourth|keempat|4|empat", "fifth|kelima|5|lima"};
        for (int i = 0; i <= last && i < order.length; i++) if (s.matches("(.* )?(" + order[i] + ")( .*)?")) return i;
        return s.matches("(.* )?(last|terakhir)( .*)?") ? last : -1;
    }

    /** Whether a message uses at least one word you really said, apart from the name. */
    static boolean shares(String said, String text, String who) {
        String s = " " + plain(said) + " ", w = " " + plain(who) + " ";
        for (String x : plain(text).split(" ")) if (!x.isEmpty() && s.contains(" " + x + " ") && !w.contains(" " + x + " ")) return true;
        return false;
    }

    private static final java.util.regex.Pattern START = java.util.regex.Pattern.compile("(please |can you |could you |tolong )?(text|message|tell|reply|send|call|video call|open|close|play|pause|stop|skip|scroll|go|search|find|look|show|turn|set|remind|wake|take|type|write|delete|rename|refresh|tap|press|what|who|when|where|why|how|is|are|kirim|bilang|balas|telepon|buka|tutup|putar|cari|hapus|ketik|tulis|geser|apa|siapa|kapan|gimana)( .*)?");
    /** How much a guess at your words sounds like something you would say to Jarvis. */
    static double sense(String s) { String p = plain(s); return (START.matcher(p).matches() ? 1.5 : 0) + (parse(s).kind != Kind.UNKNOWN ? 1 : 0) - (p.matches("([a-z] ){2,}.*") ? 1 : 0); }

    /** Whether any word of a name was in what you said, also when it was heard a little wrong. */
    static boolean mentions(String said, String name) {
        for (String w : plain(name).split(" ")) if (w.length() > 1) for (String x : plain(said).split(" ")) if (x.equals(w) || near(x, w)) return true;
        return false;
    }

    static boolean near(String a, String b) { return a.length() >= 3 && b.length() >= 3 && sound(a).equals(sound(b)) || a.length() >= 4 && b.length() >= 4 && far(a, b) <= (a.length() >= 7 ? 2 : 1); }

    private static final Pattern TAKE = Pattern.compile("^(?:take ?over|hands on|ambil alih)(?: (?:and |to |then |dan )?(.+))?$");
    private static final Pattern TYPE = Pattern.compile("(?i)^\\s*(?:(?:hey |ok |okay )?jarvis[, ]+)?(?:(?:please|can you|could you|now) )*(?:type|ketik(?:kan)?)(?: in| out)?[:,]?\\s+(.+?)[.]?\\s*$");
    private static final Pattern INTO = Pattern.compile("(?i)^(.+?) (?:in|into|on|di) (?:the |my )?((?:\\w+ ){0,2}(?:box|field|bar|search|chat|comments?|kolom \\w+))$");
    private static final Pattern JOIN = Pattern.compile("(?i)\\s*(?:,\\s*(?:and then|then|and|lalu|terus|dan)?|\\b(?:and then|then|and|after that|lalu|terus|kemudian|habis itu|dan)\\b)\\s*");
    String field = ""; // for typing: which box, when you said so

    /** Keeps your exact words and capitals. A request to compose something, such as "type a message to my lecturer", needs thought instead. */
    private static Command typing(String said) {
        Matcher m = TYPE.matcher(said);
        if (!m.matches() || m.group(1).matches("(?i)(a|an|me|my|something|some|up|the|sebuah|pesan untuk)\\b.*")) return null;
        String text = m.group(1).trim(), where = "";
        Matcher in = INTO.matcher(text);
        if (in.matches()) { text = in.group(1).trim(); where = in.group(2).toLowerCase(Locale.ENGLISH); }
        Command c = new Command(Kind.TYPE, text.replaceAll("^[\"\u201c']|[\"\u201d']$", ""));
        c.field = where;
        return c;
    }

    /** Splits "open WhatsApp and type test" into steps. Null means some part needs thought. */
    static List<Command> steps(String said) {
        List<Command> out = new ArrayList<>();
        Matcher m = JOIN.matcher(said);
        int from = 0; String joiner = "";
        while (true) {
            boolean more = m.find();
            String part = said.substring(from, more ? m.start() : said.length()).trim();
            if (!part.isEmpty()) {
                Command c = parse(part), last = out.isEmpty() ? null : out.get(out.size() - 1);
                if (last != null && last.kind == Kind.OPEN && last.what.matches(".*(spotify|music).*") && c.kind == Kind.UNKNOWN) { Command song = parse(part + " on spotify"); if (song.what.equals("play")) { try { song.with.put("app", last.what); } catch (org.json.JSONException ignored) { } c = song; } }
                boolean known = c.kind != Kind.UNKNOWN && c.kind != Kind.HELP && c.kind != Kind.TAKEOVER && (c.kind != Kind.STOP || last == null);
                if (known) out.add(c);
                else if (last != null && last.kind == Kind.TYPE && last.field.isEmpty()) out.set(out.size() - 1, new Command(Kind.TYPE, last.what + joiner + part)); // "and" was part of the text
                else return null;
            }
            if (!more) break;
            joiner = m.group().startsWith(",") ? m.group().trim() + " " : " " + m.group().trim() + " ";
            from = m.end();
        }
        return out.isEmpty() ? null : out;
    }

    private static final Pattern SCROLL = Pattern.compile("^(?:(?:go|move|page|keep going) (?=(?:all the way )?(?:down|up)\\b)|(?:keep )?(?:scroll(?:ing)?|swip(?:e|ing)|geser)\\b ?)(.*)$");

    /** Works out which way, how far, and which part of the screen. The part is empty when you didn't say. */
    private static Command scroll(String s) {
        if (s.matches("(go to (the )?(very )?(top|bottom|end|start|beginning)|(back )?to the (top|bottom)|paling (atas|bawah))( of (the|this) (page|list|chat))?")) return new Command(s.matches(".*(top|start|beginning|atas).*") ? Kind.UP : Kind.DOWN, "", true);
        if (s.matches("(up|down|keep going|ke atas|ke bawah|turun|naik)")) return new Command(s.matches("up|ke atas|naik") ? Kind.UP : Kind.DOWN, "");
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

    /** False when "remind me" comes after another job, as in "open WhatsApp and remind me", so that both get done. */
    static boolean reminder(String said) {
        Matcher m = Pattern.compile("(?i)\\b(remind me|(set|make)( me)? a reminder|ingatkan|ingetin|ingatin|pengingat)\\b").matcher(said); if (!m.find()) return true;
        String b = said.substring(0, m.start()).replaceAll("(?i)[, ]*\\b(and|then|dan|terus|please|can you|could you|tolong|buat|pasang)\\b[, ]*$", "").trim();
        Kind k = b.isEmpty() ? Kind.UNKNOWN : parse(b).kind; return k == Kind.UNKNOWN || k == Kind.HELP;
    }

    private static final Pattern FOCUS = Pattern.compile("(?:start |begin |set |mulai )?(?:a |an |the )?(?:" + NUMBER + " ?" + UNIT + " )?(?:focus|fokus|pomodoro|study)(?: (?:mode|timer|time|session))?(?: on)?(?: (?:for|selama))?(?: " + NUMBER + " ?" + UNIT + ")?"),
        FOCUSING = Pattern.compile("(?:help me |i want to |i need to |let me |aku mau |let s )(?:focus|fokus|study)(?: (?:for|selama))? " + NUMBER + " ?" + UNIT);
    /** Minutes to focus for. 0 ends it, -2 asks how long is left, -1 means this is about something else. */
    static int focus(String said) {
        String s = plain(said).replaceAll("^(please |jarvis )+| (please|jarvis|boss|now)$", "");
        if (s.matches("(stop|end|cancel|quit|turn off|berhenti|selesai|matikan)( the| my)? (focus|fokus|focusing|pomodoro)( mode| timer| session)?")) return 0;
        if (s.matches("how (long|much time|many minutes)( is| do i have)? (left|until|till).*(focus|fokus).*|(focus|fokus) (time )?left|berapa lama lagi fokus(nya)?")) return -2;
        Matcher m = FOCUS.matcher(s); boolean ok = m.matches(); if (!ok) { m = FOCUSING.matcher(s); ok = m.matches(); if (!ok) return -1; return minutes(m.group(1), m.group(2)); }
        if (s.matches("(the )?study")) return -1;
        return m.group(1) != null ? minutes(m.group(1), m.group(2)) : m.group(3) != null ? minutes(m.group(3), m.group(4)) : 25;
    }
    private static int minutes(String n, String u) { int x = number(n), per = u.matches("hour|jam") ? 60 : u.matches("minute|menit") ? 1 : 0; return x < 0 ? per / 2 : per == 0 ? Math.max(1, x / 60) : x * per; }

    /** What "take me to" may be about on the tablet itself, or nothing. */
    static String place(Command c) { return c.with == null ? "" : c.with.optString("maybe"); }

    /** Whether this describes something you can see, such as "the video with the bald guy", and not a title to search for. */
    static boolean shown(String s) { return plain(s).matches("(?:.* )?(?:(?:the |that |this |a )?(?:videos?|clip|one|thing|picture|thumbnail|song|post) (?:with|where|that|about|of|in|on|by|yang|next|below|above)|(?:first|second|third|fourth|last|top|bottom|left|right|middle|next) (?:video|one|clip|song|post|result)|video (?:pertama|kedua|terakhir|itu|ini|yang))(?: .*)?"); }
    static boolean yes(String said) { return clean(said).matches("(yes|yeah|yep|yup|ya|sure|ok|okay|correct|right|go|do it|go ahead|confirm|call|iya|yoi|oke|okey|boleh|lanjut|betul|benar|silakan)( .*)?") && !no(said); }
    static boolean no(String said) { return clean(said).matches("(.* )?(no|nope|don't|do not|stop|cancel|wrong|wait|never ?mind|tidak|tak|(e?ng)?gak?|ndak|jangan|batal|bukan|salah|tunggu|berhenti)( .*)?"); }
    private static final Pattern UPSET = Pattern.compile("(no|nope|wrong|not (that|this|him|her|what)|i said|i meant|i mean|that s (not|wrong)|that is (not|wrong)|try again|do it (again|properly)|you (didn t|did not|got it wrong)|still|actually|bukan|salah|maksudku|coba lagi)( .*)?|.*( instead| wrong| not what i (said|asked|meant)( .*)?)");
    /** Whether you are putting it right: you say it is wrong, or say nearly the same thing again. */
    static boolean unhappy(String said, String before) {
        String s = plain(said); if (UPSET.matcher(s).matches()) return true;
        java.util.List<String> a = new ArrayList<>(java.util.Arrays.asList(s.split(" "))), b = java.util.Arrays.asList(plain(before).split(" ")); int same = 0; for (String w : a) if (b.contains(w)) same++;
        return a.size() > 2 && same * 10 >= Math.max(a.size(), b.size()) * 7;
    }
    private static final java.util.Set<String> SMALL = new java.util.HashSet<>(java.util.Arrays.asList(("yes yeah yep yup ya sure ok okay correct right go do it ahead confirm call send that this is s please him her them the a one jarvis boss thanks thank you i said no nope don t dont not stop cancel wrong wait never mind nevermind um uh hmm eh oh and to now just want tell text message tap press "
            + "iya yoi oke okey boleh lanjut betul benar silakan tidak tak engga enggak ngga nggak ga gak ndak jangan batal bukan salah tunggu berhenti kirim aja dong deh sih itu ini dia nya yang ke sekarang makasih").split(" ")));
    private static final Pattern LEAD = Pattern.compile("(?i)^(?:(?:no|nope|yes|yeah|yep|sure|ok|okay|wait|stop|cancel|actually|sorry|um|uh|oh|but|not (?:to )?(?:him|her|them|that|this|it|that one|this one)|wrong (?:person|one|chat)|tidak|enggak|nggak|gak|bukan(?: (?:dia|itu|yang itu))?|jangan|salah|eh|tapi)\\b[,.! ]*)+");
    /** What you want instead, when an answer to a yes or no question says more than yes or no. "No, tell Nadia" is a change of plan, and so is "yes, but to Nadia". Empty when it was just an answer. */
    static String change(String said, String question) {
        java.util.Set<String> known = new java.util.HashSet<>(java.util.Arrays.asList(plain(question).split(" "))); boolean fresh = false;
        for (String w : plain(said).split(" ")) if (!w.isEmpty() && !SMALL.contains(w) && !known.contains(w)) fresh = true;
        return fresh ? LEAD.matcher(said.trim()).replaceFirst("").trim() : "";
    }
    private static final Pattern TOWARDS = Pattern.compile("(?i)^(?:(?:please|just|can you|i (?:mean|meant|said)|maksudku|maksudnya|send|text|tell|message|give|kirim|it'?s|that'?s|it|that|this|to|for|the|my|ke|buat|untuk|kasih)\\s+)*(\\S+(?: \\S+){0,3}?)(?: instead| please| aja| dong)?$");
    private static final Pattern REWORD = Pattern.compile("(?i)^(?:please |just |can you |tolong )*(?:say|write|change it to|make it say|put|bilang|tulis|ganti jadi|ganti)[:,]? (.+?)(?:,? (?:instead|please|aja|dong|saja))?[.]?$");
    /** The new words in "no, say good morning instead". Null when it needs thinking, such as "say it nicer" or "say that I'm late". */
    static String reworded(String change) {
        Matcher m = REWORD.matcher(change.trim()); return !m.matches() || plain(m.group(1)).matches("(it|that|this|to|if|whether|something|sorry for me|about|the same|in|him|her|them|kalau|itu|ini|yang|pakai)( .*)?") ? null : m.group(1).trim();
    }
    /** The person in "no, it's for Nadia", out of the names you have. Null when you said more than a name. */
    static String instead(String change, List<String> names) {
        Matcher m = TOWARDS.matcher(change.trim().replaceAll("[.!?]+$", "")); if (!m.matches()) return null;
        String who = plain(m.group(1)); for (String x : names) { String p = plain(x); if (who.length() > 1 && (p.equals(who) || (p + " ").startsWith(who + " "))) return m.group(1); } return null;
    }
    /** Things that are hard to undo, so Jarvis asks first. */
    static boolean risky(String label) { return RISKY.matcher(label.toLowerCase(Locale.ENGLISH)).find(); }
    static boolean wipes(String label) { return label.toLowerCase(Locale.ENGLISH).matches("(?s).*\\b(delete|remove|trash|erase|hapus|buang)\\b.*"); }
    /** Ordinary settings pages can be changed back easily, so moving around there needs no yes each time. Resetting and removing still do. */
    static boolean harmless(CharSequence pkg) { return pkg != null && pkg.toString().equals("com.android.settings"); }
    /** Places where any tap could change the tablet itself. */
    static boolean careful(CharSequence pkg) { return pkg != null && pkg.toString().matches("(?i).*(\\.settings|packageinstaller|permissioncontroller|com\\.android\\.vending|jarvis).*"); }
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

    /** Only small letters and numbers with single spaces, without accents. It is used on every name there is, so it is written to be quick. */
    static String plain(String s) {
        boolean easy = true; for (int i = 0; i < s.length() && easy; i++) easy = s.charAt(i) < 128;
        if (!easy) s = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).toLowerCase(Locale.ENGLISH);
        StringBuilder b = new StringBuilder(s.length()); boolean gap = false;
        for (int i = 0, c; i < s.length(); i += Character.charCount(c)) {
            c = s.codePointAt(i); int t = Character.getType(c);
            if (t == Character.NON_SPACING_MARK || t == Character.ENCLOSING_MARK || t == Character.COMBINING_SPACING_MARK) continue;
            if (!Character.isLetter(c) && t != Character.DECIMAL_DIGIT_NUMBER && t != Character.LETTER_NUMBER && t != Character.OTHER_NUMBER) { gap = true; continue; }
            if (gap && b.length() > 0) b.append(' ');
            gap = false; b.appendCodePoint(easy && c >= 'A' && c <= 'Z' ? c + 32 : c);
        }
        return b.toString();
    }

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
