// Gera o Mystical Creatures a partir dos mods de origem: modelos (JSON lido por JsonModels), texturas, sons, ovos,
// drops, traduções, GeneratedKinds.java e GeneratedModels.java.
// ATENÇÃO: desde a fatia 1 do porte (docs/PORTE.md) os dados das criaturas ficam em Kinds.java e as tabelas de saque
// saem de tools/ConverteSaque.java, mantidos à mão com os números dos mods originais. Rodar este script de novo
// apagaria as tabelas convertidas e criaria um GeneratedKinds.java com números estimados pelo tamanho do modelo.
// Ele fica como registro de como os modelos, as texturas e os sons foram convertidos.
// Uso (na raiz do projeto): node tools/port.js [pasta dos mods extraídos]
const fs = require('fs'), path = require('path');
const { convertGeo, convertAnims } = require('./geo.js');
const { readPng, writePng } = require('./png.js');
const proj = path.resolve(__dirname, '..');
const MOBS = process.argv[2] || 'C:/Users/Tainan/Downloads/Base Extras/Mobs';
const JAVA = path.join(proj, 'src/main/java/net/mysticalcreatures');
const ASSETS = path.join(proj, 'src/main/resources/assets/mysticalcreatures');
const DATA = path.join(proj, 'src/main/resources/data/mysticalcreatures');
const NS = 'mysticalcreatures';

const missing = [];
const mkdir = (d) => fs.mkdirSync(d, { recursive: true });
const cp = (from, to) => { if (fs.existsSync(from)) { mkdir(path.dirname(to)); fs.copyFileSync(from, to); } else missing.push(from); };
const json = (file, obj) => { mkdir(path.dirname(file)); fs.writeFileSync(file, JSON.stringify(obj, null, 2) + '\n'); };
const clamp = (x, a, b) => Math.min(Math.max(x, a), b);

// tudo o que é gerado sai antes, para não sobrar resto de uma criatura retirada
for (const d of ['models_entity', 'textures/entity', 'textures/item', 'items', 'models/item', 'sounds', 'lang']) fs.rmSync(path.join(ASSETS, d), { recursive: true, force: true });
fs.rmSync(DATA, { recursive: true, force: true });

const kinds = [], layers = [], renderers = [], sounds = {}, soundEvents = [], pt = {}, en = {};
const taken = new Set();

// ovo de invocação: formato de ovo na cor mais comum da textura, com pintas na segunda cor
const EGG_ROWS = [[1, 6, 9], [2, 5, 10], [3, 4, 11], [4, 4, 11], [5, 3, 12], [6, 3, 12], [7, 2, 13], [8, 2, 13], [9, 2, 13], [10, 2, 13], [11, 3, 12], [12, 3, 12], [13, 4, 11], [14, 6, 9]];
const SPOTS = [[6, 3], [9, 5], [5, 7], [10, 8], [7, 9], [4, 10], [8, 11], [11, 11], [6, 12], [8, 6]];
function egg(textureFile, out) {
  let colors = [[120, 120, 120], [60, 60, 60]];
  if (fs.existsSync(textureFile)) {
    let img; try { img = readPng(textureFile); } catch (e) { img = { rgba: [] }; console.log('  ovo sem cor (' + e.message.split(':')[0] + '): ' + path.basename(textureFile)); }
    const buckets = new Map();
    for (let i = 0; i < img.rgba.length; i += 4) {
      if (img.rgba[i + 3] < 200) continue;
      const k = (img.rgba[i] >> 5) + ',' + (img.rgba[i + 1] >> 5) + ',' + (img.rgba[i + 2] >> 5);
      const b = buckets.get(k) || { n: 0, sum: [0, 0, 0] };
      b.n++; for (let c = 0; c < 3; c++) b.sum[c] += img.rgba[i + c];
      buckets.set(k, b);
    }
    const sorted = [...buckets.values()].sort((a, b) => b.n - a.n).map((b) => b.sum.map((v) => Math.round(v / b.n)));
    if (sorted.length) {
      const dist = (a, b) => Math.abs(a[0] - b[0]) + Math.abs(a[1] - b[1]) + Math.abs(a[2] - b[2]);
      colors = [sorted[0], sorted.find((c) => dist(c, sorted[0]) > 90) || sorted[0].map((v) => Math.round(v * 0.55))];
    }
  }
  const mask = Array.from({ length: 16 }, () => new Array(16).fill(false));
  for (const [y, a, b] of EGG_ROWS) for (let x = a; x <= b; x++) mask[y][x] = true;
  const inside = (x, y) => x >= 0 && y >= 0 && x < 16 && y < 16 && mask[y][x];
  const mul = (c, f) => c.map((v) => clamp(Math.round(v * f), 0, 255));
  const rgba = Buffer.alloc(16 * 16 * 4);
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    if (!mask[y][x]) continue;
    const edge = !inside(x + 1, y) || !inside(x - 1, y) || !inside(x, y + 1) || !inside(x, y - 1);
    let c = SPOTS.some(([sx, sy]) => (sx === x || sx + 1 === x) && sy === y) ? colors[1] : colors[0];
    if (edge) c = mul(colors[0], 0.42);
    else if (!inside(x + 2, y) || !inside(x, y + 2)) c = mul(c, 0.8);
    else if ((!inside(x - 2, y) || !inside(x, y - 2)) && x < 9 && y < 9) c = mul(c, 1.15);
    rgba.set([...c, 255], (y * 16 + x) * 4);
  }
  writePng(out, { width: 16, height: 16, rgba });
}

function writeLoot(id, drops) {
  const pools = drops.split(',').filter(Boolean).map((d) => {
    const m = d.match(/^(\w+):(\d+)-(\d+)(?:%(\d+))?$/);
    const modifier = [{ type: 'minecraft:set_count', count: { type: 'minecraft:uniform', max: +m[3], min: +m[2] } },
      { type: 'minecraft:enchanted_count_increase', count: { type: 'minecraft:uniform', max: 1.0, min: 0.0 }, enchantment: 'minecraft:looting' }];
    return { entries: [{ type: 'minecraft:item', modifier, name: 'minecraft:' + m[1] }], rolls: 1, ...(m[4] ? { condition: { type: 'minecraft:random_chance', chance: +m[4] / 100 } } : {}) };
  });
  json(path.join(DATA, 'loot_table/entities', id + '.json'), { type: 'minecraft:entity', pools, random_sequence: NS + ':entities/' + id });
}

// papéis de animação e os nomes que cada mod costuma dar a eles (o primeiro que existir vale)
const ROLES = { idle: ['idle', 'idle1', 'ghost_idle', 'neutral'], walk: ['walk', 'walking', 'move', 'ghost_move'], run: ['run', 'running', 'sprint', 'chase'], attack: ['attack', 'attack1', 'melee', 'bite', 'bonk'], swim: ['swim'], fly: ['fly', 'flying'], sleep: ['sleep'] };

/**
 * src: { prefix, geo, anim, tex, sounds } = prefixo dos modelos e pastas do mod de origem.
 * linha: id | modelo | texturas (a,b) | temperamento h/n/p | BIOMAS | peso,mín,máx | nome pt | nome en | escala | marcas | sons | drops
 * marcas: fire (imune a fogo), sun (queima no sol); sons: ambient=a+b;hurt=c;death=d; drops: item:mín-máx[%chance]
 */
function batch(src, table) {
  for (const line of table.trim().split('\n')) {
    const [id, geo, texs, temper, biome, spawn, ptName, enName, scale, flags, snd, drops] = line.split('|');
    if (taken.has(id)) { console.log('  já existe, pulei: ' + id); continue; }
    taken.add(id);
    const P = src.prefix, name = P + '_' + geo + (scale && +scale !== 1 ? '_' + String(scale).replace('.', '') : '');
    const model = convertGeo(path.join(src.geo, geo + '.geo.json'), { scale: +scale || 1 });
    delete model.cubes;
    if (model.floor !== undefined && model.floor < 22) for (const p of model.parts) if (!p.parent) p.pos[1] += 24 - model.floor;
    delete model.floor;
    const animFile = path.join(src.anim, (src.animFile || geo) + '.animation.json');
    if (fs.existsSync(animFile)) {
      const names = new Set(Object.keys(JSON.parse(fs.readFileSync(animFile, 'utf8')).animations || {}).map((n) => n.split('.').pop()));
      for (const [role, options] of Object.entries({ ...ROLES, ...(src.roles || {}) })) {
        const found = options.map((o) => [...names].find((n) => n.toLowerCase() === o)).find(Boolean);
        if (found) convertAnims(animFile, model, { [role]: found });
      }
    }
    const [bx, by, bz] = model.bbox; delete model.bbox;
    json(path.join(ASSETS, 'models_entity', name + '.json'), model);
    const glowing = [];
    const variants = texs.split(',').map((spec, i, all) => {
      const [t, glow] = spec.split('~'), v = all.length > 1 ? `${id}_${i + 1}` : id;
      cp(path.join(src.tex, t + '.png'), path.join(ASSETS, 'textures/entity', v + '.png'));
      if (glow) { cp(path.join(src.tex, glow + '.png'), path.join(ASSETS, 'textures/entity', v + '_glow.png')); glowing.push(v); }
      return v;
    });
    egg(path.join(src.tex, texs.split(',')[0].split('~')[0] + '.png'), path.join(ASSETS, 'textures/item', id + '_spawn_egg.png'));
    json(path.join(ASSETS, 'items', id + '_spawn_egg.json'), { model: { type: 'minecraft:model', model: `${NS}:item/${id}_spawn_egg` } });
    json(path.join(ASSETS, 'models/item', id + '_spawn_egg.json'), { parent: 'minecraft:item/generated', textures: { layer0: `${NS}:item/${id}_spawn_egg` } });
    // caixa de colisão e força saem do tamanho do modelo
    const w = +clamp(Math.min(Math.max(bx, bz), Math.max(Math.min(bx, bz), Math.max(bx, bz) * 0.4)), 0.4, 4).toFixed(1), h = +clamp(by, 0.4, 5).toFixed(1);
    const mass = w * h;
    const health = Math.round(clamp(10 + 14 * mass, 8, 250)), damage = temper === 'p' ? 0 : Math.round(clamp(2 + 2 * mass, 3, 20)), speed = mass > 6 ? 0.22 : mass > 2.5 ? 0.25 : 0.28;
    if (snd && snd[0] === '@') {
      const table = JSON.parse(fs.readFileSync(path.join(src.root, 'sounds.json'), 'utf8'));
      const prefixes = snd.slice(1).split(',');
      for (const [k, ends] of Object.entries({ ambient: ['ambient', 'idle'], hurt: ['hurt', 'hit'], death: ['death', 'die'] })) {
        let entry;
        for (const p of prefixes) { for (const e of ends) { entry = entry || table[p + '_' + e]; } if (entry) break; }
        if (!entry) continue;
        const list = entry.sounds.map((s, i) => {
          const full = typeof s === 'string' ? s : s.name;
          // som do próprio jogo: aponta para ele em vez de copiar
          if (/mob\/wolf\//.test(full)) return { name: 'minecraft:entity.wolf.' + k, type: 'event' };
          if (/^minecraft:/.test(full) || !fs.existsSync(path.join(src.root, 'sounds', full.split(':').pop() + '.ogg'))) return 'minecraft:' + full.split(':').pop();
          const file = full.split(':').pop(), out = `${P}/${id}_${k}${i + 1}`;
          cp(path.join(src.root, 'sounds', file + '.ogg'), path.join(ASSETS, 'sounds', out + '.ogg'));
          return NS + ':' + out;
        });
        sounds[`entity.${id}.${k}`] = { sounds: list, subtitle: `subtitles.${NS}.${k}` };
        soundEvents.push(id + '.' + k);
      }
    } else if (snd) {
      for (const part of snd.split(';')) {
        const [k, files] = part.split('=');
        const list = files.split('+').map((f, i) => { const out = `${P}/${id}_${k}${i + 1}`; cp(path.join(src.sounds, f + '.ogg'), path.join(ASSETS, 'sounds', out + '.ogg')); return NS + ':' + out; });
        sounds[`entity.${id}.${k}`] = { sounds: list, subtitle: `subtitles.${NS}.${k}` };
        soundEvents.push(id + '.' + k);
      }
    }
    writeLoot(id, drops || (mass > 2.5 ? 'bone:0-3,rotten_flesh:0-2' : 'bone:0-1'));
    const [weight, min, max] = spawn.split(',');
    const marks = (flags || '').split(',').filter(Boolean).map((f) => ({ fire: '.fireImmune()', sun: '.burnsInSun()', fly: '.flies()', swim: '.swims()' })[f] || '').join('')
      + (glowing.length ? `.glows(${glowing.map((v) => `"${v}"`).join(', ')})` : '');
    kinds.push(`        new Kind("${id}", ${w}, ${h}, ${health}, ${damage}, ${speed}, Kind.Temper.${{ h: 'HOSTILE', n: 'NEUTRAL', p: 'PASSIVE' }[temper]}, Kind.${biome}, ${weight}, ${min}, ${max}, ${variants.map((v) => `"${v}"`).join(', ')})${marks};`);
    pt[`entity.${NS}.${id}`] = ptName; pt[`item.${NS}.${id}_spawn_egg`] = 'Ovo Gerador de ' + ptName;
    en[`entity.${NS}.${id}`] = enName; en[`item.${NS}.${id}_spawn_egg`] = enName + ' Spawn Egg';
    const layer = `        r.layer(JsonModels.location("${name}"), () -> JsonModels.layer("${name}"));`;
    if (!layers.includes(layer)) layers.push(layer);
    renderers.push(`        r.kind("${id}", ${Math.min(w * 0.6, 2).toFixed(2)}F, JsonModels.location("${name}"), root -> new JsonModel(root, "${name}"));`);
  }
}

// ---- Luminous Beasts
const LB = path.join(MOBS, 'Luminous Beasts V1.2.8 - NeoForge 1.21.1/assets/luminous_beasts');
batch({ prefix: 'lb', geo: path.join(LB, 'geo'), anim: path.join(LB, 'animations'), tex: path.join(LB, 'textures/entities'), sounds: path.join(LB, 'sounds') }, `
yeti|yeti|yeti|h|SNOWY|4,1,1|Yeti|Yeti|||
arid_yeti|yeti|aridyeti|h|DESERTS|3,1,1|Yeti do deserto|Arid Yeti|||
tree_ent|treeent|treeent,raretreeent|n|FORESTS|4,1,1|Ent|Tree Ent||||oak_log:1-4,stick:0-4,oak_sapling:0-2
gilded_ent|treeent|gildedent|n|DARK|1,1,1|Ent dourado|Gilded Ent||||oak_log:1-4,gold_nugget:2-8
mummy|mummy|mummyblue,mummygreen,mummyorange|h|DESERTS|20,1,2|Múmia|Mummy||||rotten_flesh:0-2,string:0-2,paper:0-1
red_mummy|mummy|redmummyblue,redmummygreen,redmummyorange,redmummypink|h|DESERTS|6,1,1|Múmia vermelha|Red Mummy||||rotten_flesh:0-2,string:0-2,gold_nugget:0-3
bone_stalker|bonestalker|bonestalker|h|DARK|20,1,1|Espreitador de ossos|Bone Stalker||||bone:1-4
bogged_bone_stalker|bonestalker|boggedbonestalker|h|SWAMPS|20,1,1|Espreitador do pântano|Bogged Bone Stalker||||bone:1-4,brown_mushroom:0-1
ember|ember|ember|h|NETHER|15,1,3|Brasa|Ember||fire||blaze_powder:0-1,coal:0-2
soul_ember|ember|soulember|h|SOUL|15,1,3|Brasa de almas|Soul Ember||fire||soul_sand:0-1,coal:0-2
the_furnace|furnace|furnace|h|NETHER|1,1,1|A Fornalha|The Furnace||fire||coal:4-12,iron_ingot:2-6,blaze_rod:1-3
soul_furnace|furnace|soulfurnace|h|SOUL|1,1,1|Fornalha de almas|Soul Furnace||fire||coal:4-12,iron_ingot:2-6,soul_soil:2-6
horseless_headsman|headsman|horselessheadsman|h|DARK|4,1,1|Carrasco sem cavalo|Horseless Headsman||||bone:1-3,iron_ingot:0-2,carved_pumpkin:0-1%25
hermit_king|hermitking|hermitking|n|SHORES|4,1,1|Rei eremita|Hermit King||||nautilus_shell:0-1%30,bone_meal:0-3
golden_hermit_king|hermitking|goldenhermit|n|SHORES|1,1,1|Rei eremita dourado|Golden Hermit King||||gold_ingot:1-3,nautilus_shell:1-1%50
sand_crab|sandcrab|sandhermit|n|DESERTS|8,1,2|Caranguejo-da-areia|Sand Crab||||sand:0-2,bone_meal:0-1
piglin_executioner|piglinexecutioner|aliveexecutioner|h|CRIMSON|4,1,1|Piglin carrasco|Piglin Executioner||||gold_ingot:0-3,rotten_flesh:0-2
basalt_executioner|piglinexecutioner|basaltexecutioner|h|BASALT|6,1,1|Carrasco do basalto|Basalt Executioner||fire||gold_nugget:0-5,basalt:0-3
pumpkin_minion|pumpkinminion|pumpkinminion|h|PLAINS|8,2,4|Lacaio de abóbora|Pumpkin Minion||sun||pumpkin_seeds:0-3,pumpkin:0-1%30
scarecrow|scarecrow|scarecrow|h|PLAINS|1,1,1|O Espantalho|The Scarecrow||sun||wheat:2-6,carved_pumpkin:1-1,stick:1-4
scarecrow_minion|scarecrowminion|scarecrowminion2|h|PLAINS|8,1,3|Espantalho menor|Scarecrow Minion||sun||wheat:0-3,stick:0-2
vile_gator|vilegator|toxicgator|h|SWAMPS|8,1,1|Jacaré vil|Vile Gator||||leather:0-2,slime_ball:0-2
frigid_gator|vilegator|frozengator|h|SNOWY|4,1,1|Jacaré gélido|Frigid Gator||||leather:0-2,ice:0-2
witch_doctor|witchdoctor|witchdoctor|h|JUNGLES|5,1,1|Curandeiro|Witch Doctor||||bone:0-2,glowstone_dust:0-2,redstone:0-2
woodland_witch_doctor|witchdoctor|woodlandwitchdoctor|h|DARK|5,1,1|Curandeiro da floresta|Woodland Witch Doctor||||bone:0-2,spider_eye:0-2,glass_bottle:0-1
`);


// ---- The Orcs
const ORC = path.join(MOBS, 'TheOrcs-fabric-1.20.x-1.0/assets/theorcs');
batch({ prefix: 'orc', root: ORC, geo: path.join(ORC, 'geo'), anim: path.join(ORC, 'animations'), tex: path.join(ORC, 'textures/entities') }, `
orc_grunt|orc_grunt|orc_grunt_dark,orc_grunt_light,orc_grunt_yellow|h|WILDS|10,1,3|Orc|Orc Grunt||||rotten_flesh:0-2,iron_nugget:0-4,leather:0-1
orc_ranger|orc_ranger|orc_ranger_1,orc_ranger_2,orc_ranger_3|h|WILDS|6,1,2|Orc batedor|Orc Ranger||||arrow:0-4,leather:0-2,rotten_flesh:0-1
orc_shaman|orc_shaman|orc_shaman,orc_shaman_blue|h|WILDS|3,1,1|Orc xamã|Orc Shaman||||bone:0-3,glowstone_dust:0-2,lapis_lazuli:0-2
orc_warlord|ud_orc_boss|ud_orc_boss_brown,ud_orc_boss_grey|h|MOUNTAINS|1,1,1|Senhor da guerra orc|Orc Warlord||||iron_ingot:2-5,gold_ingot:0-3,bone:1-4
`);

// ---- Imps and Demons, Creep and Crop
const DEM = path.join(MOBS, 'realmrpg_imps_and_demons_0.9.1_forge_1.20.1/assets/realmrpg_demons');
batch({ prefix: 'dem', root: DEM, geo: path.join(DEM, 'geo'), anim: path.join(DEM, 'animations'), tex: path.join(DEM, 'textures/entities') }, `
imp|imp|imp|h|NETHER|14,2,4|Diabrete|Imp||fire||gunpowder:0-1,nether_wart:0-2
imp_guard|imp_guard|imp_guard|h|NETHER|6,1,2|Diabrete guarda|Imp Guard||fire||gold_nugget:0-4,nether_wart:0-2
chort|chort|chort|h|CRIMSON|6,1,2|Chort|Chort||fire||leather:0-2,rotten_flesh:0-2
demon|demon|demon~demon_glow|h|NETHER|3,1,1|Demônio|Demon||fire||blaze_rod:0-2,magma_cream:0-2,gold_ingot:0-2
demon_minion|demon|demon_minion|h|SOUL|4,1,2|Lacaio demoníaco|Demon Minion|0.7|fire||blaze_powder:0-2,soul_sand:0-2
demon_lord|demon_lord|demon_lord~demon_lord_glow|h|NETHER|1,1,1|Lorde demônio|Demon Lord||fire||blaze_rod:2-5,gold_ingot:2-6,netherite_scrap:1-1%15
ancient_demon_lord|demon_lord|ancient_demon_lord~ancient_demon_lord_glow|h|BASALT|1,1,1|Lorde demônio ancestral|Ancient Demon Lord|1.2|fire||blaze_rod:3-6,ancient_debris:1-1%25,gold_block:0-1
`);
const CRP = path.join(MOBS, 'realmrpg_creep_and_crop_1.0.2_forge_1.20.1/assets/realmrpg_creep');
batch({ prefix: 'crp', root: CRP, geo: path.join(CRP, 'geo'), anim: path.join(CRP, 'animations'), tex: path.join(CRP, 'textures/entities') }, `
creepling|creepling|creepling~creepling_glow|h|WOODS|8,1,3|Rastejantezinho|Creepling||||gunpowder:0-2,oak_leaves:0-2
halloweed|halloweed|halloweed|h|PLAINS|6,1,2|Abóbora-daninha|Halloweed||sun||pumpkin_seeds:0-3,vine:0-2,pumpkin:0-1%25
`);

// ---- Goblins Tyranny (sem aldeia nem comércio: só as criaturas)
const GOB = path.join(MOBS, 'goblins_tyranny-neoforge-1.21.1-1.2.5/assets/goblins_tyranny');
batch({ prefix: 'gob', root: GOB, geo: path.join(GOB, 'geo'), anim: path.join(GOB, 'animations'), tex: path.join(GOB, 'textures/entities') }, `
goblin|goblin_1|goblin_1|h|WOODS|14,2,4|Goblin|Goblin|||@goblin|rotten_flesh:0-1,gold_nugget:0-3,stick:0-2
goblin_raider|goblin_2|goblin_2|h|WOODS|10,1,3|Goblin saqueador|Goblin Raider|||@goblin|gold_nugget:0-4,iron_nugget:0-3
goblin_runt|mini_gobelin|mini_gobelin|h|WOODS|10,2,4|Goblinzinho|Goblin Runt|||@minigob,goblin|gold_nugget:0-2,stick:0-1
goblin_brat|mini_gobelin_2|mini_gobelin_2|h|SWAMPS|8,2,3|Goblin pivete|Goblin Brat|||@minigob,goblin|gold_nugget:0-2,brown_mushroom:0-1
goblin_whelp|mini_gobelin_3|mini_gobelin_3|h|MOUNTAINS|8,2,3|Goblin fedelho|Goblin Whelp|||@minigob,goblin|gold_nugget:0-2,flint:0-1
cave_goblin|cavegoblin|coal_cave_goblin,copper_cave_goblin,iron_cave_goblin,gold_cave_goblin|h|OVERWORLD|8,1,3|Goblin das cavernas|Cave Goblin|||@cave_goblin|coal:0-2,raw_copper:0-2,raw_iron:0-1,raw_gold:0-1%30
goblin_knight|knight|knight|h|WOODS|4,1,1|Goblin cavaleiro|Goblin Knight|||@warrior,goblin|iron_ingot:0-2,gold_nugget:1-5
goblin_champion|champion|champion|h|MOUNTAINS|2,1,1|Goblin campeão|Goblin Champion|||@warrior,goblin|iron_ingot:1-3,gold_ingot:0-2
goblin_leader|leader|leader|h|WOODS|1,1,1|Chefe goblin|Goblin Leader|||@warrior,goblin|gold_ingot:1-4,emerald:0-2
goblin_shaman|goblin_shaman|goblin_shaman~goblin_shaman_glow|h|SWAMPS|3,1,1|Goblin xamã|Goblin Shaman|||@shaman|glowstone_dust:0-3,spider_eye:0-2,bone:0-2
goblin_blacksmith|blacksmith_goblin|blacksmith|n|MOUNTAINS|2,1,1|Goblin ferreiro|Goblin Blacksmith|||@goblin|iron_ingot:1-3,coal:0-3
goblin_engineer|goblin_engineer|goblin_engineer|n|MOUNTAINS|2,1,1|Goblin engenheiro|Goblin Engineer|||@engineeress,goblin|redstone:1-4,iron_nugget:0-5
goblin_wanderer|wanderer_goblin|wanderer_goblin~wanderer_goblin_glow|p|PLAINS|2,1,1|Goblin andarilho|Wanderer Goblin|||@merchant,goblin|gold_nugget:2-6,emerald:0-1
grobot|grobot|grobot|n|MOUNTAINS|2,1,1|Grobô|Grobot|||@goblin|iron_ingot:1-3,redstone:1-3,copper_ingot:0-3
glitteron|glitteron|glitteron~glitteronglow|p|JUNGLES|6,1,2|Glitteron|Glitteron|||@glitteron|glowstone_dust:0-2,leather:0-1
chubby_glitteron|chubby_glitteron|chubby_glitteron~chubby_glitteron_glow|p|JUNGLES|3,1,1|Glitteron gorducho|Chubby Glitteron|||@chubby_glitteron,glitteron|glowstone_dust:1-3,leather:0-2
`);

// ---- Legendary Creatures
const LEG = path.join(MOBS, 'legendarycreatures-1.20.1-1.1.2.1/assets/legendarycreatures');
batch({ prefix: 'leg', root: LEG, geo: path.join(LEG, 'geo'), anim: path.join(LEG, 'animations'), tex: path.join(LEG, 'textures/entity') }, `
corpse_eater|corpse_eater|corpse_eater~corpse_eater_glowmask|h|DARK|8,1,2|Devorador de cadáveres|Corpse Eater||sun|@corpse_eater|rotten_flesh:1-3,bone:0-2
forest_mojo|forest_mojo|mojo|h|JUNGLES|8,1,3|Mojo da floresta|Forest Mojo|||@mojo|stick:0-3,vine:0-2,feather:0-2
desert_mojo|desert_mojo|mojo|h|DESERTS|8,1,3|Mojo do deserto|Desert Mojo|||@mojo|stick:0-3,dead_bush:0-1,bone:0-1
hound|hound|hound|h|WOODS|6,1,3|Cão das raízes|Root Hound|||@hound|stick:0-2,bone:0-2,moss_block:0-1
wisp|wisp|wisp~wisp_glowmask|p|SWAMPS|8,1,3|Fogo-fátuo|Wisp||fly|@wisp|glowstone_dust:0-2
nether_wisp|wisp|nether_wisp~nether_wisp_glowmask|p|NETHER|6,1,3|Fogo-fátuo do Nether|Nether Wisp||fly,fire|@wisp|blaze_powder:0-1,glowstone_dust:0-1
ender_wisp|wisp|ender_wisp~ender_wisp_glowmask|p|END|6,1,3|Fogo-fátuo do End|Ender Wisp||fly|@wisp|ender_pearl:0-1%30,glowstone_dust:0-1
`);

// ---- Ghosts e Gnyfty Gnomes
const GHO = path.join(MOBS, 'ghosts-fabric-1.21.1-1.4.0/assets/ghosts');
batch({ prefix: 'gho', root: GHO, geo: path.join(GHO, 'geo'), anim: path.join(GHO, 'animations'), tex: path.join(GHO, 'textures/entity') }, `
ghost|ghost|ghost~ghost_glowmask|n|DARK|6,1,1|Fantasma|Ghost||fly,sun|@ghost|phantom_membrane:0-1,string:0-2
small_ghost|small_ghost|small_ghost~small_ghost_glowmask|p|DARK|8,1,3|Fantasminha|Small Ghost||fly,sun|@mini_ghost|string:0-2
`);
batch({ prefix: 'gho', root: GHO, geo: path.join(GHO, 'geo'), anim: path.join(GHO, 'animations'), animFile: 'kodama', tex: path.join(GHO, 'textures/entity') }, `
kodama|kodama_0|kodama_0|p|WOODS|6,2,4|Kodama|Kodama|||@kodama|oak_sapling:0-1,stick:0-2
mossy_kodama|kodama_2|kodama_2|p|JUNGLES|6,2,4|Kodama musgoso|Mossy Kodama|||@kodama|moss_block:0-1,stick:0-2
elder_kodama|kodama_4|kodama_4|p|DARK|3,1,2|Kodama ancião|Elder Kodama|||@kodama|dark_oak_sapling:0-1,stick:0-2
`);
const GNO = path.join(MOBS, 'gnyftygnomes-fabric-1.21.1-1.0.0/assets/gnyftygnomes');
batch({ prefix: 'gno', root: GNO, geo: path.join(GNO, 'geo/entity'), anim: path.join(GNO, 'animations/entity'), tex: path.join(GNO, 'textures/entity') }, `
warrior_gnome|warrior_gnome|warrior_gnome|n|FORESTS|5,1,3|Gnomo guerreiro|Warrior Gnome||||red_mushroom:0-2,iron_nugget:0-3
archer_gnome|archer_gnome|archer_gnome|n|FORESTS|5,1,3|Gnomo arqueiro|Archer Gnome||||red_mushroom:0-2,arrow:0-3
healing_gnome|healing_gnome|healing_gnome|p|FORESTS|4,1,2|Gnomo curandeiro|Healing Gnome||||red_mushroom:0-2,glistering_melon_slice:0-1%30
`);

// ---- Mythic Mounts (por enquanto criaturas; montar fica para depois)
const MYT = path.join(MOBS, 'mythic-mounts-1.20.1-7.4/assets/mythicmounts');
const mm = (name, n, sep) => Array.from({ length: n }, (_, i) => name + '_mount' + (sep === 1 || i > 0 ? i + 1 : '')).join(',');
// nas montarias a pose de descanso está em "neutral", e "foldwings" fecha as asas no chão
batch({ prefix: 'myt', roles: { idle: ['neutral', 'idle'], rest: ['foldwings'] }, root: MYT, geo: path.join(MYT, 'geo'), anim: path.join(MYT, 'animations'), tex: path.join(MYT, 'textures/model/entity') }, `
griffon|griffonmount|${mm('griffon', 6)}|n|MOUNTAINS|3,1,1|Grifo|Griffon||fly|@griffon|feather:1-4,leather:0-2
dragon|dragonmount|${mm('dragon', 7)}|n|MOUNTAINS|1,1,1|Dragão|Dragon||fly,fire|@dragon|leather:1-4,bone:1-4,blaze_powder:0-2
firebird|firebirdmount|${mm('firebird', 4)}|n|DESERTS|2,1,1|Pássaro de fogo|Firebird||fly,fire|@courierbird|feather:1-4,blaze_powder:0-2
courier_bird|courierbirdmount|${mm('courierbird', 7)}|p|PLAINS|4,1,2|Ave mensageira|Courier Bird||fly|@courierbird|feather:1-4
nether_bat|batmount|${mm('bat', 3)}|n|NETHER|4,1,2|Morcego gigante|Giant Bat||fly,fire|@netherbat|leather:0-2,bone:0-1
giant_moth|mothmount|${mm('moth', 5, 1)}|p|DARK|4,1,2|Mariposa gigante|Giant Moth||fly|@moth|string:0-3,white_wool:0-1
colelytra|colelytramount|${mm('colelytra', 4, 1)}|p|JUNGLES|4,1,2|Besouro colelytra|Colelytra||fly|@moth|slime_ball:0-2,string:0-1
nightmare|nightmaremount|nightmare_mount1_frame1,nightmare_mount2_frame1,nightmare_mount3_frame1,nightmare_mount4_frame1,nightmare_mount5_frame1,nightmare_mount6_frame1|n|SOUL|3,1,1|Pesadelo|Nightmare||fire|@nightmare|leather:0-2,blaze_powder:0-2,bone:0-2
dire_wolf|wolfmount|${mm('direwolf', 4)}|n|COLD|4,1,2|Lobo atroz|Dire Wolf|||@direwolf|leather:0-2,bone:1-3
acencia|acenciamount|${mm('acencia', 5, 1)}|n|JUNGLES|3,1,1|Acência|Acencia|||@acencia|leather:0-2,feather:0-2
riding_lizard|ridinglizardmount|${mm('ridinglizard', 4, 1)}|n|DESERTS|4,1,2|Lagarto de montaria|Riding Lizard|||@ridinglizard|leather:1-3
ground_lizard|groundlizardmount|${mm('groundlizard', 3)}|n|SWAMPS|4,1,2|Lagarto rasteiro|Ground Lizard|||@groundlizard|leather:1-3
nudibranch|nudibranchmount|${mm('nudibranch', 5)}|p|SHORES|3,1,2|Nudibrânquio gigante|Giant Nudibranch|||@nudibranch|slime_ball:1-3
archelon|seaturtlemount|${mm('archelon', 4)}|p|SHORES|2,1,1|Arquelônio|Archelon|||@archelon|turtle_scute:0-2,kelp:0-3
`);

// ---- fechamento
pt[`itemGroup.${NS}`] = 'Mystical Creatures'; en[`itemGroup.${NS}`] = 'Mystical Creatures';
for (const [k, p, e] of [['ambient', 'Criatura resmunga', 'Creature grumbles'], ['hurt', 'Criatura se fere', 'Creature hurts'], ['death', 'Criatura morre', 'Creature dies']]) { pt[`subtitles.${NS}.${k}`] = p; en[`subtitles.${NS}.${k}`] = e; }
json(path.join(ASSETS, 'lang/pt_br.json'), pt);
json(path.join(ASSETS, 'lang/en_us.json'), en);
json(path.join(ASSETS, 'sounds.json'), sounds);
fs.writeFileSync(path.join(JAVA, 'GeneratedKinds.java'), `package net.mysticalcreatures;

import java.util.List;

/** Gerado por tools/port.js: não editar à mão. */
final class GeneratedKinds {
    static final List<String> SOUND_EVENTS = List.of(${soundEvents.map((s) => `"${s}"`).join(', ')});

    private GeneratedKinds() {}

    static void bootstrap() {
${kinds.join('\n')}
    }
}
`);
fs.writeFileSync(path.join(JAVA, 'client/GeneratedModels.java'), `package net.mysticalcreatures.client;

/** Gerado por tools/port.js: não editar à mão. */
final class GeneratedModels {
    private GeneratedModels() {}

    static void register(MysticalCreaturesClient.Registrar r) {
${layers.join('\n')}
${renderers.join('\n')}
    }
}
`);
// ovos com arte própria valem sobre os gerados
const own = path.join(proj, 'art/eggs');
if (fs.existsSync(own)) for (const f of fs.readdirSync(own)) if (fs.existsSync(path.join(ASSETS, 'textures/item', f))) fs.copyFileSync(path.join(own, f), path.join(ASSETS, 'textures/item', f));
fs.writeFileSync(path.join(proj, 'lista-criaturas.md'), `# Mystical Creatures: lista de criaturas (${taken.size})\n\n| id | Nome | Nome em inglês |\n|---|---|---|\n` + [...taken].map((id) => `| ${id} | ${pt[`entity.${NS}.${id}`]} | ${en[`entity.${NS}.${id}`]} |`).join('\n') + '\n');
console.log(taken.size + ' criaturas, ' + layers.length + ' modelos, ' + soundEvents.length + ' sons');
if (missing.length) console.log('FALTANDO:\n  ' + missing.join('\n  '));
