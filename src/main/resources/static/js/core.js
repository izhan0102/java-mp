// Shared helpers: API client, session, i18n, formatting, UI primitives.

export const state = {
    meta: null,
    user: JSON.parse(localStorage.getItem('dihadi.user') || 'null'),
    lang: localStorage.getItem('dihadi.lang') || 'en',
};

export function setUser(u) {
    state.user = u;
    if (u) localStorage.setItem('dihadi.user', JSON.stringify(u));
    else localStorage.removeItem('dihadi.user');
    document.dispatchEvent(new CustomEvent('user-changed'));
}

export async function api(path, { method = 'GET', body } = {}) {
    const headers = { 'Accept': 'application/json' };
    if (body !== undefined) headers['Content-Type'] = 'application/json';
    if (state.user) headers['X-User'] = state.user.id;
    const res = await fetch('/api' + path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) });
    const text = await res.text();
    const data = text ? JSON.parse(text) : null;
    if (!res.ok) throw new Error((data && data.error) || res.statusText);
    return data;
}

// ------------------------------------------------------------------ i18n
const HI = {
    'nav.work': 'काम खोजें', 'nav.hire': 'काम दें', 'nav.sms': 'SMS लाइन', 'nav.insights': 'जानकारी', 'nav.verify': 'जाँच',
    'Jobs for you': 'आपके लिए काम', 'My work': 'मेरा काम', 'Wallet': 'बटुआ', 'Kaam Patra': 'काम पत्र',
    'Free for work today': 'आज काम के लिए खाली', 'Employers nearby can see you': 'पास के मालिक आपको देख सकते हैं',
    'Turn on so employers can invite you': 'चालू करें ताकि मालिक बुला सकें',
    'Apply': 'आवेदन करें', 'Applied': 'आवेदन हो गया', 'Listen': 'सुनें', 'Why this job?': 'यह काम क्यों?',
    'per day': 'प्रति दिन', 'Take-home': 'हाथ में', 'after bus fare': 'बस किराया के बाद', 'All': 'सभी',
    'Within': 'दूरी', 'Starts today': 'आज से', 'Accept offer': 'ऑफ़र मानें', 'Decline': 'मना करें',
    "I've arrived": 'मैं पहुँच गया', 'Withdraw': 'निकालें', 'Balance': 'बैलेंस', 'Rating': 'रेटिंग',
    'Shows up': 'हाज़िरी', 'Jobs done': 'काम किए', 'Wages locked in escrow': 'मज़दूरी सुरक्षित जमा है',
    'Offers & active work': 'ऑफ़र और चालू काम', 'History': 'पुराना काम', 'Below minimum wage': 'न्यूनतम मज़दूरी से कम',
    'Fair wage': 'सही मज़दूरी', 'Above market': 'बाज़ार से ज़्यादा', 'At minimum': 'न्यूनतम पर',
    'jobs match your skills': 'काम आपके हुनर से मेल खाते हैं', 'Good morning': 'नमस्ते',
};
export function t(key) {
    if (state.lang === 'hi' && HI[key]) return HI[key];
    if (key.startsWith('nav.')) return { 'nav.work': 'Find work', 'nav.hire': 'Hire', 'nav.sms': 'SMS line', 'nav.insights': 'Insights', 'nav.verify': 'Verify' }[key];
    return key;
}
export function toggleLang() {
    state.lang = state.lang === 'en' ? 'hi' : 'en';
    localStorage.setItem('dihadi.lang', state.lang);
    document.documentElement.lang = state.lang;
    document.querySelectorAll('[data-t]').forEach(el => el.textContent = t(el.dataset.t));
    document.dispatchEvent(new CustomEvent('lang-changed'));
}

// ------------------------------------------------------------------ formatting
export const esc = s => String(s ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
export const inr = n => '₹' + Number(n || 0).toLocaleString('en-IN');
export const initials = name => String(name || '?').split(/\s+/).filter(Boolean).slice(0, 2).map(p => p[0]).join('').toUpperCase();

export function skill(code) {
    return state.meta?.skills.find(s => s.code === code) || { code, label: code, hindi: code, icon: '•', minWage: 0 };
}
export const skillLabel = code => state.lang === 'hi' ? skill(code).hindi : skill(code).label;

export function ago(iso) {
    const s = Math.max(0, (Date.now() - new Date(iso).getTime()) / 1000);
    if (s < 45) return 'just now';
    if (s < 3600) return Math.round(s / 60) + 'm ago';
    if (s < 86400) return Math.round(s / 3600) + 'h ago';
    return Math.round(s / 86400) + 'd ago';
}

export function dayLabel(dateStr) {
    const d = new Date(dateStr + 'T00:00:00');
    const today = new Date(); today.setHours(0, 0, 0, 0);
    const diff = Math.round((d - today) / 86400000);
    if (diff === 0) return 'Today';
    if (diff === 1) return 'Tomorrow';
    if (diff === -1) return 'Yesterday';
    return d.toLocaleDateString('en-IN', { weekday: 'short', day: 'numeric', month: 'short' });
}

export const fmtDate = s => new Date(s.length === 10 ? s + 'T00:00:00' : s).toLocaleDateString('en-IN', { day: 'numeric', month: 'short', year: 'numeric' });
export const fmtTime = s => new Date(s).toLocaleTimeString('en-IN', { hour: 'numeric', minute: '2-digit' });

// ------------------------------------------------------------------ UI primitives
export function h(html) {
    const t = document.createElement('template');
    t.innerHTML = html.trim();
    return t.content.firstElementChild;
}

export function toast(msg, { light = false, icon = '' } = {}) {
    const el = h(`<div class="toast ${light ? 'light' : ''}">${icon ? `<span class="emoji">${icon}</span>` : ''}<span>${esc(msg)}</span></div>`);
    document.getElementById('toasts').append(el);
    setTimeout(() => { el.classList.add('out'); setTimeout(() => el.remove(), 350); }, 3800);
}

export function modal(html, onMount) {
    const root = document.getElementById('modalRoot');
    const bg = h(`<div class="modal-bg"><div class="modal">${html}</div></div>`);
    const close = () => { bg.classList.add('closing'); setTimeout(() => bg.remove(), 250); document.removeEventListener('keydown', onKey); };
    const onKey = e => { if (e.key === 'Escape') close(); };
    bg.addEventListener('click', e => { if (e.target === bg || e.target.closest('[data-close]')) close(); });
    document.addEventListener('keydown', onKey);
    root.append(bg);
    onMount?.(bg.querySelector('.modal'), close);
    return close;
}

export function scoreRing(score, size = 48) {
    const r = size / 2 - 3, c = 2 * Math.PI * r;
    const id = 'r' + Math.random().toString(36).slice(2, 8);
    requestAnimationFrame(() => requestAnimationFrame(() => {
        const el = document.getElementById(id);
        if (el) el.style.strokeDashoffset = c * (1 - score / 100);
    }));
    return `<div class="score" style="width:${size}px;height:${size}px" title="Match score">
        <svg width="${size}" height="${size}"><circle class="track" cx="${size / 2}" cy="${size / 2}" r="${r}"/>
        <circle id="${id}" class="val" cx="${size / 2}" cy="${size / 2}" r="${r}" stroke-dasharray="${c}" stroke-dashoffset="${c}"/></svg>
        <b>${score}</b></div>`;
}

export function fairBadge(wage) {
    const map = { BELOW_MINIMUM: [0, 'Below minimum wage'], AT_MINIMUM: [1, 'At minimum'], FAIR: [2, 'Fair wage'], GOOD: [3, 'Above market'] };
    const [n, label] = map[wage.verdict];
    return `<span class="fair" title="${esc(wage.message)}"><span class="bars">${[0, 1, 2].map(i => `<i class="${i < n ? 'on' : ''}"></i>`).join('')}</span>${t(label)}</span>`;
}

export function stars(n) {
    if (!n) return '<span class="faint">New</span>';
    return `${n.toFixed ? n.toFixed(1) : n}★`;
}

export function countUp(el, to, { prefix = '', duration = 1200 } = {}) {
    const from = Number(el.dataset.v || 0);
    el.dataset.v = to;
    const start = performance.now();
    const step = now => {
        const p = Math.min(1, (now - start) / duration);
        const e = 1 - Math.pow(1 - p, 4);
        el.textContent = prefix + Math.round(from + (to - from) * e).toLocaleString('en-IN');
        if (p < 1) requestAnimationFrame(step);
    };
    requestAnimationFrame(step);
}

export function observeReveal(root = document) {
    const io = new IntersectionObserver(entries => {
        entries.forEach(e => { if (e.isIntersecting) { e.target.classList.add('in'); io.unobserve(e.target); } });
    }, { threshold: .12 });
    root.querySelectorAll('.reveal').forEach(el => io.observe(el));
}

/** Animated underline for .tabs and pill for .seg */
export function inkTabs(container) {
    const ink = container.querySelector('.ink, .seg-pill');
    const on = container.querySelector('button.on');
    if (!ink || !on) return;
    ink.style.left = on.offsetLeft + 'px';
    ink.style.width = on.offsetWidth + 'px';
}

export function stagger(container) {
    [...container.children].forEach((c, i) => c.style.setProperty('--i', Math.min(i, 14)));
    container.classList.add('stagger');
}

// ------------------------------------------------------------------ voice
let speakingBtn = null;
export function speak(text, btn) {
    if (!('speechSynthesis' in window)) { toast('Voice is not supported in this browser', { light: true }); return; }
    window.speechSynthesis.cancel();
    if (speakingBtn) speakingBtn.classList.remove('speaking');
    if (speakingBtn === btn) { speakingBtn = null; return; }
    const u = new SpeechSynthesisUtterance(text);
    u.lang = state.lang === 'hi' ? 'hi-IN' : 'en-IN';
    u.rate = .95;
    speakingBtn = btn;
    btn?.classList.add('speaking');
    u.onend = u.onerror = () => { btn?.classList.remove('speaking'); speakingBtn = null; };
    window.speechSynthesis.speak(u);
}

export const ICON = {
    speaker: '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M11 5 6 9H2v6h4l5 4V5z"/><path d="M15.5 8.5a5 5 0 0 1 0 7"/><path d="M19 5a10 10 0 0 1 0 14"/></svg>',
    lock: '<svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round"><rect x="5" y="11" width="14" height="10" rx="2"/><path d="M8 11V7a4 4 0 0 1 8 0v4"/></svg>',
    send: '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M22 2 11 13"/><path d="M22 2 15 22l-4-9-9-4 20-7z"/></svg>',
    arrow: '<span class="arrow">→</span>',
    pin: '<svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 21s-7-6.1-7-11a7 7 0 0 1 14 0c0 4.9-7 11-7 11z"/><circle cx="12" cy="10" r="2.5"/></svg>',
    clock: '<svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/></svg>',
    check: '✓',
    plus: '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round"><path d="M12 5v14M5 12h14"/></svg>',
};
