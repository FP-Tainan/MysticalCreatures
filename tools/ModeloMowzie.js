// Converte um modelo em Java do Mowzie's Mobs (AdvancedModelRenderer, da LLibrary) para o nosso JSON de models_entity e
// traduz a pose dele para uma classe do cliente, que depois se acerta à mão. Só lê o texto do código decompilado.
//
//   node tools/ModeloMowzie.js <Modelo.java> <saída.json> <Classe>:<saída.java> <PREFIXO_DAS_ANIMAÇÕES>
//
// As sequências de quadros-chave (animator.*) saem do código e vão para o JSON, em "keys": uma linha de texto por
// sequência, com "anim NOME", "hold n" (setStaticKeyframe), "key n" (startKeyframe), "end", "back n" (resetKeyframe),
// "r peça x y z" (rotate) e "m peça x y z" (move). Na classe fica só a conta, com um keys("nome") no lugar delas.
// Na LLibrary a escala de uma peça não passa para as filhas; quem tem escala e filhas ganha uma peça <nome>_box só com as caixas.
const fs = require('fs');

const [source, target, classTarget, prefix] = process.argv.slice(2);
if (!prefix) throw new Error('uso: node tools/ModeloMowzie.js <Modelo.java> <saída.json> <Classe>:<saída.java> <PREFIXO>');
const text = fs.readFileSync(source, 'utf8').replace(/\r/g, '').replace(/\bthis\./g, '');
const className = /class\s+(\w+)/.exec(text)[1];

function close(s, open) {
    const pairs = {'(': ')', '{': '}', '[': ']'};
    let depth = 0;
    for (let i = open; i < s.length; i++) {
        if (s[i] in pairs) depth++;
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
const parts = new Map();
/** Conta com números, parênteses e campos de peças já criadas; null quando há outra coisa no meio. */
function number(s) {
    let clean = s.replace(/\(\s*(float|double|int)\s*\)/g, '').replace(/Math\.PI/g, '(' + Math.PI + ')')
        .replace(/\b(\w+)\.(rotateAngle|rotationPoint)([XYZ])\b/g, (all, name, what, axis) => parts.has(name) ? '(' + parts.get(name)[what === 'rotateAngle' ? 'rot' : 'pos']['XYZ'.indexOf(axis)] + ')' : all)
        .replace(/(\d|\.)[FfDd]\b/g, '$1').trim();
    if (!/^[-+*/().\deE\s]+$/.test(clean)) return null;
    let at = 0;
    const skip = () => { while (/\s/.test(clean[at] ?? '')) at++; };
    const factor = () => {
        skip();
        if (clean[at] === '-') { at++; return -factor(); }
        if (clean[at] === '+') { at++; return factor(); }
        if (clean[at] === '(') { at++; const v = sum(); skip(); at++; return v; }
        const m = /^\d*\.?\d*(?:[eE][-+]?\d+)?/.exec(clean.slice(at));
        if (!m[0]) throw new Error('número mal formado: ' + s);
        at += m[0].length;
        return Number(m[0]);
    };
    const product = () => { let v = factor(); for (skip(); '*/'.includes(clean[at] ?? ' '); skip()) v = clean[at++] === '*' ? v * factor() : v / factor(); return v; };
    const sum = () => { let v = product(); for (skip(); '+-'.includes(clean[at] ?? ' '); skip()) v = clean[at++] === '+' ? v + product() : v - product(); return v; };
    return sum();
}
const must = s => { const v = number(s); if (v === null) throw new Error('não é número: ' + s); return v; };
const round = v => { const r = Math.round(v * 1e5) / 1e5; return Object.is(r, -0) ? 0 : r; };

// ---------------------------------------------------------------- as peças

const constructors = [...text.matchAll(new RegExp('public\\s+' + className + '\\s*\\(', 'g'))].map(m => {
    const open = text.indexOf('{', close(text, text.indexOf('(', m.index)));
    return text.slice(open + 1, close(text, open));
});
let body = constructors.sort((a, b) => b.length - a.length)[0];
body = body.replace(/if \(eyesLayer\) \{[\s\S]*?\n      \}\n/, '');
let texW = 64, texH = 32;
const late = [];
for (const raw of body.split(';')) {
    const line = raw.replace(/\s+/g, ' ').trim();
    if (!line) continue;
    let m;
    if ((m = /^textureWidth = (.+)$/.exec(line))) texW = must(m[1]);
    else if ((m = /^textureHeight = (.+)$/.exec(line))) texH = must(m[1]);
    else if ((m = /^(?:AdvancedModelRenderer )?(\w+) = new (?:Advanced|Basic|Socket)Model\w*\((.+)\)$/.exec(line))) {
        const a = split(m[2]);
        parts.set(m[1], {name: m[1], uv: a.length >= 3 ? [must(a[1]), must(a[2])] : [0, 0], pos: [0, 0, 0], rot: [0, 0, 0], cubes: [], mirror: false});
    } else if ((m = /^(\w+)\.(?:setTextureOffset\((.+?)\)\.)?addBox\((.+)\)$/.exec(line))) {
        const p = parts.get(m[1]), a = split(m[3]);
        if (m[2]) p.uv = split(m[2]).map(must);
        const last = a.at(-1), flag = last === 'true' || last === 'false', n = a.filter(x => x !== 'true' && x !== 'false').map(must);
        const cube = {uv: [...p.uv], from: n.slice(0, 3).map(round), size: n.slice(3, 6).map(round), mirror: flag ? last === 'true' : p.mirror, inflate: n[6] ?? 0};
        if (n.length > 7 && (n[7] !== n[6] || n[8] !== n[6])) console.error('  caixa que cresce diferente em cada eixo: ' + line);
        if (cube.size.filter(v => v + cube.inflate * 2 === 0).length < 2) p.cubes.push(cube);
    } else if ((m = /^(\w+)\.setTextureOffset\((.+)\)$/.exec(line))) parts.get(m[1]).uv = split(m[2]).map(must);
    else if ((m = /^(\w+)\.setRotationPoint\((.+)\)$/.exec(line))) parts.get(m[1]).pos = split(m[2]).map(must);
    else if ((m = /^(\w+)\.mirror = (true|false)$/.exec(line))) parts.get(m[1]).mirror = m[2] === 'true';
    else if ((m = /^(\w+)\.addChild\((\w+)\)$/.exec(line))) parts.get(m[2]).parent = m[1];
    else if ((m = /^setRotat(?:e|ion)Angle\((\w+), (.+)\)$/.exec(line))) parts.get(m[1]).rot = split(m[2]).map(must);
    else if ((m = /^(\w+)\.(rotateAngle|rotationPoint)([XYZ])(--|\+\+| [-+]?= .+)$/.exec(line))) {
        const list = parts.get(m[1])[m[2] === 'rotateAngle' ? 'rot' : 'pos'], i = 'XYZ'.indexOf(m[3]);
        if (m[4] === '--') list[i]--;
        else if (m[4] === '++') list[i]++;
        else { const v = must(m[4].slice(m[4].indexOf('=') + 1)); list[i] = m[4][1] === '=' ? v : m[4][1] === '+' ? list[i] + v : list[i] - v; }
    } else if (/^updateDefaultPose\(\)$|\.setTextureSize\(|\.setDoubleSided\(|^super\(|^this\(/.test(line)) { /* nada a fazer */ }
    else late.push(line);
}
if (late.length) console.error('  no construtor, para ver à mão:\n    ' + late.join('\n    '));

// a escala que não passa para as filhas
const scaled = new Set([...text.matchAll(/\b(\w+)\.setScale[XYZ]?\(/g)].map(m => m[1]).filter(n => parts.has(n)));
for (const m of text.matchAll(/\b(\w+)\.(?:scaleChildren = true|setShouldScaleChildren\(true\))/g)) scaled.delete(m[1]);
const loose = new Set();
const sons = new Set([...parts.values()].map(p => p.parent).filter(Boolean));
const json = {texW, texH, scale: 1, parts: []};
const done = new Set();
const add = p => {
    if (done.has(p)) return;
    if (p.parent) add(parts.get(p.parent));
    done.add(p);
    const box = scaled.has(p.name) && sons.has(p.name) && p.cubes.length > 0;
    const row = {name: p.name, ...(p.parent ? {parent: p.parent} : {}), pos: p.pos.map(round), rot: p.rot.map(round), cubes: box ? [] : p.cubes};
    json.parts.push(row);
    if (box) {
        loose.add(p.name);
        json.parts.push({name: p.name + '_box', parent: p.name, pos: [0, 0, 0], rot: [0, 0, 0], cubes: p.cubes});
    }
};
for (const p of parts.values()) add(p);

// ---------------------------------------------------------------- a pose

const methods = [];
for (const m of text.matchAll(/\n   (?:public|protected|private) (?:static )?(\w+) (\w+)\s*\(/g)) {
    if (m[2] === 'renderToBuffer') continue;
    const end = close(text, text.indexOf('(', m.index)), open = text.indexOf('{', end);
    methods.push({head: text.slice(m.index + 1, open).replace(/\s+/g, ' ').trim(), code: text.slice(open + 1, close(text, open))});
}
json.keys = {};
const verbs = {setAnimation: 'anim', setStaticKeyframe: 'hold', startKeyframe: 'key', endKeyframe: 'end', resetKeyframe: 'back', rotate: 'r', move: 'm'};
const anims = s => s.replace(/\bEntity\w+\.([A-Z_]+?)(_ANIMATION)?\b/g, (_, n) => 'MowzAnim.' + prefix + '_' + n);
function sequences(code) {
    const out = [];
    let run = [], current = '';
    const flush = () => {
        if (!run.length) return;
        const name = (current || 'pose').toLowerCase();
        let id = name;
        for (let i = 2; id in json.keys; i++) id = name + '_' + i;
        json.keys[id] = run.join('; ');
        out.push(`            keys("${id}");`);
        run = [];
    };
    // cada chamada do animator numa linha só
    code = code.replace(/animator\s*\.\s*(\w+)\(([\s\S]*?)\);/g, (_, f, a) => `animator.${f}(${a.replace(/\s+/g, ' ')});`);
    for (const line of code.split('\n')) {
        const m = /^\s*animator\.(\w+)\((.*)\);\s*$/.exec(line);
        if (!m) { if (line.trim()) { flush(); out.push(line); } continue; }
        const a = split(m[2]);
        if (m[1] === 'setAnimation') {
            flush();
            current = /\.([A-Z_]+?)(?:_ANIMATION)?$/.exec(a[0])[1];
            run.push('anim ' + prefix + '_' + current);
        } else if (m[1] === 'rotate' || m[1] === 'move') {
            const n = a.slice(1).map(number);
            if (n.includes(null) || !parts.has(a[0])) { flush(); out.push(line.replace('animator.', 'keys.')); }
            else if (n.some(v => v !== 0)) run.push(verbs[m[1]] + ' ' + a[0] + ' ' + n.map(round).join(' '));
            // uma peça parada no quadro também conta: sem ela o quadro seguinte não a solta; mas zero é o mesmo que ausente
        } else if (a.some(v => number(v) === null)) { flush(); out.push(line.replace('animator.', 'keys.')); }
        else run.push((verbs[m[1]] + ' ' + a.map(must).join(' ')).trim());
    }
    flush();
    return out.join('\n');
}
const used = new Set();
function translate(code) {
    code = sequences(code);
    code = code.replace(/\b(\w+)\s*\.\s*rotateAngle([XYZ])\b/g, (_, n, a) => n + '.' + a.toLowerCase() + 'Rot')
        .replace(/\b(\w+)\s*\.\s*rotationPoint([XYZ])\b/g, (_, n, a) => n + '.' + a.toLowerCase())
        .replace(/\.defaultRotation([XYZ])\b/g, (_, a) => `.getInitialPose().${a.toLowerCase()}Rot()`)
        .replace(/\.defaultPosition([XYZ])\b/g, (_, a) => `.getInitialPose().${a.toLowerCase()}()`)
        .replace(/\.showModel\b/g, '.visible').replace(/\.setRotationPoint\(/g, '.setPos(')
        .replace(/\b(\w+)\.setScale\(/g, (_, n) => `scale(${loose.has(n) ? n + '_box' : n}, `)
        .replace(/\(float\) \(/g, '(float) (').replace(/\bentity\.getAnimation\(\)/g, 'look.anim').replace(/\bentity\.getAnimationTick\(\)/g, 'look.tick');
    code = anims(code);
    // a = (float)(a + conta) e a = a + conta, quando a conta não tem outra soma por fora
    code = code.replace(/^(\s*)([\w.]+) = (?:\(float\))?\(?\2 ([-+*]) (.+?)\)?;$/gm, (all, pad, field, op, rest) => {
        const wrapped = all.includes('(float)(' + field) || all.includes('= (' + field);
        let expr = rest, depth = 0;
        if (!wrapped && all.trimEnd().endsWith(');')) expr = rest + ')';
        for (let i = 0; i < expr.length; i++) {
            if (expr[i] === '(') depth++;
            else if (expr[i] === ')') depth--;
            else if (depth === 0 && i > 0 && /[-+]/.test(expr[i]) && expr[i - 1] === ' ' && expr[i + 1] === ' ') return all;
        }
        if (depth !== 0) return all;
        return `${pad}${field} ${op}= ${/^\d+\.\d+$/.test(expr) ? expr + 'F' : expr};`;
    });
    for (const n of [...parts.keys(), ...[...loose].map(n => n + '_box')]) if (new RegExp('\\b' + n + '\\b').test(code.replace(/"[^"]*"/g, ''))) used.add(n);
    return code;
}
const [name, file] = [classTarget.slice(0, classTarget.indexOf(':')), classTarget.slice(classTarget.indexOf(':') + 1)];
const code = methods.map(m => ({head: m.head, code: translate(m.code)}));
const rows = [];
for (const n of json.parts.map(p => p.name).filter(n => used.has(n))) {
    if (!rows.length || rows.at(-1).join(', ').length + n.length > 120) rows.push([]);
    rows.at(-1).push(n);
}
const indent = s => {
    let depth = 2;
    const out = [];
    for (const l of s.split('\n').map(l => l.trim()).filter(Boolean)) {
        if (/^[})]/.test(l)) depth--;
        out.push('    '.repeat(Math.max(depth, 0)) + l);
        if (/[{(]$/.test(l)) depth++;
    }
    return out.join('\n');
};
fs.writeFileSync(target, JSON.stringify(json) + '\n');
fs.writeFileSync(file, `package net.mysticalcreatures.client.mowz;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.entity.mowz.MowzLook;

/** A pose do ${className} do original, traduzida por tools/ModeloMowzie.js e acertada à mão. */
public final class ${name} extends MowzModel {
    private final ModelPart ${rows.map(r => r.join(', ')).join(',\n            ')};

    public ${name}(ModelPart root) {
        super(root, "${target.replace(/^.*\/|\.json$/g, '')}");
${[...used].length ? rows.flat().map(n => `        ${n} = part("${n}");`).join('\n') : ''}
    }

${code.map(m => '    // ' + m.head + '\n    {\n' + indent(m.code) + '\n    }').join('\n\n')}
}
`);
console.log(`${className}: ${json.parts.length} peças, ${json.parts.reduce((n, p) => n + p.cubes.length, 0)} caixas, textura ${texW}x${texH}, ${Object.keys(json.keys).length} sequências, soltas: ${[...loose].join(' ') || '-'}`);
