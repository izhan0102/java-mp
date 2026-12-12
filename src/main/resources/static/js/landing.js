import { api, state, esc, inr, ago, h, countUp, observeReveal, stagger, setUser, ICON } from './core.js';
import { cityMap, dropPin } from './map.js';

let seenJobs = new Set();

export async function landing(app, ctx) {
    app.innerHTML = `
    <div class="view">
      <section class="hero wrap">
        <div class="hero-grid">
          <div>
            <div class="eyebrow" style="margin-bottom:26px">Daily-wage work · Bengaluru</div>
            <h1 class="h-display">${words('Work today.')}<br><em>${words('Paid today.', 3)}</em></h1>
            <p class="lead">Dihadi connects masons, helpers, painters, cooks and 11 other trades with jobs nearby.
              <b>Wages are locked before you travel</b> and released to your wallet the moment work is done.
              Works on any phone, even without internet.</p>
            <div class="hero-cta">
              <a class="btn lg" href="#/work">I need work ${ICON.arrow}</a>
              <a class="btn lg ghost" href="#/hire">I want to hire</a>
            </div>
            <div class="hero-note">
              <span>${ICON.lock} Escrow-backed wages</span>
              <span>✉ SMS for feature phones</span>
              <span>⛔ No below-minimum jobs</span>
            </div>
          </div>
          <div class="map-card" id="heroMap">
            <div class="skel" style="position:absolute;inset:0;border-radius:0"></div>
          </div>
        </div>
      </section>

      <section class="stats-band">
        <div class="wrap stats-grid" id="stats">
          ${['Workers registered', 'Free for work today', 'Open positions', 'Paid out today', 'Paid on time (30 days)']
            .map(l => `<div class="stat"><div class="num">–</div><div class="lbl">${l}</div></div>`).join('')}
        </div>
      </section>

      <section class="section wrap">
        <div class="reveal">
          <div class="eyebrow">Why Dihadi is different</div>
          <h2 class="h1" style="margin-top:14px;max-width:760px">Built for the labour chowk, not the office.</h2>
          <p class="muted" style="max-width:620px;margin-top:16px">Most job apps assume a smartphone, a CV and a monthly salary.
            Daily-wage workers have none of these. Their biggest problems are unpaid wages, wasted travel and no proof of work.
            Dihadi is designed around those.</p>
        </div>
        <div class="diff-grid reveal">
          ${diff('01', 'Wages locked before you travel', 'The employer pays into escrow when hiring. You see “₹1,800 locked” before you leave home. Work done, money in your wallet in seconds.', 'Others: pay on trust, often late or never')}
          ${diff('02', 'Works on any phone', 'Send KAAM to get the 3 best jobs near you by SMS. Reply HAAN 1 to apply. No app, no internet, no reading long screens.', 'Others: smartphone + data required')}
          ${diff('03', 'Fair Wage Guard', 'Every post is checked against the legal minimum for the trade. Below-minimum jobs are blocked. Fair and above-market wages are labelled.', 'Others: race to the bottom')}
          ${diff('04', 'Employers get rated on paying', 'Every employer carries a public pay-on-time score. Workers see it before they apply. Late payers are auto-released and flagged.', 'Others: only workers get rated')}
          ${diff('05', 'Kaam Patra, a work passport', 'Every paid job is added to a verifiable work history. Show the code at a bank, landlord or NGO as income proof.', 'Others: years of work, zero records')}
          ${diff('06', 'Real take-home, explained', 'Matches show distance, bus time and pay after bus fare, with a breakdown of why each job was suggested. Listen to any job aloud.', 'Others: opaque ranking')}
        </div>
      </section>

      <section class="section wrap" style="padding-top:0">
        <div class="reveal">
          <div class="eyebrow">Try it</div>
          <h2 class="h1" style="margin-top:14px">Step into the city.</h2>
          <p class="muted" style="margin-top:12px">Every number on this site is simulated, and it is live: other workers and employers keep applying, hiring and getting paid while you click around.</p>
        </div>
        <div class="persona-grid reveal" id="personas"></div>
      </section>

      <section class="section wrap" style="padding-top:0">
        <div class="row between reveal" style="align-items:flex-end">
          <div><div class="eyebrow">Live from the chowk</div><h2 class="h1" style="margin-top:14px">Right now.</h2></div>
          <a class="btn ghost sm" href="#/insights">City insights ${ICON.arrow}</a>
        </div>
        <div class="feed-list reveal" id="feed" style="margin-top:28px"></div>
      </section>

      <section class="section wrap" style="padding-top:0">
        <div class="reveal">
          <div class="eyebrow">Compared</div>
          <table class="compare">
            <thead><tr><th></th><th class="us">Dihadi</th><th>Classifieds</th><th>Gig apps</th><th>Labour chowk</th></tr></thead>
            <tbody>
              ${cmp('Guaranteed same-day pay', '✓', '–', 'Weekly', '–')}
              ${cmp('Works without smartphone', '✓', '–', '–', '✓')}
              ${cmp('Minimum wage enforced', '✓', '–', '–', '–')}
              ${cmp('Employer payment rating', '✓', '–', '–', '–')}
              ${cmp('Verifiable work history', '✓', '–', 'Locked in app', '–')}
              ${cmp('Commission from worker', '0%', '0%', '15–30%', '0%')}
            </tbody>
          </table>
        </div>
      </section>

      <footer class="footer">
        <div class="wrap row between wrap-row">
          <div><span class="logo" style="font-size:22px">dihadi<span>.</span></span>&nbsp;&nbsp; Local job & skill matching for daily-wage workers.</div>
          <div>All data is simulated for demonstration. Java · Spring Boot.</div>
        </div>
      </footer>
    </div>`;

    observeReveal(app);
    renderPersonas(app.querySelector('#personas'), ctx);

    const [stats, map, feed] = await Promise.all([api('/stats'), api('/map'), api('/activity?limit=8')]);
    if (!app.querySelector('#heroMap')) return;
    renderStats(app, stats);
    seenJobs = new Set(map.jobs.map(j => j.id));
    const mapEl = app.querySelector('#heroMap');
    mapEl.innerHTML = cityMap(map) + `<div class="map-ticker" id="ticker"></div>
        <div class="map-legend"><span><i style="background:#0a0a0a"></i>Open job</span><span><i style="border:1.2px solid #0a0a0a"></i>Worker free today</span></div>`;
    const feedEl = app.querySelector('#feed');
    feed.forEach(a => feedEl.append(feedItem(a)));
    if (feed[0]) ticker(app, feed[0]);

    let statsTimer = null;
    ctx.onActivity(async a => {
        const f = app.querySelector('#feed');
        if (!f) return;
        f.prepend(feedItem(a, true));
        while (f.children.length > 8) f.lastElementChild.remove();
        ticker(app, a);
        if (a.kind === 'job') {
            const m = await api('/map');
            const svg = app.querySelector('#heroMap svg');
            m.jobs.filter(j => !seenJobs.has(j.id)).forEach(j => { seenJobs.add(j.id); dropPin(svg, j.lat, j.lng); });
        }
        clearTimeout(statsTimer);
        statsTimer = setTimeout(async () => renderStats(app, await api('/stats')), 600);
    });
}

function words(text, offset = 0) {
    return text.split(' ').map((w, i) => `<span class="word"><span style="animation-delay:${(i + offset) * 90 + 80}ms">${esc(w)}</span></span>`).join(' ');
}

function diff(n, title, body, vs) {
    return `<div class="diff"><div class="n">${n}</div><h3>${title}</h3><p>${body}</p><div class="vs">${vs}</div></div>`;
}

function cmp(label, ...cells) {
    return `<tr><td>${label}</td>${cells.map((c, i) => `<td class="${i === 0 ? 'us' : 'muted'}">${c}</td>`).join('')}</tr>`;
}

function renderStats(app, s) {
    const nums = app.querySelectorAll('#stats .num');
    if (!nums.length) return;
    countUp(nums[0], s.workers);
    countUp(nums[1], s.availableToday);
    countUp(nums[2], s.openSlots);
    countUp(nums[3], s.paidToday, { prefix: '₹' });
    nums[4].textContent = s.sameDayPaidPct + '%';
}

function renderPersonas(el, ctx) {
    const ps = state.meta.personas;
    el.innerHTML = ps.map(p => `
        <button class="card hover persona" data-id="${p.id}">
          <span class="avatar md ${p.role === 'employer' ? 'ghost' : ''}">${esc(p.name.split(' ').map(s => s[0]).slice(0, 2).join(''))}</span>
          <span class="grow">
            <span class="h3" style="display:block">${esc(p.name)}</span>
            <span class="small muted">${p.role === 'worker' ? 'Worker' : 'Employer'} · ${esc(p.subtitle)}${p.smartphone ? '' : ' · SMS only'}</span>
          </span>
          <span class="go">${ICON.arrow}</span>
        </button>`).join('');
    stagger(el);
    el.querySelectorAll('.persona').forEach(b => b.addEventListener('click', () => {
        const p = ps.find(x => x.id === b.dataset.id);
        if (p.role === 'worker' && !p.smartphone) {
            setUser({ id: p.id, role: p.role, name: p.name });
            location.hash = '#/sms';
            return;
        }
        setUser({ id: p.id, role: p.role, name: p.name });
        location.hash = p.role === 'worker' ? '#/work' : '#/hire';
    }));
}

export function feedItem(a, isNew = false) {
    return h(`<div class="feed-item ${isNew ? 'new' : ''}"><span class="ic emoji">${esc(a.icon)}</span><span>${esc(a.text)}</span><time data-at="${a.at}">${ago(a.at)}</time></div>`);
}

function ticker(app, a) {
    const t = app.querySelector('#ticker');
    if (!t) return;
    t.innerHTML = '';
    t.append(h(`<div class="ticker-item"><span class="emoji">${esc(a.icon)}</span><span class="ellipsis">${esc(a.text)}</span></div>`));
}
