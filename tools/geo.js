// Converte um modelo GeckoLib (.geo.json + .animation.json, coordenadas do Bedrock) para o JSON que
// net.mysticalcreatures.client.JsonModels lê, já nas coordenadas dos modelos do jogo.
const fs = require('fs');

const num = (v) => (typeof v === 'number' ? v : typeof v === 'string' && v.trim() !== '' && !isNaN(+v) ? +v : null);

// expressão Molang -> número no instante t (segundos); o que não der para avaliar vira 0
function molang(expr, t) {
  const n = num(expr);
  if (n !== null) return n;
  if (typeof expr !== 'string') return 0;
  const DEG = Math.PI / 180;
  const env = { sin: (x) => Math.sin(x * DEG), cos: (x) => Math.cos(x * DEG), abs: Math.abs, pow: Math.pow, sqrt: Math.sqrt, floor: Math.floor, ceil: Math.ceil,
    round: Math.round, min: Math.min, max: Math.max, exp: Math.exp, mod: (a, b) => a % b, clamp: (x, a, b) => Math.min(Math.max(x, a), b), lerp: (a, b, k) => a + (b - a) * k, pi: Math.PI };
  const js = expr.toLowerCase()
    .replace(/\b(query|q)\.(anim_time|life_time)\b/g, 't')
    .replace(/\bmath\.(\w+)/g, 'env.$1')
    .replace(/\b(query|q|variable|v|temp|context|c)\.\w+/g, '0');
  try { const v = Function('t', 'env', 'return (' + js + ');')(t, env); return Number.isFinite(v) ? v : 0; } catch { return 0; }
}

function convertGeo(geoFile, opts = {}) {
  const g = JSON.parse(fs.readFileSync(geoFile, 'utf8'))['minecraft:geometry'][0];
  const bones = new Map(g.bones.map((b) => [b.name, b]));
  const parts = [], done = new Set();
  const min = [1e9, 1e9, 1e9], max = [-1e9, -1e9, -1e9];
  const V = (a) => (a || [0, 0, 0]).map((x) => +x || 0);
  // rotação do Bedrock -> do jogo: o eixo X fica, Y e Z invertem (o modelo é virado 180 graus em torno de Z)
  const rad = (a) => V(a).map((d, k) => +((k === 0 ? d : -d) * Math.PI / 180).toFixed(5));
  const box = (c, p) => { const o = V(c.origin), s = V(c.size); return { from: [-(o[0] + s[0]) + p[0], p[1] - (o[1] + s[1]), o[2] - p[2]], size: s }; };
  function add(b) {
    if (done.has(b.name)) return;
    if (b.parent && bones.has(b.parent)) add(bones.get(b.parent));
    done.add(b.name);
    const p = V(b.pivot), parent = b.parent && bones.has(b.parent) ? V(bones.get(b.parent).pivot) : null;
    const part = { name: b.name, pos: parent ? [-p[0] + parent[0], parent[1] - p[1], p[2] - parent[2]] : [-p[0], 24 - p[1], p[2]], rot: rad(b.rotation), cubes: [] };
    if (parent) part.parent = b.parent;
    parts.push(part);
    (b.cubes || []).forEach((c, i) => {
      // UV por face não existe nos modelos do jogo: usa o canto da face norte como se fosse UV de caixa
      const uv = Array.isArray(c.uv) ? c.uv : (c.uv && c.uv.north && c.uv.north.uv) || [0, 0];
      const common = { uv: uv.map((x) => Math.round(x)), inflate: +(c.inflate ?? b.inflate ?? 0), mirror: !!(c.mirror ?? b.mirror) };
      const o = V(c.origin), s = V(c.size);
      for (let k = 0; k < 3; k++) { min[k] = Math.min(min[k], o[k]); max[k] = Math.max(max[k], o[k] + s[k]); }
      if (c.rotation && V(c.rotation).some((x) => x !== 0)) {
        const cp = V(c.pivot);
        parts.push({ name: `${b.name}__c${i}`, parent: b.name, pos: [-cp[0] + p[0], p[1] - cp[1], cp[2] - p[2]], rot: rad(c.rotation), cubes: [{ ...common, ...box(c, cp) }] });
      } else part.cubes.push({ ...common, ...box(c, p) });
    });
  }
  g.bones.forEach(add);
  const head = g.bones.map((b) => b.name).find((n) => /^head$/i.test(n));
  const out = { texW: g.description.texture_width, texH: g.description.texture_height, scale: opts.scale || 1, parts, anims: {} };
  if (head) out.head = head;
  // tamanho do modelo em blocos, para sugerir a caixa de colisão
  out.bbox = [0, 1, 2].map((k) => +(((max[k] - min[k]) / 16) * out.scale).toFixed(2));
  return out;
}

// canal de animação -> [[t, x, y, z, catmull(0|1)], ...]
function channel(value, length, map) {
  const vec = (v, t) => (Array.isArray(v) ? v : [v, v, v]).map((x) => molang(x, t));
  const isExpr = (v) => (Array.isArray(v) ? v : [v]).some((x) => num(x) === null);
  const frames = [];
  if (value && typeof value === 'object' && !Array.isArray(value)) {
    const keys = Object.keys(value).map((k) => [+k, value[k]]).filter(([t]) => Number.isFinite(t)).sort((a, b) => a[0] - b[0]);
    if (!keys.length && value.vector) return channel(value.vector, length, map);
    for (const [t, raw] of keys) {
      const v = raw && typeof raw === 'object' && !Array.isArray(raw) ? raw.post ?? raw.vector ?? raw.pre : raw;
      const smooth = raw && raw.lerp_mode === 'catmullrom' ? 1 : 0;
      frames.push([+t.toFixed(4), ...map(vec(v && v.vector ? v.vector : v, t)), smooth]);
    }
  } else if (isExpr(value)) {
    // expressão contínua: amostra a 20 quadros por segundo
    const end = length > 0 ? length : 2, steps = Math.max(2, Math.round(end * 20));
    for (let i = 0; i <= steps; i++) { const t = (end * i) / steps; frames.push([+t.toFixed(4), ...map(vec(value, t)), 0]); }
  } else frames.push([0, ...map(vec(value, 0)), 0]);
  return frames.map((f) => f.map((x) => +(+x).toFixed(4)));
}

/** roles: { papel: nome da animação no arquivo (sem o prefixo "animation.<modelo>.") } */
function convertAnims(animFile, model, roles) {
  const all = JSON.parse(fs.readFileSync(animFile, 'utf8')).animations || {};
  const byShort = {};
  for (const [name, a] of Object.entries(all)) byShort[name.split('.').pop()] = a;
  const partNames = new Set(model.parts.map((p) => p.name));
  for (const [role, short] of Object.entries(roles)) {
    const a = byShort[short];
    if (!a) continue;
    let length = +a.animation_length || 0;
    const bones = {};
    for (const [bone, ch] of Object.entries(a.bones || {})) {
      if (!partNames.has(bone)) continue;
      const o = {};
      if (ch.rotation !== undefined) o.rot = channel(ch.rotation, length, (v) => [v[0], -v[1], -v[2]]);
      if (ch.position !== undefined) o.pos = channel(ch.position, length, (v) => [-v[0], v[1], v[2]]);
      if (ch.scale !== undefined) o.scale = channel(ch.scale, length, (v) => v);
      for (const list of Object.values(o)) for (const f of list) length = Math.max(length, f[0]);
      bones[bone] = o;
    }
    model.anims[role] = { length: +(length || 1).toFixed(4), loop: a.loop === true || role === 'idle' || role === 'swim' || role === 'walk' || role === 'run' || role === 'fly', bones };
  }
}

module.exports = { convertGeo, convertAnims };
