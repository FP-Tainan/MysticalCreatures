// Converte um modelo em Java da biblioteca Citadel (o Ice and Fire, o Alex's Mobs) para o nosso JSON de models_entity e traduz a
// pose dele para uma classe do cliente. Põe o texto no jeito da LLibrary, que é a avó da Citadel, e passa para o ModeloMowzie.js.
//
//   node tools/ModeloCitadel.js <Modelo.java> <saída.json> <Classe>:<saída.java> <PREFIXO_DAS_ANIMAÇÕES> [pacote do cliente] [--dai]
//
// Além dos quadros-chave, tira do código as poses de "progresso" (progressRotation e parentes): cada trecho vira uma linha em
// "poses" no JSON ("peça rx ry rz" ou "peça rx ry rz px py pz", a rotação e o lugar de quando o progresso está cheio) e, na
// classe, um lean("nome", progresso, cheio). Com --dai, o progressRotationPrev do modelo soma sobre a pose de descanso sem
// descontá-la (é assim nos dois mods; a opção existe só para deixar claro no comando).
const fs = require('fs'), os = require('os'), path = require('path');
const {execFileSync} = require('child_process');

const args = process.argv.slice(2).filter(a => a !== '--dai');
const [source, target, classTarget, prefix, side = 'ice'] = args;
if (!prefix) throw new Error('uso: node tools/ModeloCitadel.js <Modelo.java> <saída.json> <Classe>:<saída.java> <PREFIXO> [pacote]');
let grown;
let text = fs.readFileSync(source, 'utf8').replace(/\r/g, '').replace(/\bthis\./g, '');

function close(s, open) {
    let depth = 0;
    for (let i = open; i < s.length; i++) {
        if ('({['.includes(s[i])) depth++;
        else if (')}]'.includes(s[i]) && --depth === 0) return i;
    }
    throw new Error('sem par: ' + s.slice(open, open + 60));
}
function split(s) {
    const out = [];
    let depth = 0, from = 0;
    for (let i = 0; i < s.length; i++) {
        if ('({['.includes(s[i])) depth++;
        else if (')}]'.includes(s[i])) depth--;
        else if (s[i] === ',' && depth === 0) { out.push(s.slice(from, i).trim()); from = i + 1; }
    }
    if (s.slice(from).trim()) out.push(s.slice(from).trim());
    return out;
}
/** Troca cada chamada de {@code name(…);} pelo que {@code change} devolver. */
function calls(s, name, change) {
    const seek = new RegExp('(?<![\\w.])' + name.replace(/\./g, '\\s*\\.\\s*') + '\\s*\\(', 'g');
    let out = '', from = 0, m;
    while ((m = seek.exec(s))) {
        const open = m.index + m[0].length - 1, end = close(s, open);
        out += s.slice(from, m.index) + change(split(s.slice(open + 1, end).replace(/\s+/g, ' ')));
        from = seek.lastIndex = end + 1;
    }
    return out + s.slice(from);
}
/** Tira o método inteiro. */
function drop(s, name) {
    const m = new RegExp('\\n   (?:@Override\\s+)?(?:public|protected|private) [^;{}()=]*\\b' + name + '\\s*\\(').exec(s);
    if (!m) return s;
    const open = s.indexOf('{', close(s, s.indexOf('(', m.index)));
    return drop(s.slice(0, m.index) + s.slice(close(s, open) + 1), name);
}

for (const name of ['renderStatue', 'getAllParts', 'parts', 'm_6195_', 'm_7695_', 'getMemeModel']) text = drop(text, name);
text = text.replace(/\btexWidth\b/g, 'textureWidth').replace(/\btexHeight\b/g, 'textureHeight')
    .replace(/\bm_14031_\b/g, 'sin').replace(/\bm_14089_\b/g, 'cos').replace(/\bm_14036_\b/g, 'clamp').replace(/\bm_14179_\b/g, 'lerp').replace(/\bm_14154_\b/g, 'abs')
    .replace(/\bf_102610_\b/g, 'look.baby')
    .replace(/\.setPos\(/g, '.setRotationPoint(').replace(/\bAdvancedModelBox\b/g, 'AdvancedModelRenderer');
// um método só de chamadas do animator (a pose das asas do anfíptero) entra no lugar de quem o chama
for (const m of [...text.matchAll(/\n   private void (\w+)\(\) \{/g)]) {
    const from = text.indexOf(m[0]), open = from + m[0].length - 1, end = close(text, open), body = text.slice(open + 1, end).trim();
    if (!/animator/.test(body)) continue;
    text = text.slice(0, from) + text.slice(end + 1);
    text = text.replace(new RegExp('\\b' + m[1] + '\\(\\);', 'g'), () => body);
}
// o Alex's Mobs: os ângulos vêm em graus pelo Maths.rad, e o tamanho extra das caixas vem no construtor (a base é a de zero)
text = calls(text, 'Maths.rad', a => /^[-+.\d]+F?$/.test(a[0]) ? `(${Number(a[0].replace('F', '')) * Math.PI / 180}F)` : `((float) Math.PI / 180.0F * (${a[0]}))`);
text = text.replace(/(\n   public \w+\()float (\w+)\) \{/, (all, head, name, at) => {
    const open = at + all.length - 1, end = close(text, open), body = text.slice(open, end + 1);
    grown = [body, body.replace(new RegExp('\\b' + name + '\\b', 'g'), '0.0F')];
    return head + ') {';
});
if (grown) text = text.replace(grown[0], () => grown[1]);
const axes = ['X', 'Y', 'Z'];
// a ajuda dos myrmex: o ângulo em graus, somado ao descanso (rotate) ou contado a partir do zero (rotateFrom)
text = text.replace(/\bModelUtils\.rotateFrom\(animator, /g, 'rotateMinus(animator, ').replace(/\bModelUtils\.rotate\(animator, /g, 'rotate(animator, ').replace(/\bvoid m_6973_\(/, 'void setupAnim(');
text = calls(text, 'rotate', a => a[0] === 'animator' ? `animator.rotate(${a[1]}, ${a.slice(2).map(v => `(${v}) * Math.PI / 180.0F`).join(', ')})` : `rotate(${a.join(', ')})`);
// a rotação absoluta: o quadro soma o que falta da pose de descanso até ela
text = calls(text, 'rotateMinus', a => `animator.rotate(${a[1]}, ${a.slice(2).map((v, i) => `(${v}) * Math.PI / 180.0F - ${a[1]}.rotateAngle${axes[i]}`).join(', ')})`);
// if (animator.setAnimation(X.ANIMATION_Y)) { … } vira a chamada solta, com o nome no jeito da LLibrary
for (let m; (m = /if \(animator\.setAnimation\((\w+)\.ANIMATION_(\w+)\)\) \{/.exec(text));) {
    const open = m.index + m[0].length - 1, end = close(text, open);
    text = text.slice(0, m.index) + `animator.setAnimation(${m[1]}.${m[2]}_ANIMATION);` + text.slice(open + 1, end) + text.slice(end + 1);
}
text = text.replace(/\b(Entity\w+)\.ANIMATION_(\w+)/g, '$1.$2_ANIMATION').replace(/new AdvancedModelRenderer\[\]\s*\{/g, '{').replace(/\bAdvancedModelRenderer\[\]/g, 'ModelPart[]')
    .replace(/\b\w+\.m_20096_\(\)/g, 'look.onGround').replace(/\b\w+\.m_20069_\(\)/g, 'look.inWater');

// ---------------------------------------------------------------- as poses de progresso

const kinds = {
    progressRotation: [3, false, 20], progressPosition: [3, false, 20], progressRotationPrev: [3, true, 20], progressPositionPrev: [3, true, 20],
    progressRotationInterp: [3, false, null], progressPositionInterp: [3, true, null]
};
const rows = [], marks = [];
for (const [name, [, , full]] of Object.entries(kinds)) {
    text = calls(text, name, a => {
        const id = rows.length;
        rows.push({name, part: a[0], progress: a[1], to: a.slice(2, 5), full: a[5] ?? full + '.0F'});
        return `@lean${id}@`;
    });
}
// as linhas seguidas do mesmo progresso formam uma pose só; o laço vai de método em método
const groups = [];
text = text.replace(/(?:@lean\d+@;\s*)+/g, run => {
    const ids = [...run.matchAll(/@lean(\d+)@/g)].map(m => Number(m[1]));
    let out = '';
    for (const id of ids) {
        const row = rows[id], last = out && groups.at(-1);
        if (last && last.progress === row.progress && last.full === row.full) last.rows.push(row);
        else {
            groups.push({progress: row.progress, full: row.full, rows: [row]});
            out += `lean("@pose${groups.length - 1}@", ${row.progress}, ${row.full});\n      `;
        }
    }
    return out + '\n';
});

const temp = path.join(os.tmpdir(), 'citadel_' + process.pid + '.java');
fs.writeFileSync(temp, text);
try {
    process.stdout.write(execFileSync('node', [path.join(__dirname, 'ModeloMowzie.js'), temp, target, classTarget, prefix], {encoding: 'utf8', stdio: ['ignore', 'pipe', 'inherit']}));
} finally {
    fs.unlinkSync(temp);
}

const json = JSON.parse(fs.readFileSync(target, 'utf8')), parts = new Map(json.parts.map(p => [p.name, p]));
const value = s => {
    const clean = s.replace(/Math\.toRadians\(([-+\d.]+)\)/g, (_, v) => String(Number(v) * Math.PI / 180)).replace(/\(\s*(float|double)\s*\)/g, '').replace(/Math\.PI/g, String(Math.PI)).replace(/(\d|\.)[FfDd]\b/g, '$1');
    if (!/^[-+*/().\deE\s]+$/.test(clean)) return null;
    return Function('return (' + clean + ')')();
};
const round = v => { const r = Math.round(v * 1e5) / 1e5; return Object.is(r, -0) ? 0 : r; };
const file = classTarget.slice(classTarget.indexOf(':') + 1);
let code = fs.readFileSync(file, 'utf8');
json.poses = {};
groups.forEach((group, index) => {
    const pose = new Map(), odd = [];
    for (const row of group.rows) {
        const part = parts.get(row.part), to = row.to.map(value);
        if (!part || to.includes(null)) { odd.push(row); continue; }
        const [, prev] = kinds[row.name], place = row.name.includes('Position');
        const own = place ? part.pos : part.rot, sum = pose.get(row.part) ?? {rot: [0, 0, 0], pos: [0, 0, 0]};
        to.forEach((v, i) => sum[place ? 'pos' : 'rot'][i] += prev ? v : v - own[i]);
        pose.set(row.part, sum);
    }
    const base = /(\w+?)Progress/.exec(group.progress)?.[1] ?? (/^\w+$/.test(group.progress) ? group.progress : 'pose');
    let id = base;
    for (let i = 2; id in json.poses; i++) id = base + '_' + i;
    const still = v => Math.abs(v) < 1e-4;
    json.poses[id] = [...pose].filter(([, s]) => ![...s.rot, ...s.pos].every(still)).map(([name, s]) => {
        const part = parts.get(name), moved = !s.pos.every(still);
        return [name, ...s.rot.map((v, i) => round(part.rot[i] + v)), ...(moved ? s.pos.map((v, i) => round(part.pos[i] + v)) : [])].join(' ');
    }).join('; ');
    code = code.replace(`@pose${index}@`, id);
    if (odd.length) console.error('  para ver à mão, pose ' + id + ': ' + odd.map(r => `${r.name}(${r.part}, ${r.progress}, ${r.to.join(', ')})`).join('; '));
});
if (!Object.keys(json.poses).length) delete json.poses;
fs.writeFileSync(target, JSON.stringify(json) + '\n');
code = code.replace('package net.mysticalcreatures.client.mowz;', `package net.mysticalcreatures.client.${side};`)
    .replace('import net.mysticalcreatures.client.CreatureRenderState;\n', '').replace('import net.mysticalcreatures.entity.mowz.MowzLook;\n', '')
    .replace('extends MowzModel', 'extends CitadelModel').replace('tools/ModeloMowzie.js', 'tools/ModeloCitadel.js');
fs.writeFileSync(file, code);
console.log('  poses: ' + (Object.entries(json.poses ?? {}).map(([k, v]) => k + '(' + (v ? v.split(';').length : 0) + ')').join(' ') || '-'));
