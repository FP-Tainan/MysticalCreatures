// Converte um modelo de entidade escrito em Java (LayerDefinition, dos mods que não usam GeckoLib) e as animações dele
// (AnimationDefinition) para o nosso JSON de models_entity. Só lê o texto do código decompilado; não executa nada dele.
//
//   node tools/ModeloJava.js <Modelo.java> <saída.json> [metodo=createBodyLayer] [head=<parte>] [escala=1] [papel=Arquivo.java:NOME ...]
//
// "papel=A.java:X+B.java:Y" junta duas animações no mesmo papel (a primeira ganha nos ossos repetidos).
const fs = require('fs');

const [source, target, ...options] = process.argv.slice(2);
if (!target) throw new Error('uso: node tools/ModeloJava.js <Modelo.java> <saída.json> [opções]');

/** Índice do parêntese (ou chave) que fecha o que abre em `open`. */
function close(text, open) {
    const pairs = {'(': ')', '{': '}', '[': ']'};
    let depth = 0, quoted = false;
    for (let i = open; i < text.length; i++) {
        const c = text[i];
        if (c === '"' && text[i - 1] !== '\\') quoted = !quoted;
        if (quoted) continue;
        if (c in pairs) depth++;
        else if (Object.values(pairs).includes(c) && --depth === 0) return i;
    }
    throw new Error('parêntese sem par perto de: ' + text.slice(open, open + 80));
}

/** Separa os argumentos de uma chamada pelas vírgulas de fora. */
function split(text) {
    const out = [];
    let depth = 0, from = 0, quoted = false;
    for (let i = 0; i < text.length; i++) {
        const c = text[i];
        if (c === '"' && text[i - 1] !== '\\') quoted = !quoted;
        if (quoted) continue;
        if ('({['.includes(c)) depth++;
        else if (')}]'.includes(c)) depth--;
        else if (c === ',' && depth === 0) {
            out.push(text.slice(from, i).trim());
            from = i + 1;
        }
    }
    const last = text.slice(from).trim();
    if (last) out.push(last);
    return out;
}

/** Conta só com números, + - * / e parênteses (o PI e as conversões de tipo saem antes). */
function number(text) {
    const clean = text.replace(/\(\s*(float|double|int)\s*\)/g, '').replace(/(java\.lang\.)?Math\.PI/g, String(Math.PI)).replace(/(\d)[FfDdL]\b/g, '$1').trim();
    if (!/^[-+*/().\deE\s]+$/.test(clean)) throw new Error('não é número: ' + text);
    let at = 0;
    const skip = () => { while (clean[at] === ' ' || clean[at] === '\n') at++; };
    const factor = () => {
        skip();
        if (clean[at] === '-') { at++; return -factor(); }
        if (clean[at] === '+') { at++; return factor(); }
        if (clean[at] === '(') { at++; const v = sum(); skip(); at++; return v; }
        const m = /^\d*\.?\d*(?:[eE][-+]?\d+)?/.exec(clean.slice(at));
        if (!m[0]) throw new Error('número mal formado: ' + text);
        at += m[0].length;
        return Number(m[0]);
    };
    const product = () => { let v = factor(); for (skip(); '*/'.includes(clean[at] || ' '); skip()) { const op = clean[at++]; const r = factor(); v = op === '*' ? v * r : v / r; } return v; };
    const sum = () => { let v = product(); for (skip(); '+-'.includes(clean[at] || ' '); skip()) { const op = clean[at++]; const r = product(); v = op === '+' ? v + r : v - r; } return v; };
    return sum();
}
const round = v => Number(v.toFixed(5));

/** As chamadas encadeadas ".nome(args)" de uma expressão, na ordem. */
function chain(text) {
    const calls = [];
    const pattern = /\.\s*(\w+)\s*\(/g;
    let match;
    while ((match = pattern.exec(text))) {
        const open = match.index + match[0].length - 1, end = close(text, open);
        calls.push({name: match[1], args: split(text.slice(open + 1, end))});
        pattern.lastIndex = end + 1;
    }
    return calls;
}

function deformation(text) {
    const m = /new\s+(?:\w+\.)*CubeDeformation\s*\(/.exec(text);
    if (!m) return /CubeDeformation\.NONE/.test(text) ? 0 : null;
    const open = m.index + m[0].length - 1;
    return number(split(text.slice(open + 1, close(text, open)))[0]);
}

function cubes(text) {
    const out = [];
    let uv = [0, 0], mirror = false;
    for (const call of chain(text)) {
        if (call.name === 'texOffs') uv = call.args.map(number);
        else if (call.name === 'mirror') mirror = call.args.length === 0 || call.args[0] === 'true';
        else if (call.name === 'addBox') {
            let args = call.args, at = uv;
            if (args[0].startsWith('"')) args = args.slice(1);
            const n = [];
            let inflate = 0, flipped = mirror;
            for (const arg of args) {
                const d = deformation(arg);
                if (d !== null) inflate = d;
                else if (arg === 'true' || arg === 'false') flipped = arg === 'true';
                else if (/Set|EnumSet/.test(arg)) throw new Error('caixa com faces escolhidas: ' + arg);
                else n.push(number(arg));
            }
            if (n.length === 8) at = n.splice(6, 2);
            if (n.length !== 6) throw new Error('caixa com ' + n.length + ' números: ' + call.args.join(', '));
            out.push({uv: [...at], inflate: round(inflate), mirror: flipped, from: n.slice(0, 3).map(round), size: n.slice(3).map(round)});
        }
    }
    return out;
}

function pose(text) {
    const m = /PartPose\.(\w+)\s*\(/.exec(text);
    if (!m) return {pos: [0, 0, 0], rot: [0, 0, 0]};
    const open = m.index + m[0].length - 1, n = split(text.slice(open + 1, close(text, open))).map(number);
    if (m[1] === 'offset') return {pos: n.map(round), rot: [0, 0, 0]};
    if (m[1] === 'rotation') return {pos: [0, 0, 0], rot: n.map(round)};
    if (m[1] === 'offsetAndRotation') return {pos: n.slice(0, 3).map(round), rot: n.slice(3, 6).map(round)};
    throw new Error('pose desconhecida: ' + m[1]);
}

function animation(ref) {
    const [file, name] = [ref.slice(0, ref.lastIndexOf(':')), ref.slice(ref.lastIndexOf(':') + 1)];
    const text = fs.readFileSync(file, 'utf8');
    const start = new RegExp('AnimationDefinition\\s+' + name + '\\s*=').exec(text);
    if (!start) throw new Error('animação ' + name + ' não está em ' + file);
    let end = start.index, depth = 0;
    for (; end < text.length; end++) {
        if (text[end] === '(' || text[end] === '{') depth++;
        else if (text[end] === ')' || text[end] === '}') depth--;
        else if (text[end] === ';' && depth === 0) break;
    }
    const result = {length: 0, loop: false, bones: {}};
    const keys = {ROTATION: 'rot', POSITION: 'pos', SCALE: 'scale'};
    for (const call of chain(text.slice(start.index + start[0].length, end))) {
        if (call.name === 'withLength') result.length = round(number(call.args[0]));
        else if (call.name === 'looping') result.loop = true;
        else if (call.name === 'addAnimation') {
            const bone = JSON.parse(call.args[0]), channel = call.args[1];
            const key = keys[/Targets\.(\w+)/.exec(channel)[1]];
            const frames = [];
            const pattern = /new\s+Keyframe\s*\(/g;
            let m;
            while ((m = pattern.exec(channel))) {
                const open = m.index + m[0].length - 1, args = split(channel.slice(open + 1, close(channel, open)));
                const vector = args[1].slice(args[1].indexOf('(') + 1, args[1].lastIndexOf(')'));
                frames.push([round(number(args[0])), ...split(vector).map(number).map(round), /CATMULLROM/.test(args[2]) ? 1 : 0]);
            }
            const channels = result.bones[bone] ??= {};
            // dois canais iguais no mesmo osso se somam no jogo; aqui ficaria só um
            if (channels[key]) throw new Error('canal repetido em ' + bone + ' de ' + name);
            channels[key] = frames;
        }
    }
    // a pose parada vem com duração zero, e o laço precisa de alguma
    if (result.length === 0) result.length = 1;
    return result;
}

const text = fs.readFileSync(source, 'utf8');
const roles = {};
let method = 'createBodyLayer', head = null, scale = 1;
for (const option of options) {
    const [key, value] = [option.slice(0, option.indexOf('=')), option.slice(option.indexOf('=') + 1)];
    if (key === 'metodo') method = value;
    else if (key === 'head') head = value;
    else if (key === 'escala') scale = Number(value);
    else roles[key] = value;
}
const at = new RegExp('LayerDefinition\\s+' + method + '\\s*\\(').exec(text);
if (!at) throw new Error('método ' + method + ' não encontrado');
const open = text.indexOf('{', at.index), body = text.slice(open, close(text, open) + 1);
const names = {}, parts = [];
const root = /PartDefinition\s+(\w+)\s*=\s*\w+\.getRoot\(\)/.exec(body);
if (root) names[root[1]] = null;
const pattern = /(?:PartDefinition\s+(\w+)\s*=\s*)?(\w+)\s*\.\s*addOrReplaceChild\s*\(/g;
let match;
while ((match = pattern.exec(body))) {
    const from = match.index + match[0].length - 1, end = close(body, from), args = split(body.slice(from + 1, end));
    const name = JSON.parse(args[0]);
    if (!(match[2] in names)) throw new Error('pai desconhecido: ' + match[2]);
    if (parts.some(p => p.name === name)) throw new Error('parte repetida: ' + name);
    parts.push({name, ...pose(args[2]), cubes: cubes(args[1]), ...(names[match[2]] ? {parent: names[match[2]]} : {})});
    if (match[1]) names[match[1]] = name;
    pattern.lastIndex = end;
}
const size = /LayerDefinition\.create\s*\(\s*\w+\s*,\s*(\d+)\s*,\s*(\d+)\s*\)/.exec(body);
const model = {texW: Number(size[1]), texH: Number(size[2]), scale, parts, anims: {}};
const known = new Set(parts.map(p => p.name)), missing = new Set();
for (const [role, refs] of Object.entries(roles)) {
    let merged = null;
    for (const ref of refs.split('+')) {
        const anim = animation(ref);
        // o jogo cai se a animação citar uma parte que o modelo não tem
        for (const bone of Object.keys(anim.bones)) if (!known.has(bone)) { missing.add(bone); delete anim.bones[bone]; }
        if (!merged) merged = anim;
        else {
            const length = Math.max(merged.length, anim.length);
            // a que se repete e é mais curta entra várias vezes dentro da comprida
            for (const part of [merged, anim]) {
                const times = part.loop ? Math.round(length / part.length) : 1;
                if (times > 1) for (const channels of Object.values(part.bones)) for (const channel of Object.keys(channels)) {
                    const once = channels[channel];
                    channels[channel] = Array.from({length: times}, (_, i) => once.map(([at, ...rest]) => [Math.round((at + i * part.length) * 1e4) / 1e4, ...rest])).flat()
                            .filter((frame, i, all) => !i || frame[0] > all[i - 1][0]);
                }
            }
            for (const [bone, channels] of Object.entries(anim.bones)) merged.bones[bone] ??= channels;
            merged.length = length;
        }
    }
    model.anims[role] = merged;
}
if (head) {
    if (!known.has(head)) throw new Error('sem a cabeça ' + head);
    model.head = head;
}
fs.writeFileSync(target, JSON.stringify(model, null, 2) + '\n');
console.log(target.split(/[\\/]/).pop() + ': ' + parts.length + ' partes, ' + parts.reduce((n, p) => n + p.cubes.length, 0) + ' caixas, animações ' + (Object.keys(model.anims).join(' ') || 'nenhuma')
        + (missing.size ? '; ossos fora do modelo: ' + [...missing].join(' ') : ''));
