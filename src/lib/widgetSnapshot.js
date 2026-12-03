/**
 * Riepilogo dei dati per i widget Android (logica pura).
 * I widget non leggono l'archivio: ricevono questo riepilogo a ogni modifica e calcolano da soli
 * "oggi", "prossimo evento" e "settimana" in base all'ora del telefono, anche ad app chiusa.
 * Contiene solo ciò che i widget mostrano; resta sul dispositivo.
 */
import { UNCATEGORIZED } from '../data/categories'
import { addDays, startOfWeek, toKey } from './dates'
import { getProgress } from './format'
import { byDateTime, projectStats } from './planner'

/** Giorni dopo oggi inclusi nel riepilogo (prossimo evento e settimana). */
export const WIDGET_DAYS_AHEAD = 45
const MAX_LIST_ITEMS = 100

export function buildWidgetSnapshot({ tasks, lists, projects, categories }, now = new Date()) {
  const today = toKey(now)
  const from = startOfWeek(today)
  const to = addDays(today, WIDGET_DAYS_AHEAD)
  const toneOf = (categoryId) => (categoryId && categories.find((c) => c.id === categoryId)?.tone) || UNCATEGORIZED.tone

  const items = tasks
    .filter((t) => t.date && t.date >= from && t.date <= to)
    .sort(byDateTime)
    .map((t) => ({
      id: t.id,
      kind: t.kind,
      title: t.title,
      date: t.date,
      time: t.time || null,
      endTime: t.endTime || null,
      location: t.location || '',
      done: t.done,
      tone: toneOf(t.categoryId),
    }))

  return {
    version: 1,
    generatedAt: now.toISOString(),
    items,
    projects: projects.map((p) => {
      const s = projectStats(p, lists, tasks)
      return { id: p.id, name: p.name, tone: p.tone, status: p.status, startDate: p.startDate, endDate: p.endDate, done: s.done, total: s.total }
    }),
    lists: lists
      .filter((l) => !l.archived)
      .map((l) => {
        const { done, total } = getProgress(l)
        // Da fare prima, poi completati (come nel dettaglio della lista)
        const ordered = [...l.items.filter((i) => !i.done), ...l.items.filter((i) => i.done)].slice(0, MAX_LIST_ITEMS)
        return {
          id: l.id,
          name: l.name,
          tone: toneOf(l.categoryId),
          projectId: l.projectId || null,
          done,
          total,
          items: ordered.map((i) => ({ id: i.id, name: i.name, done: i.done })),
        }
      }),
  }
}
