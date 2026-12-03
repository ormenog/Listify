import { useEffect, useRef } from 'react'
import { useNavigate } from 'react-router'
import { useData } from '../context/DataContext'
import { useUI } from '../context/UIContext'
import { buildWidgetSnapshot } from '../lib/widgetSnapshot'
import { isNativeApp } from './platform'
import { consumeWidgetRoute, onWidgetEvent, pendingWidgetActions, updateWidgetSnapshot } from './widgets'

const PUSH_DELAY = 400

/**
 * Collegamento con i widget Android (solo nell'app; sul web non fa nulla):
 * - invia ai widget il riepilogo dei dati dopo ogni modifica;
 * - applica all'archivio le spunte fatte dal widget "Lista" (anche ad app chiusa);
 * - apre la pagina o il modulo richiesto dal tocco su un widget.
 */
export function WidgetBridge() {
  const native = isNativeApp()
  const data = useData()
  const ui = useUI()
  const navigate = useNavigate()
  const ref = useRef({ data, ui, navigate })
  ref.current = { data, ui, navigate }
  const ackRef = useRef([])

  const { tasks, lists, projects, categories } = data

  // Riepilogo per i widget (con un breve ritardo per raggruppare le modifiche)
  useEffect(() => {
    if (!native) return
    const t = setTimeout(() => {
      const ack = ackRef.current
      updateWidgetSnapshot(buildWidgetSnapshot({ tasks, lists, projects, categories }), ack)
        .then(() => {
          ackRef.current = ackRef.current.filter((id) => !ack.includes(id))
        })
        .catch(() => {})
    }, PUSH_DELAY)
    return () => clearTimeout(t)
  }, [native, tasks, lists, projects, categories])

  useEffect(() => {
    if (!native) return

    // Spunte dal widget: applicate con il valore esatto (ripeterle non cambia nulla)
    const applyPending = async () => {
      let actions
      try {
        actions = await pendingWidgetActions()
      } catch {
        return
      }
      if (!actions.length) return
      const { data } = ref.current
      let changed = false
      for (const a of actions) {
        const item = data.lists.find((l) => l.id === a.listId)?.items.find((i) => i.id === a.itemId)
        if (item && item.done !== a.done) {
          data.updateItem(a.listId, a.itemId, { done: a.done })
          changed = true
        }
      }
      ackRef.current = [...new Set([...ackRef.current, ...actions.map((a) => a.id)])]
      // Con modifiche, la conferma parte con il prossimo riepilogo (già aggiornato).
      // Senza (azioni già applicate o elementi eliminati), si conferma subito.
      if (!changed) {
        const ack = ackRef.current
        const { tasks, lists, projects, categories } = data
        updateWidgetSnapshot(buildWidgetSnapshot({ tasks, lists, projects, categories }), ack)
          .then(() => {
            ackRef.current = ackRef.current.filter((id) => !ack.includes(id))
          })
          .catch(() => {})
      }
    }

    const openRoute = (route) => {
      if (!route) return
      const { data, ui, navigate } = ref.current
      if (route === 'new-task') ui.openCreateTask({ kind: 'task' })
      else if (route === 'new-event') ui.openCreateTask({ kind: 'event' })
      else if (route === 'new-list') ui.openCreateList()
      else if (route === 'search') {
        navigate('/')
        setTimeout(() => window.dispatchEvent(new Event('listify:open-search')), 150)
      } else if (route.startsWith('task:')) {
        const task = data.getTask(route.slice(5))
        if (!task) return navigate('/')
        if (task.date) navigate(`/calendario?vista=giorno&data=${task.date}`)
        ui.openEditTask(task.id)
      } else if (route.startsWith('/')) navigate(route)
    }

    const checkRoute = () => consumeWidgetRoute().then(openRoute).catch(() => {})
    const onVisible = () => {
      if (document.visibilityState !== 'visible') return
      applyPending()
      checkRoute()
    }

    applyPending()
    checkRoute()
    const subs = [onWidgetEvent('route', checkRoute), onWidgetEvent('pending', applyPending)].map((p) => p.catch(() => null))
    document.addEventListener('visibilitychange', onVisible)
    return () => {
      document.removeEventListener('visibilitychange', onVisible)
      subs.forEach((p) => p.then((h) => h?.remove()).catch(() => {}))
    }
  }, [native])

  return null
}
