import { state, esc, setUser, stagger, ICON } from './core.js';

/** Shown when a page needs a profile of a given role. */
export function personaGate(app, role) {
    const ps = state.meta.personas.filter(p => p.role === role);
    app.innerHTML = `<div class="view wrap" style="max-width:760px;padding:80px 28px">
        <div class="eyebrow">${role === 'worker' ? 'Find work' : 'Hire workers'}</div>
        <h1 class="h1" style="margin-top:12px;font-size:56px">${role === 'worker' ? 'Who is looking for work?' : 'Who is hiring?'}</h1>
        <p class="muted" style="margin-top:12px">This is a demo with simulated people. Pick a profile to continue. In production this is a one-time OTP login on your phone number.</p>
        <div class="stack" id="ps" style="margin-top:32px"></div>
        ${role === 'worker' ? `<p class="small muted" style="margin-top:28px">No smartphone? Workers can do everything by SMS. <a class="link" href="#/sms">Try the SMS line</a>.</p>` : ''}
      </div>`;
    const el = app.querySelector('#ps');
    el.innerHTML = ps.map(p => `<button class="card hover persona" data-id="${p.id}">
        <span class="avatar md ${role === 'employer' ? 'ghost' : ''}">${esc(p.name.split(' ').map(s => s[0]).slice(0, 2).join(''))}</span>
        <span class="grow"><span class="h3" style="display:block">${esc(p.name)}</span><span class="small muted">${esc(p.subtitle)}${p.smartphone ? '' : ' · usually uses SMS'}</span></span>
        <span class="go">${ICON.arrow}</span></button>`).join('');
    stagger(el);
    el.querySelectorAll('button').forEach(b => b.addEventListener('click', () => {
        const p = ps.find(x => x.id === b.dataset.id);
        setUser({ id: p.id, role: p.role, name: p.name });
    }));
}
