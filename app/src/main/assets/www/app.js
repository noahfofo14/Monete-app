'use strict';
/* ---------- ponte con Android ---------- */
const pend = {}; let seq = 0;
window.__r = (id, ok, v) => { const p = pend[id]; delete pend[id]; if (p) ok ? p[0](v) : p[1](new Error(v)); };
const native = (m, a = {}) => new Promise((y, n) => { const id = ++seq; pend[id] = [y, n]; window.MoneteNative.call(id, m, JSON.stringify(a)); });
window.__e = (n, v) => { if (n === 'setup') { S.setup = v; if (tab === 'foto' || tab === 'altro') paintSetup(); if (v.done) loadRefs().then(render); } };
window.__back = () => { if (!$('#sheet').hidden) { closeSheet(); return true; } if (stack.length) { stack.pop(); render(); return true; } if (tab !== 'foto') { go('foto'); return true; } return false; };

/* ---------- dati ---------- */
const $ = s => document.querySelector(s), esc = s => String(s ?? '').replace(/[&<>"']/g, c => '&#' + c.charCodeAt(0) + ';');
const NOW = new Date().getFullYear();
const S = { cat: null, types: new Map(), errors: [], coins: [], none: {}, refs: {}, setup: { state: 'no' } };
let tab = 'foto', stack = [], area = 'EUR', show = 'tutte', errK = 'tutti';
const plain = s => s.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase();
const flag = c => String.fromCodePoint(...[...c].map(x => 127397 + x.charCodeAt(0)));
function den(t) {
  const n = parseInt(t.d), k = t.d.replace(/\d+/, '');
  return n + ' ' + ({ c: n === 1 ? 'centesimo' : 'centesimi', e: 'euro', l: n === 1 ? 'lira' : 'lire', r: n === 1 ? 'centesimo' : 'centesimi', f: n === 1 ? 'franco' : 'franchi', fo: 'franchi oro' })[k];
}
const short = t => { const n = parseInt(t.d), k = t.d.replace(/\d+/, ''); return n + ({ c: ' c', e: ' €', l: ' L.', r: ' ct', f: ' fr', fo: ' fr' })[k]; };
const span = t => t.from === t.to ? '' + t.from : t.from + '–' + (t.to || 'oggi');
const yearsOf = t => t.years || Array.from({ length: (t.to || NOW) - t.from + 1 }, (_, i) => t.from + i);
const mine = id => S.coins.filter(c => c.t === id);
const qty = l => l.reduce((a, c) => a + (c.q || 1), 0);
const counted = t => t.sure ? yearsOf(t).filter(y => !(t.unsure || []).includes(y) && !(S.none[t.id] || []).includes(y)) : [];
const save = () => native('save', { coins: S.coins, none: S.none });

/** Errori noti che riguardano una moneta. Senza anno restituisce tutti quelli del tipo. */
function errorsFor(t, y, mint) {
  return S.errors.filter(e => {
    if (!e.t && !e.match) return false;
    if (e.t && !e.t.includes(t.id)) return false;
    const m = e.match;
    if (m && ((m.a && m.a !== t.a) || (m.c && m.c !== t.c) || (m.d && m.d !== t.d) || (m.com && !t.com) || (m.text && !plain(t.n + ' ' + (t.desc || '')).includes(m.text)))) return false;
    if (y && e.years && !e.years.includes(y)) return false;
    if (!y && e.years && !e.years.some(q => q >= t.from && q <= (t.to || NOW))) return false;
    return !(mint && e.mint && e.mint !== mint);
  });
}
/** Lato comune: la mappa nuova parte dal 2007, dal 2008 per Italia, San Marino, Vaticano, Austria e Portogallo. */
function mapAnomaly(t, y, map) {
  if (t.a !== 'EUR' || t.v < 10 || !map || !y) return null;
  const from = ['IT', 'SM', 'VA', 'AT', 'PT'].includes(t.c) ? 2008 : 2007;
  if (map === 'old' && y > 2007) return 'Il lato comune sembra quello vecchio, ma la moneta è del ' + y + '.';
  if (map === 'new' && y < from) return 'Il lato comune sembra quello nuovo, ma la moneta è del ' + y + '.';
  return null;
}
/** M = lati entrambi dritti, C = retro capovolto, ? = non so. */
const axisOf = (t, y) => t.a === 'CHF' && t.v >= 50 && t.v <= 500 && t.ax !== '?' ? (!y ? '?' : y <= 1981 ? 'C' : 'M') : t.ax;
const norm = d => { d %= 360; return d > 180 ? d - 360 : d <= -180 ? d + 360 : d; };
/** Anomalie misurate sulle foto: [titolo, spiegazione, id dell'errore]. */
function anomalies(r, c, t, y) {
  const o = [];
  if (!c || c.conf < 1) return o;
  const ax = axisOf(t, y);
  if (r.guided && c.degO != null && c.degR != null && ax !== '?') {
    const d = Math.round(norm(c.degO + c.degR - (ax === 'M' ? 0 : 180)));
    if (Math.abs(d) > 15) o.push([`Asse ruotato di circa ${Math.abs(d)}°`, 'I due lati non sembrano allineati. Ripeti le foto girando la moneta come una pagina: se il valore resta simile, è un\'anomalia vera.', 'gen-asse']);
  }
  for (const [k, n] of [['offO', 'fronte'], ['offR', 'retro']]) if (c[k] > .055) o.push([`Disegno decentrato sul ${n}`, `Spostato di circa il ${Math.round(c[k] * 100)}% del raggio. Controlla se il bordo è più largo da un lato.`, 'gen-decentrata']);
  const m = mapAnomaly(t, y, c.map);
  if (m) o.push(['Mappa dell\'Europa inattesa', m, 'map']);
  if (c.backDen && c.backDen !== t.d) o.push(['I due lati indicano valori diversi', `Il fronte è di ${den(t)}, il retro sembra di ${den({ d: c.backDen })}. Pesa e misura la moneta.`, t.id === 'eur-it-2c-1' || t.id === 'eur-it-1c-1' ? 'it-1c-mole' : 'gen-tondello']);
  return o;
}

/* ---------- pezzi di interfaccia ---------- */
const P = { foto: '<rect x="3" y="7" width="18" height="13" rx="2"/><path d="M8 7l1.5-3h5L16 7"/><circle cx="12" cy="13.5" r="3.5"/>', album: '<rect x="3" y="3" width="18" height="18" rx="2"/><circle cx="8" cy="8" r="2.2"/><circle cx="16" cy="8" r="2.2"/><circle cx="8" cy="16" r="2.2"/><circle cx="16" cy="16" r="2.2"/>',
  errori: '<circle cx="10.5" cy="10.5" r="6.5"/><path d="M15.5 15.5L21 21M10.5 7.5v3.5M10.5 13.6v.1"/>', altro: '<path d="M4 7h16M4 12h16M4 17h16"/>', back: '<path d="M15 5l-7 7 7 7"/>', x: '<path d="M6 6l12 12M18 6L6 18"/>', next: '<path d="M9 5l7 7-7 7"/>' };
const icon = n => `<svg class="i" viewBox="0 0 24 24" aria-hidden="true">${P[n]}</svg>`;
const file = p => '/files/' + p.split('/').map(encodeURIComponent).join('/');
const refPic = t => { const r = S.refs[t.id] || {}; return r.O || r.X || r.R; };
function well(t, l) {
  const own = l.length, p = own ? (l.find(c => c.f) || {}).f : null, r = refPic(t), bad = l.some(c => (c.err || []).length);
  if (!own) return `<span class="well miss">${r ? `<img src="${file(r)}" alt="" loading="lazy">` : ''}<b>${short(t)}</b></span>`;
  return `<span class="well own">${p || r ? `<img src="${file(p || r)}" alt="" loading="lazy">` : `<span class="disc ${t.m}">${short(t)}</span>`}${qty(l) > 1 ? `<span class="n">${qty(l)}</span>` : ''}${bad ? '<span class="f" title="Errore di conio">!</span>' : ''}</span>`;
}
const slot = (t, cap, sub) => { const l = mine(t.id); return `<button class="slot" data-type="${t.id}" aria-label="${esc(den(t) + ' ' + t.n + (l.length ? ', posseduta' : ', mancante'))}">${well(t, l)}<span class="cap">${esc(cap)}</span>${sub ? `<span class="sub num">${esc(sub)}</span>` : ''}</button>`; };
const keep = t => show === 'tutte' || (show === 'mie') === (mine(t.id).length > 0);
const bar = (a, b) => `<div class="bar" role="img" aria-label="${a} su ${b}"><i style="width:${b ? a / b * 100 : 0}%"></i></div>`;
const seg = (o, v, k) => `<div class="seg">${o.map(([a, b]) => `<button data-${k}="${a}" aria-pressed="${a === v}">${b}</button>`).join('')}</div>`;
const head = (t, s) => `<header class="row"><button class="x" style="margin:-8px 0 -8px -12px" data-back aria-label="Indietro">${icon('back')}</button><div class="g"><h1>${esc(t)}</h1>${s ? `<p class="mute sm">${s}</p>` : ''}</div></header>`;
let tt; function toast(m) { const e = $('#toast'); e.textContent = m; e.classList.add('on'); clearTimeout(tt); tt = setTimeout(() => e.classList.remove('on'), 3200); }
function sheet(h) { $('#sheet').innerHTML = `<div role="dialog" aria-modal="true">${h}</div>`; $('#sheet').hidden = false; }
const closeSheet = () => { $('#sheet').hidden = true; $('#sheet').innerHTML = ''; };

/* ---------- schermate ---------- */
function setupCard() {
  const s = S.setup;
  if (s.state === 'ok') return '';
  if (s.state === 'run') return `<div class="card stack"><h2>Preparo il riconoscimento</h2><p class="sm">${esc(s.step || '')}</p>${bar(s.n || 0, s.tot || 1)}<p class="mute sm num">${s.tot ? `${s.n} di ${s.tot}` : ''}</p><p class="mute sm">Tieni aperta l'app. Se si interrompe, riprende da dove era arrivata.</p></div>`;
  return `<div class="card stack"><h2>Prepara il riconoscimento</h2><p>L'app scarica una volta sola le immagini delle monete da BCE, Zecca svizzera e Wikimedia. Usa il Wi-Fi: sono circa 80 MB e servono alcuni minuti. Poi funziona senza internet.</p>${s.error ? `<p class="note"><b>Interrotto</b>${esc(s.error)}</p>` : ''}<button class="btn" data-do="setup">${s.state === 'part' ? 'Riprendi' : 'Scarica le immagini'}</button></div>`;
}
function paintSetup() { const e = $('#setup'); if (e) e.innerHTML = setupCard(); const b = $('#shoot'); if (b) b.disabled = S.setup.state === 'no'; }

function vFoto() {
  const last = S.coins.slice(-4).reverse();
  return `<div class="stack l"><h1>Che moneta è?</h1><div id="setup">${setupCard()}</div>
  <section class="hero"><div class="pair"><span class="well">Fronte</span><span class="well">Retro</span></div>
  <button class="btn" id="shoot" data-do="shoot" ${S.setup.state === 'no' ? 'disabled' : ''}>${icon('foto')}Fotografa la moneta</button>
  <button class="lnk" data-do="pick">Scegli dalla galleria</button></section>
  ${last.length ? `<section class="stack"><h2>Ultime aggiunte</h2><div class="tray">${last.map(c => { const t = S.types.get(c.t); return t ? `<button class="slot" data-coin="${c.id}">${well(t, [c])}<span class="cap">${esc(den(t))}</span><span class="sub num">${c.y || 'anno?'}${c.m ? ' ' + c.m : ''}</span></button>` : ''; }).join('')}</div></section>`
    : `<p class="mute">Appoggia la moneta su un foglio opaco e scuro, con luce laterale morbida. Il riflesso è il nemico principale.</p>`}</div>`;
}

function vAlbum() {
  const top = stack[stack.length - 1];
  if (top && top.c) return vCountry(top.c);
  const all = [...S.types.values()].filter(t => t.a === area), have = all.filter(t => mine(t.id).length);
  let ys = 0, yt = 0; for (const t of all) { const c = counted(t), m = new Set(mine(t.id).map(x => x.y)); if (area !== 'EUR') { yt += c.length; ys += c.filter(y => m.has(y)).length; } }
  let body;
  if (area === 'EUR') {
    const by = {}; all.forEach(t => (by[t.c] ??= []).push(t));
    body = `<div class="card list" style="padding:2px 16px">${Object.keys(by).sort((a, b) => S.cat.countries[a].localeCompare(S.cat.countries[b], 'it')).map(c => { const h = by[c].filter(t => mine(t.id).length).length; if (show === 'mie' && !h || show === 'manca' && h === by[c].length) return '';
      return `<button data-country="${c}"><span class="flag" aria-hidden="true">${flag(c)}</span><span class="g" style="flex:1"><span class="row"><b class="g">${esc(S.cat.countries[c])}</b><span class="mute sm num">${h}/${by[c].length}</span></span>${bar(h, by[c].length)}</span>${icon('next')}</button>`; }).join('') || '<p style="padding:16px 0">Ancora nessuna moneta in euro.</p>'}</div>`;
  } else {
    const g = new Map(); all.filter(keep).forEach(t => { const k = t.com && area === 'CHF' ? '5 franchi commemorativi' : den(t); g.set(k, [...(g.get(k) || []), t]); });
    body = [...g].map(([k, l]) => `<section class="stack"><h2>${k}</h2><div class="tray three">${l.map(t => slot(t, t.n, span(t))).join('')}</div></section>`).join('') || '<p>Niente da mostrare con questo filtro.</p>';
  }
  return `<div class="stack l"><div class="row"><h1 class="g">Album</h1><button class="lnk" data-do="search">Cerca</button></div>${seg([['EUR', 'Euro'], ['ITL', 'Lire'], ['CHF', 'Franchi']], area, 'area')}
  <div class="stack" style="gap:8px"><div class="row"><span class="g"><b class="num">${have.length}</b> ${have.length === 1 ? 'tipo' : 'tipi'} su <span class="num">${all.length}</span>, ne mancano <b class="num">${all.length - have.length}</b></span></div>${bar(have.length, all.length)}${yt ? `<p class="mute sm num">Anni: ${ys} su ${yt}</p>` : ''}</div>
  ${seg([['tutte', 'Tutte'], ['mie', 'Possedute'], ['manca', 'Mancanti']], show, 'show')}${body}</div>`;
}
function vCountry(c) {
  const all = [...S.types.values()].filter(t => t.a === 'EUR' && t.c === c), base = all.filter(t => !t.com), com = all.filter(t => t.com).sort((a, b) => a.from - b.from), h = all.filter(t => mine(t.id).length).length;
  const g = new Map(); base.forEach(t => { const k = t.s || 'Serie'; g.set(k, [...(g.get(k) || []), t]); });
  return `<div class="stack l">${head(S.cat.countries[c], `<span class="num">${h} su ${all.length}</span>`)}${seg([['tutte', 'Tutte'], ['mie', 'Possedute'], ['manca', 'Mancanti']], show, 'show')}
  ${[...g].map(([k, l]) => { l = l.filter(keep); return l.length ? `<section class="stack"><h2>${esc(k)}</h2><div class="tray">${l.map(t => slot(t, t.n, span(t))).join('')}</div></section>` : ''; }).join('')}
  ${com.length ? `<section class="stack"><h2>2 euro commemorativi</h2><div class="tray three">${com.filter(keep).map(t => slot(t, t.n, '' + t.from)).join('')}</div></section>` : '<p class="mute sm">Le commemorative compaiono dopo aver scaricato le immagini dalla scheda Foto.</p>'}</div>`;
}

function vErrori() {
  const todo = S.coins.map(c => { const t = S.types.get(c.t); return t && [c, t, errorsFor(t, c.y, c.m).filter(e => e.k !== 'normale' && !(c.chk || {})[e.id])]; }).filter(x => x && x[0].y && x[2].length);
  const found = S.coins.filter(c => (c.err || []).length);
  const l = S.errors.filter(e => errK === 'tutti' || e.k === errK);
  return `<div class="stack l"><h1>Errori di conio</h1>
  ${todo.length ? `<section class="card stack"><h2>Tue monete da controllare</h2><div class="list">${todo.map(([c, t, e]) => `<button data-coin="${c.id}"><span class="g" style="flex:1"><b>${esc(den(t))} ${c.y}</b><br><span class="mute sm">${esc(e[0].title)}</span></span>${icon('next')}</button>`).join('')}</div></section>` : ''}
  ${found.length ? `<section class="card stack"><h2>Trovati nella collezione</h2><div class="list">${found.map(c => { const t = S.types.get(c.t); return t ? `<button data-coin="${c.id}"><span class="g" style="flex:1"><b>${esc(den(t))} ${c.y || ''}</b><br><span class="mute sm">${esc(c.err.map(errName).join(', '))}</span></span>${icon('next')}</button>` : ''; }).join('')}</div></section>` : ''}
  ${seg([['tutti', 'Tutti'], ['errore', 'Errori'], ['variante', 'Varianti'], ['normale', 'Normali']], errK, 'errk')}
  ${errK === 'normale' ? '<p class="mute sm">Sembrano errori ma non lo sono.</p>' : ''}
  <div class="card list" style="padding:2px 16px">${l.map(e => `<button data-err="${e.id}"><span class="g" style="flex:1">${esc(e.title)}<br><span class="tag ${e.k}">${KN[e.k]}</span></span>${icon('next')}</button>`).join('')}</div></div>`;
}
const KN = { errore: 'Errore', variante: 'Variante', normale: 'È normale' };
const errName = id => (S.errors.find(e => e.id === id) || { title: id }).title;
function errSheet(id) {
  const e = S.errors.find(x => x.id === id); if (!e) return;
  sheet(`<div class="stack"><div class="row"><h2 class="g">${esc(e.title)}</h2><button class="x" data-close aria-label="Chiudi">${icon('x')}</button></div><p><span class="tag ${e.k}">${KN[e.k]}</span></p>
  <div><h3>Dove guardare</h3><p>${esc(e.look)}</p></div><div><h3>Che cosa significa</h3><p>${esc(e.why)}</p></div>
  ${e.src.length ? `<p class="sm">Fonti: ${e.src.map(s => `<a href="${s[1]}">${esc(s[0])}</a>`).join(', ')}</p>` : id.startsWith('gen-') ? '' : '<p class="mute sm">Senza una fonte affidabile: da prendere con cautela.</p>'}</div>`);
}

function vAltro() {
  const n = qty(S.coins), dup = S.coins.length && n - new Set(S.coins.map(c => c.t + c.y + (c.m || ''))).size;
  return `<div class="stack l"><h1>Altro</h1><section class="card stack"><h2>La collezione</h2><div class="two"><div><b class="num" style="font:600 28px var(--serif)">${n}</b><p class="mute sm">monete</p></div><div><b class="num" style="font:600 28px var(--serif)">${dup}</b><p class="mute sm">doppie</p></div></div>
  <button class="btn s" data-do="missing">Condividi l'elenco delle mancanti</button></section>
  <section class="card stack"><h2>Copia di sicurezza</h2><p class="sm mute">Un file unico con monete e foto. Salvalo prima di cambiare telefono o disinstallare.</p><button class="btn" data-do="export">Salva una copia</button><button class="btn s" data-do="import">Ripristina da una copia</button></section>
  <div id="setup">${setupCard()}</div>
  ${S.setup.state === 'ok' ? `<section class="card stack"><h2>Immagini di riferimento</h2><p class="num">${S.setup.refs || 0} immagini, ${Object.keys(S.refs).length} tipi coperti su ${S.types.size}</p><p class="sm mute">Per i tipi senza immagine: aggiungi la moneta a mano con una foto. Da quel momento l'app la riconosce.</p>${(S.setup.failed || []).length ? `<p class="note"><b>Non scaricate</b>${esc(S.setup.failed.join(', '))}</p>` : ''}<button class="btn s" data-do="setup">Cerca nuove monete</button></section>` : ''}
  <section class="card stack"><h2>Fonti</h2><p class="sm">Euro: Banca centrale europea. Franchi: Swissmint e Wikimedia Commons. Lire: Wikimedia Commons. Modello DINOv2 di Meta (Apache 2.0), testo letto con Google ML Kit.</p><p class="sm mute">Le tue foto restano sul telefono.</p><button class="lnk" data-do="credits">Autori delle immagini</button></section></div>`;
}

/* ---------- scheda di un tipo ---------- */
function typeSheet(id) {
  const t = S.types.get(id), l = mine(id), have = new Set(l.map(c => c.y)), r = S.refs[id] || {}, ph = [r.O, r.R, r.X].filter(Boolean).slice(0, 2), er = errorsFor(t);
  const ys = yearsOf(t).filter(y => !(S.none[id] || []).includes(y));
  sheet(`<div class="stack"><div class="row"><div class="g"><h2>${esc(den(t))}</h2><p>${esc(t.n)}${t.s ? ` <span class="mute">${esc(t.s)}</span>` : ''}</p></div><button class="x" data-close aria-label="Chiudi">${icon('x')}</button></div>
  ${ph.length ? `<div class="two">${ph.map(p => `<img class="pic big" src="${file(p)}" alt="Immagine di riferimento">`).join('')}</div>` : ''}
  <p class="sm mute num">${[S.cat.countries[t.c], span(t), t.m, String(t.mm).replace('.', ',') + ' mm', String(t.g).replace('.', ',') + ' g', t.tir].filter(Boolean).map(esc).join(' · ')}</p>
  ${l.length ? `<div class="card list" style="padding:2px 14px">${l.map(c => `<button data-coin="${c.id}">${c.f ? `<img class="pic" src="${file(c.f)}" alt="">` : ''}<span class="g num" style="flex:1"><b>${c.y || 'Anno non indicato'}${c.m ? ' ' + c.m : ''}</b>${c.q > 1 ? ` × ${c.q}` : ''} <span class="mute sm">${esc(c.g || '')}</span></span>${icon('next')}</button>`).join('')}</div>` : ''}
  <div class="stack" style="gap:8px"><h3>${ys.length > 1 ? 'Tocca un anno per aggiungerlo' : 'Aggiungi all\'album'}</h3><div class="years">${ys.map(y => `<button data-add="${id}" data-y="${y}" class="${have.has(y) ? 'h' : (t.unsure || []).includes(y) ? 'u' : ''} ${(t.sets || []).includes(y) ? 's' : ''}">${y}${(t.unsure || []).includes(y) ? '?' : ''}</button>`).join('')}</div>
  ${!t.sure ? '<p class="mute sm">Gli anni sono quelli del disegno: non tutti sono stati coniati, quindi non li conto tra i mancanti.</p>' : t.unsure ? '<p class="mute sm">Gli anni con ? potrebbero non esistere e non sono contati.</p>' : ''}${(t.sets || []).length ? '<p class="mute sm">Anni sottolineati: coniati solo per le confezioni da collezione.</p>' : ''}</div>
  ${er.length ? `<div><h3>Da sapere</h3><div class="list">${er.map(e => `<button data-err="${e.id}"><span class="g" style="flex:1">${esc(e.title)}</span><span class="tag ${e.k}">${KN[e.k]}</span></button>`).join('')}</div></div>` : ''}</div>`);
}

/* ---------- modulo di una moneta: nuova o gia' salvata ---------- */
let F = null;
const GR = ['', 'B', 'MB', 'BB', 'SPL', 'FDC'], GN = { '': 'Non indicata', B: 'B · bella', MB: 'MB · molto bella', BB: 'BB · bellissima', SPL: 'SPL · splendida', FDC: 'FDC · fior di conio' };
function form(o) { F = { chk: {}, q: 1, g: '', note: '', err: [], ...o }; stack.push({ form: 1 }); render(); $('#view').scrollTop = 0; }
const cand = () => F.res && F.res.cand.find(c => c.id === F.t);
function vForm() {
  const t = S.types.get(F.t), r = F.res, c = cand(), ys = t ? yearsOf(t) : [];
  const gu = c ? c.years || [] : [], an = t && r ? anomalies(r, c, t, F.y) : [], er = t ? errorsFor(t, F.y, F.m) : [];
  const lv = r && r.cand.length ? r.cand[0].conf : 0;
  F.auto = an.map(a => a[2]).filter(x => x !== 'map');
  const had = t ? mine(t.id).filter(x => x.y === F.y && (x.m || '') === (F.m || '') && x.id !== F.id) : [];
  return `<div class="stack l">${head(F.id ? 'La tua moneta' : r ? 'Risultato' : 'Aggiungi moneta')}
  ${F.f || F.b ? `<div class="two">${[F.f, F.b].filter(Boolean).map((p, i) => `<img class="pic big" src="${file(p)}" alt="${i ? 'Retro' : 'Fronte'}">`).join('')}</div>` : ''}
  ${t && !r && !F.f ? '<button class="btn s" data-do="addphoto">Aggiungi le foto</button>' : ''}
  ${r && r.warn && r.warn.length ? `<p class="note"><b>Foto migliorabile</b>${esc(r.warn.join(' '))}</p>` : ''}
  ${r ? `<section class="stack"><div class="row"><h2 class="g">${lv === 2 ? 'È questa' : lv === 1 ? 'Probabilmente è questa' : 'Non sono sicuro: scegli tu'}</h2></div><div class="cand">${r.cand.map(x => { const k = S.types.get(x.id); if (!k) return ''; const p = refPic(k); return `<button data-cand="${x.id}" aria-pressed="${x.id === F.t}">${p ? `<img class="pic" src="${file(p)}" alt="">` : `<span class="pic none ${k.m}">${short(k)}</span>`}<b>${esc(den(k))}</b><span>${esc(S.cat.countries[k.c])}</span></button>`; }).join('')}</div>
  <button class="lnk" data-do="search">Non è tra queste: cerca</button></section>` : ''}
  ${t ? `<section class="card stack"><div class="row"><div class="g"><h2>${esc(den(t))}</h2><p>${esc(t.n)}</p><p class="mute sm num">${esc(S.cat.countries[t.c])}, ${span(t)}</p></div>${!r && !F.id ? '<button class="lnk" data-do="search">Cambia</button>' : ''}</div>
  ${had.length ? `<p class="note"><b>Ce l'hai già</b>Salvandola la aggiungi come doppia.</p>` : !F.id && F.y ? '<p class="note ok"><b>Ti mancava</b></p>' : ''}
  <label>Anno${gu.length > 1 || (gu.length && !gu[0].sure) ? `<span class="chips">${gu.slice(0, 4).map(g => `<button class="chip num" data-year="${g.y}" aria-pressed="${g.y === F.y}">${g.y}</button>`).join('')}</span>` : ''}
  <select id="fy"><option value="">Non lo so</option>${ys.slice().reverse().map(y => `<option ${y === F.y ? 'selected' : ''}>${y}</option>`).join('')}</select></label>
  ${r && ys.length > 1 ? `<p class="mute sm">${F.y && gu[0] && gu[0].sure && gu[0].y === F.y ? 'Letto dalla foto. Controllalo.' : 'Controlla l\'anno sulla moneta: dalla foto non è certo.'}</p>` : ''}
  <div class="two"><label>Zecca${t.mints ? `<select id="fm"><option value="">Non lo so</option>${t.mints.map(m => `<option ${m === F.m ? 'selected' : ''}>${m}</option>`).join('')}</select>` : `<input id="fm" value="${esc(F.m || '')}" maxlength="4" placeholder="Nessuna">`}</label><label>Quantità<input id="fq" type="number" inputmode="numeric" min="1" value="${F.q}"></label></div>
  <label>Conservazione<select id="fg">${GR.map(g => `<option value="${g}" ${g === F.g ? 'selected' : ''}>${GN[g]}</option>`).join('')}</select></label>
  <label>Note<textarea id="fn">${esc(F.note)}</textarea></label></section>
  <section class="stack"><h2>Controllo errori di conio</h2>
  ${an.map(a => `<div class="note"><b>${esc(a[0])}</b>${esc(a[1])}</div>`).join('')}
  ${er.map(e => { const v = F.chk[e.id]; return `<div class="card stack"><div><span class="tag ${e.k}">${KN[e.k]}</span><h3 style="margin-top:8px">${esc(e.title)}</h3><p class="sm">${esc(e.look)}</p></div>${e.k === 'normale' ? `<p class="mute sm">${esc(e.why)}</p>` : `<div class="chips"><button class="chip" data-chk="${e.id}" data-v="si" aria-pressed="${v === 'si'}">Ce l'ha</button><button class="chip" data-chk="${e.id}" data-v="no" aria-pressed="${v === 'no'}">Non ce l'ha</button><button class="lnk sm" data-err="${e.id}">Dettagli</button></div>`}</div>`; }).join('')}
  ${!an.length && !er.length ? `<p class="mute">${F.y ? 'Nessun errore noto per questa moneta' : 'Scegli l\'anno per vedere gli errori noti'}${r ? ' e nessuna anomalia misurata sulla foto' : ''}.</p>` : ''}
  ${c && (c.cmpO || c.cmpR) ? '<button class="btn s" data-do="compare">Confronta con una moneta normale</button>' : ''}</section>
  <button class="btn" data-do="store">${F.id ? 'Salva le modifiche' : 'Salva nell\'album'}</button>${F.id ? '<button class="btn s" data-do="del">Elimina dall\'album</button>' : ''}` : r ? '' : '<button class="btn" data-do="search">Scegli la moneta</button>'}
  ${r && !F.id ? '<button class="btn s" data-do="shoot">Rifai le foto</button>' : ''}</div>`;
}
function readForm() { if ($('#fq')) { F.q = Math.max(1, parseInt($('#fq').value) || 1); F.note = $('#fn').value.trim(); F.g = $('#fg').value; F.m = $('#fm').value.trim().toUpperCase(); F.y = parseInt($('#fy').value) || null; } }
function pickType(id) {
  const t = S.types.get(id); F.t = id; const c = cand(), y = yearsOf(t);
  F.y = y.length === 1 ? y[0] : c && c.years && c.years[0] && c.years[0].sure ? c.years[0].y : null; F.m = t.mint || (c && c.mint) || ''; F.chk = {};
}
async function store() {
  readForm(); const t = S.types.get(F.t), isNew = !F.id, had = mine(F.t).length;
  const c = { id: F.id || Date.now().toString(36), t: F.t, y: F.y, m: F.m || '', q: F.q, g: F.g, note: F.note, f: F.f || null, b: F.b || null, chk: F.chk, ts: F.ts || Date.now() };
  c.err = [...new Set([...Object.keys(F.chk).filter(k => F.chk[k] === 'si'), ...(isNew ? F.auto : (F.err || []).filter(x => x.startsWith('gen-')))])];
  if (isNew) S.coins.push(c); else S.coins[S.coins.findIndex(x => x.id === c.id)] = c;
  try { await save(); } catch (e) { if (isNew) S.coins.pop(); toast('Non riesco a salvare: ' + e.message); return; }
  if ((isNew || F.fresh) && (F.f || F.b)) { const k = cand(); native('learn', { id: c.id, t: F.t, f: F.f, b: F.b, degO: k ? k.degO : null, degR: k ? k.degR : null, swap: k ? !!k.swap : false }).then(loadRefs).catch(() => {}); }
  stack = []; F = null; render(); toast(isNew ? `${den(t)} nell'album${had ? '' : ', è un tipo nuovo'}` : 'Modifiche salvate');
}

/* ---------- ricerca ---------- */
function searchSheet() {
  sheet(`<div class="stack"><div class="row"><h2 class="g">Cerca una moneta</h2><button class="x" data-close aria-label="Chiudi">${icon('x')}</button></div><input id="q" type="search" placeholder="Es. 100 lire, Italia 2 euro, Dante" autocomplete="off"><div id="hits" class="list"></div></div>`);
  const run = () => { const w = plain($('#q').value).split(/\s+/).filter(Boolean); const l = w.length ? [...S.types.values()].filter(t => { const s = plain([den(t), S.cat.countries[t.c], t.n, t.s, t.com ? 'commemorativa ' + t.from : ''].join(' ')); const k = s.split(/[\s,]+/); return w.every(x => /^\d{1,3}$/.test(x) ? k.includes(x) : s.includes(x)); }).slice(0, 40) : [];
    $('#hits').innerHTML = l.map(t => `<button data-hit="${t.id}">${refPic(t) ? `<img class="pic" src="${file(refPic(t))}" alt="">` : `<span class="pic none ${t.m}">${short(t)}</span>`}<span class="g" style="flex:1"><b>${esc(den(t))}</b> ${esc(t.n)}<br><span class="mute sm num">${esc(S.cat.countries[t.c])}, ${span(t)}</span></span></button>`).join('') || (w.length ? '<p class="mute">Nessuna moneta trovata.</p>' : ''); };
  $('#q').oninput = run; $('#q').focus();
}
function compareSheet() {
  const c = cand(), t = S.types.get(F.t), r = S.refs[t.id] || {}; let side = c.cmpO ? 'O' : 'R';
  const draw = () => { sheet(`<div class="stack"><div class="row"><h2 class="g">Confronto</h2><button class="x" data-close aria-label="Chiudi">${icon('x')}</button></div>${c.cmpO && c.cmpR ? seg([['O', 'Fronte'], ['R', 'Retro']], side, 'side') : ''}<div class="cmp"><img src="${file(c['cmp' + side][1])}" alt="Moneta di riferimento"><img src="${file(c['cmp' + side][0])}" alt="La tua moneta"></div><div class="row sm"><span class="g">Riferimento</span><span>La tua</span></div><input type="range" min="0" max="100" value="50" aria-label="Sposta il confine"><p class="mute sm">Sposta il cursore e cerca differenze nel disegno. Luce e usura cambiano l'aspetto: conta solo ciò che è in un posto diverso.</p></div>`);
    $('#sheet input').oninput = e => $('.cmp').style.setProperty('--p', e.target.value + '%');
    document.querySelectorAll('[data-side]').forEach(b => b.onclick = e => { e.stopPropagation(); side = b.dataset.side; draw(); }); };
  draw();
}

/* ---------- azioni ---------- */
async function recognise(p) {
  if (!p || !p.front) return;
  if (F) { stack = []; F = null; }
  $('#view').innerHTML = '<div class="stack" style="align-items:center;padding-top:34vh;text-align:center"><div class="spin"></div><p>Guardo la moneta…</p></div>';
  try {
    const r = await native('recognize', p); r.guided = !!p.guided;
    form({ res: r, f: r.f, b: r.b }); if (r.cand.length) { pickType(r.cand[0].id); render(); }
  } catch (e) { stack = []; render(); toast(e.message); }
}
const DO = {
  setup: () => { S.setup = { ...S.setup, state: 'run', step: 'Avvio…', n: 0, tot: 1 }; paintSetup(); native('setup').catch(e => { S.setup = { state: 'part', error: e.message }; paintSetup(); }); },
  shoot: async () => { try { recognise(await native('shoot')); } catch (e) { toast(e.message); } },
  pick: async () => { try { recognise(await native('pick')); } catch (e) { toast(e.message); } },
  addphoto: async () => { readForm(); const k = F; try { const p = await native('shoot'); if (!p || !p.front) return; const c = await native('prepare', p); if (F !== k) return; F.f = c.f; F.b = c.b; F.fresh = true; render(1); } catch (e) { toast(e.message); } },
  search: () => { if (F) readForm(); searchSheet(); }, compare: compareSheet, store,
  del: () => sheet(`<div class="stack"><h2>Eliminare questa moneta?</h2><p>Sparisce dall'album insieme alle sue foto. Non si può annullare.</p><button class="btn" data-do="delok">Elimina</button><button class="btn s" data-close>Annulla</button></div>`),
  delok: async () => { const c = S.coins.find(x => x.id === F.id); S.coins = S.coins.filter(x => x !== c); await save(); native('rm', { files: [c.f, c.b].filter(Boolean) }); closeSheet(); stack = []; F = null; render(); toast('Moneta eliminata'); },
  export: async () => { try { if (await native('export')) toast('Copia salvata'); } catch (e) { toast(e.message); } },
  import: async () => { try { if (await native('import')) { await loadState(); await loadRefs(); render(); toast('Collezione ripristinata'); } } catch (e) { toast(e.message); } },
  credits: async () => { const l = await native('credits'); sheet(`<div class="stack"><div class="row"><h2 class="g">Autori delle immagini</h2><button class="x" data-close aria-label="Chiudi">${icon('x')}</button></div>${l.length ? `<div class="list">${l.map(x => `<div class="it sm"><span>${esc(x)}</span></div>`).join('')}</div>` : '<p>Compaiono dopo aver scaricato le immagini.</p>'}</div>`); },
  missing: () => native('share', { text: missingText() })
};
function missingText() {
  const o = [];
  for (const [a, n] of [['EUR', 'EURO'], ['ITL', 'LIRE'], ['CHF', 'FRANCHI']]) {
    const l = [...S.types.values()].filter(t => t.a === a); if (!l.some(t => mine(t.id).length)) continue;
    o.push('', n);
    if (a === 'EUR') { const by = {}; l.filter(t => !mine(t.id).length).forEach(t => (by[t.c] ??= []).push(t.com ? `2 € ${t.from} ${t.n}` : short(t) + (t.s ? ` (${t.s})` : ''))); for (const c in by) if (l.some(t => t.c === c && mine(t.id).length)) o.push(S.cat.countries[c] + ': ' + by[c].join(', ')); }
    else l.forEach(t => { const h = new Set(mine(t.id).map(c => c.y)), m = counted(t).filter(y => !h.has(y)); if (t.sure ? m.length : !h.size) o.push(`${den(t)} ${t.n}` + (t.sure ? ': ' + m.join(', ') : '')); });
  }
  return o.length ? 'Monete che mi mancano' + o.join('\n') : 'La collezione è ancora vuota.';
}

document.addEventListener('click', e => {
  const a = e.target.closest('a[href]'); if (a) { e.preventDefault(); native('open', { url: a.href }); return; }
  if (e.target.id === 'sheet') return closeSheet();
  const b = e.target.closest('button'); if (!b) return; const d = b.dataset;
  if (d.tab) return go(d.tab); if ('back' in d) return void window.__back(); if ('close' in d) return closeSheet();
  if (d.do) return void DO[d.do]();
  if (d.area) { area = d.area; return render(); } if (d.show) { show = d.show; return render(1); } if (d.errk) { errK = d.errk; return render(1); }
  if (d.country) { stack.push({ c: d.country, y: $('#view').scrollTop }); render(); $('#view').scrollTop = 0; return; }
  if (d.type) return typeSheet(d.type); if (d.err) return errSheet(d.err);
  if (d.coin) { closeSheet(); const c = S.coins.find(x => x.id === d.coin); return form({ ...c, chk: { ...(c.chk || {}) } }); }
  if (d.add) { closeSheet(); const t = S.types.get(d.add); return form({ t: d.add, y: +d.y, m: t.mint || '' }); }
  if (d.cand) { readForm(); pickType(d.cand); return render(1); }
  if (d.hit) { closeSheet(); if (F) { pickType(d.hit); return render(1); } return typeSheet(d.hit); }
  if (d.year) { readForm(); F.y = +d.year; return render(1); }
  if (d.chk) { readForm(); F.chk[d.chk] = F.chk[d.chk] === d.v ? undefined : d.v; return render(1); }
});
document.addEventListener('change', e => { if (['fy', 'fm'].includes(e.target.id)) { readForm(); render(1); } });

function go(t) { tab = t; stack = []; F = null; closeSheet(); render(); $('#view').scrollTop = 0; }
function render(keepScroll) {
  const y = $('#view').scrollTop, cx = $('.cand') ? $('.cand').scrollLeft : 0, top = stack[stack.length - 1];
  $('#view').innerHTML = top && top.form ? vForm() : { foto: vFoto, album: vAlbum, errori: vErrori, altro: vAltro }[tab]();
  if (keepScroll) { $('#view').scrollTop = y; if ($('.cand')) $('.cand').scrollLeft = cx; }
  $('#tabs').innerHTML = [['foto', 'Foto'], ['album', 'Album'], ['errori', 'Errori'], ['altro', 'Altro']].map(([k, n]) => `<button data-tab="${k}" ${k === tab ? 'aria-current="page"' : ''}>${icon(k)}${n}</button>`).join('');
}
async function loadState() { const s = await native('load'); S.coins = s.coins || []; S.none = s.none || {}; }
async function loadRefs() {
  const r = await native('refs'); S.refs = r.refs || {};
  for (const c of r.comm || []) S.types.set(c.id, { id: c.id, a: 'EUR', c: c.c, d: '2e', v: 200, n: c.n || 'Commemorativa', s: 'Commemorativa', desc: c.desc, tir: c.tir, from: c.y, to: c.y, years: [c.y], sure: 1, com: 1, mm: 25.75, g: 8.5, m: 'bimetallica', ax: 'M', ...(c.c === 'DE' ? { mints: ['A', 'D', 'F', 'G', 'J'] } : {}) });
}
(async () => {
  const j = f => fetch(f).then(r => r.json());
  S.cat = await j('catalog.json'); S.cat.types.forEach(t => S.types.set(t.id, t)); S.errors = (await j('errors.json')).errors;
  await loadState(); await loadRefs(); S.setup = await native('status'); render(); window.__ready = true;
})().catch(e => { $('#view').innerHTML = '<p class="note"><b>L\'app non riesce ad aprire i dati</b>' + esc(e.message) + '</p>'; });
