// Enxuga as animações de um modelo de models_entity: tira os quadros que a reta entre os vizinhos já refaz.
// Serve para animações gravadas quadro a quadro (24 por segundo), que ficam enormes sem ganhar nada.
// O erro nunca passa da folga: meio grau no giro, 0,06 pixel na posição e 0,004 na escala.
// Uso: node tools/EnxugaModelo.js <modelo.json> <saída.json>
const fs = require('fs');
const FOLGA = { rot: 0.5, pos: 0.06, scale: 0.004 }, PADRAO = { rot: 0, pos: 0, scale: 1 }, CASAS = { rot: 1, pos: 2, scale: 3 };

/** O maior desvio entre os quadros do meio e a reta de a até b, e em que quadro ele está. */
function pior(quadros, a, b) {
  let maior = 0, onde = -1;
  const [t0, ...p0] = quadros[a], [t1, ...p1] = quadros[b];
  for (let i = a + 1; i < b; i++) {
    const f = t1 === t0 ? 0 : (quadros[i][0] - t0) / (t1 - t0);
    for (let e = 0; e < 3; e++) {
      const desvio = Math.abs(quadros[i][e + 1] - (p0[e] + (p1[e] - p0[e]) * f));
      if (desvio > maior) [maior, onde] = [desvio, i];
    }
  }
  return [maior, onde];
}

/** Um trecho só de retas, com as pontas; as curvas ficam como estão. */
function trecho(quadros, folga) {
  const fica = new Set([0, quadros.length - 1]), fila = [[0, quadros.length - 1]];
  while (fila.length) {
    const [a, b] = fila.pop(), [desvio, onde] = pior(quadros, a, b);
    if (desvio <= folga) continue;
    fica.add(onde);
    fila.push([a, onde], [onde, b]);
  }
  return quadros.filter((q, i) => fica.has(i));
}

function canal(tipo, quadros) {
  const folga = FOLGA[tipo], parte = quadros[0].slice(1, 4);
  const parado = quadros.every(q => parte.every((v, e) => Math.abs(q[e + 1] - v) <= folga / 2));
  if (parado) return parte.every(v => Math.abs(v - PADRAO[tipo]) <= folga / 10) ? null : [quadros[0]];
  const saida = [];
  let reta = [quadros[0]];
  for (let i = 1; i < quadros.length; i++) {
    if (quadros[i][4] === 0) {
      reta.push(quadros[i]);
      continue;
    }
    saida.push(...trecho(reta, folga));
    reta = [quadros[i]];
  }
  saida.push(...trecho(reta, folga));
  return saida;
}

const [, , entrada, destino] = process.argv, modelo = JSON.parse(fs.readFileSync(entrada, 'utf8'));
let antes = 0, depois = 0;
for (const anim of Object.values(modelo.anims || {})) {
  for (const [osso, canais] of Object.entries(anim.bones)) {
    for (const tipo of Object.keys(canais)) {
      antes += canais[tipo].length;
      const novo = canal(tipo, canais[tipo]);
      if (!novo) {
        delete canais[tipo];
        continue;
      }
      depois += novo.length;
      canais[tipo] = novo.map(([t, x, y, z, ...curva]) => [t, ...[x, y, z].map(v => +v.toFixed(CASAS[tipo]) || 0), ...curva]);
    }
    if (!Object.keys(canais).length) delete anim.bones[osso];
  }
}
fs.writeFileSync(destino, JSON.stringify(modelo) + '\n');
console.log(destino.split('/').pop(), 'quadros', antes, '->', depois, 'bytes', fs.statSync(destino).size);
