/**
 * Plugin nativo ListifyCalendar (android/app/src/main/java/com/listify/app/ListifyCalendarPlugin.java).
 * Disponibile solo nell'app Android; il codice viene caricato solo lì.
 */
import { isNativeApp } from './platform'

let plugin = null
// Nota: il proxy dei plugin Capacitor non va restituito da una Promise (ha un metodo "then" fittizio)
async function call(method, options) {
  if (!plugin) {
    const { registerPlugin } = await import('@capacitor/core')
    plugin = registerPlugin('ListifyCalendar')
  }
  return plugin[method](options)
}

export const isCalendarAvailable = () => isNativeApp()

/** @returns {Promise<'granted' | 'denied' | 'prompt' | 'prompt-with-rationale'>} */
export async function calendarPermission(request = false) {
  const result = request ? await call('requestPermissions', { permissions: ['calendar'] }) : await call('checkPermissions')
  return result.calendar
}

/** @returns {Promise<Array<{ id, name, account, accountType, visible, primary }>>} */
export async function listCalendars() {
  const { calendars } = await call('listCalendars')
  return calendars
}

/** @returns {Promise<{ saved: Array<{ key, eventId }>, deleted: string[], failed: Array<{ key?, eventId?, message }> }>} */
export function applyCalendarChanges(calendarId, upserts, deletes) {
  return call('applyChanges', { calendarId, upserts, deletes })
}
