// Haken und Schalter bleiben in diesem Browser. Klappt das Speichern nicht, gelten sie bis zum Neuladen.
const merken = (name, wert) => { try { localStorage.setItem(name, JSON.stringify(wert)); } catch {} };
const lesen = (name, sonst) => { try { return JSON.parse(localStorage.getItem(name)) ?? sonst; } catch { return sonst; } };
const alle = (wahl, in_ = document) => [...in_.querySelectorAll(wahl)];
const haken = new Set(lesen('vadem.haken', []));

for (const a of alle('.kopf nav a')) if (location.pathname.startsWith(new URL(a.href).pathname) && a.host === location.host) a.setAttribute('aria-current', 'page');

// Kampagne: abhaken, nur Story, Karten blättern
for (const kasten of alle('[data-schritt]')) {
  kasten.checked = haken.has(kasten.dataset.schritt);
  kasten.addEventListener('change', () => {
    kasten.checked ? haken.add(kasten.dataset.schritt) : haken.delete(kasten.dataset.schritt);
    merken('vadem.haken', [...haken]);
    merken('vadem.stand', { ...lesen('vadem.stand', {}), [location.pathname]: alle('.story > input:checked').length });
  });
}
const nurStory = document.querySelector('#nurstory');
if (nurStory) {
  const zeigen = () => document.body.classList.toggle('nur-story', nurStory.checked);
  nurStory.checked = lesen('vadem.nurstory', false);
  nurStory.addEventListener('change', () => { merken('vadem.nurstory', nurStory.checked); zeigen(); });
  zeigen();
  if (matchMedia('(max-width: 52rem)').matches) document.querySelector('.sprungliste').open = false;
}
for (const knopf of alle('.blaettern')) {
  const skizzen = alle('.skizze', knopf.parentElement);
  let n = 0;
  knopf.addEventListener('click', () => {
    skizzen[n].hidden = true;
    n = (n + 1) % skizzen.length;
    skizzen[n].hidden = false;
    knopf.textContent = knopf.dataset.text.replace('{n}', n + 1).replace('{alle}', skizzen.length);
  });
}

const stand = lesen('vadem.stand', {});
for (const zeile of alle('.akte a')) {
  const fertig = stand[new URL(zeile.href).pathname];
  const rechts = zeile.querySelector('[data-stand]');
  if (!fertig) continue;
  rechts.textContent = rechts.dataset.stand.replace('{n}', fertig);
  zeile.parentElement.classList.add('angefangen');
}

// Ein Link aus der Suche klappt den Schritt gleich auf
const aufklappen = () => {
  const ziel = document.getElementById(location.hash.slice(1));
  if (!ziel?.classList.contains('schritt')) return;
  if (!ziel.classList.contains('story') && nurStory?.checked) nurStory.click();
  ziel.querySelector('details').open = true;
  ziel.scrollIntoView({ block: 'center' });
};
addEventListener('hashchange', aufklappen);
aufklappen();

// Suche über alle Akte
const suche = document.querySelector('#suche');
if (suche) {
  const treffer = document.querySelector('.treffer');
  let liste;
  const suchen = async () => {
    const worte = suche.value.toLowerCase().split(/\s+/).filter(Boolean);
    if (!worte.length) return treffer.replaceChildren();
    liste ??= await fetch(new URL('../suche.json', location)).then(a => a.json());
    // Zuerst, was genau so heißt, dann, was so anfängt, dann Treffer im Titel, zuletzt Treffer in der Erklärung
    const gesucht = worte.join(' ');
    const rang = ([titel]) => { const t = titel.toLowerCase(); return t === gesucht ? 0 : t.startsWith(gesucht) ? 1 : worte.every(w => t.includes(w)) ? 2 : 3; };
    const passend = liste.filter(e => { const t = [e[0], e[1], e[3]].join(' ').toLowerCase(); return worte.every(w => t.includes(w)); });
    treffer.replaceChildren(...passend.sort((a, b) => rang(a) - rang(b)).slice(0, 12).map(([titel, ort, adresse]) => {
      const a = Object.assign(document.createElement('a'), { href: adresse, textContent: titel });
      a.append(Object.assign(document.createElement('small'), { textContent: ort }));
      const li = document.createElement('li');
      li.append(a);
      return li;
    }));
    if (!treffer.children.length) treffer.append(Object.assign(document.createElement('li'), { className: 'leise', textContent: treffer.dataset.leer }));
  };
  suche.addEventListener('input', suchen);
  suche.form.addEventListener('submit', e => { e.preventDefault(); treffer.querySelector('a')?.click(); });
}

// Vorführung auf der Startseite
const szenen = alle('.szene');
if (szenen.length) {
  const zeile = document.querySelector('.spielen');
  const knopf = zeile.querySelector('button');
  let n = 0;
  zeile.hidden = false;
  knopf.textContent = szenen[0].dataset.weiter;
  knopf.addEventListener('click', () => {
    szenen[n].hidden = true;
    n = (n + 1) % szenen.length;
    szenen[n].hidden = false;
    knopf.textContent = szenen[n].dataset.weiter;
  });
}
