// Pendura peças de um modelo "plano" (todas na raiz) numa peça-mãe, mantendo a pose de descanso,
// qualquer que seja a rotação da mãe. Rotação das peças do jogo: R = Rz * Ry * Rx.
const mul = (a, b) => a.map((r, i) => [0, 1, 2].map((j) => r[0] * b[0][j] + r[1] * b[1][j] + r[2] * b[2][j]));
const tr = (a) => [0, 1, 2].map((i) => [0, 1, 2].map((j) => a[j][i]));
const app = (a, v) => a.map((r) => r[0] * v[0] + r[1] * v[1] + r[2] * v[2]);
function matrix([x, y, z]) {
  const cx = Math.cos(x), sx = Math.sin(x), cy = Math.cos(y), sy = Math.sin(y), cz = Math.cos(z), sz = Math.sin(z);
  return [[cz * cy, cz * sy * sx - sz * cx, cz * sy * cx + sz * sx], [sz * cy, sz * sy * sx + cz * cx, sz * sy * cx - cz * sx], [-sy, cy * sx, cy * cx]];
}
const euler = (m) => [Math.atan2(m[2][1], m[2][2]), Math.asin(Math.max(-1, Math.min(1, -m[2][0]))), Math.atan2(m[1][0], m[0][0])];

// map: { filha: mãe }. O modelo precisa estar plano (sem pais) ao chegar aqui.
function hang(model, map) {
  const by = new Map(model.parts.map((p) => [p.name, p]));
  for (const p of model.parts) if (p.parent) throw new Error('hang: modelo já tem hierarquia (' + p.name + ')');
  const abs = new Map(model.parts.map((p) => [p.name, { m: matrix(p.rot), pos: [...p.pos] }]));
  for (const [child, parent] of Object.entries(map)) {
    const c = by.get(child), a = abs.get(parent);
    if (!c || !a) throw new Error('hang: peça não existe: ' + child + ' <- ' + parent);
    const inv = tr(a.m), own = abs.get(child);
    c.pos = app(inv, [0, 1, 2].map((k) => own.pos[k] - a.pos[k])).map((v) => +v.toFixed(4));
    c.rot = euler(mul(inv, own.m)).map((v) => +v.toFixed(6));
    c.parent = parent;
  }
  // mãe sempre antes da filha
  const out = [], seen = new Set();
  const add = (p) => { if (seen.has(p.name)) return; if (p.parent) add(by.get(p.parent)); seen.add(p.name); out.push(p); };
  model.parts.forEach(add);
  model.parts = out;
  return model;
}
module.exports = { hang };
