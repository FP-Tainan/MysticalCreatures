// Lê um modelo declarado em código no formato do jogo (LayerDefinition / TexturedModelData, com nomes
// ofuscados ou não) e devolve o JSON de net.mysticalcreatures.client.JsonModels. Sem animações: o jogo usa o andar genérico.
const fs = require('fs');

const ADD = /(?:(\w+) = )?(\w+)\.(?:m_171599_|method_32117|addOrReplaceChild|addChild)\(/g;
const ROT_ONLY = new Set(['m_171430_', 'method_32092', 'rotation']);
const nums = (s) => (s.match(/-?\d+(?:\.\d+)?(?:E-?\d+)?(?=F|\b)/g) || []).map(parseFloat);

function balanced(text, open) {
  let depth = 0;
  for (let i = open; i < text.length; i++) {
    if (text[i] === '(') depth++;
    else if (text[i] === ')' && --depth === 0) return i;
  }
  throw new Error('parênteses');
}

// separa os argumentos de primeiro nível
function topArgs(s) {
  const out = []; let depth = 0, cur = '', str = false;
  for (const ch of s) {
    if (ch === '"') str = !str;
    if (!str && ch === '(') depth++;
    if (!str && ch === ')') depth--;
    if (!str && ch === ',' && depth === 0) { out.push(cur.trim()); cur = ''; } else cur += ch;
  }
  if (cur.trim()) out.push(cur.trim());
  return out;
}

function convertLayer(file, opts = {}) {
  let code = fs.readFileSync(file, 'utf8');
  // constantes escritas como conta: (float) (Math.PI / 6), (float) -Math.PI ...
  code = code.replace(/\(float\) ?\(([^()]*Math\.PI[^()]*)\)/g, (_, e) => String(+eval(e.replace(/(\d)F/g, "$1")).toFixed(6)) + "F")
    .replace(/\(float\) ?(-?)Math\.PI/g, (_, sign) => sign + "3.141593F");
  if (opts.method) {
    const at = code.indexOf(' ' + opts.method + '(');
    if (at < 0) throw new Error('método ' + opts.method);
    code = code.slice(at, code.indexOf('\n   }', at));
  }
  const varPart = new Map(), parts = [], used = new Set();
  let texW = 64, texH = 32, m;
  if ((m = code.match(/(?:m_171565_|method_32110|LayerDefinition\.create|TexturedModelData\.of)\(\w+, (\d+), (\d+)\)/))) { texW = +m[1]; texH = +m[2]; }
  ADD.lastIndex = 0;
  while ((m = ADD.exec(code))) {
    const open = ADD.lastIndex - 1, close = balanced(code, open);
    const args = topArgs(code.slice(open + 1, close));
    if (args.length < 3 || !/^"/.test(args[0])) continue;
    let name = args[0].replace(/"/g, '');
    const parent = varPart.get(m[2]);
    if (used.has(name)) name = (parent || 'root') + '_' + name;
    let k = 2; const base = name;
    while (used.has(name)) name = base + '_' + k++;
    used.add(name);
    if (m[1]) varPart.set(m[1], name);
    const part = { name, pos: [0, 0, 0], rot: [0, 0, 0], cubes: [] };
    if (parent) part.parent = parent;
    // peças
    let uv = [0, 0], mirror = false;
    for (const c of args[1].matchAll(/\.(\w+)\(((?:[^()]|\([^()]*\))*)\)/g)) {
      const a = topArgs(c[2]), n = nums(c[2].replace(/"[^"]*"/g, ''));
      if (a.length === 2 && n.length === 2) uv = [n[0], n[1]];
      else if (a.length === 0) { if (!/^(m_171558_|method_32108|create)$/.test(c[1])) mirror = true; }
      else if (a.length === 1 && /^(true|false)$/.test(a[0])) mirror = a[0] === 'true';
      else if (n.length >= 6) {
        const box = { uv: [...uv], from: n.slice(0, 3), size: n.slice(3, 6), inflate: n.length === 7 ? n[6] : 0, mirror };
        if (/\btrue\b/.test(c[2])) box.mirror = true;
        part.cubes.push(box);
      }
    }
    // posição e rotação
    const pose = args[2].match(/\.(\w+)\(([^()]*)\)/);
    if (pose) {
      const n = nums(pose[2]);
      if (n.length === 6) { part.pos = n.slice(0, 3); part.rot = n.slice(3); }
      else if (n.length === 3) { if (ROT_ONLY.has(pose[1])) part.rot = n; else part.pos = n; }
    }
    parts.push(part);
  }
  if (!parts.length) throw new Error('sem peças');
  const abs = new Map(), min = [1e9, 1e9, 1e9], max = [-1e9, -1e9, -1e9];
  for (const p of parts) {
    const b = p.parent ? abs.get(p.parent) : [0, 0, 0];
    const a = [0, 1, 2].map((i) => b[i] + p.pos[i]);
    abs.set(p.name, a);
    for (const c of p.cubes) for (let i = 0; i < 3; i++) { min[i] = Math.min(min[i], a[i] + c.from[i]); max[i] = Math.max(max[i], a[i] + c.from[i] + c.size[i]); }
  }
  const scale = opts.scale || 1;
  const model = { texW, texH, scale, parts, anims: {} };
  const head = parts.map((p) => p.name).find((x) => /^head$/i.test(x));
  if (head) model.head = head;
  model.bbox = [0, 1, 2].map((i) => +(((max[i] - min[i]) / 16) * scale).toFixed(2));
  model.cubes = parts.reduce((t, p) => t + p.cubes.length, 0);
  // os pés ficam em y=24 no espaço do modelo; guarda o ponto mais baixo para conferência
  model.floor = +max[1].toFixed(1);
  return model;
}
module.exports = { convertLayer };
