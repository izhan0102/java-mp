import { api, esc, inr, skill, fmtDate, initials, toast, ICON } from './core.js';

export async function passportView(app, ctx, id) {
    app.innerHTML = `<div class="view passport-wrap wrap"><div class="skel" style="height:600px"></div></div>`;
    let p;
    try { p = await api(`/workers/${id}/passport`); }
    catch (err) { app.innerHTML = `<div class="view verify-box"><div class="big h1">Not found</div><p class="muted">${esc(err.message)}</p></div>`; return; }
    renderPassport(app, p, true);
}

export function renderPassport(app, p, own) {
    const w = p.worker;
    const maxM = Math.max(...p.months.map(m => m.earned), 1);
    const url = `${location.origin}/#/verify/${p.code}`;
    app.innerHTML = `<div class="view passport-wrap wrap">
      <div class="row between no-print" style="margin-bottom:18px">
        <a class="small muted link" href="${own ? '#/work' : '#/verify'}">← Back</a>
        <div class="row"><button class="btn ghost sm" id="copy">Copy verify link</button><button class="btn sm" onclick="window.print()">Print / Save PDF</button></div>
      </div>
      <div class="passport">
        <div class="passport-head">
          <div class="row" style="gap:18px;align-items:flex-start">
            <span class="avatar lg" style="background:#fff;color:#0a0a0a">${initials(w.name)}</span>
            <div><div class="tiny" style="letter-spacing:.16em;text-transform:uppercase;opacity:.6">Kaam Patra · Work Passport</div>
              <div class="h1" style="font-size:40px;margin-top:6px">${esc(w.name)}</div>
              <div class="small" style="opacity:.7;margin-top:4px">${w.skills.map(s => esc(skill(s).label)).join(' · ')} · ${esc(w.area)} · ${esc(p.phoneMasked)}</div></div>
          </div>
          <div class="seal"><div>Verified<br><b style="font-size:12px;letter-spacing:.04em">${esc(p.code)}</b><br>by escrow</div></div>
        </div>
        <div class="passport-body">
          <div class="p-kpis">
            <div><b>${p.daysWorked}</b><span>Days of paid work</span></div>
            <div><b>${inr(p.totalEarned)}</b><span>Total earned on Dihadi</span></div>
            <div><b>${w.rating ? w.rating.toFixed(1) + '★' : '–'}</b><span>${w.ratingCount} employer ratings</span></div>
            <div><b>${w.reliability}%</b><span>Turn-up rate</span></div>
          </div>
          <div class="grid-2" style="margin-top:28px;gap:28px">
            <div><div class="eyebrow">Monthly income</div>
              <div class="months" style="margin-top:14px">${p.months.map(m => `<div class="col" title="${inr(m.earned)} · ${m.days} days"><i data-h="${m.earned / maxM * 100}"></i>${m.label}</div>`).join('')}</div>
              <p class="small" style="margin-top:12px">Average <b>${inr(p.avgMonthlyIncome)}</b>/month over the last 3 full months.</p></div>
            <div><div class="eyebrow">Skills endorsed by employers</div>
              <div class="stack" style="margin-top:14px;gap:8px">${w.skills.map(s => `<div class="row between small"><span><span class="emoji">${skill(s).icon}</span>&nbsp; ${esc(skill(s).label)}</span><b>${w.endorsements[s] || 0} endorsements</b></div>`).join('')}</div>
              <hr class="divider">
              <div class="small muted">Worked for <b style="color:var(--fg)">${p.employers}</b> employers, <b style="color:var(--fg)">${p.repeatEmployers}</b> hired again. Member since ${fmtDate(p.memberSince)}. ${w.verified ? 'ID verified.' : ''}</div></div>
          </div>
          <div class="eyebrow" style="margin-top:32px">Recent verified work</div>
          <table class="hist" style="margin-top:10px"><thead><tr><th>Date</th><th>Work</th><th>Employer</th><th>Area</th><th>Days</th><th>Rating</th><th>Paid</th></tr></thead>
            <tbody>${p.history.map(e => `<tr><td>${fmtDate(e.date)}</td><td>${esc(skill(e.skill).label)}</td><td>${esc(e.employer)}</td><td>${esc(e.area)}</td><td>${e.days}</td><td>${e.rating ? e.rating + '★' : '–'}</td><td>${inr(e.amount)}</td></tr>`).join('')}</tbody></table>
          <p class="tiny muted" style="margin-top:20px">Every entry is generated from an escrow settlement on Dihadi and cannot be edited by the worker. Verify this passport at <span class="mono">${esc(url)}</span>. Issued ${fmtDate(p.issued)}.</p>
        </div>
      </div></div>`;
    requestAnimationFrame(() => requestAnimationFrame(() => app.querySelectorAll('[data-h]').forEach(e => e.style.height = Math.max(2, e.dataset.h) + '%')));
    app.querySelector('#copy').addEventListener('click', async () => {
        try { await navigator.clipboard.writeText(url); toast('Verification link copied', { light: true }); }
        catch { toast(url, { light: true }); }
    });
}

export async function verifyView(app, ctx, code) {
    if (code) {
        try { const p = await api('/passport/verify/' + encodeURIComponent(code)); renderPassport(app, p, false); return; }
        catch { toast('No passport found for ' + code); }
    }
    app.innerHTML = `<div class="view verify-box wrap">
        <div class="eyebrow">For banks, landlords, NGOs</div>
        <h1 class="h1" style="font-size:52px;margin-top:12px">Verify a Kaam Patra</h1>
        <p class="muted">Enter the code printed on a worker's passport to see their verified work and income history.</p>
        <form class="row" id="vf" style="margin-top:28px"><input class="input mono" id="code" placeholder="DH-XXXX-XXXX" style="text-transform:uppercase" value="${esc(code || '')}"><button class="btn">Verify ${ICON.arrow}</button></form>
        <p class="tiny muted" style="margin-top:16px">Try a demo worker's code: <a class="link" href="#" id="demo">fetch Ramesh's code</a></p>
      </div>`;
    app.querySelector('#vf').addEventListener('submit', e => { e.preventDefault(); location.hash = '#/verify/' + app.querySelector('#code').value.trim().toUpperCase(); });
    app.querySelector('#demo').addEventListener('click', async e => {
        e.preventDefault();
        const p = await api('/workers/W101/passport');
        app.querySelector('#code').value = p.code;
    });
}
