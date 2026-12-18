// Transforma os rostos de 16x16 (arte de base) em ovos de invocação: formato de ovo na cor do bicho, com o rosto pintado.
// uso: node tools/eggs.js <pasta com <id>_spawn_egg.png de base> <pasta de saída> [pasta para folhas de conferência]
const fs = require('fs'), path = require('path');
const { readPng, writePng } = require('./png.js');
const [src, out, sheets] = process.argv.slice(2);

// silhueta do ovo: [linha, primeira coluna, última coluna]
const ROWS = [[1, 6, 9], [2, 5, 10], [3, 4, 11], [4, 4, 11], [5, 3, 12], [6, 3, 12], [7, 2, 13], [8, 2, 13], [9, 2, 13], [10, 2, 13], [11, 3, 12], [12, 3, 12], [13, 4, 11], [14, 6, 9]];
const MASK = Array.from({ length: 16 }, () => new Array(16).fill(false));
for (const [y, a, b] of ROWS) for (let x = a; x <= b; x++) MASK[y][x] = true;
const inside = (x, y) => x >= 0 && y >= 0 && x < 16 && y < 16 && MASK[y][x];
const NEAR = [[1, 0], [-1, 0], [0, 1], [0, -1]];
const edge = (x, y) => NEAR.some(([dx, dy]) => !inside(x + dx, y + dy));
const lum = (c) => 0.3 * c[0] + 0.59 * c[1] + 0.11 * c[2];
const mul = (c, f) => c.map((v) => Math.max(0, Math.min(255, Math.round(v * f))));

function egg(img) {
  const px = (x, y) => (x < 0 || y < 0 || x >= img.width || y >= img.height || img.rgba[(y * img.width + x) * 4 + 3] < 128 ? null : [...img.rgba.subarray((y * img.width + x) * 4, (y * img.width + x) * 4 + 3)]);
  // contorno do rosto original (encosta no transparente) sai: o contorno passa a ser o do ovo
  const ring = (x, y) => NEAR.some(([dx, dy]) => !px(x + dx, y + dy));
  let x0 = 16, x1 = -1, y0 = 16, y1 = -1;
  const buckets = new Map();
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const c = px(x, y);
    if (!c) continue;
    x0 = Math.min(x0, x); x1 = Math.max(x1, x); y0 = Math.min(y0, y); y1 = Math.max(y1, y);
    if (ring(x, y) || lum(c) < 45) continue;
    const k = (c[0] >> 5) + ',' + (c[1] >> 5) + ',' + (c[2] >> 5);
    const b = buckets.get(k) || { n: 0, sum: [0, 0, 0] };
    b.n++; c.forEach((v, i) => (b.sum[i] += v));
    buckets.set(k, b);
  }
  // cor do bicho = o tom mais comum do rosto
  const top = [...buckets.values()].sort((a, b) => b.n - a.n)[0];
  const base = top.sum.map((v) => Math.round(v / top.n));
  // rosto centrado no ovo, um pouco abaixo do meio (a parte larga)
  const dx = Math.round(7.5 - (x0 + x1) / 2), dy = Math.round(8.5 - (y0 + y1) / 2);
  const rgba = Buffer.alloc(16 * 16 * 4);
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    if (!MASK[y][x]) continue;
    let c;
    if (edge(x, y)) c = mul(base, 0.42);
    else {
      const f = px(x - dx, y - dy);
      c = f && !ring(x - dx, y - dy) ? f : base;
      // volume: luz em cima à esquerda, sombra embaixo à direita
      const lit = !inside(x - 2, y) || !inside(x, y - 2) || (edge(x - 1, y) && y < 8) || (edge(x, y - 1) && x < 8);
      const dark = !inside(x + 2, y) || !inside(x, y + 2);
      if (dark && !(lit && y < 8 && x < 8)) c = mul(c, 0.8);
      else if (lit && x < 9 && y < 9) c = mul(c, 1.14);
    }
    rgba.set([...c, 255], (y * 16 + x) * 4);
  }
  // brilho do ovo
  for (const [x, y] of [[5, 4], [5, 5]]) if (!px(x - dx, y - dy) || lum(px(x - dx, y - dy)) > 60) rgba.set([...mul([...rgba.subarray((y * 16 + x) * 4, (y * 16 + x) * 4 + 3)], 1.3), 255], (y * 16 + x) * 4);
  return { width: 16, height: 16, rgba };
}

fs.mkdirSync(out, { recursive: true });
const files = fs.readdirSync(src).filter((f) => f.endsWith('_spawn_egg.png')).sort();
const made = [];
for (const f of files) {
  const e = egg(readPng(path.join(src, f)));
  writePng(path.join(out, f), e);
  made.push(e);
}
console.log(files.length + ' ovos');
if (sheets) {
  const S = 6, COLS = 14, CELL = 16 * S + 6, PER = 70;
  for (let p = 0; p * PER < made.length; p++) {
    const part = made.slice(p * PER, (p + 1) * PER), W = COLS * CELL, H = Math.ceil(part.length / COLS) * CELL, rgba = Buffer.alloc(W * H * 4);
    for (let i = 0; i < W * H; i++) rgba.set([139, 139, 139, 255], i * 4);
    part.forEach((img, n) => {
      const ox = (n % COLS) * CELL + 3, oy = Math.floor(n / COLS) * CELL + 3;
      for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
        if (!img.rgba[(y * 16 + x) * 4 + 3]) continue;
        for (let a = 0; a < S; a++) for (let b = 0; b < S; b++) rgba.set([...img.rgba.subarray((y * 16 + x) * 4, (y * 16 + x) * 4 + 3), 255], ((oy + y * S + a) * W + ox + x * S + b) * 4);
      }
    });
    writePng(path.join(sheets, 'ovos' + (p + 1) + '.png'), { width: W, height: H, rgba });
  }
}
