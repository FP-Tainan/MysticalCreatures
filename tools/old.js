// Lê um modelo no formato antigo do jogo (1.12: ModelRenderer no construtor, nomes ofuscados ou não)
// e devolve o JSON de net.mysticalcreatures.client.JsonModels. Sem animações: o jogo usa o andar genérico.
const fs = require('fs');

function convertOld(file, opts = {}) {
  const code = fs.readFileSync(file, 'utf8').replace(/\(float\) ?\(([^()]*Math\.PI[^()]*)\)/g, (_, e) => String(+eval(e.replace(/(\d)F/g, '$1')).toFixed(6)) + 'F');
  const F = '(-?[\\d.]+(?:E-?\\d+)?)F?';
  const n = parseFloat;
  const parts = new Map(), order = [];
  const get = (k) => { if (!parts.has(k)) { parts.set(k, { name: k, pos: [0, 0, 0], rot: [0, 0, 0], cubes: [], uv: [0, 0], mirror: false }); order.push(k); } return parts.get(k); };
  let texW = 64, texH = 32, m;
  if ((m = code.match(/this\.(?:field_78090_t|textureWidth) = (\d+)/))) texW = +m[1];
  if ((m = code.match(/this\.(?:field_78089_u|textureHeight) = (\d+)/))) texH = +m[1];
  const start = code.search(/\n   public \w+\([^)]*\) \{/);
  const body = code.slice(start, code.indexOf('\n   }', start));
  for (const st of body.split(';')) {
    const s = st.replace(/\s+/g, ' ').trim();
    if ((m = s.match(/^this\.(\w+) = new ModelRenderer\(this(?:, (\d+), (\d+))?\)/))) { const p = get(m[1]); if (m[2]) p.uv = [+m[2], +m[3]]; continue; }
    if ((m = s.match(/^\(?this\.(\w+)\)?\.(?:func_78784_a|setTextureOffset)\((\d+), (\d+)\)(.*)$/))) { get(m[1]).uv = [+m[2], +m[3]]; if (!m[4]) continue; }
    if ((m = s.match(new RegExp(`^this\\.(\\w+)\\.(?:func_78793_a|setRotationPoint)\\(${F}, ${F}, ${F}\\)`)))) { get(m[1]).pos = [n(m[2]), n(m[3]), n(m[4])]; continue; }
    if ((m = s.match(/^this\.(\w+)\.(?:func_78792_a|addChild)\(this\.(\w+)\)/))) { get(m[2]).parent = m[1]; continue; }
    if ((m = s.match(new RegExp(`^this\\.setRotation(\\w*)\\(this\\.(\\w+), ${F}, ${F}, ${F}\\)`)))) { const k = m[1] === 'G' ? Math.PI / 180 : 1; get(m[2]).rot = [n(m[3]) * k, n(m[4]) * k, n(m[5]) * k]; continue; }
    if ((m = s.match(new RegExp(`^this\\.(\\w+)\\.(field_78795_f|field_78796_g|field_78808_h|rotateAngle[XYZ]) = ${F}`)))) { get(m[1]).rot[{ field_78795_f: 0, field_78796_g: 1, field_78808_h: 2, rotateAngleX: 0, rotateAngleY: 1, rotateAngleZ: 2 }[m[2]]] = n(m[3]); continue; }
    if ((m = s.match(/^this\.(\w+)\.(?:field_78809_i|mirror) = (true|false)/))) { get(m[1]).mirror = m[2] === 'true'; continue; }
    if ((m = s.match(/^\(?this\.(\w+)\)?\./))) {
      const p = get(m[1]);
      for (const b of s.matchAll(new RegExp(`\\.(?:func_78789_a|func_78790_a|func_178769_a|addBox)\\(${F}, ${F}, ${F}, ${F}, ${F}, ${F}(?:, ${F})?(?:, (true|false))?\\)`, 'g'))) {
        p.cubes.push({ uv: [...p.uv], from: [n(b[1]), n(b[2]), n(b[3])], size: [n(b[4]), n(b[5]), n(b[6])], inflate: b[7] ? n(b[7]) : 0, mirror: b[8] ? b[8] === 'true' : p.mirror });
      }
    }
  }
  const out = [], seen = new Set();
  const add = (k) => { if (seen.has(k)) return; const p = parts.get(k); if (p.parent && parts.has(p.parent)) add(p.parent); seen.add(k); const { mirror, uv, ...rest } = p; if (rest.parent && !parts.has(rest.parent)) delete rest.parent; out.push(rest); };
  order.forEach(add);
  if (opts.only) { const keep = new Set(opts.only); for (let i = out.length - 1; i >= 0; i--) if (!keep.has(out[i].name)) out.splice(i, 1); }
  if (opts.skip) { const re = opts.skip; for (let i = out.length - 1; i >= 0; i--) if (re.test(out[i].name)) out.splice(i, 1); }
  // quem era filho de uma peça retirada sai junto
  for (let changed = true; changed;) {
    changed = false;
    const names = new Set(out.map((p) => p.name));
    for (let i = out.length - 1; i >= 0; i--) if (out[i].parent && !names.has(out[i].parent)) { out.splice(i, 1); changed = true; }
  }
  if (!out.length) throw new Error('sem peças');
  // modelo desenhado de lado (o mod de origem girava na hora de desenhar): gira tudo em torno do eixo vertical
  if (opts.yaw) {
    for (const p of out) if (!p.parent) p.parent = 'root';
    out.unshift({ name: 'root', pos: [0, 0, 0], rot: [0, opts.yaw, 0], cubes: [] });
  }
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
  model.floor = +max[1].toFixed(1);
  return model;
}
module.exports = { convertOld };
