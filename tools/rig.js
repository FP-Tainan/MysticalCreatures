// Modelos "planos" trazem bico, pés e barbatanas como peças soltas, vizinhas da cabeça, da perna e da cauda.
// No mod de origem o código girava todas juntas; aqui elas viram filhas da peça que comanda, para girar com ela.
const HEAD_BITS = /beak|bill|nose|snout|mouth|jaw|ear|crest|quiff|eye|horn|tongue|teeth|tooth|comb|wattle|goatie|lip|fang|whisker|mane|hair|chin/i;
const LIMB = /leg|arm|foot|feet|paw|thigh|flipper|knee|ankle|claw|toe|finger|hoof/i;
const near = (a, b, e = 0.01) => Math.abs(a - b) <= e;
const samePivot = (a, b) => near(a.pos[0], b.pos[0]) && near(a.pos[1], b.pos[1]) && near(a.pos[2], b.pos[2]);

// pendura child em parent, mantendo a pose de descanso; só quando a rotação do pai é nula ou só em X
function attach(child, parent) {
  const [rx, ry, rz] = parent.rot;
  if (!near(ry, 0, 1e-4) || !near(rz, 0, 1e-4)) return false;
  if (!near(rx, 0, 1e-4) && (!near(child.rot[1], 0, 1e-4) || !near(child.rot[2], 0, 1e-4))) return false;
  const d = [0, 1, 2].map((i) => child.pos[i] - parent.pos[i]);
  const c = Math.cos(-rx), s = Math.sin(-rx);
  child.pos = [d[0], d[1] * c - d[2] * s, d[1] * s + d[2] * c].map((v) => +v.toFixed(4));
  child.rot = [+(child.rot[0] - rx).toFixed(6), child.rot[1], child.rot[2]];
  child.parent = parent.name;
  return true;
}

function rig(model) {
  const snapshot = model.parts.map((p) => ({ name: p.name, pos: [...p.pos], rot: [...p.rot] }));
  const rest = (name) => snapshot.find((p) => p.name === name);
  let moved = 0;
  const hang = (child, parent) => {
    if (child === parent || child.parent) return;
    // usa a pose original do pai (ele pode já ter sido pendurado em outro)
    const p = rest(parent.name), saved = { pos: child.pos, rot: child.rot };
    if (attach(child, { name: parent.name, pos: p.pos, rot: p.rot })) moved++; else Object.assign(child, saved);
  };
  // cabeça
  // só mexe em peças soltas na raiz; o que já tem pai fica como está
  const head = model.parts.find((p) => !p.parent && /^head$/i.test(p.name));
  if (head) {
    for (const p of model.parts) {
      if (p === head || p.parent || /neck|body|chest|torso/i.test(p.name)) continue;
      if (HEAD_BITS.test(p.name) && !LIMB.test(p.name) && !/tail/i.test(p.name) || samePivot(rest(p.name), rest(head.name))) hang(p, head);
    }
  }
  // pernas: junta as peças de cada perna (mesmo lado, perto em z) sob a mais alta
  const limbs = model.parts.filter((p) => !p.parent && LIMB.test(p.name) && !/wing|tail/i.test(p.name));
  const clusters = [];
  for (const p of limbs) {
    const r = rest(p.name);
    const cl = clusters.find((c) => Math.abs(c.x - r.pos[0]) < 1.2 && Math.abs(c.z - r.pos[2]) < 3.5);
    if (cl) cl.parts.push(p); else clusters.push({ x: r.pos[0], z: r.pos[2], parts: [p] });
  }
  for (const cl of clusters) {
    if (cl.parts.length < 2) continue;
    const top = cl.parts.reduce((a, b) => (rest(b.name).pos[1] < rest(a.name).pos[1] ? b : a));
    for (const p of cl.parts) hang(p, top);
  }
  // cauda e barbatanas da cauda
  const tails = model.parts.filter((p) => !p.parent && /tail/i.test(p.name));
  if (tails.length > 1) {
    const root = tails.find((p) => /^tail(root|base|1)?$/i.test(p.name)) || tails[0];
    for (const p of tails) hang(p, root);
  }
  // pais antes dos filhos
  const out = [], seen = new Set();
  const add = (p) => { if (seen.has(p.name)) return; if (p.parent) add(model.parts.find((x) => x.name === p.parent)); seen.add(p.name); out.push(p); };
  model.parts.forEach(add);
  model.parts = out;
  return moved;
}
module.exports = { rig };
