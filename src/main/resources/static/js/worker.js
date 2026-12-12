import { api, state, t, esc, inr, ago, dayLabel, fmtTime, h, toast, modal, scoreRing, fairBadge, stars,
    skill, skillLabel, initials, speak, stagger, inkTabs, ICON, countUp } from './core.js';
import { cityMap } from './map.js';
import { personaGate } from './gate.js';

const ui = { tab: 'jobs', skill: '', km: 15, open: new Set() };

export async function workerView(app, ctx) {
    if (!state.user || state.user.role !== 'worker') return personaGate(app, 'worker');
    const id = state.user.id;

    app.innerHTML = `<div class="view wrap shell">
        <aside class="side" id="side"><div class="skel" style="height:220px"></div><div class="skel" style="height:90px"></div></aside>
        <section>
          <div class="main-head">
            <div><div class="eyebrow" id="greet">${t('Good morning')}</div><h1 class="h1" id="headline" style="margin-top:8px">&nbsp;</h1></div>
          </div>
          <div class="tabs" id="tabs">
            <button data-tab="jobs">${t('Jobs for you')}</button>
            <button data-tab="work">${t('My work')}<span class="count hidden" id="workCount"></span></button>
            <button data-tab="wallet">${t('Wallet')}</button>
            <button data-tab="passport">${t('Kaam Patra')}</button>
            <span class="ink"></span>
          </div>
          <div id="pane"></div>
        </section>
      </div>`;

    const tabs = app.querySelector('#tabs');
    tabs.querySelectorAll('button').forEach(b => b.addEventListener('click', () => {
        if (b.dataset.tab === 'passport') { location.hash = '#/passport/' + id; return; }
        ui.tab = b.dataset.tab; render();
    }));

    let profile, map;
    async function loadSide() {
        [profile, map] = await Promise.all([api(`/workers/${id}`), api('/map')]);
        if (!app.querySelector('#side')) return;
        renderSide(app.querySelector('#side'), profile, map, async v => {
            await api(`/workers/${id}/availability`, { method: 'POST', body: { available: v } });
            toast(v ? 'You are visible to employers nearby today' : 'Marked busy for today', { light: true });
            loadSide();
        });
        const hr = new Date().getHours();
        app.querySelector('#greet').textContent = state.lang === 'hi' ? t('Good morning') : hr < 12 ? 'Good morning' : hr < 17 ? 'Good afternoon' : 'Good evening';
    }

    async function render() {
        tabs.querySelectorAll('button').forEach(b => b.classList.toggle('on', b.dataset.tab === ui.tab));
        inkTabs(tabs);
        const pane = app.querySelector('#pane');
        const [jobs, engs] = await Promise.all([
            api(`/workers/${id}/jobs?maxKm=${ui.km}${ui.skill ? '&skill=' + ui.skill : ''}`),
            api(`/workers/${id}/engagements`),
        ]);
        if (!pane.isConnected) return;
        const actionable = engs.filter(e => ['OFFERED', 'HIRED', 'WORKING'].includes(e.engagement.status)).length;
        const wc = app.querySelector('#workCount');
        wc.textContent = actionable; wc.classList.toggle('hidden', !actionable);
        const fresh = jobs.filter(j => !j.myStatus).length;
        app.querySelector('#headline').innerHTML = `${esc(state.user.name.split(' ')[0])}, ${fresh} ${t('jobs match your skills')}.`;
        inkTabs(tabs);
        if (ui.tab === 'jobs') renderJobs(pane, jobs, profile, render);
        if (ui.tab === 'work') renderWork(pane, engs, render);
        if (ui.tab === 'wallet') renderWallet(pane, id, loadSide);
    }

    await loadSide();
    await render();

    let timer;
    ctx.onActivity(a => {
        if (!a.actors.includes(id)) return;
        if (a.kind === 'invite') toast('New job offer! Open My work to accept.', { icon: '📨' });
        if (a.kind === 'hire') toast("You're hired. Wages are locked for you.", { icon: '🤝' });
        if (a.kind === 'paid') toast(a.text, { icon: '₹' });
        clearTimeout(timer);
        timer = setTimeout(() => { loadSide(); render(); }, 300);
    });
    ctx.onLang(() => workerView(app, ctx));
}

function renderSide(el, p, map, onToggle) {
    const b = p.brief;
    el.innerHTML = `
      <div class="card profile-card">
        <div class="row"><span class="avatar lg">${initials(p.name)}</span>
          <div class="grow"><div class="name">${esc(p.name)} ${b.verified ? '<span class="badge-verified" title="ID verified"><svg width="9" height="9" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="4" stroke-linecap="round" stroke-linejoin="round"><path d="M5 12l5 5 9-10"/></svg></span>' : ''}</div>
          <div class="small muted">${esc(skillLabel(b.primarySkill))} · ${esc(b.area)}</div>
          <div class="tiny faint">${b.years} yrs experience · ${esc(p.language)}</div></div></div>
        <div class="chips" style="margin-top:14px">${b.skills.map(s => `<span class="chip"><span class="emoji">${skill(s).icon}</span>${esc(skillLabel(s))}${b.endorsements[s] ? ` · ${b.endorsements[s]}` : ''}</span>`).join('')}</div>
        <div class="kpis">
          <div class="kpi"><b>${stars(b.rating)}</b><span>${t('Rating')}</span></div>
          <div class="kpi"><b>${b.reliability}%</b><span>${t('Shows up')}</span></div>
          <div class="kpi"><b>${b.completed}</b><span>${t('Jobs done')}</span></div>
        </div>
      </div>
      <label class="card avail-card ${b.available ? 'on' : ''}">
        <div class="grow"><div class="h3">${t('Free for work today')}</div>
          <div class="small muted">${b.available ? t('Employers nearby can see you') : t('Turn on so employers can invite you')}</div></div>
        <span class="switch"><input type="checkbox" id="avail" ${b.available ? 'checked' : ''}><span></span></span>
      </label>
      <div class="map-card" style="aspect-ratio:1/1;border-radius:var(--radius)">${cityMap(map, { me: { lat: p.lat, lng: p.lng, radiusKm: p.radiusKm }, labels: true })}
        <div class="map-legend"><span>${ICON.pin}&nbsp;You · ${p.radiusKm} km radius</span></div></div>
      <a class="card hover wallet-card" href="#/work" id="walletLink">
        <div class="small muted">${t('Balance')}</div><div class="bal" id="bal">${inr(0)}</div>
        <div class="tiny muted">Withdraw anytime to UPI or at a Dihadi kiosk</div>
      </a>`;
    countUp(el.querySelector('#bal'), p.wallet, { prefix: '₹', duration: 900 });
    el.querySelector('#avail').addEventListener('change', e => {
        el.querySelector('.avail-card').classList.toggle('on', e.target.checked);
        onToggle(e.target.checked);
    });
    el.querySelector('#walletLink').addEventListener('click', e => {
        e.preventDefault(); ui.tab = 'wallet';
        document.querySelector('#tabs [data-tab=wallet]').click();
    });
}

function renderJobs(pane, jobs, profile, rerender) {
    const mySkills = profile.brief.skills;
    pane.innerHTML = `
      <div class="toolbar" id="skillBar">
        <button class="filter-chip ${!ui.skill ? 'on' : ''}" data-s="">${t('All')}</button>
        ${mySkills.map(s => `<button class="filter-chip ${ui.skill === s ? 'on' : ''}" data-s="${s}"><span class="ico">${skill(s).icon}</span>${esc(skillLabel(s))}</button>`).join('')}
      </div>
      <div class="range-row"><span>${t('Within')}</span><input type="range" min="2" max="20" value="${ui.km}" id="km"><b id="kmv" style="color:var(--fg)">${ui.km} km</b></div>
      <div class="stack" id="jobList"></div>`;
    pane.querySelectorAll('[data-s]').forEach(b => b.addEventListener('click', () => { ui.skill = b.dataset.s; rerender(); }));
    const km = pane.querySelector('#km');
    let deb;
    km.addEventListener('input', () => {
        pane.querySelector('#kmv').textContent = km.value + ' km';
        clearTimeout(deb); deb = setTimeout(() => { ui.km = +km.value; rerender(); }, 250);
    });

    const list = pane.querySelector('#jobList');
    if (!jobs.length) {
        list.innerHTML = `<div class="empty"><div class="big">No matches nearby</div>Increase the distance, or turn on “Free for work today” so employers can invite you.</div>`;
        return;
    }
    jobs.slice(0, 30).forEach(c => list.append(jobCard(c, rerender)));
    stagger(list);
}

function jobCard(c, rerender) {
    const j = c.job, m = c.match, e = c.employer;
    const status = c.myStatus;
    const isOpen = ui.open.has(j.id);
    const el = h(`
      <article class="card hover job">
        <div class="skill-ic emoji">${skill(j.skill).icon}</div>
        <div style="min-width:0">
          <div class="title">${esc(j.title)}</div>
          <div class="emp">${esc(e.name)} ${e.verified ? '<span class="badge-verified" title="Verified employer"><svg width="9" height="9" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="4" stroke-linecap="round" stroke-linejoin="round"><path d="M5 12l5 5 9-10"/></svg></span>' : ''}
            · ${e.payScore >= 95 ? 'Pays on time' : 'Pays on time ' + e.payScore + '%'} · ${stars(e.rating)}</div>
          <div class="desc">${esc(j.description)}</div>
          <div class="chips">
            <span class="chip">${ICON.pin}${m.km} km · ${esc(j.area.name)}</span>
            <span class="chip">${ICON.clock}${dayLabel(j.startDate)} ${esc(j.startTime)}</span>
            ${j.days > 1 ? `<span class="chip">${j.days} days</span>` : ''}
            ${j.slots > 1 ? `<span class="chip">${j.slots - j.filled} of ${j.slots} open</span>` : ''}
            ${j.urgent ? '<span class="chip dark">Urgent</span>' : ''}
            ${j.perks.map(p => `<span class="chip outline">${esc(p)}</span>`).join('')}
          </div>
        </div>
        <div class="wage">
          <div class="row" style="justify-content:flex-end;gap:14px">
            <div><b>${inr(j.wage)}</b><div class="per">${t('per day')}</div></div>
            ${scoreRing(m.score)}
          </div>
          <div class="take">${t('Take-home')} ${inr(m.takeHome)} ${t('after bus fare')}</div>
          <div style="margin-top:6px">${fairBadge(c.wage)}</div>
          <div class="job-actions">
            <button class="icon-btn" data-act="speak" title="${t('Listen')}">${ICON.speaker}</button>
            <button class="btn ghost sm" data-act="why">${t('Why this job?')}</button>
            ${status ? `<span class="status s-${status}">${statusLabel(status)}</span>`
                     : `<button class="btn sm" data-act="apply">${t('Apply')}</button>`}
          </div>
        </div>
        <div class="why ${isOpen ? 'open' : ''}"><div><div class="why-inner">
          ${m.factors.map(f => `<div class="factor"><span>${esc(f.label)}</span><span class="bar"><i data-w="${f.points / f.max * 100}"></i></span><span class="d">${esc(f.detail)} · ${f.points}/${f.max}</span></div>`).join('')}
          <div class="tiny muted">${esc(m.reasons.join(' · '))}. Bus about ${m.commuteMinutes} min, ${m.busFare ? inr(m.busFare) + ' each way' : 'walkable'}.</div>
        </div></div></div>
      </article>`);
    const why = el.querySelector('.why');
    const fill = () => why.querySelectorAll('.bar i').forEach(i => i.style.width = (why.classList.contains('open') ? i.dataset.w : 0) + '%');
    if (isOpen) requestAnimationFrame(fill);
    el.querySelector('[data-act=why]').addEventListener('click', () => {
        why.classList.toggle('open');
        why.classList.contains('open') ? ui.open.add(j.id) : ui.open.delete(j.id);
        setTimeout(fill, 60);
    });
    el.querySelector('[data-act=speak]').addEventListener('click', ev => speak(spoken(c), ev.currentTarget));
    el.querySelector('[data-act=apply]')?.addEventListener('click', async ev => {
        const btn = ev.currentTarget;
        btn.disabled = true;
        try {
            await api(`/workers/${state.user.id}/apply/${j.id}`, { method: 'POST' });
            btn.outerHTML = `<span class="status s-APPLIED">${statusLabel('APPLIED')}</span>`;
            toast(`Applied to ${e.name}. We'll tell you when they reply.`, { icon: '✋' });
        } catch (err) { toast(err.message); btn.disabled = false; }
    });
    return el;
}

function spoken(c) {
    const j = c.job, m = c.match;
    if (state.lang === 'hi') {
        return `${skill(j.skill).hindi} का काम, ${j.area.name} में। ${j.wage} रुपये प्रति दिन, ${j.days} दिन। ${m.km} किलोमीटर दूर। ${dayLabel(j.startDate) === 'Today' ? 'आज' : 'कल'} ${j.startTime} बजे से। मालिक ${c.employer.payScore} प्रतिशत समय पर पैसे देते हैं।`;
    }
    return `${skill(j.skill).label} work in ${j.area.name}. ${j.wage} rupees per day, for ${j.days} day${j.days > 1 ? 's' : ''}. ${m.km} kilometres away, about ${m.commuteMinutes} minutes. Starts ${dayLabel(j.startDate)} at ${j.startTime}. This employer pays on time ${c.employer.payScore} percent of the time.`;
}

export function statusLabel(s) {
    return { APPLIED: 'Applied', OFFERED: 'Offer', HIRED: 'Hired', WORKING: 'On site', PAID: 'Paid', REJECTED: 'Not selected',
        DECLINED: 'Declined', WITHDRAWN: 'Withdrawn', NO_SHOW: 'Absent' }[s] || s;
}

export function timeline(status) {
    const steps = ['Applied', 'Hired', 'On site', 'Paid'];
    const idx = { APPLIED: 0, OFFERED: 0, HIRED: 1, WORKING: 2, PAID: 3 }[status] ?? -1;
    return `<div class="timeline">${steps.map((s, i) => `${i ? `<span class="ln ${i <= idx ? 'done' : ''}"></span>` : ''}
        <span class="st ${i <= idx ? 'done' : ''} ${i === idx && status !== 'PAID' ? 'cur' : ''}"><i></i>${i === 0 && status === 'OFFERED' ? 'Offered' : s}</span>`).join('')}</div>`;
}

function renderWork(pane, engs, rerender) {
    const active = engs.filter(e => ['OFFERED', 'HIRED', 'WORKING', 'APPLIED'].includes(e.engagement.status));
    const order = { OFFERED: 0, WORKING: 1, HIRED: 2, APPLIED: 3 };
    active.sort((a, b) => order[a.engagement.status] - order[b.engagement.status]);
    const past = engs.filter(e => !active.includes(e)).slice(0, 15);
    pane.innerHTML = `<h3 class="h3" style="margin-bottom:12px">${t('Offers & active work')}</h3><div class="stack" id="act"></div>
        <h3 class="h3" style="margin:36px 0 12px">${t('History')}</h3><div class="card" style="padding:4px 20px" id="past"></div>`;
    const act = pane.querySelector('#act');
    if (!active.length) act.innerHTML = `<div class="empty"><div class="big">Nothing in progress</div>Apply to a job or switch on “Free for work today”.</div>`;
    active.forEach(v => act.append(activeCard(v, rerender)));
    stagger(act);
    const pastEl = pane.querySelector('#past');
    if (!past.length) pastEl.innerHTML = '<div class="muted small" style="padding:16px 0">No past jobs yet.</div>';
    past.forEach(v => pastEl.append(pastRow(v, rerender)));
}

function activeCard(v, rerender) {
    const g = v.engagement, j = v.job, e = v.employer;
    const s = g.status;
    const el = h(`<div class="card">
        <div class="row between">
          <div class="row"><span class="emoji" style="font-size:22px">${skill(j.skill).icon}</span>
            <div><div class="h3">${esc(j.title)}</div><div class="small muted">${esc(e.name)} · ${esc(j.area.name)} · ${dayLabel(j.startDate)} ${esc(j.startTime)}</div></div></div>
          <div style="text-align:right"><div style="font-weight:600;font-size:18px">${inr(g.amount)}</div><div class="tiny muted">${inr(j.wage)} × ${j.days} day${j.days > 1 ? 's' : ''}</div></div>
        </div>
        ${timeline(s)}
        ${s === 'HIRED' || s === 'WORKING' ? `<div class="escrow-note"><span class="lock">${ICON.lock}</span><span><b>${inr(g.amount)}</b> ${t('Wages locked in escrow')}. Released to your wallet when the work is confirmed${s === 'WORKING' ? ', or automatically if the employer forgets.' : '.'}</span></div>` : ''}
        ${s === 'OFFERED' ? `<div class="escrow-note"><span class="lock">!</span><span>${esc(e.name)} invited you. Pays on time ${e.payScore}% · ${stars(e.rating)}. Accept and ${inr(g.amount)} is locked for you instantly.</span></div>` : ''}
        <div class="row" style="justify-content:flex-end;margin-top:14px;gap:8px">
          ${s === 'OFFERED' ? `<button class="btn ghost sm" data-a="decline">${t('Decline')}</button><button class="btn sm" data-a="accept">${t('Accept offer')}</button>` : ''}
          ${s === 'APPLIED' ? `<span class="small muted grow">Applied ${ago(g.createdAt)}. Waiting for employer.</span><button class="btn ghost sm" data-a="withdraw">Withdraw</button>` : ''}
          ${s === 'HIRED' ? `<button class="btn sm" data-a="checkin">${ICON.pin} ${t("I've arrived")}</button>` : ''}
          ${s === 'WORKING' ? `<span class="small muted grow">Checked in at ${fmtTime(g.checkInAt)}. Working.</span>` : ''}
        </div>
      </div>`);
    el.querySelectorAll('[data-a]').forEach(b => b.addEventListener('click', async () => {
        b.disabled = true;
        try {
            await api(`/workers/${state.user.id}/engagements/${g.id}/${b.dataset.a}`, { method: 'POST' });
            const msg = { accept: `Confirmed! ${inr(g.amount)} is locked for you.`, decline: 'Offer declined', withdraw: 'Application withdrawn', checkin: 'Check-in recorded. Have a good day of work.' }[b.dataset.a];
            toast(msg, { icon: b.dataset.a === 'accept' ? '🤝' : '' });
            rerender();
        } catch (err) { toast(err.message); b.disabled = false; }
    }));
    return el;
}

function pastRow(v, rerender) {
    const g = v.engagement, j = v.job, e = v.employer;
    const canRate = g.status === 'PAID' && !g.ratingByWorker;
    const el = h(`<div class="txn">
        <span class="emoji" style="font-size:18px">${skill(j.skill).icon}</span>
        <div class="grow"><div style="font-weight:500">${esc(skillLabel(j.skill))} · ${esc(e.name)}</div>
          <div class="tiny muted">${g.paidAt ? new Date(g.paidAt).toLocaleDateString('en-IN', { day: 'numeric', month: 'short' }) : ago(g.createdAt)} · <span class="status s-${g.status}" style="font-size:10px">${statusLabel(g.status)}</span>${g.autoReleased ? ' · auto-released' : ''}</div></div>
        ${canRate ? `<span class="stars" title="Rate employer">${[1, 2, 3, 4, 5].map(n => `<button data-n="${n}">★</button>`).join('')}</span>` : g.ratingByWorker ? `<span class="tiny muted">You rated ${g.ratingByWorker}★</span>` : ''}
        <span class="amt">${g.status === 'PAID' ? '+' + inr(g.amount) : ''}</span>
      </div>`);
    const st = el.querySelector('.stars');
    if (st) {
        const btns = [...st.querySelectorAll('button')];
        btns.forEach(b => {
            b.addEventListener('mouseenter', () => btns.forEach(x => x.classList.toggle('on', +x.dataset.n <= +b.dataset.n)));
            b.addEventListener('click', async () => {
                try { await api(`/workers/${state.user.id}/engagements/${g.id}/rate`, { method: 'POST', body: { stars: +b.dataset.n } }); toast('Thanks for rating', { light: true }); rerender(); }
                catch (err) { toast(err.message); }
            });
        });
        st.addEventListener('mouseleave', () => btns.forEach(x => x.classList.remove('on')));
    }
    return el;
}

async function renderWallet(pane, id, reloadSide) {
    const w = await api(`/workers/${id}/wallet`);
    pane.innerHTML = `
      <div class="grid-2">
        <div class="card dark"><div class="small muted">${t('Balance')}</div><div style="font-family:var(--serif);font-size:52px;line-height:1.1" id="wb">₹0</div>
          <button class="btn ghost sm" style="margin-top:14px;background:#fff" id="wd">${t('Withdraw')}</button></div>
        <div class="card"><div class="small muted">In escrow for current jobs</div><div style="font-family:var(--serif);font-size:52px;line-height:1.1">${inr(w.inEscrow)}</div>
          <div class="tiny muted" style="margin-top:14px">${ICON.lock} Locked by employers, guaranteed to reach you.</div></div>
      </div>
      <h3 class="h3" style="margin:32px 0 6px">Transactions</h3>
      <div id="txns"></div>`;
    countUp(pane.querySelector('#wb'), w.balance, { prefix: '₹' });
    const list = pane.querySelector('#txns');
    w.transactions.forEach(tx => list.append(h(`<div class="txn">
        <span class="avatar ghost md">${tx.type === 'WITHDRAWAL' ? '↑' : '↓'}</span>
        <div class="grow"><div style="font-weight:500">${esc(tx.note)}</div><div class="tiny muted">${new Date(tx.at).toLocaleString('en-IN', { day: 'numeric', month: 'short', hour: 'numeric', minute: '2-digit' })}${tx.ref ? ' · ' + esc(tx.ref) : ''}</div></div>
        <span class="amt ${tx.amount < 0 ? 'neg' : ''}">${tx.amount < 0 ? '−' : '+'}${inr(Math.abs(tx.amount))}</span></div>`)));
    stagger(list);
    pane.querySelector('#wd').addEventListener('click', () => modal(`
        <h2 class="h1" style="font-size:32px">Withdraw</h2><p class="muted small">Instant transfer to UPI (simulated).</p>
        <div class="stack" style="margin-top:18px">
          <div class="field"><label>Amount</label><input class="input" id="amt" type="number" min="1" max="${w.balance}" value="${w.balance}"></div>
          <div class="field"><label>UPI ID</label><input class="input" id="upi" placeholder="name@upi"></div>
          <div class="row" style="justify-content:flex-end;margin-top:8px"><button class="btn ghost" data-close>Cancel</button><button class="btn" id="go">Send ${ICON.arrow}</button></div>
        </div>`, (m, close) => {
        m.querySelector('#go').addEventListener('click', async () => {
            try {
                await api(`/workers/${id}/withdraw`, { method: 'POST', body: { amount: +m.querySelector('#amt').value, upi: m.querySelector('#upi').value } });
                close(); toast('Money sent', { icon: '₹' }); renderWallet(pane, id, reloadSide); reloadSide();
            } catch (err) { toast(err.message); }
        });
    }));
}
