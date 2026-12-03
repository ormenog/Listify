import { useEffect, useRef, useState } from 'react'
import { CalendarDays, CircleAlert, CircleCheck, Info, RefreshCw } from 'lucide-react'
import { cn } from '../../lib/cn'
import { useCalendarSync } from '../../context/CalendarSyncContext'
import { useToast } from '../../context/ToastContext'
import { useConfirm } from '../ui/ConfirmDialog'
import { Button } from '../ui/Button'
import { Select } from '../ui/Field'
import { Switch } from '../ui/Switch'

const fmt = (iso) =>
  iso ? new Intl.DateTimeFormat('it', { day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' }).format(new Date(iso)) : '—'

const calendarLabel = (c) => (c.account && c.account !== c.name ? `${c.name} · ${c.account}` : c.name)

/** Impostazioni → Calendario del telefono (solo app Android). */
export function CalendarSection() {
  const sync = useCalendarSync()
  const toast = useToast()
  const confirm = useConfirm()
  const [calendars, setCalendars] = useState([])
  const busyRef = useRef(false)

  // Elenco dei calendari quando la sincronizzazione è attiva
  useEffect(() => {
    if (!sync.enabled) return
    let alive = true
    sync
      .loadCalendars()
      .then((list) => alive && setCalendars(list))
      .catch(() => alive && setCalendars([]))
    return () => {
      alive = false
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [sync.enabled])

  const guard = async (fn) => {
    if (busyRef.current) return
    busyRef.current = true
    try {
      await fn()
    } finally {
      busyRef.current = false
    }
  }

  const toggle = (on) =>
    guard(async () => {
      if (on) {
        const result = await sync.enable()
        if (result.reason === 'permission') {
          toast({ tone: 'error', title: 'Permesso negato', description: 'Per sincronizzare, consenti a Listify di accedere al calendario.', duration: 7000 })
        } else if (result.reason === 'no-calendar') {
          toast({ tone: 'error', title: 'Nessun calendario disponibile', description: 'Sul telefono non c’è un calendario in cui Listify possa scrivere.', duration: 7000 })
        } else if (result.error) {
          toast({ tone: 'error', title: 'Sincronizzazione non riuscita', description: result.error, duration: 7000 })
        } else {
          toast({ title: 'Sincronizzazione attiva', description: `Calendario: ${result.calendarName}` })
        }
        return
      }
      const ok = await confirm({
        title: 'Disattivare la sincronizzazione?',
        description: 'Gli eventi e le attività che Listify ha aggiunto al calendario del telefono verranno rimossi. I dati in Listify non cambiano.',
        confirmLabel: 'Disattiva',
      })
      if (!ok) return
      const result = await sync.disable()
      toast(
        result.ok
          ? { title: 'Sincronizzazione disattivata', description: 'Gli elementi di Listify sono stati rimossi dal calendario.' }
          : { tone: 'error', title: 'Sincronizzazione disattivata', description: 'Alcuni elementi non sono stati rimossi dal calendario: puoi eliminarli dall’app Calendario.', duration: 7000 },
      )
    })

  const changeCalendar = (id) =>
    guard(async () => {
      const calendar = calendars.find((c) => c.id === id)
      if (!calendar) return
      const result = await sync.changeCalendar(calendar)
      toast(
        result.ok
          ? { title: 'Calendario cambiato', description: calendar.name }
          : { tone: 'error', title: 'Calendario non cambiato', description: result.error ?? 'Riprova più tardi.', duration: 7000 },
      )
    })

  const syncNow = () =>
    guard(async () => {
      const result = await sync.syncNow()
      toast(result.ok ? { title: 'Calendario aggiornato' } : { tone: 'error', title: 'Sincronizzazione non riuscita', description: result.error, duration: 7000 })
    })

  const options = calendars.length
    ? calendars.map((c) => ({ value: c.id, label: calendarLabel(c) }))
    : [{ value: sync.calendarId ?? '', label: sync.calendarName || 'Calendario' }]

  return (
    <>
      <div className="-my-1 divide-y divide-border">
        <div className="flex items-center justify-between gap-4 py-4">
          <div className="flex min-w-0 items-start gap-3">
            <CalendarDays size={18} className="mt-0.5 shrink-0 text-fg-muted" aria-hidden />
            <div className="min-w-0">
              <p className="text-[14px] font-semibold text-fg">Sincronizza con il calendario</p>
              <p className="mt-0.5 text-[12.5px] text-fg-muted">Eventi e attività con una data vengono copiati e tenuti aggiornati nel calendario del telefono.</p>
            </div>
          </div>
          <div className="shrink-0">
            <Switch checked={sync.enabled} onChange={toggle} disabled={sync.busy} label="Sincronizza con il calendario" />
          </div>
        </div>

        {sync.enabled && (
          <div className="flex flex-col gap-3 py-4 sm:flex-row sm:items-end sm:justify-between sm:gap-4">
            <div className="min-w-0 flex-1 sm:max-w-sm">
              <label htmlFor="calendar-target" className="mb-2 block text-[13px] font-bold text-fg">
                Calendario
              </label>
              <Select id="calendar-target" value={sync.calendarId ?? ''} onChange={changeCalendar} options={options} disabled={sync.busy || !calendars.length} />
            </div>
            <Button variant="secondary" icon={RefreshCw} onClick={syncNow} disabled={sync.busy}>
              Sincronizza ora
            </Button>
          </div>
        )}
      </div>

      {sync.enabled && (
        <div className="mt-1 flex items-start gap-3 rounded-[14px] border border-border bg-surface-2/50 p-3.5">
          {sync.error ? (
            <CircleAlert size={20} className="mt-0.5 shrink-0 text-warning" aria-hidden />
          ) : (
            <CircleCheck size={20} className={cn('mt-0.5 shrink-0 text-success', sync.busy && 'opacity-60')} aria-hidden />
          )}
          <div className="min-w-0 flex-1">
            <p className="text-[14px] font-bold text-fg">{sync.error ? 'Sincronizzazione da verificare' : sync.busy ? 'Sincronizzazione in corso…' : 'Calendario aggiornato'}</p>
            <p className="mt-0.5 text-[12.5px] leading-snug text-fg-muted">
              {sync.error ?? `${sync.syncedCount} ${sync.syncedCount === 1 ? 'elemento' : 'elementi'} nel calendario · Ultima sincronizzazione: ${fmt(sync.lastSyncAt)}`}
            </p>
          </div>
        </div>
      )}

      <p className="mt-3 flex items-start gap-2 text-[12.5px] leading-relaxed text-fg-muted">
        <Info size={15} className="mt-0.5 shrink-0" aria-hidden />
        <span>
          La sincronizzazione va solo da Listify al calendario: modifica sempre da Listify, perché le modifiche fatte nell’app Calendario verrebbero sovrascritte.
        </span>
      </p>
    </>
  )
}
