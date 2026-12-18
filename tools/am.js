// Lê o construtor de um modelo do Alex's Mobs (Citadel: AdvancedModelBox) e devolve o JSON de
// net.mysticalcreatures.client.JsonModels. As coordenadas já são as dos modelos do jogo; as animações
// desses modelos são código, então o modelo sai sem animação e o jogo usa o andar genérico.
const fs = require('fs');

function convertCitadel(file, opts = {}) {
  const code = fs.readFileSync(file, 'utf8');
  const F = '(-?[\\d.]+(?:E-?\\d+)?)F?';
  const n = (s) => parseFloat(s);
  const parts = new Map();
  const get = (k) => { if (!parts.has(k)) parts.set(k, { name: k, pos: [0, 0, 0], rot: [0, 0, 0], cubes: [], mirror: false }); return parts.get(k); };
  let texW = 64, texH = 32, m;
  if ((m = code.match(/this\.texWidth = (\d+)/))) texW = +m[1];
  if ((m = code.match(/this\.texHeight = (\d+)/))) texH = +m[1];
  const ctor = code.slice(code.search(/\n   public \w+\([^)]*\) \{/));
  const body = ctor.slice(0, ctor.search(/\n   \}/));
  let order = [];
  for (const st of body.split(';')) {
    const s = st.replace(/\s+/g, ' ').trim();
    if ((m = s.match(/^this\.(\w+) = new AdvancedModelBox\(/))) { get(m[1]); order.push(m[1]); continue; }
    if ((m = s.match(new RegExp(`^this\\.(\\w+)\\.(?:setPos|setRotationPoint)\\(${F}, ${F}, ${F}\\)`)))) { get(m[1]).pos = [n(m[2]), n(m[3]), n(m[4])]; continue; }
    if ((m = s.match(/^this\.(\w+)\.addChild\(this\.(\w+)\)/))) { get(m[2]).parent = m[1]; continue; }
    if ((m = s.match(new RegExp(`^this\\.setRotationAngle\\(this\\.(\\w+), ${F}, ${F}, ${F}\\)`)))) { get(m[1]).rot = [n(m[2]), n(m[3]), n(m[4])]; continue; }
    if ((m = s.match(new RegExp(`^this\\.(\\w+)\\.rotateAngle([XYZ]) = ${F}`)))) { get(m[1]).rot['XYZ'.indexOf(m[2])] = n(m[3]); continue; }
    if ((m = s.match(/^this\.(\w+)\.mirror = (true|false)/))) { get(m[1]).mirror = m[2] === 'true'; continue; }
    if ((m = s.match(/^this\.(\w+)\.setTextureOffset\((\d+), (\d+)\)(.*)$/))) {
      const p = get(m[1]);
      for (const b of m[4].matchAll(new RegExp(`\\.addBox\\(${F}, ${F}, ${F}, ${F}, ${F}, ${F}(?:, ${F})?(?:, (true|false))?\\)`, 'g'))) {
        p.cubes.push({ uv: [+m[2], +m[3]], from: [n(b[1]), n(b[2]), n(b[3])], size: [n(b[4]), n(b[5]), n(b[6])], inflate: b[7] ? n(b[7]) : 0, mirror: b[8] ? b[8] === 'true' : p.mirror });
      }
    }
  }
  // pais antes dos filhos
  const out = [], seen = new Set();
  const add = (k) => { if (seen.has(k) || !parts.has(k)) return; const p = parts.get(k); if (p.parent) add(p.parent); seen.add(k); const { mirror, ...rest } = p; if (rest.parent && !parts.has(rest.parent)) delete rest.parent; out.push(rest); };
  order.forEach(add);
  // tamanho aproximado: posições absolutas sem contar rotações
  const abs = new Map(), min = [1e9, 1e9, 1e9], max = [-1e9, -1e9, -1e9];
  for (const p of out) {
    const base = p.parent ? abs.get(p.parent) : [0, 0, 0];
    const a = [0, 1, 2].map((k) => base[k] + p.pos[k]);
    abs.set(p.name, a);
    for (const c of p.cubes) for (let k = 0; k < 3; k++) { min[k] = Math.min(min[k], a[k] + c.from[k]); max[k] = Math.max(max[k], a[k] + c.from[k] + c.size[k]); }
  }
  const scale = opts.scale || 1;
  const model = { texW, texH, scale, parts: out, anims: {} };
  const head = out.map((p) => p.name).find((x) => /^head$/i.test(x));
  if (head) model.head = head;
  model.bbox = [0, 1, 2].map((k) => +(((max[k] - min[k]) / 16) * scale).toFixed(2));
  model.cubes = out.reduce((t, p) => t + p.cubes.length, 0);
  return model;
}
module.exports = { convertCitadel };
