/**
 * Stato della sincronizzazione con il calendario del telefono (solo app Android).
 * È un'informazione del dispositivo, come le preferenze: non fa parte dell'archivio né dei backup.
 * Chiave: listify_calendar_sync → { version, enabled, calendarId, calendarName, lastSyncAt, events }
 *   events: { [id attività/evento]: { eventId, hash } } — gli eventi creati da Listify nel calendario.
 */
import { readJson, writeJson } from './localStore'

export const CALENDAR_SYNC_KEY = 'listify_calendar_sync'
const VERSION = 1

export const EMPTY_CALENDAR_SYNC = { enabled: false, calendarId: null, calendarName: '', lastSyncAt: null, events: {} }

const isEntry = (e) => e && typeof e === 'object' && typeof e.eventId === 'string' && typeof e.hash === 'string'

export function loadCalendarSync() {
  const stored = readJson(CALENDAR_SYNC_KEY)
  const v = stored.status === 'ok' && stored.value && typeof stored.value === 'object' ? stored.value : {}
  const events = {}
  if (v.events && typeof v.events === 'object') {
    for (const [id, e] of Object.entries(v.events)) if (isEntry(e)) events[id] = { eventId: e.eventId, hash: e.hash }
  }
  return {
    enabled: v.enabled === true,
    calendarId: typeof v.calendarId === 'string' ? v.calendarId : null,
    calendarName: typeof v.calendarName === 'string' ? v.calendarName : '',
    lastSyncAt: typeof v.lastSyncAt === 'string' ? v.lastSyncAt : null,
    events,
  }
}

export function saveCalendarSync(state) {
  return writeJson(CALENDAR_SYNC_KEY, { version: VERSION, ...state })
}
