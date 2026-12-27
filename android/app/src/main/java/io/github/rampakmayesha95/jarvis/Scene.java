package io.github.rampakmayesha95.jarvis;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Says what is on the screen the way a person would: one short sentence, and more only when asked. */
final class Scene {
    static String brief(String pkg, String app, List<String> words) {
        String p = pkg.toLowerCase(Locale.ROOT), all = ("\n" + String.join("\n", words) + "\n").toLowerCase(Locale.ROOT);
        if (p.contains("youtube.music") || p.contains("spotify")) return "You're on " + app + (all.contains("\npause") ? ", playing music." : ".");
        if (p.contains("youtube")) return "You're on YouTube" + (all.contains("\nvideo player") || all.contains("pause video") || all.contains("play video") ? ", watching a video." : all.contains("\nsearch youtube") && !all.contains("\nhome") ? ", searching." : ", looking for something to watch.");
        if (p.equals(Calls.WHATSAPP)) return "You're on WhatsApp" + (all.contains("\nvoice call\n") || all.contains("\nvideo call\n") ? ", in a chat." : ".");
        if (p.contains("docs.editors.docs") || p.contains("office.word")) return "You're in " + app + ", with a document.";
        if (p.contains("docs.editors.sheets") || p.contains("office.excel")) return "You're in " + app + ", with a spreadsheet.";
        if (p.contains("docs.editors.slides") || p.contains("office.powerpoint")) return "You're in " + app + ", with a presentation.";
        if (p.contains("chrome") || p.contains("sbrowser") || p.contains("firefox") || p.contains("emmx")) return "You're in " + app + ", on a web page.";
        if (p.contains("launcher")) return "You're on your home screen.";
        if (p.endsWith(".settings")) return "You're in Settings.";
        return "You're in " + app + ".";
    }

    /** The three most telling lines. Buttons, times and menus are left out. */
    static String details(List<String> words) {
        List<String> out = new ArrayList<>();
        for (String w : words) {
            String t = Mind.tidy(w.replaceAll("[^\\p{L}\\p{N}\\p{P}\\p{Sc}\\s]", ""));
            if (t.length() < 12 || !t.contains(" ") || t.matches("(?i).*\\b\\d+ (seconds?|minutes?) of .*|(go to|more|open|close|show|hide|navigate|tap|double tap|action|drag|add|share|video player)\\b.*|[\\d\\s\\p{P}]+(views|ago)?.*")) continue;
            t = t.replaceAll("(?i)\\s*-\\s*\\d+ (h|m|s|hours?|minutes?|seconds?)\\b.*$", "");
            if (t.length() > 60) t = t.substring(0, t.lastIndexOf(' ', 60) > 20 ? t.lastIndexOf(' ', 60) : 60);
            if (!out.contains(t)) out.add(t);
            if (out.size() == 3) break;
        }
        return out.isEmpty() ? "I can't make out more than that." : "I can see " + (out.size() == 1 ? out.get(0) : String.join(", ", out.subList(0, out.size() - 1)) + ", and " + out.get(out.size() - 1)) + ".";
    }
}
