// Runs before slot itself: checks the browser, keeps slot to one tab, and explains what stands in the way.
(() => {
  const german = (navigator.language || '').toLowerCase().startsWith('de');
  const text = german ? {
    old: 'Dieser Browser ist zu alt für slot. Aktualisiere ihn oder nimm die aktuelle Version von Chrome, Edge, Firefox oder Safari.',
    tab: 'slot ist schon in einem anderen Tab offen. Mach dort weiter, damit nichts durcheinandergerät.',
    load: 'slot konnte nicht geladen werden. Prüfe deine Verbindung.',
    again: 'Noch einmal versuchen',
  } : {
    old: 'This browser is too old for slot. Update it, or use a current version of Chrome, Edge, Firefox or Safari.',
    tab: 'slot is already open in another tab. Carry on there, so nothing gets mixed up.',
    load: 'slot couldn’t be loaded. Check your connection.',
    again: 'Try again',
  };
  if (german) document.documentElement.lang = 'de';
  const wait = document.getElementById('wait'), words = document.getElementById('words'), again = document.getElementById('again');
  const say = (t, button) => { words.textContent = t; words.hidden = false; again.textContent = text.again; again.hidden = !button; };
  again.onclick = () => location.reload();
  globalThis.slotReady = () => { wait.classList.add('gone'); setTimeout(() => wait.remove(), 300); };

  // The smallest program that needs garbage-collected WebAssembly, which slot is made of.
  const modern = WebAssembly.validate(new Uint8Array([0, 97, 115, 109, 1, 0, 0, 0, 1, 3, 1, 95, 0]));
  if (!modern || !globalThis.indexedDB || !(globalThis.crypto && crypto.subtle)) return say(text.old, false);

  const start = () => {
    const s = document.createElement('script');
    s.src = 'slot.js';
    s.onerror = () => say(text.load, true);
    document.body.appendChild(s);
  };
  if (!navigator.locks) return start();
  // Held until this tab closes.
  navigator.locks.request('slot', { ifAvailable: true }, lock => {
    if (!lock) { say(text.tab, true); return; }
    start();
    return new Promise(() => {});
  });
})();
