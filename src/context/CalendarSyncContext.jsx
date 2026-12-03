import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react'
import { useData } from './DataContext'
import { diffCalendar } from '../lib/calendarSync'
import { applyCalendarChanges, calendarPermission, isCalendarAvailable, listCalendars } from '../native/calendar'
import { EMPTY_CALENDAR_SYNC, loadCalendarSync, saveCalendarSync } from '../storage/calendarSyncRepository'

/**
 * Sincronizzazione Listify → calendario del telefono (solo app Android, attivabile in Impostazioni).
 * Una sola direzione: il calendario è una copia aggiornata di eventi e attività con data.
 * Le operazioni sul calendario passano da una coda e non si sovrappongono mai.
 */
const CalendarSyncContext = createContext(null)

const SYNC_DELAY = 1000

const ERRORS = {
  PERMISSION: 'Listify non ha più il permesso di usare il calendario. Concedilo dalle impostazioni di Android.',
  CALENDAR: 'Il calendario scelto non è più disponibile. Scegline un altro.',
}
const errorMessage = (e) => ERRORS[e?.code] ?? 'Sincronizzazione non riuscita. Riprova più tardi.'

/** Calendario proposto all'attivazione: il principale dell'account Google, altrimenti il primo visibile. */
function pickDefault(calendars) {
  const visible = calendars.filter((c) => c.visible)
  const pool = visible.length ? visible : calendars
  return (
    pool.find((c) => c.primary && c.accountType === 'com.google') ??
    pool.find((c) => c.accountType === 'com.google') ??
    pool.find((c) => c.primary) ??
    pool[0] ??
    null
  )
}

export function CalendarSyncProvider({ children }) {
  const available = isCalendarAvailable()
  const { tasks, projects, lists } = useData()
  const dataRef = useRef({ tasks, projects, lists })
  dataRef.current = { tasks, projects, lists }

  const [config, setConfig] = useState(() => (available ? loadCalendarSync() : EMPTY_CALENDAR_SYNC))
  const configRef = useRef(config)
  const [status, setStatus] = useState({ busy: false, error: null })

  const persist = useCallback((next) => {
    configRef.current = next
    setConfig(next)
    saveCalendarSync(next)
  }, [])

  // Coda: ogni operazione parte solo quando la precedente è finita
  const queueRef = useRef(Promise.resolve())
  const syncQueuedRef = useRef(false)
  const enqueue = useCallback((job) => {
    const run = queueRef.current.then(async () => {
      setStatus((s) => ({ ...s, busy: true }))
      try {
        return await job()
      } finally {
        setStatus((s) => ({ ...s, busy: false }))
      }
    })
    queueRef.current = run.catch(() => {})
    return run
  }, [])

  /** Scrive nel calendario le differenze (force: riscrive tutto). Da chiamare dentro la coda. */
  const pushChanges = useCallback(async (force = false) => {
    const cfg = configRef.current
    if (!cfg.enabled || !cfg.calendarId) return { ok: true }
    const { tasks, projects, lists } = dataRef.current
    const timeZone = Intl.DateTimeFormat().resolvedOptions().timeZone
    const { upserts, deletes } = diffCalendar(tasks, cfg.events, { projects, lists, timeZone }, force)
    if (!upserts.length && !deletes.length) {
      persist({ ...cfg, lastSyncAt: new Date().toISOString() })
      setStatus((s) => ({ ...s, error: null }))
      return { ok: true }
    }
    try {
      const result = await applyCalendarChanges(
        cfg.calendarId,
        upserts.map(({ hash: _hash, ...entry }) => entry),
        deletes.map((d) => d.eventId),
      )
      const events = { ...configRef.current.events }
      const deleted = new Set(result.deleted)
      for (const d of deletes) if (deleted.has(d.eventId)) delete events[d.key]
      const hashes = new Map(upserts.map((u) => [u.key, u.hash]))
      for (const s of result.saved) events[s.key] = { eventId: s.eventId, hash: hashes.get(s.key) }
      persist({ ...configRef.current, events, lastSyncAt: new Date().toISOString() })
      const failed = result.failed.length
      setStatus((s) => ({
        ...s,
        error: failed ? `${failed} ${failed === 1 ? 'elemento non è stato sincronizzato' : 'elementi non sono stati sincronizzati'}. Riprova con “Sincronizza ora”.` : null,
      }))
      return { ok: !failed }
    } catch (e) {
      setStatus((s) => ({ ...s, error: errorMessage(e) }))
      return { ok: false, error: errorMessage(e) }
    }
  }, [persist])

  /** Rimuove dal calendario tutto ciò che Listify vi ha scritto. Da chiamare dentro la coda. */
  const removeAll = useCallback(async () => {
    const cfg = configRef.current
    const entries = Object.entries(cfg.events)
    if (!entries.length || !cfg.calendarId) return { ok: true }
    try {
      const result = await applyCalendarChanges(cfg.calendarId, [], entries.map(([, e]) => e.eventId))
      const deleted = new Set(result.deleted)
      const events = Object.fromEntries(entries.filter(([, e]) => !deleted.has(e.eventId)))
      persist({ ...configRef.current, events })
      return { ok: Object.keys(events).length === 0 }
    } catch (e) {
      return { ok: false, error: errorMessage(e) }
    }
  }, [persist])

  // Sincronizzazione automatica dopo ogni modifica (con un breve ritardo per raggruppare le modifiche)
  const scheduleSync = useCallback(() => {
    if (!configRef.current.enabled || syncQueuedRef.current) return
    syncQueuedRef.current = true
    enqueue(async () => {
      syncQueuedRef.current = false
      await pushChanges(false)
    })
  }, [enqueue, pushChanges])

  useEffect(() => {
    if (!available || !config.enabled) return
    const t = setTimeout(scheduleSync, SYNC_DELAY)
    return () => clearTimeout(t)
  }, [available, config.enabled, tasks, projects, lists, scheduleSync])

  // Al ritorno nell'app (es. dopo aver cambiato i permessi) si riprova
  useEffect(() => {
    if (!available) return
    const onVisible = () => document.visibilityState === 'visible' && scheduleSync()
    document.addEventListener('visibilitychange', onVisible)
    return () => document.removeEventListener('visibilitychange', onVisible)
  }, [available, scheduleSync])

  const api = useMemo(
    () => ({
      available,
      enabled: config.enabled,
      calendarId: config.calendarId,
      calendarName: config.calendarName,
      lastSyncAt: config.lastSyncAt,
      syncedCount: Object.keys(config.events).length,
      busy: status.busy,
      error: status.error,

      /** Calendari scrivibili del telefono (richiede il permesso). */
      loadCalendars: async () => {
        if ((await calendarPermission()) !== 'granted') {
          setStatus((s) => ({ ...s, error: ERRORS.PERMISSION }))
          return []
        }
        return listCalendars()
      },

      /** Attiva la sincronizzazione: chiede il permesso e sceglie un calendario. */
      enable: () =>
        enqueue(async () => {
          try {
            if ((await calendarPermission(true)) !== 'granted') return { ok: false, reason: 'permission' }
            const calendars = await listCalendars()
            const current = calendars.find((c) => c.id === configRef.current.calendarId)
            const chosen = current ?? pickDefault(calendars)
            if (!chosen) return { ok: false, reason: 'no-calendar' }
            persist({ ...configRef.current, enabled: true, calendarId: chosen.id, calendarName: chosen.name })
            const result = await pushChanges(false)
            return { ...result, calendarName: chosen.name }
          } catch (e) {
            return { ok: false, error: errorMessage(e) }
          }
        }),

      /** Disattiva e rimuove dal calendario gli elementi creati da Listify. */
      disable: () =>
        enqueue(async () => {
          const result = await removeAll()
          persist({ ...configRef.current, enabled: false })
          setStatus((s) => ({ ...s, error: null }))
          return result
        }),

      /** Sposta tutto in un altro calendario. */
      changeCalendar: (calendar) =>
        enqueue(async () => {
          if (calendar.id === configRef.current.calendarId) return { ok: true }
          const removed = await removeAll()
          if (!removed.ok) return { ok: false, error: removed.error ?? 'Non è stato possibile rimuovere gli elementi dal calendario precedente.' }
          persist({ ...configRef.current, calendarId: calendar.id, calendarName: calendar.name, events: {} })
          return pushChanges(true)
        }),

      /** Riscrive tutto (ricrea anche gli elementi eliminati a mano dal calendario). */
      syncNow: () => enqueue(() => pushChanges(true)),
    }),
    [available, config, status, enqueue, persist, pushChanges, removeAll],
  )

  return <CalendarSyncContext.Provider value={api}>{children}</CalendarSyncContext.Provider>
}

export function useCalendarSync() {
  const ctx = useContext(CalendarSyncContext)
  if (!ctx) throw new Error('useCalendarSync deve essere usato dentro CalendarSyncProvider')
  return ctx
}
