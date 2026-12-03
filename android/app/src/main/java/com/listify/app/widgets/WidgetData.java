package com.listify.app.widgets;

import com.listify.app.R;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/** Date locali, orari e toni: le stesse regole dell'app (date 'YYYY-MM-DD', ore 'HH:MM', settimana da lunedì). */
public final class WidgetData {

    static final Locale IT = Locale.ITALIAN;

    private WidgetData() {}

    static String key(Calendar cal) {
        return String.format(Locale.ROOT, "%04d-%02d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH));
    }

    static String todayKey() {
        return key(Calendar.getInstance());
    }

    static Calendar parse(String key) {
        Calendar cal = Calendar.getInstance();
        cal.clear();
        String[] p = key.split("-");
        cal.set(Integer.parseInt(p[0]), Integer.parseInt(p[1]) - 1, Integer.parseInt(p[2]), 0, 0, 0);
        return cal;
    }

    static String addDays(String key, int days) {
        Calendar cal = parse(key);
        cal.add(Calendar.DAY_OF_MONTH, days);
        return key(cal);
    }

    static String mondayOf(String key) {
        Calendar cal = parse(key);
        int dow = cal.get(Calendar.DAY_OF_WEEK); // domenica = 1
        int back = (dow + 5) % 7;
        cal.add(Calendar.DAY_OF_MONTH, -back);
        return key(cal);
    }

    /** Giorni tra due date (b - a). */
    static int diffDays(String a, String b) {
        long ms = parse(b).getTimeInMillis() - parse(a).getTimeInMillis();
        return (int) Math.round(ms / 86400000.0);
    }

    static boolean hasTime(JSONObject t) {
        String time = t.optString("time", "");
        return time.matches("\\d{2}:\\d{2}");
    }

    static int minutes(String time) {
        return Integer.parseInt(time.substring(0, 2)) * 60 + Integer.parseInt(time.substring(3, 5));
    }

    static long at(String date, int minutes) {
        Calendar cal = parse(date);
        cal.add(Calendar.MINUTE, minutes);
        return cal.getTimeInMillis();
    }

    static long start(JSONObject t) {
        return hasTime(t) ? at(t.optString("date"), minutes(t.optString("time"))) : at(t.optString("date"), 0);
    }

    /** Fine: endTime se valida, altrimenti +1 h (eventi) o +30 min (attività); senza orario, fine giornata. */
    static long end(JSONObject t) {
        if (!hasTime(t)) return at(t.optString("date"), 24 * 60);
        int s = minutes(t.optString("time"));
        String endTime = t.optString("endTime", "");
        int e = endTime.matches("\\d{2}:\\d{2}") && minutes(endTime) > s ? minutes(endTime) : s + ("event".equals(t.optString("kind")) ? 60 : 30);
        return at(t.optString("date"), e);
    }

    static List<JSONObject> items(JSONObject snap) {
        List<JSONObject> out = new ArrayList<>();
        JSONArray arr = snap == null ? null : snap.optJSONArray("items");
        if (arr == null) return out;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null) out.add(o);
        }
        return out;
    }

    static JSONObject find(JSONObject snap, String collection, String id) {
        JSONArray arr = snap == null ? null : snap.optJSONArray(collection);
        if (arr == null || id == null) return null;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null && id.equals(o.optString("id"))) return o;
        }
        return null;
    }

    /** "Ven 11 dic" */
    static String shortDay(String key) {
        String s = new SimpleDateFormat("EEE d MMM", IT).format(parse(key).getTime()).replace(".", "");
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    static String hhmm(long millis) {
        return new SimpleDateFormat("HH:mm", IT).format(millis);
    }

    static int toneBar(String tone) {
        switch (tone == null ? "" : tone) {
            case "sage": return R.drawable.widget_tone_sage;
            case "amber": return R.drawable.widget_tone_amber;
            case "rose": return R.drawable.widget_tone_rose;
            case "sky": return R.drawable.widget_tone_sky;
            case "plum": return R.drawable.widget_tone_plum;
            case "teal": return R.drawable.widget_tone_teal;
            case "indigo": return R.drawable.widget_tone_indigo;
            default: return R.drawable.widget_tone_lavender;
        }
    }
}
