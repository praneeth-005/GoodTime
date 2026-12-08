import { badge, esc } from './views.js';
import './login.css';

const googleIcon = `<svg width="15" height="15" viewBox="0 0 24 24" aria-hidden="true">
  <path fill="#EA4335" d="M12 10.2v3.9h5.5c-.24 1.25-.96 2.31-2.04 3.02l3.3 2.56c1.92-1.77 3.04-4.38 3.04-7.48 0-.72-.06-1.41-.18-2.08H12z"/>
  <path fill="#34A853" d="M12 22c2.7 0 4.96-.89 6.62-2.42l-3.3-2.56c-.91.61-2.08.98-3.32.98-2.55 0-4.71-1.72-5.48-4.04H3.1v2.64C4.75 19.88 8.11 22 12 22z"/>
  <path fill="#4A90E2" d="M6.52 13.96A6.01 6.01 0 0 1 6.2 12c0-.68.12-1.34.32-1.96V7.4H3.1A10 10 0 0 0 2 12c0 1.61.39 3.13 1.1 4.6l3.42-2.64z"/>
  <path fill="#FBBC05" d="M12 6c1.47 0 2.79.51 3.83 1.5l2.87-2.87C16.95 2.99 14.69 2 12 2 8.11 2 4.75 4.12 3.1 7.4l3.42 2.64C7.29 7.72 9.45 6 12 6z"/>
</svg>`;

const brandLogo = `<svg class="login-brand-mark" viewBox="0 0 36 36" aria-hidden="true">
  <path d="M18 18 L18 2 A16 16 0 0 1 34 18 Z" fill="#FEF3C7"/>
  <path d="M18 18 L34 18 A16 16 0 0 1 18 34 Z" fill="#B45309"/>
  <path d="M18 18 L18 34 A16 16 0 0 1 2 18 Z" fill="#FFFBEB"/>
  <path d="M18 18 L2 18 A16 16 0 0 1 18 2 Z" fill="#D97706"/>
</svg>`;

export function loginView({ auth, busy, error, notice, keepSignedIn, now }) {
  const user = auth?.user;
  const status = now?.current?.status || 'GOOD';
  const panchangLine = now?.currentNakshatra?.name
    ? `${now.currentNakshatra.name} · ${now.currentTithi?.name || 'Daily Panchang'}`
    : 'ABHIJIT MUHURAT · 11:48 – 12:36 IST';

  const rightPanel = user
    ? `<div class="login-pill verified"><span class="login-pill-dot"></span>ALIGNMENT VERIFIED</div>
       <h1 class="login-heading">Ephemeris Ready</h1>
       <p class="login-subtitle">Your session is active. Your daily Panchang, natal star, and planetary windows are synced.</p>
       <div class="login-account-box">
         ${user.avatarUrl ? `<img class="login-account-avatar" src="${esc(user.avatarUrl)}" alt="">` : ''}
         <div>
           <div class="login-account-label">Signed in as</div>
           <div class="login-account-email">${esc(user.email)}</div>
         </div>
       </div>
       <div class="login-actions-stack">
         <a class="btn-sso-google" href="#today">Open Today’s Timings</a>
         <button type="button" class="btn-login-secondary" data-action="google-logout" ${busy ? 'disabled' : ''}>
           Sign out / Switch Google account
         </button>
       </div>`
    : `<div class="login-pill"><span class="login-pill-dot"></span>SOLAR TRANSIT · VERIFIED</div>
       <h1 class="login-heading">Welcome back</h1>
       <p class="login-subtitle">Sign in or sign up with Google to access your daily ephemeris and transit windows.</p>
       ${error ? `<div class="login-alert error" role="alert"><span>${esc(error)}</span></div>` : ''}
       ${notice ? `<div class="login-alert notice" role="status"><span>${esc(notice)}</span>
         <button type="button" class="login-alert-close" data-action="dismiss-login-notice" aria-label="Dismiss notice">×</button></div>` : ''}
       <div class="login-keep-row">
         <label class="login-checkbox">
           <input type="checkbox" id="keep-aligned" name="keepSignedIn" ${keepSignedIn ? 'checked' : ''}>
           <span>Keep me aligned</span>
         </label>
       </div>
       <button type="button" class="btn-sso-google" data-action="google-sso" ${busy ? 'disabled' : ''}>
         <span class="google-badge">${googleIcon}</span>
         <span>${busy ? 'Connecting to Google…' : 'Continue with Google'}</span>
       </button>
       <div class="login-divider">or</div>
       <button type="button" class="btn-login-secondary" data-action="continue-guest">
         Continue as guest
       </button>`;

const lowPolyBackdrop = `<svg class="login-bg-poly" viewBox="0 0 1440 900" preserveAspectRatio="xMidYMid slice" aria-hidden="true">
  <polygon points="0,0 380,0 240,290 0,250" fill="#FCF8EF"/>
  <polygon points="380,0 760,0 590,260 240,290" fill="#FEF4D8"/>
  <polygon points="760,0 1120,0 960,280 590,260" fill="#FAF1DE"/>
  <polygon points="1120,0 1440,0 1440,300 960,280" fill="#F5E9D6"/>
  <polygon points="0,250 240,290 190,560 0,520" fill="#F8EFE0"/>
  <polygon points="240,290 590,260 470,540 190,560" fill="#FEF2C7"/>
  <polygon points="590,260 960,280 860,520 470,540" fill="#FDE68A"/>
  <polygon points="960,280 1440,300 1240,560 860,520" fill="#F7E8D0"/>
  <polygon points="1440,300 1440,590 1240,560" fill="#EFE0CC"/>
  <polygon points="520,250 710,180 790,320 610,390" fill="#F59E0B"/>
  <polygon points="710,180 860,270 790,320" fill="#D97706"/>
  <polygon points="520,250 610,390 480,350" fill="#B45309"/>
  <polygon points="0,520 190,560 360,480 470,540 310,720 0,690" fill="#E6D5C1"/>
  <polygon points="470,540 690,460 860,520 740,700 310,720" fill="#DECBB5"/>
  <polygon points="860,520 1120,470 1240,560 1440,590 1440,730 1050,710 740,700" fill="#D4BEA6"/>
  <polygon points="0,690 280,620 510,730 340,900 0,900" fill="#C86D28"/>
  <polygon points="280,620 620,660 510,730" fill="#B75E20"/>
  <polygon points="510,730 620,660 880,610 780,900 340,900" fill="#9D4B14"/>
  <polygon points="880,610 1160,680 1040,900 780,900" fill="#B75E20"/>
  <polygon points="880,610 1440,640 1440,900 1040,900" fill="#D1772E"/>
</svg>
<div class="login-bg-veil" aria-hidden="true"></div>`;

  return `<div class="login-ambient">
    ${lowPolyBackdrop}
    <section class="split-card" aria-label="Goodtime sign in">
      <div class="login-art">
        <canvas class="login-canvas" aria-hidden="true"></canvas>
        <div class="login-brand">
          ${brandLogo}
          <div>
            <div class="login-brand-name">GOODTIME</div>
            <div class="login-brand-sub">PANCHANG &amp; EPHEMERIS</div>
          </div>
        </div>
        <div class="login-panchang-card">
          <div class="login-panchang-top">
            <span class="login-panchang-title">Daily Panchang</span>
            ${badge(status)}
          </div>
          <div class="login-panchang-meta">${esc(panchangLine)}</div>
        </div>
      </div>
      <div class="login-panel">
        ${rightPanel}
      </div>
    </section>
  </div>`;
}

let frameId = 0;

export function mountLoginCanvas(canvas) {
  if (frameId) { cancelAnimationFrame(frameId); frameId = 0; }
  if (!canvas) return;
  const ctx = canvas.getContext('2d');
  if (!ctx) return;

  const reduced = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches;
  let width = 0;
  let height = 0;
  let skyTris = [];
  let backRidge = [];
  let frontRidge = [];
  let particles = [];
  let targetX = 0;
  let targetY = 0;
  let curX = 0;
  let curY = 0;

  // Unit icosahedron geometry
  const t = (1 + Math.sqrt(5)) / 2;
  const rawVerts = [
    [-1, t, 0], [1, t, 0], [-1, -t, 0], [1, -t, 0],
    [0, -1, t], [0, 1, t], [0, -1, -t], [0, 1, -t],
    [t, 0, -1], [t, 0, 1], [-t, 0, -1], [-t, 0, 1],
  ].map(([x, y, z]) => {
    const len = Math.hypot(x, y, z);
    return [x / len, y / len, z / len];
  });
  const faces = [
    [0, 11, 5], [0, 5, 1], [0, 1, 7], [0, 7, 10], [0, 10, 11],
    [1, 5, 9], [5, 11, 4], [11, 10, 2], [10, 7, 6], [7, 1, 8],
    [3, 9, 4], [3, 4, 2], [3, 2, 6], [3, 6, 8], [3, 8, 9],
    [4, 9, 5], [2, 4, 11], [6, 2, 10], [8, 6, 7], [9, 8, 1],
  ];

  function buildScene() {
    const rect = canvas.getBoundingClientRect();
    const dpr = Math.min(window.devicePixelRatio || 1, 2);
    width = Math.max(1, rect.width);
    height = Math.max(1, rect.height);
    canvas.width = Math.round(width * dpr);
    canvas.height = Math.round(height * dpr);
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);

    // Deterministic pseudo-random sky mesh (padded so parallax shifts never reveal bare edges)
    const pad = 28;
    const cols = 6;
    const rows = 7;
    const pts = [];
    for (let r = 0; r <= rows; r++) {
      const row = [];
      for (let c = 0; c <= cols; c++) {
        const jx = (c === 0 || c === cols) ? 0 : Math.sin(r * 12.9898 + c * 78.233) * 18;
        const jy = (r === 0 || r === rows) ? 0 : Math.cos(r * 45.164 + c * 19.317) * 16;
        row.push([-pad + c * ((width + pad * 2) / cols) + jx, -pad + r * ((height + pad * 2) / rows) + jy]);
      }
      pts.push(row);
    }
    const skyColors = ['#FCF8EF', '#FAF4E7', '#F8F0DF', '#FEF7DF', '#F6ECE0'];
    skyTris = [];
    for (let r = 0; r < rows; r++) {
      for (let c = 0; c < cols; c++) {
        const p1 = pts[r][c], p2 = pts[r][c + 1], p3 = pts[r + 1][c], p4 = pts[r + 1][c + 1];
        skyTris.push({ pts: [p1, p2, p4], color: skyColors[(r * 3 + c) % skyColors.length] });
        skyTris.push({ pts: [p1, p4, p3], color: skyColors[(r * 5 + c + 2) % skyColors.length] });
      }
    }

    // Back & front low-poly mountain ridges (padded horizontally & vertically for parallax)
    const makeRidge = (yBase, amp, palette) => {
      const tris = [];
      const steps = 10;
      const dx = (width + pad * 2) / steps;
      const top = [];
      for (let i = 0; i <= steps; i++) {
        const wave = Math.sin(i * 1.15 + yBase) * amp + Math.cos(i * 2.1) * (amp * 0.45);
        top.push([-pad + i * dx, height * yBase + wave]);
      }
      for (let i = 0; i < steps; i++) {
        const midX = (top[i][0] + top[i + 1][0]) / 2;
        const midY = (top[i][1] + top[i + 1][1]) / 2 + amp * 0.85;
        const b1 = [top[i][0], height + pad];
        const b2 = [top[i + 1][0], height + pad];
        tris.push({ pts: [top[i], top[i + 1], [midX, midY]], color: palette[i % palette.length] });
        tris.push({ pts: [top[i], [midX, midY], b1], color: palette[(i + 1) % palette.length] });
        tris.push({ pts: [top[i + 1], b2, [midX, midY]], color: palette[(i + 2) % palette.length] });
        tris.push({ pts: [[midX, midY], b2, b1], color: palette[(i + 3) % palette.length] });
      }
      return tris;
    };
    backRidge = makeRidge(0.68, 22, ['#E8DAC9', '#DECBB5', '#D2BDA5', '#E3D3BF']);
    frontRidge = makeRidge(0.79, 26, ['#B75E20', '#C86D28', '#9D4B14', '#D1772E']);

    particles = Array.from({ length: 16 }, (_, i) => ({
      x: ((i * 73 + 19) % 92 + 4) / 100,
      y: ((i * 41 + 11) % 62 + 8) / 100,
      size: 2.4 + (i % 3) * 1.1,
      speed: 0.4 + (i % 4) * 0.15,
      phase: i * 1.3,
    }));
  }

  function rotate([x, y, z], rx, ry, rz) {
    const cy = Math.cos(ry), sy = Math.sin(ry);
    const x1 = x * cy + z * sy, z1 = -x * sy + z * cy;
    const cx = Math.cos(rx), sx = Math.sin(rx);
    const y2 = y * cx - z1 * sx, z2 = y * sx + z1 * cx;
    const cz = Math.cos(rz), sz = Math.sin(rz);
    return [x1 * cz - y2 * sz, x1 * sz + y2 * cz, z2];
  }

  function drawRing(cx, cy, radius, rx, ry, rz, color, count = 24) {
    const pts = [];
    for (let i = 0; i <= count; i++) {
      const a = (i / count) * Math.PI * 2;
      const p = rotate([Math.cos(a) * radius, Math.sin(a) * radius, 0], rx, ry, rz);
      pts.push([cx + p[0], cy + p[1], p[2]]);
    }
    ctx.strokeStyle = color;
    ctx.lineWidth = 3.2;
    ctx.beginPath();
    pts.forEach(([x, y], idx) => (idx === 0 ? ctx.moveTo(x, y) : ctx.lineTo(x, y)));
    ctx.stroke();
    return pts;
  }

  function drawTris(tris, ox, oy) {
    for (const tri of tris) {
      ctx.fillStyle = tri.color;
      ctx.beginPath();
      ctx.moveTo(tri.pts[0][0] + ox, tri.pts[0][1] + oy);
      ctx.lineTo(tri.pts[1][0] + ox, tri.pts[1][1] + oy);
      ctx.lineTo(tri.pts[2][0] + ox, tri.pts[2][1] + oy);
      ctx.closePath();
      ctx.fill();
    }
  }

  function renderFrame(timeMs) {
    if (!canvas.isConnected) { frameId = 0; return; }
    const sec = timeMs * 0.001;
    if (!reduced) {
      curX += (targetX - curX) * 0.08;
      curY += (targetY - curY) * 0.08;
      if (ambient) {
        ambient.style.setProperty('--mx', curX.toFixed(3));
        ambient.style.setProperty('--my', curY.toFixed(3));
      }
    }
    ctx.clearRect(0, 0, width, height);

    drawTris(skyTris, -curX * 7, -curY * 5);

    const cx = width * 0.5 + curX * 16;
    const cy = height * 0.46 + curY * 12;
    const scale = Math.min(width, height) * 0.125;

    // Warm halo behind icosahedron
    const halo = ctx.createRadialGradient(cx, cy, scale * 0.3, cx, cy, scale * 3.1);
    halo.addColorStop(0, 'rgba(254, 243, 199, 0.85)');
    halo.addColorStop(1, 'rgba(254, 243, 199, 0)');
    ctx.fillStyle = halo;
    ctx.beginPath();
    ctx.arc(cx, cy, scale * 3.1, 0, Math.PI * 2);
    ctx.fill();

    // Floating diamonds
    for (const p of particles) {
      const px = p.x * width + curX * 12;
      const py = p.y * height + Math.sin(sec * p.speed + p.phase) * 5 + curY * 9;
      ctx.fillStyle = 'rgba(217, 119, 6, 0.45)';
      ctx.beginPath();
      ctx.moveTo(px, py - p.size);
      ctx.lineTo(px + p.size * 0.75, py);
      ctx.lineTo(px, py + p.size);
      ctx.lineTo(px - p.size * 0.75, py);
      ctx.closePath();
      ctx.fill();
    }

    // Back halves of rings (subtly tilted with pointer)
    const silverRx = 1.24 + curY * 0.14;
    const silverRy = 0.28 + curX * 0.18;
    const goldRx = 0.96 + curY * 0.16;
    const goldRy = -0.58 + curX * 0.2;
    drawRing(cx, cy, scale * 2.35, silverRx, silverRy, 0.16, 'rgba(203, 213, 225, 0.75)');
    drawRing(cx, cy, scale * 1.72, goldRx, goldRy, 0.25, 'rgba(217, 119, 6, 0.75)');

    // Faceted 3D amber icosahedron
    const rotVerts = rawVerts.map(v => rotate(v, 0.35 + sec * 0.22 + curY * 0.28, sec * 0.38 + curX * 0.36, 0.15));
    const light = [0.45, -0.65, 0.61];
    const sorted = faces.map(([a, b, c]) => {
      const va = rotVerts[a], vb = rotVerts[b], vc = rotVerts[c];
      const ux = vb[0] - va[0], uy = vb[1] - va[1], uz = vb[2] - va[2];
      const vx = vc[0] - va[0], vy = vc[1] - va[1], vz = vc[2] - va[2];
      const nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx;
      const len = Math.hypot(nx, ny, nz) || 1;
      const lum = Math.max(0, Math.min(1, ((nx * light[0] + ny * light[1] + nz * light[2]) / len + 1) * 0.5));
      const z = (va[2] + vb[2] + vc[2]) / 3;
      return { va, vb, vc, z, lum };
    }).filter(f => {
      const [ax, ay] = f.va, [bx, by] = f.vb, [cx2, cy2] = f.vc;
      return (bx - ax) * (cy2 - ay) - (by - ay) * (cx2 - ax) > 0;
    }).sort((a, b) => a.z - b.z);

    for (const f of sorted) {
      const shade = f.lum > 0.72 ? '#F59E0B' : f.lum > 0.5 ? '#D97706' : f.lum > 0.3 ? '#B45309' : '#92400E';
      ctx.fillStyle = shade;
      ctx.strokeStyle = 'rgba(254, 243, 199, 0.35)';
      ctx.lineWidth = 0.8;
      ctx.beginPath();
      ctx.moveTo(cx + f.va[0] * scale, cy + f.va[1] * scale);
      ctx.lineTo(cx + f.vb[0] * scale, cy + f.vb[1] * scale);
      ctx.lineTo(cx + f.vc[0] * scale, cy + f.vc[1] * scale);
      ctx.closePath();
      ctx.fill();
      ctx.stroke();
    }

    // Orbiting tetrahedral satellites on gold & silver rings
    const satGold = rotate([Math.cos(sec * 0.55) * scale * 1.72, Math.sin(sec * 0.55) * scale * 1.72, 0], goldRx, goldRy, 0.25);
    ctx.fillStyle = '#DC2626';
    ctx.beginPath();
    ctx.moveTo(cx + satGold[0], cy + satGold[1] - 10);
    ctx.lineTo(cx + satGold[0] + 10, cy + satGold[1] + 6);
    ctx.lineTo(cx + satGold[0] - 9, cy + satGold[1] + 5);
    ctx.closePath();
    ctx.fill();

    const satSilver = rotate([Math.cos(sec * -0.4 + 1.2) * scale * 2.35, Math.sin(sec * -0.4 + 1.2) * scale * 2.35, 0], silverRx, silverRy, 0.16);
    ctx.fillStyle = '#F8FAFC';
    ctx.strokeStyle = '#94A3B8';
    ctx.lineWidth = 1;
    ctx.beginPath();
    ctx.moveTo(cx + satSilver[0], cy + satSilver[1] - 7);
    ctx.lineTo(cx + satSilver[0] + 7, cy + satSilver[1] + 4);
    ctx.lineTo(cx + satSilver[0] - 7, cy + satSilver[1] + 4);
    ctx.closePath();
    ctx.fill();
    ctx.stroke();

    // Parallax mountain ridges
    drawTris(backRidge, curX * 10, curY * 5);
    drawTris(frontRidge, curX * 20, curY * 9);

    if (!reduced) frameId = requestAnimationFrame(renderFrame);
  }

  buildScene();
  const ambient = canvas.closest('.login-ambient');
  const card = canvas.closest('.split-card') || canvas;
  const onPointerMove = event => {
    if (!canvas.isConnected) { cleanup(); return; }
    const rect = card.getBoundingClientRect();
    if (!rect.width || !rect.height) return;
    targetX = Math.max(-1, Math.min(1, ((event.clientX - rect.left) / rect.width - 0.5) * 2));
    targetY = Math.max(-1, Math.min(1, ((event.clientY - rect.top) / rect.height - 0.5) * 2));
  };
  const onPointerLeave = () => { targetX = 0; targetY = 0; };
  const onResize = () => { if (canvas.isConnected) buildScene(); else cleanup(); };
  function cleanup() {
    window.removeEventListener('resize', onResize);
    window.removeEventListener('pointermove', onPointerMove);
    card.removeEventListener('pointerleave', onPointerLeave);
  }
  window.addEventListener('resize', onResize);
  window.addEventListener('pointermove', onPointerMove, { passive: true });
  card.addEventListener('pointerleave', onPointerLeave);
  renderFrame(performance.now());
}
