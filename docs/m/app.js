// Kadrokur web answers: ?m=CODE opens a match, ?g=CODE the next match of a team.
// The Firebase web configuration is public by design; access is limited by firestore.rules.
import { initializeApp } from 'https://www.gstatic.com/firebasejs/12.6.0/firebase-app.js';
import { getAuth, signInAnonymously, onAuthStateChanged } from 'https://www.gstatic.com/firebasejs/12.6.0/firebase-auth.js';
import { getFirestore, doc, collection, onSnapshot, setDoc, updateDoc, deleteDoc, arrayUnion } from 'https://www.gstatic.com/firebasejs/12.6.0/firebase-firestore.js';

/** Set to true once the app is public on Google Play: shows the download button. */
const APP_LIVE = false;
const PKG = 'com.maximasoft.kadrokur';
const PLAY = 'https://play.google.com/store/apps/details?id=' + PKG;

const fb = initializeApp({ apiKey: 'AIzaSyAtuW6K8iCikPCu5MdIXffAipF1Ji0yfyQ', authDomain: 'kadrokur-de607.firebaseapp.com', projectId: 'kadrokur-de607',
  storageBucket: 'kadrokur-de607.firebasestorage.app', messagingSenderId: '832615916753', appId: '1:832615916753:web:7f60c155bcb106d2b711f0' });
const auth = getAuth(fb), db = getFirestore(fb);

const T = {
  tr: { coming: 'Geliyorum', maybe: 'Belki', out: 'Gelemem', ask: 'Geliyor musun?', yours: 'Yanıtın', name: 'Adın', pos: 'Mevki', GK: 'Kaleci', DEF: 'Defans', MID: 'Orta saha', FWD: 'Forvet',
    listed: 'Adım listede var', whichName: 'Adını seç', notListed: 'Listede yok, yeni ekle', nameFirst: 'Önce adını yaz', saved: 'Yanıtın kaydedildi', failed: 'Kaydedilemedi. Bağlantını kontrol et veya WhatsApp\'tan bildir.', denied: 'Kaydedilmedi: yanıt süresi dolmuş olabilir.',
    changeLater: 'Yanıtını bu tarayıcıdan istediğin zaman değiştirebilirsin.', pendingApproval: 'Organizatörün onayı bekleniyor', waiting: 'Kadro dolu, yedek listesindesin', full: 'Kadro ve yedek listesi dolu', closed: 'Yanıt süresi doldu',
    cancelled: 'Maç iptal edildi', finished: 'Maç bitti', whatsapp: 'WhatsApp\'tan bildir', waHint: 'Buradan olmuyorsa hazır mesajı organizatöre gönder.', waMsg: (n, a, t, c) => `Merhaba, ${t} için yanıtım: ${a}${n ? ' – ' + n : ''} (kod ${c})`,
    venue: 'Saha', map: 'Haritada aç', format: 'Format', duration: 'Süre', min: 'dk', price: 'Kişi başı', priceMonth: 'Kişi başı (aylık)', note: 'Not', organizer: 'Organizatör', deadline: 'Son yanıt', calendar: 'Takvime ekle',
    players: 'Gelenler', reserves: 'Yedek', maybeL: 'Belki', outL: 'Gelemeyenler', nobody: 'Henüz kimse yok. İlk sen ol!', web: 'web', you: 'sen',
    pay: 'Ödemen', paidBtn: 'Ödedim', cash: 'Nakit', bank: 'Havale / EFT', other: 'Diğer', how: 'Nasıl ödedin?', payNone: 'Ödenmedi', payPending: 'Onay bekliyor', payPaid: 'Ödendi', undo: 'Geri al', payNote: 'Buradan para gönderilmez, yalnızca organizatöre haber verilir.',
    lineup: 'Kadro', balance: 'Denge', proposals: 'Kadro önerileri', proposalOf: n => n + ' öneriyor', vote: 'Oy ver', voted: 'Oyun', votes: 'oy', result: 'Sonuç', mvp: 'Maçın adamı', A: 'A Takımı', B: 'B Takımı',
    missing: 'Maç bulunamadı', missingT: 'Linki kontrol et. Organizatör maçı silmiş olabilir.', noNext: 'Sıradaki maç henüz açılmadı', noNextT: 'Bu link hep aynı kalır, maç açılınca burada görünür.', offline: 'Bağlantı kurulamadı', offlineT: 'İnternetini kontrol edip tekrar dene.', retry: 'Tekrar dene',
    openApp: 'Uygulamada aç', getApp: 'Uygulamayı indir', privacy: 'Gizlilik', privacyNote: 'Adın bu maçın linkini bilen kişilere görünür.', enterCode: 'Maç kodunu yaz', go: 'Aç', remove: 'Kaydımı sil', removed: 'Kaydın silindi', every: (d, t) => `Her ${d} ${t}` },
  en: { coming: 'Coming', maybe: 'Maybe', out: 'Can\'t come', ask: 'Are you coming?', yours: 'Your answer', name: 'Your name', pos: 'Position', GK: 'Goalkeeper', DEF: 'Defender', MID: 'Midfielder', FWD: 'Forward',
    listed: 'My name is on the list', whichName: 'Choose your name', notListed: 'Not listed, add me', nameFirst: 'Type your name first', saved: 'Your answer is saved', failed: 'Not saved. Check your connection or tell the organizer on WhatsApp.', denied: 'Not saved: answers may be closed.',
    changeLater: 'You can change your answer later in this browser.', pendingApproval: 'Waiting for the organizer\'s approval', waiting: 'The team is full, you are a reserve', full: 'The squad and the reserve list are full', closed: 'Answers are closed',
    cancelled: 'The match is cancelled', finished: 'Match finished', whatsapp: 'Tell on WhatsApp', waHint: 'If this page does not work for you, send the ready message to the organizer.', waMsg: (n, a, t, c) => `Hi, my answer for ${t}: ${a}${n ? ' – ' + n : ''} (code ${c})`,
    venue: 'Pitch', map: 'Open map', format: 'Format', duration: 'Duration', min: 'min', price: 'Per player', priceMonth: 'Per player (monthly)', note: 'Note', organizer: 'Organizer', deadline: 'Answer until', calendar: 'Add to calendar',
    players: 'Coming', reserves: 'Reserves', maybeL: 'Maybe', outL: 'Not coming', nobody: 'Nobody yet. Be the first!', web: 'web', you: 'you',
    pay: 'Your payment', paidBtn: 'I paid', cash: 'Cash', bank: 'Bank transfer', other: 'Other', how: 'How did you pay?', payNone: 'Not paid', payPending: 'To confirm', payPaid: 'Paid', undo: 'Undo', payNote: 'No money is sent here, the organizer is only informed.',
    lineup: 'Line-up', balance: 'Balance', proposals: 'Proposed line-ups', proposalOf: n => 'Proposed by ' + n, vote: 'Vote', voted: 'Your vote', votes: 'votes', result: 'Result', mvp: 'Man of the match', A: 'Team A', B: 'Team B',
    missing: 'Match not found', missingT: 'Check the link. The organizer may have deleted the match.', noNext: 'The next match is not open yet', noNextT: 'This link never changes; the match appears here once it is open.', offline: 'No connection', offlineT: 'Check your internet connection and try again.', retry: 'Try again',
    openApp: 'Open in the app', getApp: 'Get the app', privacy: 'Privacy', privacyNote: 'Your name is visible to people who know the link of this match.', enterCode: 'Type the match code', go: 'Open', remove: 'Delete my entry', removed: 'Your entry is deleted', every: (d, t) => `Every ${d}, ${t}` }
};
const store = { get: k => { try { return localStorage.getItem(k) } catch { return null } }, set: (k, v) => { try { localStorage.setItem(k, v) } catch {} } };
let lang = store.get('lang') || ((navigator.language || 'tr').toLowerCase().startsWith('tr') ? 'tr' : 'en');
let L = T[lang];

const q = new URLSearchParams(location.search);
const clean = v => (v || '').toUpperCase().replace(/[^A-Z0-9]/g, '').slice(0, 6);
const groupId = clean(q.get('g')); let code = clean(q.get('m'));
const S = { me: null, group: undefined, match: undefined, players: null, pay: null, proposals: [], votes: {}, offline: false, claiming: false, paying: false, busy: false, openProp: null };
const app = document.getElementById('app');
const last = JSON.parse(store.get('person') || '{}');

// the two inputs live through every redraw, so typing is never interrupted
const nameIn = h('input', { id: 'name', maxLength: 40, autocomplete: 'name', value: last.name || '' });
const posIn = h('select', { id: 'pos' }); let posV = last.pos || 'MID'; posIn.onchange = () => posV = posIn.value;

/** Element helper; text is always inserted as text, never as HTML. */
function h(tag, props, ...kids) {
  const e = document.createElement(tag);
  for (const [k, v] of Object.entries(props || {})) { if (v == null || v === false) continue; if (k === 'style') e.style.cssText = v; else if (k in e && k !== 'list') e[k] = v; else e.setAttribute(k, v); }
  e.append(...kids.flat(9).filter(x => x != null && x !== false)); return e;
}
let toastT; function toast(t) { const e = document.getElementById('toast'); e.textContent = t; e.className = 'on'; clearTimeout(toastT); toastT = setTimeout(() => e.className = '', 3800); }
const loc = () => lang === 'tr' ? 'tr-TR' : 'en-GB';
const time = t => new Date(t).toLocaleTimeString(loc(), { hour: '2-digit', minute: '2-digit' });
const date = t => new Date(t).toLocaleDateString(loc(), { weekday: 'long', day: 'numeric', month: 'long' });
const color = v => '#' + (Number(v || 0) % 0x1000000).toString(16).padStart(6, '0');
const initials = n => n.trim().split(/\s+/).slice(0, 2).map(x => x[0]).join('').toLocaleUpperCase(loc());
const short = n => { const p = n.trim().split(/\s+/); return p.length > 1 ? p[0].slice(0, 10) + ' ' + p[p.length - 1][0] + '.' : n.slice(0, 12) };
const POSC = { GK: '#b7791f', DEF: '#2b6cb0', MID: '#2f855a', FWD: '#c53030' };
const safeUrl = u => { try { const x = new URL(u); return x.protocol === 'https:' || x.protocol === 'http:' ? x.href : null } catch { return null } };
const title = m => m.title || (m.venue ? m.venue : date(m.startAt)) ;
const teamN = (m, s) => (s === 'a' ? m.settings.nameA : m.settings.nameB) || (s === 'a' ? L.A : L.B);
const deadline = m => m.startAt - (m.settings.deadlineHours || 0) * 3600000;

function roster(m) {
  const ok = S.players.filter(p => p.approved !== false), by = (a, b) => a.name.localeCompare(b.name, 'tr');
  const going = ok.filter(p => p.status === 'in').sort((a, b) => a.respondedAt - b.respondedAt || by(a, b)), cap = m.sizeA + m.sizeB;
  return { cap, playing: going.slice(0, cap), waiting: going.slice(cap), maybe: ok.filter(p => p.status === 'maybe').sort(by), out: ok.filter(p => p.status === 'out').sort(by) };
}

// ---- drawing -------------------------------------------------------------------------------------------------------

function draw() {
  const focus = document.activeElement, keep = focus === nameIn, sel = keep ? [nameIn.selectionStart, nameIn.selectionEnd] : null;
  document.documentElement.lang = lang;
  app.replaceChildren(head(), ...body(), foot());
  if (keep) { nameIn.focus({ preventScroll: true }); nameIn.setSelectionRange(...sel); }
}
const head = () => h('div', { className: 'top' }, h('img', { src: '../icon.png', alt: '' }), h('span', {}, 'Kadrokur'),
  h('button', { className: 'lang', lang: lang === 'tr' ? 'en' : 'tr', onclick: () => { lang = lang === 'tr' ? 'en' : 'tr'; L = T[lang]; store.set('lang', lang); draw(); } }, lang === 'tr' ? 'English' : 'Türkçe'));
const foot = () => h('div', { className: 'foot' }, h('p', {}, L.privacyNote), h('p', {}, h('a', { href: '../privacy.html' }, L.privacy)));
const message = (t, sub, ...more) => [h('div', { className: 'card' }, h('h1', {}, t), sub && h('p', { className: 'mute' }, sub), ...more)];

function body() {
  if (!code && !groupId) { const i = h('input', { maxLength: 6, 'aria-label': L.enterCode, autocapitalize: 'characters' });
    return message(L.enterCode, null, h('form', { className: 'card', style: 'padding:0', onsubmit: e => { e.preventDefault(); const c = clean(i.value); if (c.length === 6) location.search = '?m=' + c; } }, i, h('button', { className: 'btn' }, L.go))); }
  if (S.offline && !S.match) return message(L.offline, L.offlineT, h('button', { className: 'btn', onclick: () => location.reload() }, L.retry), whatsapp(null));
  if (groupId && S.group === null) return message(L.missing, L.missingT);
  if (groupId && S.group && (!code || S.match === null)) return message(S.group.name, L.noNext + '. ' + L.noNextT);
  if (S.match === null) return message(L.missing, L.missingT);
  if (!S.match || !S.players || !S.me) return [h('div', { className: 'load' }, h('div', { className: 'ball' }, '⚽'))];
  const m = S.match, r = roster(m), mine = S.players.find(p => p.uid === S.me);
  return [hero(m, r), m.status === 'finished' && m.result ? result(m) : null, m.status === 'open' ? answer(m, r, mine) : null,
    mine && mine.status === 'in' && m.settings.payTracking && m.price > 0 ? payment(m, mine) : null,
    lineup(m), info(m), list(m, r), m.status === 'open' && m.settings.proposals !== 'off' && S.proposals.length ? proposals(m, mine) : null, links(m)].filter(Boolean);
}

function hero(m, r) {
  const st = m.status === 'cancelled' ? L.cancelled : m.status === 'finished' ? L.finished : `${r.playing.length}/${r.cap}`;
  return h('section', { className: 'hero' }, h('div', { className: 'row' }, h('span', { className: 'pill lime' }, `${m.sizeA}v${m.sizeB}`), h('span', { className: 'grow' }), h('span', { className: 'pill' }, st)),
    h('div', { className: 'time' }, time(m.startAt)), h('h1', {}, date(m.startAt)), h('p', { className: 'sub' }, [m.title, m.venue].filter(Boolean).join(' · ')), S.group && S.group.name !== m.title ? h('p', { className: 'sub' }, '🔁 ' + S.group.name) : null);
}

function answer(m, r, mine) {
  const open = Date.now() < deadline(m), card = h('section', { className: 'card' });
  const state = !open ? L.closed : !mine ? L.ask : mine.approved === false ? L.pendingApproval : mine.status === 'in' && r.waiting.some(p => p.id === mine.id) ? L.waiting : L.yours + ': ' + { in: L.coming, maybe: L.maybe, out: L.out }[mine.status];
  card.append(h('h2', {}, state));
  const free = S.players.filter(p => !p.uid && p.source === 'manual');
  if (!mine && open) {
    if (S.claiming) { const s = h('select', { id: 'claim', 'aria-label': L.whichName }, h('option', { value: '' }, L.whichName), free.map(p => h('option', { value: p.id, selected: S.claimId === p.id }, p.name))); s.onchange = () => S.claimId = s.value;
      card.append(s, h('button', { className: 'link', onclick: () => { S.claiming = false; S.claimId = null; draw(); } }, L.notListed)); }
    else { posIn.replaceChildren(...['GK', 'DEF', 'MID', 'FWD'].map(p => h('option', { value: p, selected: p === posV }, L[p])));
      card.append(h('label', {}, L.name, nameIn), h('label', {}, L.pos, posIn));
      if (free.length) card.append(h('button', { className: 'link', onclick: () => { S.claiming = true; draw(); } }, L.listed)); }
  }
  const b = (st, icon, text, c) => h('button', { className: mine?.status === st ? 'on' : '', style: '--c:var(--' + c + ')', disabled: !open || S.busy, 'aria-pressed': mine?.status === st ? 'true' : 'false', onclick: () => send(m, r, mine, st) }, h('b', { 'aria-hidden': 'true' }, icon), text);
  card.append(h('div', { className: 'ans' }, b('in', '✓', L.coming, 'in'), b('maybe', '?', L.maybe, 'maybe'), b('out', '✕', L.out, 'out')));
  if (mine && open) card.append(h('p', { className: 'mute' }, L.changeLater));
  card.append(whatsapp(m, mine));
  if (mine && open && mine.id === S.me) card.append(h('button', { className: 'link mute', onclick: () => write(() => deleteDoc(doc(db, 'matches', m.code, 'players', mine.id)), L.removed) }, L.remove));
  return card;
}
function whatsapp(m, mine) {
  return h('details', {}, h('summary', { className: 'mute' }, L.whatsapp), h('p', { className: 'mute', style: 'margin:8px 0' }, L.waHint),
    h('div', { className: 'ans' }, [['in', L.coming], ['maybe', L.maybe], ['out', L.out]].map(([k, t]) => h('button', { style: '--c:var(--' + k + ');min-height:48px', onclick: () =>
      open('https://wa.me/?text=' + encodeURIComponent(L.waMsg(mine?.name || nameIn.value.trim(), t, m ? `${title(m)} ${date(m.startAt)} ${time(m.startAt)}` : 'Kadrokur', code || groupId)), '_blank', 'noopener') }, t))));
}

function payment(m, mine) {
  const st = S.pay?.status || 'none', pill = { none: [L.payNone, 'out'], pending: [L.payPending, 'maybe'], paid: [L.payPaid, 'in'] }[st];
  const set = (status, method) => write(() => setDoc(doc(db, 'matches', m.code, 'payments', mine.id), { status, method, updatedAt: Date.now() }), null).then(() => { S.paying = false; draw(); });
  return h('section', { className: 'card' }, h('div', { className: 'row' }, h('h2', { className: 'grow' }, `${L.pay}: ${m.price} ${m.currency}`), h('span', { className: 'pill ' + pill[1] }, pill[0])),
    st === 'none' && !S.paying ? h('button', { className: 'btn', onclick: () => { S.paying = true; draw(); } }, '💸 ' + L.paidBtn) : null,
    st === 'none' && S.paying ? [h('p', {}, L.how), h('div', { className: 'ans' }, [['cash', L.cash], ['bank', L.bank], ['other', L.other]].map(([k, t]) => h('button', { style: '--c:var(--in);min-height:52px', disabled: S.busy, onclick: () => set('pending', k) }, t)))] : null,
    st === 'pending' ? h('button', { className: 'link', onclick: () => set('none', '') }, L.undo) : null, h('p', { className: 'mute' }, L.payNote));
}

function info(m) {
  const rows = [[L.venue, m.venue], [L.format, `${m.sizeA}v${m.sizeB}`], [L.duration, `${m.durationMin} ${L.min}`], [m.monthlyFee ? L.priceMonth : L.price, m.price > 0 && `${m.price} ${m.currency}`],
    [L.deadline, m.settings.deadlineHours > 0 && `${date(deadline(m))} ${time(deadline(m))}`], [L.organizer, m.organizerName], [L.note, m.note]].filter(x => x[1]);
  const map = safeUrl(m.mapsUrl) || (m.venue ? 'https://www.google.com/maps/search/?api=1&query=' + encodeURIComponent(m.venue) : null);
  return h('section', { className: 'card' }, h('dl', {}, rows.map(([a, b]) => [h('dt', {}, a), h('dd', {}, b)])),
    h('div', { className: 'row' }, map ? h('a', { className: 'btn soft', href: map, target: '_blank', rel: 'noopener noreferrer' }, '📍 ' + L.map) : null, m.status === 'open' ? h('button', { className: 'btn soft', onclick: () => calendar(m) }, '📅 ' + L.calendar) : null));
}
function calendar(m) {
  const f = t => new Date(t).toISOString().replace(/[-:]|\.\d+/g, '');
  const u = new URLSearchParams({ action: 'TEMPLATE', text: '⚽ ' + title(m), dates: f(m.startAt) + '/' + f(m.startAt + m.durationMin * 60000), location: m.venue || '', details: location.href });
  open('https://calendar.google.com/calendar/render?' + u, '_blank', 'noopener');
}

function list(m, r) {
  const sec = (t, l, num) => l.length ? [h('h2', {}, `${t} (${l.length})`), h('ol', { className: 'pl' }, l.map((p, i) => h('li', {}, num ? h('span', { className: 'no' }, i + 1) : null,
    h('span', { className: 'av', style: 'background:' + (POSC[p.pos] || POSC.MID) }, initials(p.name)), h('span', { className: 'n' }, p.name, p.uid === S.me ? ` (${L.you})` : ''), h('span', { className: 'mute' }, (p.source === 'web' ? '🌐 ' : '') + (L[p.pos] || '')))))] : null;
  return h('section', { className: 'card' }, r.playing.length ? null : h('p', { className: 'mute' }, L.nobody), sec(L.players, r.playing, true), sec(L.reserves, r.waiting, true), sec(L.maybeL, r.maybe), sec(L.outL, r.out));
}

const NS = 'http://www.w3.org/2000/svg';
function svg(tag, a, ...k) { const e = document.createElementNS(NS, tag); for (const [x, v] of Object.entries(a)) e.setAttribute(x, v); e.append(...k); return e; }
function pitch(m, l) {
  const s = svg('svg', { viewBox: '0 0 70 112', class: 'pitch', role: 'img', 'aria-label': L.lineup });
  for (let i = 0; i < 10; i++) s.append(svg('rect', { x: 0, y: i * 11.2, width: 70, height: 11.3, fill: i % 2 ? '#14663a' : '#187445' }));
  const line = { fill: 'none', stroke: '#ffffffa8', 'stroke-width': .5 };
  s.append(svg('rect', { x: 2.5, y: 2.5, width: 65, height: 107, rx: 1, ...line }), svg('path', { d: 'M2.5 56h65M19 2.5v14h32v-14M19 109.5v-14h32v14M28 2.5v5h14v-5M28 109.5v-5h14v5', ...line }), svg('circle', { cx: 35, cy: 56, r: 9, ...line }));
  const by = Object.fromEntries(S.players.map(p => [p.id, p])), most = Math.max(l.a.length, l.b.length), r = most <= 7 ? 3.9 : most <= 9 ? 3.5 : 3.1, names = [];
  for (const [ids, isA, c] of [[l.a, true, color(m.settings.colorA)], [l.b, false, color(m.settings.colorB)]]) ids.forEach((id, i) => {
    const [px, py] = l.spots?.[id] || [(i + 1) / (ids.length + 1), .5], x = (isA ? px : 1 - px) * 70, y = isA ? 102.5 - py * 41.5 : 6 + py * 41.5, n = by[id]?.name || '?';
    const v = parseInt(c.slice(1), 16), dark = (v >> 16) * .3 + (v >> 8 & 255) * .59 + (v & 255) * .11 > 150;
    s.append(svg('circle', { cx: x, cy: y, r, fill: c, stroke: '#fff', 'stroke-width': .5 }), svg('text', { x, y: y + r * .33, 'text-anchor': 'middle', 'font-size': r * .95, 'font-weight': 800, fill: dark ? '#111' : '#fff' }, initials(n)));
    names.push(svg('text', { x, y: y + r + 2.9, 'text-anchor': 'middle', 'font-size': 2.6, 'font-weight': 700, fill: '#fff', stroke: '#0a2a18', 'stroke-width': .7, 'paint-order': 'stroke' }, short(n)));
  });
  s.append(...names); return s;
}
const teams = m => h('div', { className: 'teams' }, ['a', 'b'].map(s => h('span', {}, h('i', { className: 'dot', style: 'background:' + color(s === 'a' ? m.settings.colorA : m.settings.colorB) }), teamN(m, s))));
function lineup(m) {
  const l = m.lineup; if (!l || !(l.a || []).length) return null;
  return h('section', { className: 'card' }, h('div', { className: 'row' }, h('h2', { className: 'grow' }, L.lineup), l.balance ? h('span', { className: 'pill in' }, `${L.balance} ${l.balance}`) : null), teams(m), pitch(m, l));
}
function result(m) {
  const r = m.result, by = Object.fromEntries(S.players.map(p => [p.id, p.name]));
  const goals = ids => ids.filter(i => r.goals?.[i]).map(i => h('div', { className: 'mute' }, `⚽${r.goals[i]} ${short(by[i] || '?')}`));
  return h('section', { className: 'card' }, h('div', { className: 'score' }, h('div', {}, teamN(m, 'a')), h('b', {}, `${r.scoreA} - ${r.scoreB}`), h('div', {}, teamN(m, 'b')), h('div', {}, goals(m.lineup?.a || [])), h('span'), h('div', {}, goals(m.lineup?.b || []))),
    r.mvp && by[r.mvp] ? h('p', { style: 'text-align:center' }, `⭐ ${L.mvp}: ${by[r.mvp]}`) : null);
}
function proposals(m, mine) {
  const count = {}; Object.values(S.votes).forEach(v => count[v] = (count[v] || 0) + 1); const my = S.votes[S.me];
  return h('section', { className: 'card' }, h('h2', {}, L.proposals), [...S.proposals].sort((a, b) => (count[b.id] || 0) - (count[a.id] || 0)).map(p => h('details', { open: S.openProp === p.id, ontoggle: e => { if (e.target.open) S.openProp = p.id; else if (S.openProp === p.id) S.openProp = null; } },
    h('summary', { style: 'padding:8px 0' }, `${L.proposalOf(p.name)} · ${L.balance} ${p.lineup?.balance || 0} · ${count[p.id] || 0} ${L.votes}`), pitch(m, { a: [], b: [], ...p.lineup }),
    m.settings.voting && mine ? h('button', { className: 'btn' + (my === p.id ? '' : ' soft'), style: 'margin-top:10px', disabled: S.busy, onclick: () => write(() => my === p.id ? deleteDoc(doc(db, 'matches', m.code, 'votes', S.me)) : setDoc(doc(db, 'matches', m.code, 'votes', S.me), { p: p.id }), null) }, my === p.id ? '✓ ' + L.voted : '👍 ' + L.vote) : null)));
}
function links(m) {
  const android = /Android/i.test(navigator.userAgent), path = `erhancppur-oss.github.io/Kadrokur/m?m=${m.code}`;
  if (!android && !APP_LIVE) return null;
  return h('section', { className: 'card' }, android ? h('a', { className: 'btn soft', href: `intent://${path}#Intent;scheme=https;package=${PKG};S.browser_fallback_url=${encodeURIComponent(APP_LIVE ? PLAY : location.href)};end` }, '📱 ' + L.openApp) : null, APP_LIVE ? h('a', { className: 'btn soft', href: PLAY }, L.getApp) : null);
}

// ---- writing -------------------------------------------------------------------------------------------------------

/** Runs one write and always ends with a message; a missing network never leaves the buttons locked. */
async function write(f, ok) {
  if (S.busy) return false; S.busy = true; draw();
  try { await Promise.race([f(), new Promise((_, no) => setTimeout(() => no(new Error('timeout')), 12000))]); if (ok) toast(ok); return true; }
  catch (e) { console.warn(e); toast(e.code === 'permission-denied' ? L.denied : L.failed); return false; }
  finally { S.busy = false; draw(); }
}
function send(m, r, mine, status) {
  if (status === 'in' && mine?.status !== 'in' && r.playing.length >= r.cap && r.waiting.length >= m.settings.subs) return toast(L.full);
  const now = Date.now(), players = id => doc(db, 'matches', m.code, 'players', id), who = !mine && S.claiming ? S.players.find(p => p.id === S.claimId) : null;
  if (!mine && S.claiming && !who) return toast(L.whichName);
  const name = nameIn.value.trim();
  if (!mine && !who && !name) { toast(L.nameFirst); return nameIn.focus(); }
  write(async () => {
    const later = s => status === 'in' && s !== 'in' ? { respondedAt: now } : {};
    if (mine) await updateDoc(players(mine.id), { status, changedAt: now, ...later(mine.status) });
    else if (who) await updateDoc(players(who.id), { uid: S.me, source: 'web', status, changedAt: now, ...later(who.status) });
    else { store.set('person', JSON.stringify({ name, pos: posV }));
      await setDoc(players(S.me), { name, uid: S.me, status, source: 'web', approved: !m.settings.webApproval, pos: posV, pos2: null, foot: 'R', age: 0, number: 0,
        skills: { speed: 5, tech: 5, shot: 5, defence: 5, stamina: 5, keeper: posV === 'GK' ? 7 : 5 }, stats: {}, respondedAt: now, changedAt: now, regular: false }); }
    if (!(m.memberIds || []).includes(S.me)) await updateDoc(doc(db, 'matches', m.code), { memberIds: arrayUnion(S.me) }).catch(e => console.warn('member', e));
  }, L.saved);
}

// ---- live data -----------------------------------------------------------------------------------------------------

let subs = [];
function watchMatch(c) {
  subs.forEach(f => f()); subs = []; code = c; Object.assign(S, { match: undefined, players: null, proposals: [], votes: {}, pay: null });
  if (!c) return draw();
  const on = (ref, f, quiet) => { const off = onSnapshot(ref, s => { f(s); draw(); }, e => { console.warn(e); if (!quiet) { S.offline = true; draw(); } }); subs.push(off); return off; };
  const all = s => s.docs.map(d => ({ ...d.data(), id: d.id }));
  let payFor = null, payOff = null;
  on(doc(db, 'matches', c), s => { if (s.exists()) S.match = { ...s.data(), code: c }; else if (!s.metadata.fromCache) S.match = null; else S.offline = true; });
  on(collection(db, 'matches', c, 'players'), s => {
    if (s.metadata.fromCache && s.empty) return;
    S.players = all(s); const id = S.players.find(p => p.uid === S.me)?.id || null;
    if (id !== payFor) { payOff?.(); payFor = id; S.pay = null; if (id) payOff = on(doc(db, 'matches', c, 'payments', id), d => { S.pay = d.data() || null; }, true); }
  });
  on(collection(db, 'matches', c, 'proposals'), s => { S.proposals = all(s).filter(p => p.lineup); }, true);
  on(collection(db, 'matches', c, 'votes'), s => { S.votes = Object.fromEntries(s.docs.map(d => [d.id, d.data().p])); }, true);
}
function start() {
  if (groupId) onSnapshot(doc(db, 'groups', groupId), s => {
    if (!s.exists()) { if (!s.metadata.fromCache) S.group = null; else S.offline = true; return draw(); }
    const before = S.group?.nextMatch; S.group = s.data();
    if (S.group.nextMatch !== before) watchMatch(S.group.nextMatch || ''); draw();
  }, e => { console.warn(e); S.offline = true; draw(); });
  else if (code) watchMatch(code);
}
draw();
if (code || groupId) {
  let begun = false;
  onAuthStateChanged(auth, u => { if (u) { S.me = u.uid; if (!begun) { begun = true; start(); } draw(); } else signInAnonymously(auth).catch(e => { console.warn(e); S.offline = true; draw(); }); });
  setInterval(() => { if (!document.hidden && S.match && document.activeElement?.tagName !== 'SELECT' && !document.querySelector('details[open]')) draw(); }, 60000);
}
