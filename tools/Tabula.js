// Converte um modelo do Tabula (.tbl) com as suas poses para o nosso JSON de models_entity.
//
//   node tools/Tabula.js <pasta> <base> <saída.json> <pose=arquivo> [<pose=arquivo> …]
//
// Cada .tbl é um zip com um model.json. A base vira as peças; de cada pose sobra só o que ela tem de diferente da base, em
// "poses": uma linha por pose, com "peça rx ry rz" (radianos) ou "peça rx ry rz px py pz" quando a peça também sai do lugar.
const fs = require('fs'), zlib = require('zlib'), path = require('path');

const [folder, base, target, ...wanted] = process.argv.slice(2);
if (!target) throw new Error('uso: node tools/Tabula.js <pasta> <base> <saída.json> <pose=arquivo> …');

/** O model.json de dentro do zip, achado pelo índice do fim do arquivo. */
function open(name) {
    const file = fs.readFileSync(path.join(folder, name + '.tbl'));
    let end = file.length - 22;
    while (file.readUInt32LE(end) !== 0x06054b50) end--;
    let at = file.readUInt32LE(end + 16);
    for (let i = file.readUInt16LE(end + 10); i > 0; i--) {
        const method = file.readUInt16LE(at + 10), size = file.readUInt32LE(at + 20), nameLength = file.readUInt16LE(at + 28), local = file.readUInt32LE(at + 42);
        if (file.toString('utf8', at + 46, at + 46 + nameLength) === 'model.json') {
            const from = local + 30 + file.readUInt16LE(local + 26) + file.readUInt16LE(local + 28), data = file.subarray(from, from + size);
            return JSON.parse((method === 0 ? data : zlib.inflateRawSync(data)).toString('utf8'));
        }
        at += 46 + nameLength + file.readUInt16LE(at + 30) + file.readUInt16LE(at + 32);
    }
    throw new Error(name + '.tbl sem model.json');
}
const round = v => { const r = Math.round(v * 1e4) / 1e4; return Object.is(r, -0) ? 0 : r; };
const radians = v => round(v * Math.PI / 180);
function pieces(model) {
    const out = new Map();
    const add = (cube, parent) => {
        // o segundo com o mesmo nome ganha um número
        if (out.has(cube.name)) { let i = 2; while (out.has(cube.name + '_' + i)) i++; cube.name += '_' + i; }
        out.set(cube.name, {cube, parent, pos: cube.position.map(round), rot: cube.rotation.map(radians)});
        for (const child of cube.children) add(child, cube.name);
    };
    const groups = list => { for (const group of list ?? []) { for (const cube of group.cubes) add(cube); groups(group.cubeGroups); } };
    for (const cube of model.cubes) add(cube);
    groups(model.cubeGroups);
    return out;
}

const main = open(base), parts = pieces(main), json = {texW: main.textureWidth, texH: main.textureHeight, scale: 1, parts: [], poses: {}};
for (const [name, {cube, parent, pos, rot}] of parts) {
    if (cube.scale.some(v => v !== 1)) console.error(`  ${base}: ${name} tem escala ${cube.scale}`);
    const size = cube.dimensions, thin = size.filter(v => v + (cube.mcScale ?? 0) * 2 === 0).length >= 2;
    json.parts.push({name, ...(parent ? {parent} : {}), pos, rot,
        cubes: thin || cube.hidden ? [] : [{uv: cube.txOffset, from: cube.offset.map(round), size, mirror: !!cube.txMirror, inflate: cube.mcScale ?? 0}]});
}
const odd = new Set();
for (const entry of wanted) {
    const [pose, file] = entry.split('=');
    const rows = [], other = pieces(open(file));
    for (const [name, {pos, rot}] of other) {
        const own = parts.get(name);
        if (!own) { odd.add(name); continue; }
        const turned = rot.some((v, i) => v !== own.rot[i]), moved = pos.some((v, i) => v !== own.pos[i]);
        if (turned || moved) rows.push([name, ...rot, ...(moved ? pos : [])].join(' '));
    }
    for (const name of parts.keys()) if (!other.has(name)) odd.add('-' + name + '@' + pose);
    json.poses[pose] = rows.join('; ');
}
if (odd.size) console.error('  peças que não casam: ' + [...odd].join(' '));
fs.writeFileSync(target, JSON.stringify(json) + '\n');
console.log(`${base}: ${json.parts.length} peças, ${json.parts.reduce((n, p) => n + p.cubes.length, 0)} caixas, textura ${json.texW}x${json.texH}, ${wanted.length} poses, ${(fs.statSync(target).size / 1024).toFixed(0)} KB`);
