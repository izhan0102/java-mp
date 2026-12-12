import { api, state, esc, fmtTime, h, toast, ICON } from './core.js';

const COMMANDS = [
    ['KAAM', 'Top 3 jobs near you that match your skills'],
    ['KAAM PAINTER', 'Jobs for a specific trade'],
    ['HAAN 1', 'Apply to job 1 from the last list, or accept an offer'],
    ['NA', 'Decline the latest offer'],
    ['AAJ', 'Mark yourself free for work today'],
    ['AAYA', 'Check in when you reach the site'],
    ['STATUS', 'Your applications and confirmed jobs'],
    ['PAISA', 'Wallet balance and money in escrow'],
    ['PATRA', 'Your Kaam Patra code and work summary'],
    ['REGISTER Raju MASON Jayanagar', 'Join from a new number'],
];

let phone = null;

export async function smsView(app, ctx) {
    const lakshmi = state.meta.personas.find(p => p.id === 'W102');
    const cur = state.user?.role === 'worker' ? state.meta.personas.find(p => p.id === state.user.id) : null;
    phone = phone || cur?.phone || lakshmi.phone;
    const options = [
        ...state.meta.personas.filter(p => p.role === 'worker').map(p => ({ phone: p.phone, label: `${p.name} · ${p.subtitle}` })),
        { phone: '9000012345', label: 'New number (not registered)' },
    ];
    if (!options.some(o => o.phone === phone)) options.push({ phone, label: phone });

    app.innerHTML = `<div class="view wrap sms-grid">
        <div class="phone"><div class="phone-screen"><div class="phone-notch"></div>
          <div class="phone-head"><div class="who">DIHADI</div><div class="tiny muted">SMS · 56767</div></div>
          <div class="thread" id="thread"></div>
          <div class="quick" id="quick">${['KAAM', 'HAAN 1', 'STATUS', 'AAYA', 'PAISA', 'AAJ', 'PATRA', 'MADAD'].map(c => `<button>${c}</button>`).join('')}</div>
          <form class="compose" id="compose"><input id="msg" maxlength="160" placeholder="Text message" autocomplete="off"><button aria-label="Send">${ICON.send}</button></form>
        </div></div>
        <div style="max-width:560px">
          <div class="eyebrow">No smartphone needed</div>
          <h1 class="h1" style="margin-top:12px;font-size:52px">The whole platform, by SMS.</h1>
          <p class="muted" style="margin-top:14px">About half of India's daily-wage workers use a basic phone or have no data plan. On Dihadi they can find jobs, apply, accept offers, check in and check their wages with short Hinglish keywords. Replies are numbered so “HAAN 1” is enough.</p>
          <div class="field" style="margin:28px 0 10px"><label>Texting from</label>
            <select class="input" id="from">${options.map(o => `<option value="${o.phone}" ${o.phone === phone ? 'selected' : ''}>${esc(o.label)} · ${o.phone}</option>`).join('')}</select></div>
          <p class="tiny muted">Lakshmi has a pending job offer from Priya. Try <span class="kbd" data-c="STATUS">STATUS</span> then <span class="kbd" data-c="HAAN">HAAN</span>.</p>
          <table class="cmd-table" style="margin-top:24px">${COMMANDS.map(([c, d]) => `<tr><td><span class="kbd" data-c="${c}">${c}</span></td><td class="muted">${d}</td></tr>`).join('')}</table>
          <p class="tiny muted" style="margin-top:18px">In production, an SMS aggregator forwards messages to <span class="mono">POST /api/sms</span>. Here the phone on the left plays that role.</p>
        </div>
      </div>`;

    const thread = app.querySelector('#thread');
    const input = app.querySelector('#msg');

    async function load() {
        const msgs = await api('/sms/' + phone);
        thread.innerHTML = '';
        if (!msgs.length) thread.append(h(`<div class="tiny muted" style="text-align:center;margin-top:40px">No messages yet.<br>Send MADAD to start.</div>`));
        msgs.forEach(m => thread.append(bubble(m, false)));
        thread.scrollTop = thread.scrollHeight;
    }

    async function send(text) {
        text = text.trim();
        if (!text) return;
        input.value = '';
        const placeholder = thread.querySelector('.tiny.muted');
        placeholder?.remove();
        thread.append(bubble({ inbound: true, text, at: new Date().toISOString() }, true));
        const typing = h('<div class="typing"><i></i><i></i><i></i></div>');
        thread.append(typing);
        thread.scrollTop = thread.scrollHeight;
        try {
            const [msgs] = await Promise.all([api('/sms', { method: 'POST', body: { phone, text } }), new Promise(r => setTimeout(r, 650))]);
            typing.remove();
            thread.append(bubble(msgs[msgs.length - 1], true));
            thread.scrollTop = thread.scrollHeight;
        } catch (err) { typing.remove(); toast(err.message); }
    }

    app.querySelector('#compose').addEventListener('submit', e => { e.preventDefault(); send(input.value); });
    app.querySelector('#quick').addEventListener('click', e => { if (e.target.tagName === 'BUTTON') send(e.target.textContent); });
    app.querySelectorAll('[data-c]').forEach(k => k.addEventListener('click', () => { input.value = k.dataset.c; input.focus(); }));
    app.querySelector('#from').addEventListener('change', e => { phone = e.target.value; load(); });

    await load();

    // Outbound messages pushed by the platform (offers, hires, payments) appear live.
    let timer;
    ctx.onActivity(() => {
        clearTimeout(timer);
        timer = setTimeout(async () => {
            const msgs = await api('/sms/' + phone);
            const shown = thread.querySelectorAll('.bubble').length;
            if (msgs.length > shown && !thread.querySelector('.typing')) {
                msgs.slice(shown).forEach(m => thread.append(bubble(m, true)));
                thread.scrollTop = thread.scrollHeight;
            }
        }, 500);
    });
}

function bubble(m, animate) {
    const el = h(`<div class="bubble ${m.inbound ? 'in' : 'out'}">${esc(m.text)}<time>${fmtTime(m.at)}</time></div>`);
    if (!animate) el.style.animation = 'none';
    return el;
}
