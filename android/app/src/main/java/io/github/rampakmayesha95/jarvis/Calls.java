package io.github.rampakmayesha95.jarvis;

import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.provider.ContactsContract;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Finds people in your contacts and starts a WhatsApp call. Names and numbers stay on the tablet. */
final class Calls {
    static final String WHATSAPP = "com.whatsapp";

    static final class Person {
        final String name, number;
        final long row; // the direct WhatsApp call entry, or -1
        Person(String name, String number, long row) { this.name = name; this.number = number; this.row = row; }
    }

    static List<Person> people(Context c, boolean video) {
        List<Person> out = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        read(c, ContactsContract.Data.CONTENT_URI, new String[]{ContactsContract.Data.CONTACT_ID, ContactsContract.Data.DISPLAY_NAME, ContactsContract.Data._ID}, ContactsContract.Data.MIMETYPE + "=?", new String[]{"vnd.android.cursor.item/vnd.com.whatsapp." + (video ? "video" : "voip") + ".call"}, true, out, seen);
        read(c, ContactsContract.CommonDataKinds.Phone.CONTENT_URI, new String[]{ContactsContract.Data.CONTACT_ID, ContactsContract.Data.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NORMALIZED_NUMBER}, null, null, false, out, seen);
        return out;
    }

    /** People with a phone number, for writing a message. */
    static List<Person> numbers(Context c) {
        List<Person> out = new ArrayList<>();
        read(c, ContactsContract.CommonDataKinds.Phone.CONTENT_URI, new String[]{ContactsContract.Data.CONTACT_ID, ContactsContract.Data.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NORMALIZED_NUMBER}, null, null, false, out, new HashSet<>());
        return out;
    }

    static Intent message(Person p, String text) { return new Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/" + p.number.replaceAll("\\D", "") + "?text=" + Uri.encode(text))).setPackage(WHATSAPP).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); }

    private static void read(Context c, Uri from, String[] cols, String where, String[] args, boolean direct, List<Person> out, Set<Long> seen) {
        try (Cursor q = c.getContentResolver().query(from, cols, where, args, null)) {
            while (q != null && q.moveToNext()) {
                String name = q.getString(1), number = direct ? null : q.getString(2);
                if (name == null || (!direct && number == null) || !seen.add(q.getLong(0))) continue;
                out.add(new Person(name, number, direct ? q.getLong(2) : -1));
            }
        }
    }

    static Intent direct(Person p, boolean video) {
        return new Intent(Intent.ACTION_VIEW).setDataAndType(Uri.withAppendedPath(ContactsContract.Data.CONTENT_URI, String.valueOf(p.row)), "vnd.android.cursor.item/vnd.com.whatsapp." + (video ? "video" : "voip") + ".call").setPackage(WHATSAPP).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    static Intent chat(Person p) { return new Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/" + p.number.replaceAll("\\D", ""))).setPackage(WHATSAPP).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); }
}
