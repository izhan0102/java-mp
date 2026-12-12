import { api, state, setUser, esc, t, toggleLang, modal, initials, ICON } from './core.js';
import { landing } from './landing.js';
import { workerView } from './worker.js';
import { employerView } from './employer.js';
import { smsView } from './sms.js';
import { insightsView } from './insights.js';
import { passportView, verifyView } from './passport.js';

const app = document.getElementById('app');
let handlers = { activity: [], lang: [] };

function ctx() {
    return {
        onActivity: fn => handlers.activity.push(fn),
        onLang: fn => handlers.lang.push(fn),
    };
}

async function route() {
    handlers = { activity: [], lang: [] };
    window.speechSynthesis?.cancel();
    const [, page = '', arg] = location.hash.replace(/^#/, '').split('/');
    document.querySelectorAll('[data-nav]').forEach(a => a.classList.toggle('active', a.dataset.nav === page));
    document.querySelectorAll('.mobile-nav a').forEach(a => a.classList.toggle('active', a.dataset.nav === page));
    window.scrollTo({ top: 0, behavior: 'instant' in window ? 'instant' : 'auto' });
    const c = ctx();
    try {
        switch (page) {
            case 'work': return await workerView(app, c);
            case 'hire': return await employerView(app, c);
            case 'sms': return await smsView(app, c);
            case 'insights': return await insightsView(app, c);
            case 'passport': return await passportView(app, c, arg);
            case 'verify': return await verifyView(app, c, arg);
            default: return await landing(app, c);
        }
    } catch (err) {
        console.error(err);
        app.innerHTML = `<div class="view verify-box wrap"><div class="h1">Something went wrong</div><p class="muted">${esc(err.message)}</p><a class="btn" href="#/">Home</a></div>`;
    }
}

function renderChip() {
    const chip = document.getElementById('profileChip');
    const u = state.user;
    if (!u) {
        chip.className = 'profile-chip empty';
        chip.textContent = 'Choose profile';
    } else {
        chip.className = 'profile-chip';
        chip.innerHTML = `<span class="avatar ${u.role === 'employer' ? 'ghost' : ''}">${initials(u.name)}</span>${esc(u.name.split(' ')[0])}`;
    }
}

function profileMenu() {
    const ps = state.meta.personas;
    modal(`<div class="eyebrow">Demo profiles</div><h2 class="h1" style="font-size:34px;margin:8px 0 18px">Switch profile</h2>
        <div class="stack" style="gap:8px">${ps.map(p => `<button class="card hover persona" data-id="${p.id}" style="padding:14px">
          <span class="avatar md ${p.role === 'employer' ? 'ghost' : ''}">${initials(p.name)}</span>
          <span class="grow"><span class="h3" style="display:block">${esc(p.name)} ${state.user?.id === p.id ? '<span class="chip dark" style="height:20px;margin-left:6px">current</span>' : ''}</span>
          <span class="small muted">${p.role === 'worker' ? 'Worker' : 'Employer'} · ${esc(p.subtitle)}</span></span><span class="go">${ICON.arrow}</span></button>`).join('')}</div>
        ${state.user ? '<div class="row" style="justify-content:flex-end;margin-top:16px"><button class="btn ghost sm" id="out">Sign out</button></div>' : ''}`,
        (m, close) => {
            m.querySelectorAll('[data-id]').forEach(b => b.addEventListener('click', () => {
                const p = ps.find(x => x.id === b.dataset.id);
                close();
                setUser({ id: p.id, role: p.role, name: p.name });
                location.hash = p.role === 'worker' ? '#/work' : '#/hire';
            }));
            m.querySelector('#out')?.addEventListener('click', () => { close(); setUser(null); location.hash = '#/'; });
        });
}

function connectStream() {
    const dot = document.querySelector('.live-dot');
    const es = new EventSource('/api/stream');
    es.addEventListener('hello', () => dot.classList.remove('off'));
    es.addEventListener('activity', e => {
        const a = JSON.parse(e.data);
        handlers.activity.forEach(fn => { try { fn(a); } catch (err) { console.error(err); } });
    });
    es.onerror = () => dot.classList.add('off');
}

function mobileNav() {
    const nav = document.createElement('nav');
    nav.className = 'mobile-nav';
    nav.innerHTML = [['', 'Home'], ['work', 'Work'], ['hire', 'Hire'], ['sms', 'SMS'], ['insights', 'Insights']]
        .map(([k, l]) => `<a href="#/${k}" data-nav="${k}">${l}</a>`).join('');
    document.body.append(nav);
}

async function boot() {
    state.meta = await api('/meta');
    document.documentElement.lang = state.lang;
    document.querySelectorAll('[data-t]').forEach(el => el.textContent = t(el.dataset.t));
    renderChip();
    mobileNav();
    document.getElementById('profileChip').addEventListener('click', profileMenu);
    document.getElementById('langBtn').addEventListener('click', () => { toggleLang(); handlers.lang.forEach(fn => fn()); });
    document.addEventListener('user-changed', () => { renderChip(); route(); });
    window.addEventListener('hashchange', route);
    const nav = document.getElementById('nav');
    window.addEventListener('scroll', () => nav.classList.toggle('scrolled', window.scrollY > 8), { passive: true });
    // Keep relative timestamps fresh.
    setInterval(() => document.querySelectorAll('time[data-at]').forEach(el => {
        const s = (Date.now() - new Date(el.dataset.at)) / 1000;
        el.textContent = s < 45 ? 'just now' : s < 3600 ? Math.round(s / 60) + 'm ago' : Math.round(s / 3600) + 'h ago';
    }), 30000);
    connectStream();
    route();
}

boot();
