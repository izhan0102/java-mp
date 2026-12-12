import { api, esc, inr, skill, countUp, stagger, ICON } from './core.js';
import { cityMap, project } from './map.js';

export async function insightsView(app, ctx) {
    app.innerHTML = `<div class="view wrap" style="padding:40px 28px 80px">
        <div class="main-head"><div><div class="eyebrow">City insights · live</div><h1 class="h1" style="margin-top:8px">Where the work is.</h1>
          <p class="muted" style="margin-top:8px;max-width:620px">Demand, supply and wages across Bengaluru. Useful for workers deciding what to learn, NGOs planning skilling, and the labour department checking wage compliance.</p></div></div>
        <div class="tiles" id="tiles"></div>
        <div class="ins-grid">
          <div class="card"><div class="row between"><h2 class="h2">Demand vs supply by trade</h2>
            <span class="tiny muted"><span style="display:inline-block;width:14px;height:6px;background:#0a0a0a;border-radius:3px"></span> open positions &nbsp; <span style="display:inline-block;width:14px;height:6px;border:1px solid #0a0a0a;border-radius:3px"></span> free workers</span></div>
            <div id="ss" style="margin-top:12px"></div></div>
          <div class="stack" style="gap:20px">
            <div class="card"><h2 class="h2">Wages paid, last 14 days</h2><div class="trend" id="trend"></div></div>
            <div class="card"><h2 class="h2">Where jobs are open</h2><div class="map-card" style="margin-top:14px;border-radius:12px" id="heat"></div></div>
          </div>
        </div>
        <div class="ins-grid">
          <div class="card"><div class="row between"><h2 class="h2">Offered wage vs legal minimum</h2><span class="tiny muted">bar = avg offered · line = minimum</span></div><div id="wages" style="margin-top:14px"></div></div>
          <div class="card"><h2 class="h2">Payment watchlist</h2><p class="small muted">Employers with the lowest pay-on-time score. Their wages are always held in escrow, so workers stay protected.</p><div id="watch"></div></div>
        </div>
      </div>`;

    async function render(first) {
        const d = await api('/insights');
        if (!app.querySelector('#tiles')) return;
        const tiles = app.querySelector('#tiles');
        const T = [
            ['Paid out today', d.paidToday, '₹'], ['Held in escrow now', d.inEscrow, '₹'],
            ['Open positions', d.openSlots, ''], ['Free for work today', d.availableToday, ''],
            ['Workers registered', d.workers, ''], ['Use SMS only', d.smsWorkers, ''],
            ['Paid on time, 30 days', d.sameDayPaidPct, '%'], ['Below-minimum posts blocked', d.blockedBelowMinimum, ''],
        ];
        if (first) {
            tiles.innerHTML = T.map(([l]) => `<div class="card tile"><div class="num">0</div><div class="lbl">${l}</div></div>`).join('');
            stagger(tiles);
        }
        tiles.querySelectorAll('.num').forEach((n, i) => {
            const [, v, u] = T[i];
            if (u === '%') n.textContent = v + '%'; else countUp(n, v, { prefix: u });
        });

        const maxSS = Math.max(...d.skills.map(s => Math.max(s.openSlots, s.availableWorkers)), 1);
        app.querySelector('#ss').innerHTML = d.skills.map(s => `<div class="ss-row">
            <span><span class="emoji">${skill(s.skill).icon}</span>&nbsp; ${esc(skill(s.skill).label)}</span>
            <span class="ss-bars"><i class="b" data-w="${s.openSlots / maxSS * 100}" title="${s.openSlots} open"></i><i class="b sup" data-w="${s.availableWorkers / maxSS * 100}" title="${s.availableWorkers} free"></i></span>
            <span class="sig ${s.signal}">${s.signal === 'SHORTAGE' ? 'SHORTAGE' : s.signal === 'SURPLUS' ? 'surplus' : 'balanced'}</span></div>`).join('');

        const maxT = Math.max(...d.trend.map(t => t.amount), 1);
        app.querySelector('#trend').innerHTML = d.trend.map(t => `<div class="col" title="${inr(t.amount)}"><i data-h="${t.amount / maxT * 100}"></i><span>${t.label}</span></div>`).join('');

        const maxW = Math.max(...d.skills.map(s => Math.max(s.avgOffered, s.minWage))) * 1.1;
        app.querySelector('#wages').innerHTML = [...d.skills].sort((a, b) => b.avgOffered - a.avgOffered).map(s => `<div class="wage-row">
            <span>${esc(skill(s.skill).label)}</span>
            <span class="wage-track"><i class="avg" data-w="${s.avgOffered / maxW * 100}"></i><i class="min" style="left:${s.minWage / maxW * 100}%"></i></span>
            <span class="small" style="text-align:right">${inr(s.avgOffered)}</span></div>`).join('');

        app.querySelector('#watch').innerHTML = d.watchlist.map(w => `<div class="txn"><span class="avatar ghost md">${w.payScore}</span>
            <div class="grow"><div style="font-weight:500">${esc(w.name)}</div><div class="tiny muted">${w.jobs} payments · ${100 - w.payScore}% needed auto-release</div></div></div>`).join('');

        const heat = app.querySelector('#heat');
        const maxA = Math.max(...d.areas.map(a => a.openSlots), 1);
        heat.innerHTML = cityMap({ areas: d.areas, jobs: [], workers: [] });
        const svg = heat.querySelector('svg');
        d.areas.forEach(a => {
            const [x, y] = project(a.lat, a.lng);
            const c = document.createElementNS('http://www.w3.org/2000/svg', 'circle');
            c.setAttribute('cx', x); c.setAttribute('cy', y); c.setAttribute('r', 0);
            c.setAttribute('fill', 'rgba(10,10,10,.75)');
            c.style.transition = 'r 1s cubic-bezier(.16,1,.3,1)';
            const title = document.createElementNS('http://www.w3.org/2000/svg', 'title');
            title.textContent = `${a.area}: ${a.openSlots} open, ${a.availableWorkers} free workers`;
            c.append(title);
            svg.append(c);
            requestAnimationFrame(() => requestAnimationFrame(() => c.setAttribute('r', 6 + 26 * Math.sqrt(a.openSlots / maxA))));
        });

        requestAnimationFrame(() => requestAnimationFrame(() => {
            app.querySelectorAll('[data-w]').forEach(e => e.style.width = e.dataset.w + '%');
            app.querySelectorAll('[data-h]').forEach(e => e.style.height = e.dataset.h + '%');
        }));
    }

    await render(true);
    let timer;
    ctx.onActivity(() => { clearTimeout(timer); timer = setTimeout(() => render(false), 2500); });
}
