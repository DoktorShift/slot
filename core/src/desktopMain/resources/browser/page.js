'use strict'
// The place where slot and a signer extension meet. It passes one question at a time to the extension
// and the answer back to slot on this same computer. It talks to nobody else.
const de = (navigator.language || 'en').toLowerCase().startsWith('de')
document.documentElement.lang = de ? 'de' : 'en'
const say = de ? {
  look: ['Einen Moment', 'slot und deine Erweiterung lernen sich kennen.'],
  key: ['Mit slot verbinden', 'Deine Erweiterung fragt gleich, ob slot dein Profil sehen darf.'],
  ask: ['Bitte bestätigen', 'Deine Erweiterung fragt gleich nach: '],
  no: ['Noch nicht bestätigt', 'Die Erweiterung hat abgelehnt oder ihr Fenster wurde geschlossen. Es ist nichts passiert.'],
  missing: ['Keine Erweiterung gefunden', 'In diesem Browser meldet sich keine Signier-Erweiterung. Ist sie in einem anderen Browser? Dann kopiere diese Adresse und öffne sie dort.'],
  done: ['Alles erledigt', 'Du kannst zu slot zurückkehren und diesen Tab schließen.'],
  gone: ['Weiter im anderen Tab', 'slot hat einen neueren Tab geöffnet. Diesen hier kannst du schließen.'],
  closed: ['slot antwortet nicht', 'Öffne slot wieder und versuche es dort noch einmal.'],
  again: 'Noch einmal fragen', refuse: 'Nicht bestätigen', copy: 'Adresse kopieren', copied: 'Kopiert',
  kinds: { 0: 'dein Profil', 5: 'App offline nehmen', 1111: 'deine Antwort', 3063: 'die App-Datei', 10002: 'wo dein Profil zu finden ist', 24242: 'Dateien senden', 30063: 'die neue Version', 30509: 'der Nachweis, dass die App dir gehört', 32267: 'die Seite deiner App' }, other: 'ein Eintrag',
} : {
  look: ['One moment', 'slot and your extension are getting to know each other.'],
  key: ['Connect with slot', 'Your extension is about to ask whether slot may see your profile.'],
  ask: ['Please approve', 'Your extension is about to ask for: '],
  no: ['Not approved yet', 'The extension said no, or its window was closed. Nothing has happened.'],
  missing: ['No extension found', 'No signer extension answers in this browser. Is it in another one? Then copy this address and open it there.'],
  done: ['All done', 'You can go back to slot and close this tab.'],
  gone: ['Carrying on in the other tab', 'slot opened a newer tab. You can close this one.'],
  closed: ['slot isn’t answering', 'Open slot again and try once more from there.'],
  again: 'Ask again', refuse: 'Don’t approve', copy: 'Copy the address', copied: 'Copied',
  kinds: { 0: 'your profile', 5: 'taking the app down', 1111: 'your answer', 3063: 'the app file', 10002: 'where to find your profile', 24242: 'sending files', 30063: 'the new version', 30509: 'proof that the app is yours', 32267: 'your app’s page' }, other: 'a record',
}
const el = id => document.getElementById(id)
const sleep = ms => new Promise(ok => setTimeout(ok, ms))
const tab = crypto.randomUUID()

// The secret in the address never reaches a server log or the browser's history of this tab.
let token = location.hash.slice(1)
if (token) { sessionStorage.setItem('slot', token); history.replaceState(null, '', '/') } else token = sessionStorage.getItem('slot') || ''

const call = async (path, body) => {
  const r = await fetch(path, { method: 'POST', headers: { 'X-Slot': token }, body: JSON.stringify({ tab, ...body }) })
  if (!r.ok) throw new Error(r.status)
  return r.json()
}
const name = q => say.kinds[q.event.kind] || say.other

function show(what, q, buttons = []) {
  const [title, text] = say[what]
  el('title').textContent = title
  el('text').textContent = text + (what === 'ask' ? name(q) + '.' : '')
  for (const [id, label] of [['again', say.again], ['no', say.refuse], ['copy', say.copy]]) { el(id).textContent = label; el(id).hidden = !buttons.includes(id) }
}
function finished(q) {
  if (!q.event) return
  const li = document.createElement('li')
  li.textContent = name(q)
  el('done').append(li)
  el('done').hidden = false
}

let now = null
let attempt = 0
async function ask(q) {
  const mine = ++attempt
  const valid = () => mine === attempt && now === q
  show(q.event ? 'ask' : 'key', q)
  // Extensions announce themselves shortly after a page has loaded.
  for (let i = 0; i < 20 && !window.nostr; i++) await sleep(100)
  if (!window.nostr) {
    show('missing', q, ['copy'])
    while (!window.nostr) { if (!valid()) return; await sleep(400) }
    show(q.event ? 'ask' : 'key', q)
  }
  if (!valid()) return
  // Some extensions stay silent when their window is closed. Then the person can simply ask again.
  const hint = setTimeout(() => { if (valid()) show(q.event ? 'ask' : 'key', q, ['again', 'no']) }, 6000)
  try {
    let result
    if (q.event) {
      const { created_at, kind, tags, content } = q.event
      result = JSON.stringify({ created_at, kind, tags, content, ...await window.nostr.signEvent({ created_at, kind, tags, content }) })
    } else result = await window.nostr.getPublicKey()
    if (!valid()) return
    attempt++
    await call('/answer', { id: q.id, result })
    finished(q)
  } catch (e) {
    if (valid()) show('no', q, ['again', 'no'])
  } finally { clearTimeout(hint) }
}
el('again').onclick = () => now && ask(now)
el('no').onclick = () => { attempt++; if (now) call('/answer', { id: now.id }).catch(() => {}) }
el('copy').onclick = async () => { await navigator.clipboard.writeText(location.origin + '/#' + token); el('copy').textContent = say.copied }

async function listen() {
  let after = null
  let worked = false
  for (;;) {
    try {
      const q = await call(after === null ? '/hello' : '/next', { after })
      if (q.gone) { now = null; attempt++; return show('gone') }
      if (q.id === after) continue
      after = q.id
      now = q.id ? q : null
      if (now) { worked = true; ask(now) } else {
        attempt++
        // The next question often follows at once.
        setTimeout(() => { if (!now) show(worked ? 'done' : 'look') }, 500)
      }
    } catch (e) {
      now = null; attempt++; after = null
      show('closed')
      await sleep(2000)
    }
  }
}
show('look')
listen()
