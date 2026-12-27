// Schneidet aus einer Client.txt alles weg, was nicht zur Kampagne gehört, bevor irgendetwas diesen Browser verlässt.
// Die Regeln stehen in auszug.txt. Der Server prüft jede Zeile noch einmal mit derselben Datei.
const HOECHSTENS = 60000;
const LESEN = 300 * 1024 * 1024;

export function regeln(text) {
  const r = { muster: [], sprecher: new Set(), satz: null, nie: null, ab: '' };
  for (const zeile of text.split('\n')) {
    if (!zeile.trim() || zeile.startsWith('#')) continue;
    const art = zeile.slice(0, zeile.indexOf(': ')), wert = zeile.slice(zeile.indexOf(': ') + 2);
    if (art === 'muster') r.muster.push(new RegExp(wert, 'u'));
    else if (art === 'sprecher') r.sprecher.add(wert);
    else if (art === 'ab') r.ab = wert;
    else r[art] = new RegExp(wert, 'u');
  }
  return r;
}

export class Auszug {
  #regeln; #namen = new Map(); #codes = new Set(); #zeilen = []; #gebiet = '';
  gelesen = 0;

  constructor(regeln) { this.#regeln = regeln; }

  zeile(roh) {
    this.gelesen++;
    const m = /^(\d{4}\/\d\d\/\d\d \d\d:\d\d:\d\d) \d+ ([0-9a-f]+) \[\w+ Client \d+\] (.*?)\s*$/.exec(roh);
    if (!m || m[1] < this.#regeln.ab) return;
    const [, zeit, code, text] = m;
    for (const muster of this.#regeln.muster) {
      const treffer = muster.exec(text);
      if (!treffer) continue;
      // Meldungen über Figuren und gesprochene Sätze kommen im Spiel aus derselben Stelle und tragen dieselbe Kennung.
      if (text.startsWith(': ')) this.#codes.add(code);
      this.#gebiet = /^Generating level \d+ area "([^"]+)"/.exec(text)?.[1] ?? this.#gebiet;
      this.#merken(zeit, null, treffer[1] === undefined ? text : text.replace(treffer[1], this.#figur(treffer[1])));
      return;
    }
    const satz = this.#regeln.satz.exec(text);
    if (!satz || this.#regeln.nie.test(satz[2])) return;
    const bekannt = this.#regeln.sprecher.has(satz[1]) || this.#regeln.sprecher.has(`${satz[1]} @ ${this.#gebiet}`);
    if (bekannt || satz[1].includes(' ')) this.#merken(zeit, { code, bekannt }, text);
  }

  #figur(name) {
    if (!this.#namen.has(name)) this.#namen.set(name, 'Figur' + (this.#namen.size + 1));
    return this.#namen.get(name);
  }

  #merken(zeit, sprecher, text) {
    const [j, mo, t, h, mi, s] = zeit.split(/\D/).map(Number);
    this.#zeilen.push({ wann: Date.UTC(j, mo - 1, t, h, mi, s), sprecher, text });
  }

  /** Die fertigen Zeilen. Aus dem Datum wird die Zeit seit der ersten Zeile, gezählt ab dem 1. Januar 2000. */
  fertig() {
    const gut = this.#zeilen.filter(z => !z.sprecher || (this.#codes.size ? this.#codes.has(z.sprecher.code) : z.sprecher.bekannt)).slice(-HOECHSTENS);
    const start = Math.min(...gut.slice(0, 1).map(z => z.wann));
    return gut.map(z => {
      const zeit = new Date(Date.UTC(2000, 0, 1) + Math.max(0, z.wann - start)).toISOString();
      return `${zeit.slice(0, 10).replaceAll('-', '/')} ${zeit.slice(11, 19)} 1 a [INFO Client 1] ${z.text}`;
    });
  }
}

/** Liest auch sehr große Dateien Stück für Stück. Von einer riesigen nur das Ende, denn dort steht das Neueste. */
export async function lies(datei, auszug, fortschritt = () => {}) {
  const teil = datei.slice(Math.max(0, datei.size - LESEN));
  const leser = teil.stream().pipeThrough(new TextDecoderStream()).getReader();
  let rest = '', gelesen = 0;
  for (;;) {
    const { value, done } = await leser.read();
    if (done) break;
    gelesen += value.length;
    const zeilen = (rest + value).split('\n');
    rest = zeilen.pop();
    for (const zeile of zeilen) auszug.zeile(zeile);
    fortschritt(Math.min(99, Math.round(100 * gelesen / teil.size)));
  }
  if (rest) auszug.zeile(rest);
}

if (typeof document !== 'undefined') {
  const brief = document.querySelector('#brief');
  const wahl = brief.querySelector('#datei');
  const ergebnis = brief.querySelector('#ergebnis');
  const meldung = brief.querySelector('#meldung');
  const senden = brief.querySelector('button[type=submit]');
  const t = brief.dataset;
  let zeilen = [], adresse = '';

  const zeigen = (was, art = '') => { meldung.textContent = was; meldung.className = art; meldung.hidden = !was; };
  const verwerfen = () => {
    zeilen = [];
    wahl.value = '';
    ergebnis.hidden = true;
    brief.text.required = true;
    if (adresse) URL.revokeObjectURL(adresse);
    adresse = '';
  };
  brief.querySelector('#auszug').hidden = false;
  brief.querySelector('#verwerfen').addEventListener('click', verwerfen);

  wahl.addEventListener('change', async () => {
    const datei = wahl.files[0];
    if (!datei) return verwerfen();
    try {
      senden.disabled = true;
      const auszug = new Auszug(regeln(await fetch('/statisch/auszug.txt').then(a => a.text())));
      await lies(datei, auszug, p => zeigen(t.liest.replace('{p}', p)));
      zeilen = auszug.fertig();
      zeigen('');
      if (!zeilen.length) {
        verwerfen();
        return zeigen(t.leer, 'hinweis');
      }
      const zahl = n => n.toLocaleString(document.documentElement.lang);
      ergebnis.querySelector('p').textContent = t.uebrig.replace('{n}', zahl(zeilen.length)).replace('{alle}', zahl(auszug.gelesen));
      ergebnis.querySelector('pre').textContent = zeilen.slice(-400).map(z => z.replace(/ 1 a \[INFO Client 1]/, '')).join('\n');
      if (adresse) URL.revokeObjectURL(adresse);
      adresse = URL.createObjectURL(new Blob([zeilen.join('\n') + '\n'], { type: 'text/plain' }));
      ergebnis.querySelector('a').href = adresse;
      ergebnis.hidden = false;
      brief.text.required = false;
    } catch {
      verwerfen();
      zeigen(t.kaputt, 'hinweis');
    } finally {
      senden.disabled = false;
    }
  });

  brief.addEventListener('submit', async e => {
    e.preventDefault();
    senden.disabled = true;
    zeigen(t.sendet);
    try {
      const angaben = new URLSearchParams({ text: brief.text.value.trim() || t.nurauszug, kontakt: brief.kontakt.value, betreff: brief.betreff.value });
      const antwort = await fetch(brief.action, { method: 'POST', body: angaben, headers: { 'X-Skript': '1' } });
      if (!antwort.ok) throw new Error(antwort.status < 500 ? await antwort.text() : '');
      const [nummer, schluessel] = (await antwort.text()).split(' ');
      let danke = t.danke.replace('{nr}', nummer);
      if (zeilen.length && schluessel) {
        const gepackt = await new Response(new Blob([zeilen.join('\n') + '\n']).stream().pipeThrough(new CompressionStream('gzip'))).blob();
        const auszug = await fetch('/mitmachen/auszug', { method: 'POST', body: gepackt, headers: { 'X-Schluessel': schluessel } }).catch(() => null);
        danke += ' ' + (auszug?.ok ? t.mitauszug : t.ohneauszug);
      }
      verwerfen();
      const p = Object.assign(document.createElement('p'), { className: 'geschafft', textContent: danke, tabIndex: -1 });
      brief.replaceWith(p);
      p.focus();
    } catch (fehler) {
      senden.disabled = false;
      zeigen(fehler.message && !(fehler instanceof TypeError) ? fehler.message : t.fehler, 'hinweis');
    }
  });
}
