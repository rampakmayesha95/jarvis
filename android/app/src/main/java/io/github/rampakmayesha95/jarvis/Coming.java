package io.github.rampakmayesha95.jarvis;

import android.content.Context;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

/** What is coming up: your reminders and your Spectrum deadlines in one list, soonest first. */
final class Coming {
    String text, from; long at; Spectrum.Due due;
    ZonedDateTime when() { return Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()); }
    static List<Coming> list(Context c) {
        List<Coming> l = new ArrayList<>(); long now = System.currentTimeMillis();
        for (Spectrum.Due d : Spectrum.ahead(c)) { Coming x = new Coming(); x.text = d.name; x.from = d.course; x.at = d.at; x.due = d; l.add(x); }
        for (Remind.One r : Remind.all(c)) if (r.at > now) { Coming x = new Coming(); x.text = r.text; x.from = r.repeat.isEmpty() ? "Reminder" : "Repeats"; x.at = r.at; l.add(x); }
        l.sort(java.util.Comparator.comparingLong(x -> x.at)); return l;
    }
}
