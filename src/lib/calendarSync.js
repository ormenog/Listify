/**
 * Logica pura della sincronizzazione Listify → calendario del telefono.
 * - Eventi (kind 'event') e attività con data diventano voci di calendario; quelli senza data no.
 * - Con orario: evento a orario (fine = endTime, altrimenti +1 h per gli eventi e +30 min per le attività).
 *   Senza orario: evento "tutto il giorno".
 * - Attività ed eventi completati restano nel calendario, con "✓ " davanti al titolo.
 * - Le attività risultano "libere" nel calendario, gli eventi "occupati".
 */
import { isValidDateKey, isValidTime } from './dates'

const DAY_MS = 24 * 60 * 60 * 1000

const parts = (dateKey) => dateKey.split('-').map(Number)
const minutes = (time) => {
  const [h, m] = time.split(':').map(Number)
  return h * 60 + m
}

/** Voce di calendario per un'attività/evento, oppure null se non va nel calendario. */
export function toCalendarEntry(task, { projects = [], lists = [], timeZone } = {}) {
  if (!task || !isValidDateKey(task.date)) return null
  const [y, mo, d] = parts(task.date)
  const isEvent = task.kind === 'event'
  let start, end, allDay
  if (isValidTime(task.time)) {
    const startMin = minutes(task.time)
    // Data e ora locali del dispositivo (la WebView usa il fuso del telefono)
    start = new Date(y, mo - 1, d, 0, startMin).getTime()
    const endMin = isValidTime(task.endTime) && minutes(task.endTime) > startMin ? minutes(task.endTime) : startMin + (isEvent ? 60 : 30)
    end = new Date(y, mo - 1, d, 0, endMin).getTime()
    allDay = false
  } else {
    start = Date.UTC(y, mo - 1, d)
    end = start + DAY_MS
    allDay = true
  }
  const project = task.projectId && projects.find((p) => p.id === task.projectId)
  const list = task.listId && lists.find((l) => l.id === task.listId)
  const notes = [task.description?.trim(), [project && `Progetto: ${project.name}`, list && `Lista: ${list.name}`].filter(Boolean).join('\n')]
    .filter(Boolean)
    .join('\n\n')
  return {
    title: `${task.done ? '✓ ' : ''}${task.title}`,
    description: notes,
    location: task.location || '',
    start,
    end,
    allDay,
    timeZone: allDay ? 'UTC' : timeZone,
    busy: isEvent,
  }
}

export const entryHash = (entry) => JSON.stringify(entry)

/**
 * Confronta ciò che dovrebbe essere nel calendario con ciò che Listify vi ha già scritto.
 * @param tasks attività ed eventi di Listify
 * @param synced { [taskId]: { eventId, hash } }
 * @param force riscrive tutte le voci (es. "Sincronizza ora": ricrea quelle eliminate a mano dal calendario)
 * @returns {{ upserts: Array<{ key, eventId?, hash, ...entry }>, deletes: Array<{ key, eventId }> }}
 */
export function diffCalendar(tasks, synced, context, force = false) {
  const upserts = []
  const wanted = new Set()
  for (const task of tasks) {
    const entry = toCalendarEntry(task, context)
    if (!entry) continue
    wanted.add(task.id)
    const hash = entryHash(entry)
    const current = synced[task.id]
    if (!force && current && current.hash === hash) continue
    upserts.push({ key: task.id, eventId: current?.eventId, hash, ...entry })
  }
  const deletes = Object.entries(synced)
    .filter(([key]) => !wanted.has(key))
    .map(([key, e]) => ({ key, eventId: e.eventId }))
  return { upserts, deletes }
}
