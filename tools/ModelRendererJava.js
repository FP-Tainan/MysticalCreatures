// Converte um modelo de entidade do Minecraft antigo (ModelRenderer, dos mods de 1.12 para trás) para o nosso JSON de
// models_entity e, se pedido, traduz a animação dele (setRotationAngles) para uma classe Java do cliente, que depois se
// acerta à mão. Só lê o texto do código decompilado; não executa nada dele.
//
//   node tools/ModelRendererJava.js <Modelo.java> <saída.json> [classe=<Nome>:<saída.java>] [pacote=<pacote>] [head=<parte>] [escala=1]
//
// O que ele entende do construtor: new ModelRenderer(this, u, v), setTextureOffset, setTextureSize, addBox, setRotationPoint,
// addChild, mirror, rotateAngleX/Y/Z, rotationPointX/Y/Z, isHidden, setRotation e setRotationG (graus). Como no jogo antigo, o
// espelho e a textura valem para as caixas que vêm depois da linha, não antes.
const fs = require('fs');

const [source, target, ...options] = process.argv.slice(2);
if (!target) throw new Error('uso: node tools/ModelRendererJava.js <Modelo.java> <saída.json> [opções]');
const option = Object.fromEntries(options.map(o => [o.slice(0, o.indexOf('=')), o.slice(o.indexOf('=') + 1)]));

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
    let depth = 0, from = 0;
    for (let i = 0; i < text.length; i++) {
        if ('({['.includes(text[i])) depth++;
        else if (')}]'.includes(text[i])) depth--;
        else if (text[i] === ',' && depth === 0) {
            out.push(text.slice(from, i).trim());
            from = i + 1;
        }
    }
    const last = text.slice(from).trim();
    if (last) out.push(last);
    return out;
}

/** Conta só com números, + - * / e parênteses (o PI, o radianF e as conversões de tipo saem antes). */
function number(text) {
    const clean = text.replace(/\(\s*(float|double|int)\s*\)/g, '').replace(/(java\.lang\.)?Math\.PI/g, String(Math.PI))
        .replace(/\bradianF\b/g, String(180 / Math.PI)).replace(/(\d|\.)[FfDdL]\b/g, '$1').trim();
    if (!/^[-+*/().\deE\s]+$/.test(clean)) throw new Error('não é número: ' + text);
    let at = 0;
    const skip = () => { while (/\s/.test(clean[at] ?? '')) at++; };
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
    const product = () => {
        let v = factor();
        for (skip(); clean[at] === '*' || clean[at] === '/'; skip()) v = clean[at++] === '*' ? v * factor() : v / factor();
        return v;
    };
    const sum = () => {
        let v = product();
        for (skip(); clean[at] === '+' || clean[at] === '-'; skip()) v = clean[at++] === '+' ? v + product() : v - product();
        return v;
    };
    return sum();
}

const text = fs.readFileSync(source, 'utf8').replace(/\r/g, '').replace(/\/\*[\s\S]*?\*\//g, '').replace(/(^|\s)\/\/.*$/gm, '');
const className = /class\s+(\w+)/.exec(text)[1];
const start = new RegExp('public\\s+' + className + '\\s*\\(').exec(text);
if (!start) throw new Error('construtor não encontrado: ' + className);
const open = text.indexOf('{', close(text, text.indexOf('(', start.index)));
// as peças criadas na própria declaração do campo entram antes do construtor
const body = [...text.matchAll(/ModelRenderer (\w+) = (new ModelRenderer\([^;]+\));/g)].filter(m => m.index < start.index).map(m => `${m[1]} = ${m[2]};`).join('\n')
    + text.slice(open + 1, close(text, open));

const field = name => name.replace(/^this\./, '').replace(/^[A-Z]+(?=[A-Z][a-z]|\d|$)|^[A-Z]/, m => m.toLowerCase());
const round = v => { const r = Math.round(v * 1e6) / 1e6; return Object.is(r, -0) ? 0 : r; };
const parts = new Map();
let texW = 64, texH = 32;
const RAD = Math.PI / 180;

function part(name) {
    const p = parts.get(field(name));
    if (!p) throw new Error('parte desconhecida: ' + name);
    return p;
}

for (const raw of body.split(';')) {
    const line = raw.replace(/\s+/g, ' ').trim();
    if (!line) continue;
    let m;
    if ((m = /^(?:this\.)?textureWidth = (.+)$/.exec(line))) texW = number(m[1]);
    else if ((m = /^(?:this\.)?textureHeight = (.+)$/.exec(line))) texH = number(m[1]);
    else if ((m = /^(?:this\.|ModelRenderer )?(\w+) = \(?new ModelRenderer\((.+)\)\)?$/.exec(line))) {
        const args = split(m[2]);
        const uv = args.length >= 3 ? [number(args[1]), number(args[2])] : [0, 0];
        parts.set(field(m[1]), {name: field(m[1]), uv, pos: [0, 0, 0], rot: [0, 0, 0], cubes: [], mirror: false});
    } else if ((m = /^(?:this\.)?(\w+)\.addBox\((.+)\)$/.exec(line))) {
        const p = part(m[1]), a = split(m[2]);
        const last = a[a.length - 1];
        const mirror = last === 'true' ? true : last === 'false' ? false : p.mirror;
        const inflate = a.length >= 7 && last !== 'true' && last !== 'false' ? number(a[6]) : 0;
        p.cubes.push({uv: [...p.uv], from: a.slice(0, 3).map(number), size: a.slice(3, 6).map(number), mirror, inflate});
    } else if ((m = /^(?:this\.)?(\w+)\.setTextureOffset\((.+)\)(?:\.addBox\((.+)\))?$/.exec(line))) {
        const p = part(m[1]);
        p.uv = split(m[2]).map(number);
        if (m[3]) {
            const a = split(m[3]);
            p.cubes.push({uv: [...p.uv], from: a.slice(0, 3).map(number), size: a.slice(3, 6).map(number), mirror: p.mirror, inflate: a.length >= 7 ? number(a[6]) : 0});
        }
    } else if ((m = /^(?:this\.)?(\w+)\.setRotationPoint\((.+)\)$/.exec(line))) part(m[1]).pos = split(m[2]).map(number);
    else if ((m = /^(?:this\.)?(\w+)\.setTextureSize\((.+)\)$/.exec(line))) {
        const [w, h] = split(m[2]).map(number);
        if (w !== texW || h !== texH) throw new Error('textura de outro tamanho em ' + m[1]);
    } else if ((m = /^(?:this\.)?(\w+)\.mirror = (true|false)$/.exec(line))) part(m[1]).mirror = m[2] === 'true';
    else if ((m = /^(?:this\.)?(\w+)\.isHidden = (true|false)$/.exec(line))) { /* a animação decide o que aparece */ }
    else if ((m = /^(?:this\.)?(\w+)\.addChild\((?:this\.)?(\w+)\)$/.exec(line))) part(m[2]).parent = field(m[1]);
    else if ((m = /^(?:this\.)?(\w+)\.rotateAngle([XYZ]) = (.+)$/.exec(line))) part(m[1]).rot['XYZ'.indexOf(m[2])] = number(m[3]);
    else if ((m = /^(?:this\.)?(\w+)\.rotationPoint([XYZ]) = (.+)$/.exec(line))) part(m[1]).pos['XYZ'.indexOf(m[2])] = number(m[3]);
    else if ((m = /^(?:this\.)?(setRotation|setRotationG|setRotateAngle|setRotationAngle)\((?:this\.)?(.+)\)$/.exec(line))) {
        const a = split(m[2]);
        part(a[0]).rot = a.slice(1, 4).map(number).map(v => m[1] === 'setRotationG' ? v * RAD : v);
    } else console.error('linha ignorada: ' + line.slice(0, 160));
}

// os pais antes dos filhos, senão na ordem do original
const ordered = [];
const add = p => {
    if (ordered.includes(p)) return;
    if (p.parent) add(part(p.parent));
    ordered.push(p);
};
for (const p of parts.values()) add(p);
const json = {texW, texH, scale: Number(option.escala ?? 1)};
if (option.head) json.head = option.head;
json.parts = ordered.map(p => ({
    name: p.name, ...(p.parent ? {parent: p.parent} : {}), pos: p.pos.map(round), rot: p.rot.map(round),
    cubes: p.cubes.map(c => ({uv: c.uv, from: c.from.map(round), size: c.size.map(round), mirror: c.mirror, inflate: c.inflate})),
}));
json.anims = {};
fs.writeFileSync(target, JSON.stringify(json) + '\n');
console.log(`${className}: ${ordered.length} partes, ${ordered.reduce((n, p) => n + p.cubes.length, 0)} caixas, textura ${texW}x${texH}`);

// ---------------------------------------------------------------- a animação

if (option.classe) {
    const [name, file] = [option.classe.slice(0, option.classe.indexOf(':')), option.classe.slice(option.classe.indexOf(':') + 1)];
    const at = text.search(/public void (setRotationAngles|func_78087_a)\s*\(/);
    let code = '';
    if (at >= 0) {
        const from = text.indexOf('{', close(text, text.indexOf('(', at)));
        code = text.slice(from + 1, close(text, from));
    }
    const names = {f: 'walk', f1: 'speed', f2: 'age', f3: 'yaw', f4: 'pitch', f5: 'unit'};
    code = code.replace(/^\s*(float )?radianF = .*;\n/gm, '').replace(/\bMathHelper\.(sin|cos)\b/g, 'Mth.$1')
        .replace(/\/ \(float\) ?\(180\.0 \/ Math\.PI\)/g, '* RAD').replace(/\/ (?:this\.)?radianF\b/g, '* RAD')
        .replace(/\bthis\./g, '').replace(/\s*\.\s*rotateAngle([XYZ])\b/g, (_, a) => '.' + a.toLowerCase() + 'Rot')
        .replace(/\.\s*rotationPoint([XYZ])\b/g, (_, a) => '.' + a.toLowerCase())
        .replace(/\.isHidden = true\b/g, '.visible = false').replace(/\.isHidden = false\b/g, '.visible = true')
        .replace(/\bf[1-5]?\b/g, m => names[m]);
    const used = new Set();
    for (const original of [...parts.keys()].flatMap(n => [n, n[0].toUpperCase() + n.slice(1)])) {
        // o nome no original pode começar com maiúscula; aqui os campos começam com minúscula
        code = code.replace(new RegExp('\\b' + original + '\\b(?=\\.(?:xRot|yRot|zRot|x|y|z|visible)\\b)', 'g'), () => { used.add(field(original)); return field(original); });
    }
    for (const m of code.matchAll(/\b([A-Z]\w*)\.(?:xRot|yRot|zRot|x|y|z|visible)\b/g)) {
        code = code.replaceAll(new RegExp('\\b' + m[1] + '\\b(?=\\.)', 'g'), field(m[1]));
        used.add(field(m[1]));
    }
    // uma expressão partida em duas linhas volta a ser uma
    code = code.replace(/([\w)])\n\s*\./g, '$1.');
    // a chave que fecha no fim da linha vai para a linha dela
    const lines = [];
    for (const l of code.split('\n')) {
        let line = l.replace(/^\t+/, '').trimEnd(), closers = 0;
        while (/ \}$/.test(line)) { line = line.slice(0, -2).trimEnd(); closers++; }
        if (line) lines.push(line);
        for (let i = 0; i < closers; i++) lines.push('}');
    }
    // cópias seguidas do mesmo ângulo viram uma linha só (a.xRot = b.xRot = head.xRot)
    for (let i = 0; i < lines.length; i++) {
        const copy = /^((?:\w+\.\w+ = )+)(\w+\.(\w+));$/.exec(lines[i]);
        if (!copy) continue;
        let targets = copy[1];
        while (i + 1 < lines.length && targets.length < 110) {
            const next = /^((?:\w+\.\w+ = )+)(\w+\.\w+);$/.exec(lines[i + 1]);
            if (!next || next[2] !== copy[2]) break;
            targets += next[1];
            lines.splice(i + 1, 1);
        }
        lines[i] = targets + copy[2] + ';';
    }
    let depth = 2;
    const out = [];
    for (const line of lines) {
        if (line.startsWith('}')) depth--;
        out.push('    '.repeat(depth) + line);
        if (line.endsWith('{') || /^(case .*|default):$/.test(line)) depth++;
    }
    const fields = [...used].map(n => n);
    const rows = [];
    for (let i = 0; i < fields.length; i += 10) rows.push(fields.slice(i, i + 10).join(', '));
    const java = `package ${option.pacote ?? 'net.mysticalcreatures.client.moc'};

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.mysticalcreatures.client.CodedModel;
import net.mysticalcreatures.client.CreatureRenderState;

/** A pose do ${className} do original, traduzida por tools/ModelRendererJava.js e acertada à mão. */
public final class ${name} extends CodedModel {
    private final ModelPart ${rows.join(',\n            ')};

    public ${name}(ModelPart root) {
        super(root);
${fields.map(n => `        this.${n} = this.part("${n}");`).join('\n')}
    }

    @Override
    protected void pose(CreatureRenderState state, float walk, float speed, float age, float yaw, float pitch) {
${out.join('\n')}
    }
}
`;
    fs.writeFileSync(file, java);
    console.log('  animação: ' + out.length + ' linhas em ' + file);
}
