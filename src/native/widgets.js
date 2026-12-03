/**
 * Plugin nativo ListifyWidgets (android/app/src/main/java/com/listify/app/widgets/).
 * Disponibile solo nell'app Android; il codice viene caricato solo lì.
 */
let plugin = null
// Il proxy dei plugin Capacitor non va restituito da una Promise (ha un metodo "then" fittizio)
async function get() {
  if (!plugin) {
    const { registerPlugin } = await import('@capacitor/core')
    plugin = registerPlugin('ListifyWidgets')
  }
}

/** Aggiorna i widget. ack: id delle azioni dei widget già applicate all'archivio. */
export async function updateWidgetSnapshot(snapshot, ack = []) {
  await get()
  return plugin.updateSnapshot({ snapshot: JSON.stringify(snapshot), ack })
}

/** Spunte fatte dai widget e non ancora applicate: [{ id, listId, itemId, done }]. Restano finché non vengono confermate. */
export async function pendingWidgetActions() {
  await get()
  const { actions } = await plugin.getPendingActions()
  return actions
}

/** Destinazione richiesta da un tocco su un widget (null se nessuna). */
export async function consumeWidgetRoute() {
  await get()
  const { route } = await plugin.consumeRoute()
  return route || null
}

/** event: 'route' (tocco su un widget ad app aperta) | 'pending' (nuova spunta da un widget). */
export async function onWidgetEvent(event, callback) {
  await get()
  return plugin.addListener(event, callback)
}
