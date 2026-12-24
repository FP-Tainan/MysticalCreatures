// Tira do modelo Java de uma criatura do Mowzie's Mobs as fórmulas de andar (as funções "...Anim(blend, limbSwing, limbSwingAmount, speed)",
// que somam ondas a cada osso por cima das animações do GeckoLib) e as guarda no JSON do modelo, em "gaits":
//   node tools/PassosMowzie.js <Modelo.java> <models_entity/modelo.json>
// Cada linha vira números: gaits.<andar>.speed, e em gaits.<andar>.bones.<osso>.<eixo> a constante e depois, para cada meia passada (1, 2, 3...),
// o quanto entra do cosseno e do seno dela (uma onda elevada a potência quebrada fica a menos de dois milésimos). Eixos: x, y, z giram (radianos, já no sentido do jogo) e py desloca. O conversor do modelo apaga "gaits": rode de novo depois dele.
const fs = require('fs');
const [javaFile, jsonFile] = process.argv.slice(2);
const code = fs.readFileSync(javaFile, 'utf8');
const model = JSON.parse(fs.readFileSync(jsonFile, 'utf8'));
const sign = {addRotX: ['x', -1], addRotY: ['y', -1], addRotZ: ['z', 1], addPosY: ['py', -1], addPosX: ['px', 1], addPosZ: ['pz', 1]};
const plain = text => text.replace(/\((float|double)\)/g, '').replace(/(\d)F\b/g, '$1');
const round = v => Math.abs(v) < 1e-6 ? 0 : +v.toFixed(5);
model.gaits = {};
// as ondas que o original eleva a uma potência, sempre positivas
const poweredWave = (x, speed, offset, power) => Math.pow((Math.cos(x * speed + offset) + 1) / 2, power);
for (const [, verb, form, body] of code.matchAll(/void (\w+)Anim(\w*)\((?:float|double) blend, float limbSwing, float limbSwingAmount, float speed\) \{([\s\S]*?)\n   \}/g)) {
    const name = verb + form;
    const consts = {};
    let speed = 1;
    for (const [, id, value] of body.matchAll(/float (global\w+) = ([\d.]+)F;/g)) consts[id] = +value;
    for (const [, id, value] of body.matchAll(/double (\w+) = ([^;]+);/g)) consts[id] = new Function('return ' + plain(value))();
    const change = body.match(/speed = \(float\)\(speed \* ([\d.]+)\);/) ?? body.match(/speed \*= ([\d.]+)F;/);
    if (change) speed = +change[1];
    // a variável nem sempre tem o nome do osso; e quando a perna direita aponta para o osso da esquerda (um deslize do original), vale a direita
    const named = {};
    for (const [, id, bone] of body.matchAll(/MowzieGeoBone (\w+) = this\.getMowzieBone\("(\w+)"\)/g)) named[id] = id.startsWith('right') ? bone.replace(/L(_day)$/, 'R$1') : bone;
    const bones = {};
    let lines = 0;
    for (const statement of body.split(';')) {
        const found = statement.match(/(\w+)\.(add(?:Rot|Pos)[XYZ])\(([\s\S]*)\)\s*$/);
        if (!found) continue;
        const [, id, call, expression] = found, bone = named[id] ?? id, [axis, way] = sign[call];
        const names = Object.keys(consts);
        const waves = new Function('poweredWave', 'limbSwing', 'speed', 'blend', 'limbSwingAmount', ...names, 'return ' + plain(expression).trim().replaceAll('this.poweredWave', 'poweredWave')), wave = (...args) => waves(poweredWave, ...args);
        const at = angle => wave(angle * 2, 1, 1, 1, ...names.map(id => consts[id]));
        // toda fórmula dá uma volta inteira em duas passadas, então uma soma curta de ondas a refaz sem erro
        const STEPS = 64, terms = [0];
        for (let i = 0; i < STEPS; i++) terms[0] += at(i / STEPS * 2 * Math.PI) / STEPS;
        for (let wave = 1; wave <= 12; wave++) {
            let cos = 0, sin = 0;
            for (let i = 0; i < STEPS; i++) {
                const angle = i / STEPS * 2 * Math.PI;
                cos += at(angle) * Math.cos(wave * angle) * 2 / STEPS;
                sin += at(angle) * Math.sin(wave * angle) * 2 / STEPS;
            }
            terms.push(cos, sin);
        }
        for (const probe of [0.7, 2.9, 4.4]) {
            let sum = terms[0];
            for (let wave = 1; wave <= 12; wave++) sum += terms[wave * 2 - 1] * Math.cos(wave * probe) + terms[wave * 2] * Math.sin(wave * probe);
            if (!(Math.abs(at(probe) - sum) <= (/poweredWave/.test(expression) ? 2e-3 : 1e-6))) throw new Error('onda estranha: ' + statement);
        }
        const sum = (bones[bone] ??= {})[axis] ??= [];
        terms.forEach((value, i) => sum[i] = (sum[i] ?? 0) + way * value);
        lines++;
    }
    for (const axes of Object.values(bones)) for (const axis in axes) {
        const terms = axes[axis].map(round);
        while (terms.length > 1 && !terms.at(-1) && !terms.at(-2)) terms.splice(-2);
        axes[axis] = terms;
    }
    model.gaits[name] = {speed, bones};
    console.log(name, lines, 'linhas,', Object.keys(bones).length, 'ossos');
}
// o arquivo segue com uma parte por linha
const text = fs.readFileSync(jsonFile, 'utf8').replace(/,?\n? *"gaits": .*\n/, '\n').trimEnd();
fs.writeFileSync(jsonFile, text.replace(/\}$/, '').trimEnd() + ',\n  "gaits": ' + JSON.stringify(model.gaits) + '\n}\n');
JSON.parse(fs.readFileSync(jsonFile, 'utf8'));
