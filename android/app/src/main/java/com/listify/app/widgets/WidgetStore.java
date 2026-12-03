package com.listify.app.widgets;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Archivio dei widget sul dispositivo (SharedPreferences, privato dell'app).
 * - snapshot: riepilogo dei dati inviato dall'app a ogni modifica;
 * - pending: spunte fatte dal widget "Lista" e non ancora applicate all'archivio di Listify.
 *   Restano finché l'app non le conferma (ack), quindi non si perdono se l'app è chiusa;
 * - config: progetto o lista scelti per ogni widget.
 */
public final class WidgetStore {

    private static final String PREFS = "listify_widgets";
    private static final String KEY_SNAPSHOT = "snapshot";
    private static final String KEY_PENDING = "pending";
    private static final String KEY_SEQ = "pending_seq";

    private WidgetStore() {}

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** Salva il riepilogo e toglie dalla coda le spunte già applicate dall'app. */
    public static synchronized void saveSnapshot(Context c, String json, JSONArray ack) {
        JSONArray pending = pending(c);
        JSONArray kept = new JSONArray();
        for (int i = 0; i < pending.length(); i++) {
            JSONObject a = pending.optJSONObject(i);
            if (a != null && !contains(ack, a.optString("id"))) kept.put(a);
        }
        prefs(c).edit().putString(KEY_SNAPSHOT, json).putString(KEY_PENDING, kept.toString()).apply();
    }

    /** Riepilogo con le spunte in attesa già applicate (null se l'app non l'ha ancora inviato). */
    public static synchronized JSONObject snapshot(Context c) {
        String raw = prefs(c).getString(KEY_SNAPSHOT, null);
        if (raw == null) return null;
        try {
            JSONObject snap = new JSONObject(raw);
            applyPending(snap, pending(c));
            return snap;
        } catch (Exception e) {
            return null;
        }
    }

    public static synchronized JSONArray pending(Context c) {
        try {
            return new JSONArray(prefs(c).getString(KEY_PENDING, "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    /** Aggiunge (o sostituisce) la spunta di un elemento. */
    public static synchronized void addPending(Context c, String listId, String itemId, boolean done) {
        try {
            SharedPreferences p = prefs(c);
            long seq = p.getLong(KEY_SEQ, 0) + 1;
            JSONArray current = pending(c);
            JSONArray next = new JSONArray();
            for (int i = 0; i < current.length(); i++) {
                JSONObject a = current.optJSONObject(i);
                if (a == null) continue;
                if (listId.equals(a.optString("listId")) && itemId.equals(a.optString("itemId"))) continue;
                next.put(a);
            }
            JSONObject action = new JSONObject();
            action.put("id", "w" + seq);
            action.put("listId", listId);
            action.put("itemId", itemId);
            action.put("done", done);
            next.put(action);
            p.edit().putLong(KEY_SEQ, seq).putString(KEY_PENDING, next.toString()).apply();
        } catch (Exception ignored) {}
    }

    public static void setConfig(Context c, int widgetId, String value) {
        prefs(c).edit().putString("config_" + widgetId, value).apply();
    }

    public static String getConfig(Context c, int widgetId) {
        return prefs(c).getString("config_" + widgetId, null);
    }

    public static void removeConfig(Context c, int widgetId) {
        prefs(c).edit().remove("config_" + widgetId).apply();
    }

    private static boolean contains(JSONArray arr, String value) {
        if (arr == null) return false;
        for (int i = 0; i < arr.length(); i++) if (value.equals(arr.optString(i))) return true;
        return false;
    }

    /** Applica le spunte in attesa a liste e progressi dei progetti collegati. */
    private static void applyPending(JSONObject snap, JSONArray pending) throws Exception {
        JSONArray lists = snap.optJSONArray("lists");
        JSONArray projects = snap.optJSONArray("projects");
        if (lists == null) return;
        for (int p = 0; p < pending.length(); p++) {
            JSONObject a = pending.optJSONObject(p);
            if (a == null) continue;
            for (int l = 0; l < lists.length(); l++) {
                JSONObject list = lists.getJSONObject(l);
                if (!a.optString("listId").equals(list.optString("id"))) continue;
                JSONArray items = list.optJSONArray("items");
                if (items == null) continue;
                for (int i = 0; i < items.length(); i++) {
                    JSONObject item = items.getJSONObject(i);
                    if (!a.optString("itemId").equals(item.optString("id"))) continue;
                    boolean done = a.optBoolean("done");
                    if (item.optBoolean("done") == done) continue;
                    item.put("done", done);
                    int delta = done ? 1 : -1;
                    list.put("done", list.optInt("done") + delta);
                    String projectId = list.optString("projectId", "");
                    if (projects != null && !projectId.isEmpty() && !"null".equals(projectId)) {
                        for (int k = 0; k < projects.length(); k++) {
                            JSONObject pr = projects.getJSONObject(k);
                            if (projectId.equals(pr.optString("id"))) pr.put("done", pr.optInt("done") + delta);
                        }
                    }
                }
            }
        }
    }
}
