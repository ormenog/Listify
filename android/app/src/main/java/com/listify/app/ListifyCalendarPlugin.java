package com.listify.app;

import android.Manifest;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.PermissionState;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import org.json.JSONObject;

/**
 * Sincronizzazione Listify → calendario del telefono (una sola direzione).
 *
 * Scrive, aggiorna ed elimina soltanto gli eventi di cui il JavaScript conosce l'id, cioè quelli creati
 * da Listify: ogni modifica o eliminazione verifica anche che l'evento appartenga al calendario scelto.
 * Nessun dato lascia il dispositivo: è il calendario (es. l'account Google del telefono) a gestire
 * l'eventuale sincronizzazione, secondo le impostazioni dell'utente.
 */
@CapacitorPlugin(
    name = "ListifyCalendar",
    permissions = { @Permission(alias = "calendar", strings = { Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR }) }
)
public class ListifyCalendarPlugin extends Plugin {

    private boolean hasPermission() {
        return getPermissionState("calendar") == PermissionState.GRANTED;
    }

    /** Calendari in cui l'utente può scrivere. */
    @PluginMethod
    public void listCalendars(PluginCall call) {
        if (!hasPermission()) {
            call.reject("Permesso calendario non concesso", "PERMISSION");
            return;
        }
        String[] projection = {
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.ACCOUNT_TYPE,
            CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL,
            CalendarContract.Calendars.VISIBLE,
            CalendarContract.Calendars.IS_PRIMARY,
        };
        JSArray calendars = new JSArray();
        try (
            Cursor c = getContext()
                .getContentResolver()
                .query(
                    CalendarContract.Calendars.CONTENT_URI,
                    projection,
                    CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL + " >= ?",
                    new String[] { String.valueOf(CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR) },
                    null
                )
        ) {
            while (c != null && c.moveToNext()) {
                JSObject cal = new JSObject();
                cal.put("id", String.valueOf(c.getLong(0)));
                cal.put("name", c.getString(1));
                cal.put("account", c.getString(2));
                cal.put("accountType", c.getString(3));
                cal.put("visible", c.getInt(5) == 1);
                cal.put("primary", !c.isNull(6) && c.getInt(6) == 1);
                calendars.put(cal);
            }
        } catch (Exception e) {
            call.reject("Impossibile leggere i calendari", "READ", e);
            return;
        }
        JSObject result = new JSObject();
        result.put("calendars", calendars);
        call.resolve(result);
    }

    /**
     * Applica un insieme di modifiche.
     * Opzioni: calendarId, upserts: [{ key, eventId?, title, description, location, start, end, allDay, timeZone, busy }],
     * deletes: [eventId]. Risultato: { saved: [{ key, eventId }], deleted: [eventId], failed: [{ key, message }] }.
     */
    @PluginMethod
    public void applyChanges(PluginCall call) {
        if (!hasPermission()) {
            call.reject("Permesso calendario non concesso", "PERMISSION");
            return;
        }
        String calendarIdRaw = call.getString("calendarId");
        long calendarId;
        try {
            calendarId = Long.parseLong(calendarIdRaw);
        } catch (Exception e) {
            call.reject("Calendario non valido", "CALENDAR");
            return;
        }
        if (!calendarExists(calendarId)) {
            call.reject("Calendario non trovato", "CALENDAR");
            return;
        }

        ContentResolver resolver = getContext().getContentResolver();
        JSArray saved = new JSArray();
        JSArray deleted = new JSArray();
        JSArray failed = new JSArray();

        JSArray deletes = call.getArray("deletes", new JSArray());
        for (int i = 0; i < deletes.length(); i++) {
            String id = deletes.optString(i, null);
            try {
                long eventId = Long.parseLong(id);
                if (eventCalendar(eventId) == calendarId) {
                    resolver.delete(ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId), null, null);
                }
                // Evento già assente (eliminato dall'utente) o di un altro calendario: nulla da fare
                deleted.put(id);
            } catch (Exception e) {
                JSObject f = new JSObject();
                f.put("eventId", id);
                f.put("message", String.valueOf(e.getMessage()));
                failed.put(f);
            }
        }

        JSArray upserts = call.getArray("upserts", new JSArray());
        for (int i = 0; i < upserts.length(); i++) {
            JSONObject u = upserts.optJSONObject(i);
            if (u == null) continue;
            String key = u.optString("key");
            try {
                ContentValues values = toValues(u, calendarId);
                long eventId = -1;
                String existing = u.optString("eventId", "");
                if (!existing.isEmpty()) {
                    long candidate = Long.parseLong(existing);
                    // Aggiorna solo se l'evento esiste ancora nello stesso calendario; altrimenti lo ricrea
                    if (eventCalendar(candidate) == calendarId) {
                        resolver.update(ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, candidate), values, null, null);
                        eventId = candidate;
                    }
                }
                if (eventId < 0) {
                    Uri uri = resolver.insert(CalendarContract.Events.CONTENT_URI, values);
                    if (uri == null) throw new IllegalStateException("Inserimento non riuscito");
                    eventId = ContentUris.parseId(uri);
                }
                JSObject s = new JSObject();
                s.put("key", key);
                s.put("eventId", String.valueOf(eventId));
                saved.put(s);
            } catch (Exception e) {
                JSObject f = new JSObject();
                f.put("key", key);
                f.put("message", String.valueOf(e.getMessage()));
                failed.put(f);
            }
        }

        JSObject result = new JSObject();
        result.put("saved", saved);
        result.put("deleted", deleted);
        result.put("failed", failed);
        call.resolve(result);
    }

    private ContentValues toValues(JSONObject u, long calendarId) {
        ContentValues v = new ContentValues();
        v.put(CalendarContract.Events.CALENDAR_ID, calendarId);
        v.put(CalendarContract.Events.TITLE, u.optString("title"));
        v.put(CalendarContract.Events.DESCRIPTION, u.optString("description"));
        v.put(CalendarContract.Events.EVENT_LOCATION, u.optString("location"));
        v.put(CalendarContract.Events.DTSTART, u.optLong("start"));
        v.put(CalendarContract.Events.DTEND, u.optLong("end"));
        boolean allDay = u.optBoolean("allDay");
        v.put(CalendarContract.Events.ALL_DAY, allDay ? 1 : 0);
        // Gli eventi "tutto il giorno" vanno espressi in UTC (mezzanotte → mezzanotte)
        v.put(CalendarContract.Events.EVENT_TIMEZONE, allDay ? "UTC" : u.optString("timeZone", java.util.TimeZone.getDefault().getID()));
        v.put(
            CalendarContract.Events.AVAILABILITY,
            u.optBoolean("busy") ? CalendarContract.Events.AVAILABILITY_BUSY : CalendarContract.Events.AVAILABILITY_FREE
        );
        return v;
    }

    private boolean calendarExists(long calendarId) {
        try (
            Cursor c = getContext()
                .getContentResolver()
                .query(
                    ContentUris.withAppendedId(CalendarContract.Calendars.CONTENT_URI, calendarId),
                    new String[] { CalendarContract.Calendars._ID },
                    null,
                    null,
                    null
                )
        ) {
            return c != null && c.moveToFirst();
        }
    }

    /** Calendario a cui appartiene un evento non eliminato, oppure -1. */
    private long eventCalendar(long eventId) {
        try (
            Cursor c = getContext()
                .getContentResolver()
                .query(
                    ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId),
                    new String[] { CalendarContract.Events.CALENDAR_ID, CalendarContract.Events.DELETED },
                    null,
                    null,
                    null
                )
        ) {
            if (c == null || !c.moveToFirst()) return -1;
            if (!c.isNull(1) && c.getInt(1) == 1) return -1;
            return c.getLong(0);
        }
    }
}
