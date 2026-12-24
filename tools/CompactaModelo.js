// Regrava modelos de models_entity com uma peça e um osso animado por linha, sem mudar os valores.
// Uso: node tools/CompactaModelo.js <modelo.json>...
const fs = require('fs');
for (const file of process.argv.slice(2)) {
  const before = fs.readFileSync(file, 'utf8'), model = JSON.parse(before), out = [];
  for (const [key, value] of Object.entries(model)) {
    if (key === 'parts') out.push(`"parts":[\n${value.map(part => JSON.stringify(part)).join(',\n')}\n]`);
    else if (key === 'anims') {
      out.push(`"anims":{\n${Object.entries(value).map(([role, anim]) => {
        const { bones, ...rest } = anim, head = JSON.stringify(rest).slice(1, -1);
        const lines = Object.entries(bones || {}).map(([bone, tracks]) => `${JSON.stringify(bone)}:${JSON.stringify(tracks)}`).join(',\n');
        return `${JSON.stringify(role)}:{${head ? head + ',' : ''}"bones":{\n${lines}\n}}`;
      }).join(',\n')}\n}`);
    } else out.push(`${JSON.stringify(key)}:${JSON.stringify(value)}`);
  }
  const after = `{${out.join(',\n')}}\n`;
  const sorted = value => Array.isArray(value) ? value.map(sorted) : value && typeof value === 'object' ? Object.fromEntries(Object.keys(value).sort().map(key => [key, sorted(value[key])])) : value;
  if (JSON.stringify(sorted(JSON.parse(after))) !== JSON.stringify(sorted(model))) throw new Error('mudou: ' + file);
  fs.writeFileSync(file, after);
  console.log(file.split('/').pop(), before.length, '->', after.length);
}
