package io.github.rampakmayesha95.jarvis;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads what to remember and when from one sentence, in English or Indonesian. When there is no clear time it says so, and never makes one up. */
final class When {
    String what = "", repeat = ""; ZonedDateTime at; boolean day, over; // day: a day was said, but no time yet. over: that time has passed. repeat: day, workday or week

    private static final java.util.Map<String, Integer> NUMBER = new java.util.HashMap<>(), LENGTH = new java.util.HashMap<>();
    static {
        String[] en = "zero one two three four five six seven eight nine ten eleven twelve thirteen fourteen fifteen sixteen seventeen eighteen nineteen".split(" "), id = "nol satu dua tiga empat lima enam tujuh delapan sembilan sepuluh sebelas".split(" "), tens = "twenty thirty forty fifty sixty seventy eighty ninety".split(" ");
        for (int i = 0; i < en.length; i++) NUMBER.put(en[i], i); for (int i = 0; i < id.length; i++) NUMBER.put(id[i], i); for (int i = 0; i < tens.length; i++) NUMBER.put(tens[i], 20 + i * 10); NUMBER.put("fourty", 40); NUMBER.put("seratus", 100);
        for (String x : "second seconds sec secs detik s".split(" ")) LENGTH.put(x, 1); for (String x : "minute minutes min mins menit menitan m".split(" ")) LENGTH.put(x, 60); for (String x : "hour hours hr hrs jam h".split(" ")) LENGTH.put(x, 3600);
    }
    /** How long was said, in seconds, or 0. A small brain is bad at sums, so the length of a timer always comes from here. */
    static int length(String said) {
        double all = 0, now = -1; int last = 0; boolean one = false;
        String[] w = said.toLowerCase(java.util.Locale.ENGLISH).replaceAll("(\\d),(\\d)", "$1.$2").replaceAll("(\\d)([a-z])", "$1 $2").replaceAll("[^a-z0-9.]+|\\.(?!\\d)", " ").trim().split(" +");
        for (int i = 0; i < w.length; i++) {
            String x = w[i]; Integer n = NUMBER.get(x), per = LENGTH.get(x);
            if (x.matches("\\d{1,5}(\\.\\d+)?")) { now = Double.parseDouble(x); one = false; }
            else if (n != null) { now = now >= 20 && now % 10 == 0 && n < 10 ? now + n : n; one = false; }
            else if (x.equals("belas") && now > 0) now += 10;
            else if (x.equals("puluh") && now > 0) now *= 10;
            else if (x.equals("hundred") && (now > 0 || one)) now = Math.max(1, now) * 100;
            else if (x.equals("a") || x.equals("an")) one = true;
            else if (x.matches("half|setengah|stengah|quarter|seperempat")) {
                double part = x.matches("half|s.*engah") ? .5 : .25; boolean ahead = false; for (int k = i + 1; k < w.length && k <= i + 3; k++) if (LENGTH.containsKey(w[k])) { ahead = true; break; } else if (!w[k].matches("an?|of|the")) break;
                if (last > 0 && !ahead) { all += last * part; last = 0; now = -1; } else now = Math.max(0, now) + part; one = false;
            }
            else if (x.equals("sejam")) { all += 3600; last = 3600; } else if (x.equals("semenit")) { all += 60; last = 60; }
            else if (per != null) { if (now > 0 || one) { all += (now > 0 ? now : 1) * per; last = per; } now = -1; one = false; }
            else if (!x.matches("and|of|dan|the")) { now = -1; one = false; last = 0; }
        }
        return (int) Math.round(all);
    }

    private static final int CI = Pattern.CASE_INSENSITIVE;
    private static final String N = "(\\d{1,4}|half an|half a|an?|one|two|three|four|five|six|seven|eight|nine|ten|fifteen|twenty|thirty|forty five|forty|setengah|se|satu|dua|tiga|empat|lima|enam|tujuh|delapan|sembilan|sepuluh|lima belas|dua puluh|tiga puluh)",
        U = "(seconds?|secs?|minutes?|mins?|hours?|days?|weeks?|detik|menit|jam|hari|minggu)",
        H = "(\\d{1,2}|one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve|satu|dua|tiga|empat|lima|enam|tujuh|delapan|sembilan|sepuluh|sebelas)(?:(?:\\.|:)(\\d{2}))?",
        PART = "(a\\.?\\s?m\\b\\.?|p\\.?\\s?m\\b\\.?|in the morning|in the afternoon|in the evening|at night|pagi|siang|sore|malam)";
    private static final Pattern START = Pattern.compile("\\b(?:(?:please |can you |could you |tolong )*(?:remind me|set (?:a |me a )?reminder|make (?:a |me a )?reminder|(?:ingatkan|ingetin|ingatin)(?: (?:aku|saya|gue|gw|gua))?|(?:buat|pasang)(?:kan)? pengingat))\\b", CI),
        SOON = Pattern.compile("\\b(?:(?:in|dalam) " + N + " ?" + U + "\\b(?: lagi)?|" + N + " ?" + U + " (?:from now|lagi)\\b)", CI),
        CLOCK = Pattern.compile("\\b(?:(?:at|by|jam|pukul) " + H + "(?:\\s?" + PART + ")?(?!\\w|:)|" + H + "\\s?" + PART + "|(\\d{1,2})(?:\\.|:)(\\d{2})(?!\\w|:)|(?:at )?(noon|midnight|tengah malam|tengah hari))", CI),
        DAY = Pattern.compile("\\b(?:on |this |next |hari |pada )?(day after tomorrow|tomorrow|today|tonight|lusa|besok|hari ini|nanti malam|malam ini|monday|tuesday|wednesday|thursday|friday|saturday|sunday|senin|selasa|rabu|kamis|jum'?at|sabtu|minggu)\\b(?!'s)(?: (morning|afternoon|evening|night|pagi|siang|sore|malam)\\b)?", CI),
        DATE = Pattern.compile("\\b(?:on |the |pada |tanggal )*(?:(\\d{1,2})(?:st|nd|rd|th)?(?: of)? " + months() + "|" + months() + " (\\d{1,2})(?:st|nd|rd|th)?)\\b", CI);
    private static final Pattern NTH = Pattern.compile("\\b(?:on the (\\d{1,2})(?:st|nd|rd|th)|(?:pada )?(?:tanggal|tgl) (\\d{1,2}))\\b", CI);
    private static final Pattern EVERY = Pattern.compile("\\b(?:every ?|each |setiap |tiap )(day|weekday|workday|morning|evening|night|hari kerja|hari(?! (?:senin|selasa|rabu|kamis|jum|sabtu|minggu))|pagi|malam|(?:hari )?(?:monday|tuesday|wednesday|thursday|friday|saturday|sunday|senin|selasa|rabu|kamis|jum'?at|sabtu|minggu))\\b|\\b(daily)\\b", CI);
    private static String months() { return "(jan(?:uary|uari)?|feb(?:ruary|ruari)?|mar(?:ch|et)?|apr(?:il)?|may|mei|june?|juni|july?|juli|aug(?:ust)?|agustus|sep(?:t|tember)?|oct(?:ober)?|oktober|nov(?:ember)?|dec(?:ember)?|desember)"; }

    static boolean asks(String said) { return START.matcher(said).find(); }

    static When read(String said, ZonedDateTime now) {
        When w = new When();
        String s = START.matcher(said).replaceFirst(" \u0001 ").replaceAll("[?!]|[.,](?=\\s|$)", " ").replaceAll("\\s+", " ");
        Matcher m = last(EVERY, s); String often = "";
        if (m != null) {
            String e = m.group(1) == null ? "day" : m.group(1).toLowerCase(Locale.ENGLISH); w.repeat = e.matches("weekday|workday|hari kerja") ? "workday" : e.matches("day|hari|morning|evening|night|pagi|malam") ? "day" : "week";
            s = w.repeat.equals("week") ? s.substring(0, m.start()) + " " + e + " " + s.substring(m.end()) : cut(s, m); if (e.matches("morning|evening|night|pagi|malam")) often = e;
        }
        m = last(SOON, s);
        if (m != null) {
            String u = (m.group(2) != null ? m.group(2) : m.group(4)).toLowerCase(Locale.ENGLISH); double n = number(m.group(1) != null ? m.group(1) : m.group(3));
            long sec = Math.round(n * (u.startsWith("s") || u.equals("detik") ? 1 : u.startsWith("min") && !u.equals("minggu") || u.equals("menit") ? 60 : u.startsWith("h") && !u.equals("hari") || u.equals("jam") ? 3600 : u.startsWith("d") || u.equals("hari") ? 86400 : 604800));
            s = cut(s, m); if (sec > 0) w.at = now.plusSeconds(sec);
        } else {
            LocalDate on = null; String part = often;
            m = last(DATE, s);
            if (m != null) {
                int d = Integer.parseInt(m.group(1) != null ? m.group(1) : m.group(4)), mo = month(m.group(2) != null ? m.group(2) : m.group(3));
                try { on = LocalDate.of(now.getYear(), mo, d); if (on.isBefore(now.toLocalDate())) on = on.plusYears(1); s = cut(s, m); } catch (java.time.DateTimeException e) { on = null; }
            }
            if (on == null && (m = last(NTH, s)) != null) {
                int d = Integer.parseInt(m.group(1) != null ? m.group(1) : m.group(2)); LocalDate t = now.toLocalDate();
                for (int i = 0; i < 3 && on == null && d > 0 && d < 32; i++) { LocalDate f = t.withDayOfMonth(1).plusMonths(i); if (d <= f.lengthOfMonth() && !f.withDayOfMonth(d).isBefore(t)) on = f.withDayOfMonth(d); }
                if (on != null) s = cut(s, m);
            }
            if (on == null && (m = last(DAY, s)) != null) {
                String d = m.group(1).toLowerCase(Locale.ENGLISH); part = m.group(2) == null ? "" : m.group(2).toLowerCase(Locale.ENGLISH); LocalDate t = now.toLocalDate();
                if (d.matches("tonight|nanti malam|malam ini")) { on = t; part = "night"; } else if (d.matches("today|hari ini")) on = t; else if (d.matches("tomorrow|besok")) on = t.plusDays(1); else if (d.matches("day after tomorrow|lusa")) on = t.plusDays(2);
                else { int want = weekday(d), ahead = (want - t.getDayOfWeek().getValue() + 7) % 7; on = t.plusDays(ahead == 0 ? 7 : ahead); }
                s = cut(s, m);
            }
            m = last(CLOCK, s);
            if (m != null) {
                int h, min; String p = part;
                if (m.group(9) != null) { boolean night = m.group(9).toLowerCase(Locale.ENGLISH).matches("midnight|tengah malam"); h = night ? 0 : 12; min = 0; p = "exact"; if (night && on != null) on = on.plusDays(1); }
                else {
                    String hs = m.group(1) != null ? m.group(1) : m.group(4) != null ? m.group(4) : m.group(7), ms = m.group(1) != null ? m.group(2) : m.group(4) != null ? m.group(5) : m.group(8), x = m.group(1) != null ? m.group(3) : m.group(6);
                    h = (int) number(hs); min = ms == null ? 0 : Integer.parseInt(ms); if (x != null) p = x.toLowerCase(Locale.ENGLISH).replaceAll("[.\\s]", "");
                }
                if (h < 24 && min < 60) {
                    s = cut(s, m);
                    boolean am = p.matches("am|inthemorning|morning|pagi"), late = p.matches("pm|intheafternoon|intheevening|atnight|afternoon|evening|night|sore|malam|siang");
                    if (am && h == 12) h = 0; else if (late && h < 12 && !(p.equals("siang") && h >= 10)) h += 12;
                    boolean open = !am && !late && !p.equals("exact") && h >= 1 && h <= 12; // 8 could be morning or evening
                    LocalDate d = on == null ? now.toLocalDate() : on; ZonedDateTime t = d.atTime(LocalTime.of(h, min)).atZone(now.getZone());
                    if (open) { // without a day it is the next time the clock shows this. With a day it is the waking hour, and Jarvis says it out loud so you can correct it
                        if (h == 12) h = 12; else if (on != null && !on.equals(now.toLocalDate()) && h < 7) h += 12;
                        t = d.atTime(LocalTime.of(h, min)).atZone(now.getZone());
                        if (!t.isAfter(now) && h < 12) t = t.plusHours(12);
                    }
                    if (!t.isAfter(now) && on == null) t = d.plusDays(1).atTime(open ? LocalTime.of(h, min) : t.toLocalTime()).atZone(now.getZone());
                    if (t.isAfter(now)) w.at = t; else w.over = true;
                }
            } else w.day = on != null;
        }
        if (w.at != null && w.repeat.equals("workday") && w.at.getDayOfWeek().getValue() > 5) w.at = next(w.at, w.repeat, now);
        s = s.replaceFirst("^.*\u0001", mark(s)).replaceAll("\\s+", " ").trim();
        for (String b = ""; !b.equals(s); ) { b = s; s = s.replaceFirst("(?i)^(?:to|that|about|for|untuk|buat|supaya|kalau|tentang|and|please|hey|jarvis|me)\\b[, ]*", "").replaceFirst("(?i)[, ]*\\b(?:on|at|by|to|pada|please|jarvis|boss)$", "").trim(); }
        w.what = s; return w;
    }
    /** Words said before "remind me" are part of it only when they say something, as in "tomorrow I have a quiz, remind me at 7". */
    private static String mark(String s) { int i = s.indexOf('\u0001'); String b = i < 0 ? "" : s.substring(0, i).trim(), a = i < 0 ? "" : s.substring(i + 1).trim(); return a.matches("(?i)(?:(?:to|about|that|on|at|untuk|buat) ?)*") ? Matcher.quoteReplacement(b) : ""; }

    private static Matcher last(Pattern p, String s) { Matcher m = p.matcher(s); int at = -1; while (m.find()) at = m.start(); return at >= 0 && m.find(at) ? m : null; }
    private static String cut(String s, Matcher m) { return s.substring(0, m.start()) + " " + s.substring(m.end()); }
    private static int month(String m) { return " jan feb mar apr may jun jul aug sep oct nov dec".indexOf(m.toLowerCase(Locale.ENGLISH).substring(0, 3).replace("mei", "may").replace("agu", "aug").replace("okt", "oct").replace("des", "dec")) / 4 + 1; }
    private static int weekday(String d) { String[] a = {"monday senin", "tuesday selasa", "wednesday rabu", "thursday kamis", "friday jumat", "saturday sabtu", "sunday minggu"}; for (int i = 0; i < 7; i++) if (a[i].contains(d.replace("'", ""))) return DayOfWeek.of(i + 1).getValue(); return 1; }
    private static double number(String n) {
        n = n.toLowerCase(Locale.ENGLISH); if (n.matches("\\d+")) return Integer.parseInt(n);
        String[] w = {"a", "an", "se", "one two three four five six seven eight nine ten eleven twelve", "satu dua tiga empat lima enam tujuh delapan sembilan sepuluh sebelas"};
        if (n.matches("half an?|setengah")) return .5; if (n.matches("an?|se")) return 1;
        for (int i = 3; i < 5; i++) { String[] l = w[i].split(" "); for (int k = 0; k < l.length; k++) if (l[k].equals(n)) return k + 1; }
        switch (n) { case "fifteen": case "lima belas": return 15; case "twenty": case "dua puluh": return 20; case "thirty": case "tiga puluh": return 30; case "forty": return 40; case "forty five": return 45; default: return 0; }
    }

    /** The next time after this one. */
    static ZonedDateTime next(ZonedDateTime t, String repeat, ZonedDateTime now) {
        do { t = t.plusDays(repeat.equals("week") ? 7 : 1); } while (!t.isAfter(now) || repeat.equals("workday") && t.getDayOfWeek().getValue() > 5);
        return t;
    }

    /** Such as "tomorrow at 8:00 PM". */
    static String say(ZonedDateTime t, ZonedDateTime now) {
        long d = java.time.temporal.ChronoUnit.DAYS.between(now.toLocalDate(), t.toLocalDate());
        return (d == 0 ? "today" : d == 1 ? "tomorrow" : t.format(DateTimeFormatter.ofPattern(d < 7 ? "EEEE" : "EEEE d MMMM", Locale.ENGLISH))) + " at " + t.format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH));
    }
}
