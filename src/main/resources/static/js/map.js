// Monochrome SVG city map. Projects lat/lng into a square viewport.
import { esc } from './core.js';

const B = { minLat: 12.82, maxLat: 13.12, minLng: 77.46, maxLng: 77.77 };
const W = 600, H = 600;

export function project(lat, lng) {
    const x = (lng - B.minLng) / (B.maxLng - B.minLng) * W;
    const y = (1 - (lat - B.minLat) / (B.maxLat - B.minLat)) * H;
    return [x, y];
}

/**
 * @param data {areas, jobs, workers}
 * @param opts {me: {lat,lng,radiusKm}, highlight: Set<jobId>, labels: bool}
 */
export function cityMap(data, opts = {}) {
    const grid = [];
    for (let i = 1; i < 6; i++) {
        grid.push(`<line x1="${i * W / 6}" y1="0" x2="${i * W / 6}" y2="${H}" stroke="#eee" stroke-width="1"/>`);
        grid.push(`<line x1="0" y1="${i * H / 6}" x2="${W}" y2="${i * H / 6}" stroke="#eee" stroke-width="1"/>`);
    }
    // A stylised ring road connecting the outer areas, for orientation.
    const ring = ['Hebbal', 'KR Puram', 'Marathahalli', 'Bellandur', 'HSR Layout', 'BTM Layout', 'Banashankari', 'Rajajinagar', 'Peenya', 'Hebbal']
        .map(n => data.areas.find(a => a.name === n)).filter(Boolean).map(a => project(a.lat, a.lng));
    const ringPath = ring.length ? 'M' + ring.map(p => p.map(v => v.toFixed(1)).join(',')).join(' L') : '';

    const labels = opts.labels === false ? '' : data.areas.map(a => {
        const [x, y] = project(a.lat, a.lng);
        return `<text class="area-label" x="${x.toFixed(1)}" y="${(y - 9).toFixed(1)}" text-anchor="middle">${esc(a.name)}</text>`;
    }).join('');

    const workers = (data.workers || []).map(w => {
        const [x, y] = project(w.lat, w.lng);
        return `<circle class="dot-worker" cx="${x.toFixed(1)}" cy="${y.toFixed(1)}" r="2.6"/>`;
    }).join('');

    const jobs = (data.jobs || []).map(j => {
        const [x, y] = project(j.lat, j.lng);
        const hi = opts.highlight?.has(j.id);
        return `<circle class="dot-job" data-job="${esc(j.id)}" cx="${x.toFixed(1)}" cy="${y.toFixed(1)}" r="${hi ? 4.5 : 3.2}" opacity="${opts.highlight && !hi ? .25 : 1}"/>`;
    }).join('');

    let me = '';
    if (opts.me) {
        const [x, y] = project(opts.me.lat, opts.me.lng);
        const kmPx = W / ((B.maxLng - B.minLng) * 108.5);
        const r = (opts.me.radiusKm || 8) * kmPx;
        me = `<circle cx="${x}" cy="${y}" r="${r}" fill="rgba(0,0,0,.035)" stroke="#0a0a0a" stroke-dasharray="3 4" stroke-width="1"/>
              <circle class="map-pulse" cx="${x}" cy="${y}" r="7" stroke-width="1.5"/>
              <circle cx="${x}" cy="${y}" r="6" fill="#0a0a0a" stroke="#fff" stroke-width="2.5"/>`;
    }

    return `<svg viewBox="0 0 ${W} ${H}" preserveAspectRatio="xMidYMid slice" aria-label="City map">
        ${grid.join('')}
        <path d="${ringPath}" fill="none" stroke="#dcdcdc" stroke-width="10" stroke-linejoin="round" stroke-linecap="round"/>
        <path d="${ringPath}" fill="none" stroke="#fff" stroke-width="7" stroke-linejoin="round" stroke-linecap="round"/>
        <g>${labels}</g><g>${workers}</g><g class="jobs-layer">${jobs}</g>${me}
    </svg>`;
}

export function dropPin(svgEl, lat, lng) {
    if (!svgEl) return;
    const [x, y] = project(lat, lng);
    const ns = 'http://www.w3.org/2000/svg';
    const ring = document.createElementNS(ns, 'circle');
    ring.setAttribute('class', 'map-pulse');
    ring.setAttribute('cx', x); ring.setAttribute('cy', y); ring.setAttribute('r', 6); ring.setAttribute('stroke-width', 1.5);
    ring.style.animationIterationCount = '2';
    const dot = document.createElementNS(ns, 'circle');
    dot.setAttribute('class', 'dot-job dot-new');
    dot.setAttribute('cx', x); dot.setAttribute('cy', y); dot.setAttribute('r', 3.6);
    const layer = svgEl.querySelector('.jobs-layer') || svgEl;
    layer.append(dot, ring);
    setTimeout(() => ring.remove(), 4600);
}
