package io.github.rampakmayesha95.jarvis;

import static org.junit.Assert.*;
import java.time.*;
import org.junit.Test;

/** Now is Monday 28 December 2026, 14:00. */
public class WhenTest {
    private final ZonedDateTime now = ZonedDateTime.of(2026, 12, 28, 14, 0, 0, 0, ZoneId.of("Asia/Kuala_Lumpur"));

    @Test public void lengths() {
        String[][] all = {{"ten minutes for the noodles", "600"}, {"give me five minutes on the clock", "300"}, {"half an hour", "1800"}, {"an hour and a half please", "5400"}, {"one and a half hours", "5400"}, {"1.5 hours", "5400"}, {"twenty five minutes", "1500"}, {"forty-five min", "2700"}, {"90 seconds", "90"}, {"an hour and twenty minutes", "4800"}, {"two hours and five minutes", "7500"}, {"a quarter of an hour", "900"}, {"setengah jam", "1800"}, {"dua puluh lima menit buat mie", "1500"}, {"lima belas menit", "900"}, {"sebelas menit", "660"}, {"sejam setengah", "5400"}, {"satu jam setengah", "5400"}, {"semenit", "60"}, {"10m", "600"}, {"two and a half minutes", "150"}, {"a hundred seconds", "100"}, {"three eggs for seven minutes", "420"},
            {"put the noodles on", "0"}, {"bangunin jam 6", "0"}, {"the second one", "0"}, {"wake me at 7", "0"}, {"", "0"}};
        for (String[] a : all) org.junit.Assert.assertEquals(a[0], Integer.parseInt(a[1]), When.length(a[0]));
    }

    @Test public void readsWhatAndWhen() {
        String[][] all = {
            {"remind me to call mum at 8 pm", "call mum", "2026-12-28T20:00"}, {"remind me to call mum at 8", "call mum", "2026-12-28T20:00"}, {"remind me at 3 to drink water", "drink water", "2026-12-28T15:00"},
            {"Remind me to submit the ERD tomorrow at 9", "submit the ERD", "2026-12-29T09:00"}, {"remind me tomorrow at 3 to print the form", "print the form", "2026-12-29T15:00"}, {"remind me in 20 minutes to check the oven", "check the oven", "2026-12-28T14:20"},
            {"remind me to stretch in half an hour", "stretch", "2026-12-28T14:30"}, {"remind me to read chapter 5 at 7:30 pm", "read chapter 5", "2026-12-28T19:30"}, {"remind me about the meeting on Friday at 10 a.m.", "the meeting", "2027-01-01T10:00"},
            {"remind me on 3 January at 4 pm to renew my pass", "renew my pass", "2027-01-03T16:00"}, {"set a reminder for lab report at 11:15 tonight", "lab report", "2026-12-28T23:15"}, {"remind me to pray at noon", "pray", "2026-12-29T12:00"},
            {"remind me to buy milk and eggs at 5", "buy milk and eggs", "2026-12-28T17:00"}, {"tomorrow at 7 am remind me to jog", "jog", "2026-12-29T07:00"}, {"I have a quiz tomorrow, remind me at 9 pm", "I have a quiz", "2026-12-29T21:00"},
            {"ingetin aku jam 8 malam buat belajar", "belajar", "2026-12-28T20:00"}, {"ingatkan saya besok jam 9 pagi untuk kirim email", "kirim email", "2026-12-29T09:00"}, {"ingetin aku 10 menit lagi buat angkat jemuran", "angkat jemuran", "2026-12-28T14:10"},
            {"ingetin gue makan siang jam 12 besok", "makan siang", "2026-12-29T12:00"}, {"ingatkan aku setengah jam lagi untuk istirahat", "istirahat", "2026-12-28T14:30"}, {"ingetin aku hari jumat jam 4 sore kumpul", "kumpul", "2027-01-01T16:00"},
            {"ingetin aku bayar kos tanggal 1 jam 9 pagi", "bayar kos", "2027-01-01T09:00"}, {"remind me on the 30th at 2 pm to pay rent", "pay rent", "2026-12-30T14:00"},
            {"remind me to finish tomorrow's report at 6", "finish tomorrow's report", "2026-12-28T18:00"}, {"remind me in two hours to email Dr Lim", "email Dr Lim", "2026-12-28T16:00"}, {"remind me at 14:30 to join the call", "join the call", "2026-12-28T14:30"}};
        StringBuilder bad = new StringBuilder();
        for (String[] a : all) { assertTrue(a[0], When.asks(a[0])); When w = When.read(a[0], now); String got = w.what + " | " + (w.at == null ? "no time" : w.at.toLocalDateTime()); if (!got.equals(a[1] + " | " + a[2])) bad.append(a[0]).append(" => ").append(got).append(", wanted ").append(a[2]).append('\n'); }
        assertEquals("", bad.toString());
    }

    @Test public void repeats() {
        String[][] all = {{"remind me every day at 7 am to take vitamins", "take vitamins", "day", "2026-12-29T07:00"}, {"remind me to check Spectrum every weekday at 8:30 am", "check Spectrum", "workday", "2026-12-29T08:30"}, {"remind me every Friday at 1 pm to pack for home", "pack for home", "week", "2027-01-01T13:00"},
            {"ingetin aku tiap hari jam 9 malam buat baca", "baca", "day", "2026-12-28T21:00"}, {"remind me to water the plants every morning at 7", "water the plants", "day", "2026-12-29T07:00"}, {"ingatkan saya setiap hari senin jam 8 pagi rapat", "rapat", "week", "2027-01-04T08:00"}};
        for (String[] a : all) { When w = When.read(a[0], now); assertEquals(a[0], a[1] + a[2] + a[3], w.what + w.repeat + (w.at == null ? "" : w.at.toLocalDateTime())); }
        ZonedDateTime friday = ZonedDateTime.of(2027, 1, 1, 8, 0, 0, 0, now.getZone());
        assertEquals("a weekday one skips the weekend", 4, When.next(friday, "workday", friday).getDayOfMonth());
    }

    @Test public void neverMakesUpATime() {
        for (String s : new String[]{"remind me to call mum", "remind me to call mum tomorrow", "ingetin aku besok pagi buat olahraga", "remind me to read 3 pages", "remind me to call at 25"}) assertNull(s, When.read(s, now).at);
        assertTrue(When.read("remind me to call mum tomorrow", now).day);
        assertEquals("2026-12-29T18:00", When.read("remind me to call mum tomorrow 6 pm", now).at.toLocalDateTime().toString()); // the answer is added to what you said first
        assertNull("already over", When.read("remind me to eat today at 9 am", now).at);
        for (String s : new String[]{"open youtube", "text Rani see you at 8", "set a timer for 5 minutes"}) assertFalse(s, When.asks(s));
        assertEquals("tomorrow at 9:00 AM", When.say(now.plusHours(19), now));
    }
}
