import { api, state, esc, inr, ago, dayLabel, fmtTime, h, toast, modal, scoreRing, fairBadge, stars,
    skill, initials, stagger, ICON, countUp } from './core.js';
import { personaGate } from './gate.js';
import { statusLabel, timeline } from './worker.js';

const ui = { sel: null };

export async function employerView(app, ctx) {
    if (!state.user || state.user.role !== 'employer') return personaGate(app, 'employer');
    const id = state.user.id;

    app.innerHTML = `<div class="view wrap shell">
        <aside class="side" id="side"><div class="skel" style="height:240px"></div></aside>
        <section>
          <div class="main-head">
            <div><div class="eyebrow">Hire</div><h1 class="h1" style="margin-top:8px">Your jobs</h1></div>
            <button class="btn" id="postBtn">${ICON.plus} Post a job</button>
          </div>
          <div class="emp-grid"><div class="stack" id="jobs"></div><div class="detail" id="detail"></div></div>
        </section>
      </div>`;
    app.querySelector('#postBtn').addEventListener('click', () => postJob(id, reload));

    let profile;
    async function loadSide() {
        const [p, w] = await Promise.all([api(`/employers/${id}`), api(`/employers/${id}/wallet`)]);
        profile = p;
        if (!app.querySelector('#side')) return;
        renderSide(app.querySelector('#side'), p, w, id, reload);
    }

    async function loadJobs() {
        const jobs = await api(`/employers/${id}/jobs`);
        const el = app.querySelector('#jobs');
        if (!el) return;
        if (!jobs.length) {
            el.innerHTML = `<div class="empty"><div class="big">No jobs yet</div>Post your first job. It takes 30 seconds.</div>`;
            app.querySelector('#detail').innerHTML = '';
            return;
        }
        if (!ui.sel || !jobs.some(j => j.job.id === ui.sel)) ui.sel = (jobs.find(j => j.job.status !== 'CLOSED') || jobs[0]).job.id;
        const first = !el.children.length || el.querySelector('.empty');
        el.innerHTML = '';
        jobs.forEach(j => el.append(jobRow(j, () => { ui.sel = j.job.id; loadJobs(); })));
        if (first) stagger(el);
        await loadDetail();
    }

    async function loadDetail() {
        if (!ui.sel) return;
        const d = await api(`/employers/${id}/jobs/${ui.sel}/candidates`);
        if (!app.querySelector('#detail')) return;
        renderDetail(app.querySelector('#detail'), d, id, reload);
    }

    async function reload() { await Promise.all([loadSide(), loadJobs()]); }

    await reload();

    let timer;
    ctx.onActivity(a => {
        if (!a.actors.includes(id)) return;
        if (a.kind === 'apply') toast(a.text, { icon: '✋', light: true });
        if (a.kind === 'checkin') toast(a.text, { icon: '📍', light: true });
        clearTimeout(timer);
        timer = setTimeout(reload, 300);
    });
}

function renderSide(el, p, w, id, reload) {
    const b = p.brief;
    el.innerHTML = `
      <div class="card profile-card">
        <div class="row"><span class="avatar lg ghost">${initials(p.name)}</span>
          <div class="grow"><div class="name">${esc(p.name)} ${b.verified ? '<span class="badge-verified" title="Verified"><svg width="9" height="9" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="4" stroke-linecap="round" stroke-linejoin="round"><path d="M5 12l5 5 9-10"/></svg></span>' : ''}</div>
          <div class="small muted">${b.type[0] + b.type.slice(1).toLowerCase()} · ${esc(b.area)}</div></div></div>
        <div class="kpis">
          <div class="kpi"><b>${b.payScore}%</b><span>Pay on time</span></div>
          <div class="kpi"><b>${stars(b.rating)}</b><span>From workers</span></div>
          <div class="kpi"><b>${b.jobsPaid}</b><span>Jobs paid</span></div>
        </div>
        <p class="tiny muted" style="margin:14px 0 0">Workers see your pay-on-time score before applying. Release wages promptly to keep it high.</p>
      </div>
      <div class="card wallet-card">
        <div class="row between"><div class="small muted">Wallet</div><span class="tiny muted">${ICON.lock} ${inr(w.inEscrow)} in escrow</span></div>
        <div class="bal" id="bal">₹0</div>
        <button class="btn ghost sm" id="top" style="margin-top:10px">Add money</button>
      </div>
      <div class="card flat small">
        <div class="h3" style="margin-bottom:8px">How paying works</div>
        <ol class="muted" style="margin:0;padding-left:18px;display:grid;gap:6px">
          <li>Hiring locks the wage from your wallet.</li>
          <li>The worker checks in when they arrive.</li>
          <li>You confirm work done, wages reach them instantly.</li>
          <li>Forget to confirm? It auto-releases and your score drops.</li>
        </ol>
      </div>`;
    countUp(el.querySelector('#bal'), w.balance, { prefix: '₹', duration: 900 });
    el.querySelector('#top').addEventListener('click', () => modal(`
        <h2 class="h1" style="font-size:32px">Add money</h2><p class="muted small">UPI payment (simulated).</p>
        <div class="row wrap-row" style="margin:18px 0">${[2000, 5000, 10000, 25000].map(a => `<button class="filter-chip" data-a="${a}">${inr(a)}</button>`).join('')}</div>
        <div class="field"><label>Amount</label><input class="input" id="amt" type="number" value="5000"></div>
        <div class="row" style="justify-content:flex-end;margin-top:18px"><button class="btn ghost" data-close>Cancel</button><button class="btn" id="go">Pay ${ICON.arrow}</button></div>`,
        (m, close) => {
            m.querySelectorAll('[data-a]').forEach(b => b.addEventListener('click', () => m.querySelector('#amt').value = b.dataset.a));
            m.querySelector('#go').addEventListener('click', async () => {
                try { await api(`/employers/${id}/topup`, { method: 'POST', body: { amount: +m.querySelector('#amt').value } }); close(); toast('Money added', { icon: '₹' }); reload(); }
                catch (err) { toast(err.message); }
            });
        }));
}

function jobRow(ej, onClick) {
    const j = ej.job;
    const el = h(`<div class="card hover job-row ${ui.sel === j.id ? 'sel' : ''}">
        <div class="skill-ic emoji">${skill(j.skill).icon}</div>
        <div style="min-width:0"><div class="h3 ellipsis">${esc(j.title)}</div>
          <div class="pipeline" style="margin-top:4px">
            ${ej.applicants ? `<span><b>${ej.applicants}</b>new</span>` : ''}
            ${ej.hired + ej.working ? `<span><b>${ej.hired + ej.working}</b>hired</span>` : ''}
            ${ej.paid ? `<span><b>${ej.paid}</b>paid</span>` : ''}
            <span>${dayLabel(j.startDate)}</span>
          </div></div>
        <div style="text-align:right"><div style="font-weight:600">${inr(j.wage)}</div><div class="tiny muted">${j.filled}/${j.slots} filled</div></div>
        <span class="status s-${j.status === 'OPEN' ? 'APPLIED' : j.status === 'FILLED' ? 'HIRED' : 'REJECTED'}" style="font-size:10px">${j.status.toLowerCase()}</span>
      </div>`);
    el.addEventListener('click', onClick);
    return el;
}

function renderDetail(el, d, id, reload) {
    const j = d.job;
    const groups = {
        onjob: d.involved.filter(c => ['HIRED', 'WORKING'].includes(c.engagement.status)),
        applied: d.involved.filter(c => c.engagement.status === 'APPLIED'),
        offered: d.involved.filter(c => c.engagement.status === 'OFFERED'),
        paid: d.involved.filter(c => c.engagement.status === 'PAID'),
    };
    el.innerHTML = `<div class="card" style="padding:24px">
        <div class="row between" style="align-items:flex-start">
          <div><div class="eyebrow">${esc(j.id)} · ${esc(j.area.name)}</div><h2 class="h2" style="margin-top:6px">${esc(j.title)}</h2>
            <div class="small muted" style="margin-top:4px">${dayLabel(j.startDate)} ${esc(j.startTime)} · ${j.days} day${j.days > 1 ? 's' : ''} · ${j.filled}/${j.slots} filled</div></div>
          <div style="text-align:right"><div style="font-size:22px;font-weight:600">${inr(j.wage)}<span class="tiny muted">/day</span></div>${fairBadge(d.wage)}</div>
        </div>
        ${j.status !== 'CLOSED' ? `<div class="row" style="justify-content:flex-end;margin-top:10px"><button class="btn ghost sm" id="closeJob">Close job</button></div>` : ''}
        ${section('On the job', groups.onjob)}
        ${section('Applicants, best match first', groups.applied, groups.applied.length ? '' : 'No new applicants yet. Invite someone below.')}
        ${section('Offers sent', groups.offered)}
        ${section('Paid', groups.paid)}
        ${j.status === 'OPEN' ? section('Free today nearby · not yet applied', d.suggested, 'No free workers with this skill nearby right now.', true) : ''}
      </div>`;
    el.querySelector('#closeJob')?.addEventListener('click', async () => {
        try { await api(`/employers/${id}/jobs/${j.id}/close`, { method: 'POST' }); toast('Job closed', { light: true }); reload(); }
        catch (err) { toast(err.message); }
    });
    el.querySelectorAll('[data-act]').forEach(b => b.addEventListener('click', () => act(b, id, j, d, reload)));
    el.querySelectorAll('[data-why]').forEach(b => b.addEventListener('click', () => {
        const box = el.querySelector(`#why-${b.dataset.why}`);
        box.classList.toggle('open');
        setTimeout(() => box.querySelectorAll('.bar i').forEach(i => i.style.width = (box.classList.contains('open') ? i.dataset.w : 0) + '%'), 60);
    }));
}

function section(title, list, emptyText, suggested = false) {
    if (!list.length && !emptyText) return '';
    return `<div style="margin-top:24px"><div class="row between"><div class="eyebrow">${title}</div><span class="tiny muted">${list.length || ''}</span></div>
        ${list.length ? list.map(c => cand(c, suggested)).join('') : `<p class="small muted">${emptyText}</p>`}</div>`;
}

function cand(c, suggested) {
    const w = c.worker, m = c.match, g = c.engagement;
    const s = g?.status;
    const key = (g?.id || w.id);
    let acts = '';
    if (suggested) acts = `<button class="btn sm" data-act="invite" data-w="${w.id}">Invite</button>`;
    else if (s === 'APPLIED') acts = `<button class="btn ghost sm" data-act="reject" data-e="${g.id}">Pass</button><button class="btn sm" data-act="hire" data-e="${g.id}">Hire · lock ${inr(g.amount)}</button>`;
    else if (s === 'HIRED') acts = `<button class="btn ghost sm" data-act="noshow" data-e="${g.id}">Absent</button><button class="btn sm" data-act="release" data-e="${g.id}" data-n="${esc(w.name)}" data-amt="${g.amount}">Work done · pay</button>`;
    else if (s === 'WORKING') acts = `<button class="btn sm" data-act="release" data-e="${g.id}" data-n="${esc(w.name)}" data-amt="${g.amount}">Work done · pay</button>`;
    else if (s === 'PAID' && !g.ratingByEmployer) acts = `<button class="btn ghost sm" data-act="rate" data-e="${g.id}" data-n="${esc(w.name)}">Rate</button>`;
    else if (s === 'PAID') acts = `<span class="tiny muted">Paid ${inr(g.amount)} · ${g.ratingByEmployer}★</span>`;
    else if (s === 'OFFERED') acts = `<span class="tiny muted">Sent ${ago(g.createdAt)}</span>`;

    const total = m.factors.reduce((a, f) => a + f.max, 0);
    return `<div class="cand">
        <span class="avatar md ${w.smartphone ? '' : 'ghost'}" title="${w.smartphone ? '' : 'Uses SMS'}">${initials(w.name)}</span>
        <div style="min-width:0">
          <div class="row" style="gap:8px"><span class="h3">${esc(w.name)}</span>${w.verified ? '<span class="badge-verified"><svg width="9" height="9" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="4" stroke-linecap="round" stroke-linejoin="round"><path d="M5 12l5 5 9-10"/></svg></span>' : ''}
            ${s ? `<span class="status s-${s}" style="font-size:10px">${statusLabel(s)}</span>` : ''}${g?.origin === 'SMS' ? '<span class="chip outline" style="height:20px">via SMS</span>' : ''}</div>
          <div class="small muted">${esc(skill(w.primarySkill).label)} · ${w.years} yrs · ${stars(w.rating)} · shows up ${w.reliability}% · ${m.km} km</div>
          ${m.reasons.length ? `<div class="tiny muted" style="margin-top:4px">${esc(m.reasons.slice(0, 3).join(' · '))}</div>` : ''}
          ${s === 'WORKING' ? `<div class="tiny" style="margin-top:4px">${ICON.pin} Checked in ${fmtTime(g.checkInAt)}</div>` : ''}
          <div class="mini-factors" style="max-width:240px">${m.factors.map(f => `<i style="flex:${f.points}" title="${esc(f.label)} ${f.points}/${f.max}"></i>`).join('')}<i class="rest" style="flex:${total - m.score}"></i></div>
          <button class="link tiny muted" style="border:0;background:none;padding:6px 0 0" data-why="${key}">Score breakdown</button>
          <div class="why" id="why-${key}" style="grid-column:auto"><div><div class="why-inner">
            ${m.factors.map(f => `<div class="factor"><span>${esc(f.label)}</span><span class="bar"><i data-w="${f.points / f.max * 100}"></i></span><span class="d">${esc(f.detail)}</span></div>`).join('')}
          </div></div></div>
        </div>
        <div style="display:flex;flex-direction:column;align-items:flex-end;gap:10px">${scoreRing(m.score, 42)}<div class="acts">${acts}</div></div>
      </div>`;
}

async function act(b, id, j, d, reload) {
    const a = b.dataset.act;
    if (a === 'release' || a === 'rate') return releaseModal(b, id, a, reload);
    b.disabled = true;
    try {
        if (a === 'invite') {
            await api(`/employers/${id}/jobs/${j.id}/invite`, { method: 'POST', body: { workerId: b.dataset.w } });
            toast('Invitation sent. SMS workers get it as a text.', { icon: '📨' });
        } else {
            await api(`/employers/${id}/engagements/${b.dataset.e}/${a}`, { method: 'POST' });
            toast({ hire: 'Hired. Wage locked in escrow.', reject: 'Applicant passed', noshow: 'Marked absent. Escrow refunded.' }[a], { light: a !== 'hire' });
        }
        reload();
    } catch (err) {
        b.disabled = false;
        if (err.message.startsWith('Add ₹')) toast(err.message + ' Use "Add money".');
        else toast(err.message);
    }
}

function releaseModal(b, id, kind, reload) {
    const name = b.dataset.n, amt = +b.dataset.amt || 0;
    let n = 5;
    modal(`<div style="text-align:center">
        <div class="eyebrow">${kind === 'release' ? 'Confirm work done' : 'Rate worker'}</div>
        <h2 class="h1" style="font-size:36px;margin-top:10px">${kind === 'release' ? `Pay ${esc(name)} ${inr(amt)}` : `How was ${esc(name)}?`}</h2>
        ${kind === 'release' ? '<p class="muted small">Released from escrow to their wallet immediately.</p>' : ''}
        <div class="stars" id="st" style="margin:22px 0;justify-content:center">${[1, 2, 3, 4, 5].map(i => `<button class="on" data-n="${i}" style="font-size:34px">★</button>`).join('')}</div>
        <p class="tiny muted">4★ and above adds a skill endorsement to their Kaam Patra.</p>
        <div class="row" style="justify-content:center;margin-top:20px"><button class="btn ghost" data-close>Cancel</button><button class="btn" id="go">${kind === 'release' ? 'Release payment' : 'Save rating'} ${ICON.arrow}</button></div>
      </div>`, (m, close) => {
        const btns = [...m.querySelectorAll('#st button')];
        const paint = k => btns.forEach(x => x.classList.toggle('on', +x.dataset.n <= k));
        btns.forEach(x => {
            x.addEventListener('mouseenter', () => paint(+x.dataset.n));
            x.addEventListener('click', () => { n = +x.dataset.n; paint(n); });
        });
        m.querySelector('#st').addEventListener('mouseleave', () => paint(n));
        m.querySelector('#go').addEventListener('click', async () => {
            try {
                await api(`/employers/${id}/engagements/${b.dataset.e}/${kind}`, { method: 'POST', body: { stars: n } });
                close();
                toast(kind === 'release' ? `${inr(amt)} paid to ${name}` : 'Rating saved', { icon: kind === 'release' ? '₹' : '' });
                reload();
            } catch (err) { toast(err.message); }
        });
    });
}

function postJob(id, reload) {
    const skills = state.meta.skills;
    const today = new Date().toISOString().slice(0, 10);
    modal(`<div class="eyebrow">New job</div><h2 class="h1" style="font-size:34px;margin:8px 0 20px">What do you need done?</h2>
      <div class="toolbar" id="tr" style="flex-wrap:wrap">${skills.map((s, i) => `<button class="filter-chip ${i === 1 ? 'on' : ''}" data-s="${s.code}"><span class="ico">${s.icon}</span>${esc(s.label)}</button>`).join('')}</div>
      <div class="stack" style="margin-top:8px">
        <div class="field"><label>Title</label><input class="input" id="title" maxlength="80" placeholder="e.g. Compound wall construction"></div>
        <div class="field"><label>Details</label><textarea class="input" id="desc" maxlength="400" placeholder="What, where, materials, anything workers should know"></textarea></div>
        <div class="grid-3">
          <div class="field"><label>Daily wage (₹)</label><input class="input" id="wage" type="number" step="10"></div>
          <div class="field"><label>Days</label><input class="input" id="days" type="number" min="1" max="30" value="1"></div>
          <div class="field"><label>Workers needed</label><input class="input" id="slots" type="number" min="1" max="25" value="1"></div>
        </div>
        <div>
          <div class="meter" id="meter"><div class="fill"></div><div class="mark min"><span>Minimum</span></div><div class="mark mkt"><span>Market</span></div></div>
          <div class="meter-msg" id="msg">Enter a wage to check it.</div>
        </div>
        <div class="grid-3">
          <div class="field"><label>Area</label><select class="input" id="area">${state.meta.areas.map(a => `<option>${esc(a.name)}</option>`).join('')}</select></div>
          <div class="field"><label>Start date</label><input class="input" id="date" type="date" min="${today}" value="${today}"></div>
          <div class="field"><label>Start time</label><input class="input" id="time" type="time" value="09:00"></div>
        </div>
        <div class="row wrap-row">${['Lunch provided', 'Tea & snacks', 'Travel paid', 'Tools provided', 'Overtime paid'].map(p => `<button class="filter-chip" data-p="${p}">${p}</button>`).join('')}
          <label class="row small" style="margin-left:auto;gap:8px"><span class="switch" style="transform:scale(.8)"><input type="checkbox" id="urgent"><span></span></span>Urgent</label></div>
        <div class="row between" style="margin-top:8px"><span class="small muted" id="total"></span>
          <div class="row"><button class="btn ghost" data-close>Cancel</button><button class="btn" id="go">Post job ${ICON.arrow}</button></div></div>
      </div>`, async (m, close) => {
        let sk = skills[1].code;
        const prof = await api(`/employers/${id}`);
        m.querySelector('#area').value = prof.brief.area;
        const wage = m.querySelector('#wage');
        const setDefault = () => { wage.value = Math.round(skills.find(s => s.code === sk).minWage * 1.15 / 10) * 10; check(); };
        m.querySelectorAll('[data-s]').forEach(b => b.addEventListener('click', () => {
            m.querySelectorAll('[data-s]').forEach(x => x.classList.toggle('on', x === b));
            sk = b.dataset.s; setDefault();
        }));
        m.querySelectorAll('[data-p]').forEach(b => b.addEventListener('click', () => b.classList.toggle('on')));
        let deb;
        const check = () => {
            clearTimeout(deb);
            deb = setTimeout(async () => {
                const v = +wage.value || 0;
                const a = await api(`/wage-check?skill=${sk}&wage=${v}`);
                const max = Math.max(a.minimum, a.marketAverage, v) * 1.25;
                m.querySelector('.meter .fill').style.width = Math.min(100, v / max * 100) + '%';
                m.querySelector('.meter .min').style.left = (a.minimum / max * 100) + '%';
                m.querySelector('.meter .mkt').style.left = (a.marketAverage / max * 100) + '%';
                m.querySelector('.meter .min span').textContent = 'Min ' + inr(a.minimum);
                m.querySelector('.meter .mkt span').textContent = 'Market ' + inr(a.marketAverage);
                const msg = m.querySelector('#msg');
                msg.textContent = a.message;
                msg.classList.toggle('bad', a.verdict === 'BELOW_MINIMUM');
                m.querySelector('#go').disabled = a.verdict === 'BELOW_MINIMUM';
                updateTotal();
            }, 180);
        };
        const updateTotal = () => {
            const t = (+wage.value || 0) * (+m.querySelector('#days').value || 1);
            m.querySelector('#total').textContent = `${inr(t)} per worker is locked when you hire.`;
        };
        wage.addEventListener('input', check);
        m.querySelector('#days').addEventListener('input', updateTotal);
        setDefault();
        m.querySelector('#go').addEventListener('click', async () => {
            const body = {
                skill: sk, title: m.querySelector('#title').value, description: m.querySelector('#desc').value,
                area: m.querySelector('#area').value, wage: +wage.value, days: +m.querySelector('#days').value,
                slots: +m.querySelector('#slots').value, startDate: m.querySelector('#date').value, startTime: m.querySelector('#time').value,
                urgent: m.querySelector('#urgent').checked, perks: [...m.querySelectorAll('[data-p].on')].map(b => b.dataset.p),
            };
            try {
                const j = await api(`/employers/${id}/jobs`, { method: 'POST', body });
                ui.sel = j.id; close(); toast('Job posted. It now shows in matching workers\' feeds and SMS job lists.', { icon: '📣' }); reload();
            } catch (err) { toast(err.message); }
        });
    });
}
