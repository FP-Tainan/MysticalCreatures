# Porte das criaturas para o 26.4

O Mystical Creatures junta 343 criaturas de 31 mods (lista em `lista-criaturas.md`) numa entidade só, `Creature`,
guiada pelos dados de cada `Kind` (lista em `Kinds.java`). Este arquivo diz de onde vem cada uma, o que já está pronto,
o que falta e em que ordem o trabalho vai.

Os levantamentos completos de cada mod (com bytecode lido por `javap`, nada executado) ficaram nas notas da sessão:
`levantamento-luminous-beasts.md`, `levantamento-orcs-demonios-creep.md`, `levantamento-goblins.md`,
`levantamento-legendary-ghosts-gnomes.md`, `levantamento-mythic-mounts.md`, `spec11_lagartos_B.md` e `spec11_elfo.md`.
O resumo que importa está aqui.

## Onde estamos

**100% (560 de 560 pontos)** da lista de 89 criaturas. A fatia 11 trouxe as quatro estruturas: o acampamento orc, a
estátua dos gnomos, o acampamento dos homens-lagarto e o acampamento goblin.

**Na conta geral, 100% (2056 de 2056).** As fatias 31 e 32 trouxeram o Enderman Overhaul inteiro (125 pontos): os dezoito endermen dos biomas, os três
mascotes, o escaravelho e o espírito que saem de dentro de outros, as oito pérolas, os três capuzes, a lâmina, o escudo e o craniozinho. Com ele, tudo o que
estava na lista do pente fino está aqui.

Antes das fatias 31 e 32: **94% (1931 de 2056).** A fatia 30 trouxe as nove fênix do Exotic Birds e as aranhas (92 pontos): as onze do Spider Overhaul e a do Realistic
Spider. A conta subiu de 2040 para 2056, porque o Spider Overhaul tem onze aranhas, e não sete.
O pronto ganhou também 4 pontos que faltavam na soma desde a fatia 23: ela valia 86 (4 da base da colônia dos myrmex e 82 das criaturas) e entrou como 82.

Antes da fatia 30: **90% (1835 de 2040).** A fatia 29 trouxe o Creatures and Beasts e quatro mods pequenos (72 pontos): a baleia do End, o cactem, o
cindershell, o lilytad, o minipad, o sporeling e o yeti das geleiras; os ribbits, com a banda e a vila do brejo; o snuffle; a fada do prado; e as
duas abelhas do Bee Queen.

Antes da fatia 29: **86% (1763 de 2040).** A fatia 28 trouxe a terceira e última parte do Alex's Mobs (66 pontos): o bunfungo, a centopeia
das cavernas, o drop bear, o flutter, o espreitador do gelo, o guster, o rolador rochoso, o urso-do-mar, o skelewag, o pássaro do sol e o tusklin.
Com ela, as 31 criaturas míticas desse mod estão todas aqui.

Antes da fatia 28: **83% (1697 de 2040).** A fatia 27 trouxe a segunda parte do Alex's Mobs (64 pontos): do End, o enderiófago, o endergrade, o
cosmaw, o bacalhau cósmico, o espectro e o mimicubo; do Nether, o sapo distorcido; das cavernas, o murmur, o minerador fantasma e o skreecher;
e o mungo, da ilha dos cogumelos.

Antes da fatia 27: **80% (1633 de 2040).** A fatia 26 trouxe a primeira parte do Alex's Mobs (62 pontos): os cinco grandes (a serpente de
ossos, o vidente, o laviatã, o verme do vazio, que é um chefe, e o mosco distorcido) e, do Nether, o mosquito carmesim, o abutre das almas,
o straddler e o filhote dele, o stradpole, com o que eles soltam e o que se faz com isso.

Antes da fatia 26: **77% (1571 de 2040).** A fatia 25 trouxe o mar (100 pontos): as catorze criaturas do Thalassophobia, dos três
leviatãs (Colossoteus, com o filhote, El Gran Maja e Alpha Reaverfish) aos peixes pequenos, com os itens, os baldes e o choque
elétrico; e, com modelos próprios, o dragão do oceano e o mermorfo, com a gruta de um e a vila do outro no fundo do mar.

Antes da fatia 25: **72% (1471 de 2040).** A fatia 24 trouxe o Saint's Dragons inteiro (88 pontos): os oito dragões grandes
(Atroxiia, Cindervane, Ignivorus, Nulljaw, Raevyx, Stegonaut, Varasuchus e Volitans), com a doma, a montaria no chão, no ar e na água,
os golpes, os ovos e os filhotes; o Mossback, o Moop e a Ivy, a mercadora que vira companheira; e três moradas.

Antes da fatia 24: **68% (1383 de 2040).** A fatia 23 trouxe o fim do Ice and Fire (82 pontos): os sete do pavor (o servo, o carniçal, a fera, o
rastejador, o cavaleiro com o cavalo dele, o lich e a rainha), com as espadas, os cajados, a chave que acorda a rainha e o mausoléu
onde ela dorme; e as seis castas dos myrmex (a operária, o soldado, a sentinela, a princesa, a rainha e a voadora), com os ovos, a
infância em três fases, a confiança da colônia, as trocas, o cajado, o enxame, os blocos e os formigueiros do deserto e da selva.

Antes da fatia 23: **64% (1301 de 2040).** A fatia 22 trouxe a segunda parte do Ice and Fire (74 pontos): o troll, o fantasma do
cemitério, a pixie, a cocatriz, a górgona, a sereia, a ave estinfália, o ciclope, o verme da morte, a serpente marinha e a hidra,
com a cabeça que petrifica, o canto que puxa quem ouve, a estátua de pedra, as armas do troll, o baú e a terra do cemitério, as
casas e o jarro da pixie, o olho do ciclope e o coração da hidra, e as seis moradas onde elas nascem.

Antes da fatia 22: **60% (1227 de 2040).** A fatia 21 trouxe a primeira parte do Ice and Fire (56 pontos): os dragões de fogo,
de gelo e de raio, com tudo o que vem com eles (ovo, crescimento, montaria, sopro, armadura, chifre, flauta, crânio, sangue e
coração), os covis deles, e as três montarias: o hipogrifo, o anfíptero e o hipocampo. A conta caiu de 2048 para 2040, porque
o Black Frost só tem nome e textura no original.

Antes da fatia 21: **57% (1171 de 2048).** As fatias 19 e 20 trouxeram o Mowzie's Mobs (92 pontos): as 14 criaturas dele, do
Forjonauta ao Escultor, com as máscaras, a Bênção do Sol, o machado, o cristal, a manopla da terra, as armas da Naga e as
patas da lua, e as quatro estruturas onde os chefes moram: a câmara, o covil de gelo, o bosque dos umvuthana e o mosteiro.

Antes da fatia 19: **53% (1079 de 2048).** A fatia 18 trouxe, junto com a 17, o Primitive Mobs (128 pontos): as 23
criaturas dele, do Trollager ao espírito do bosque, com a maça goblin, os ovos misteriosos, a seiva maravilhosa, o orbe e
os baús marcados. A conta caiu de 2086 para 2048, porque 8 das 31 criaturas contadas não têm código no original.

Antes da fatia 17: **46% (951 de 2048; eram 2086).** A fatia 16 trouxe o Fangs n' Claws (92 pontos): os hobgoblins e o
ciclope das cavernas, os golens de terra e de gelo, o goblin ladrão e o dardeiro, o imp alado, o urso-coruja e o da
neve, o morcego maligno, o fantasma de fogo, o mímico, a planta carnívora e o verme roxo, com os forcados, a
zarabatana, as armaduras de coruja e os seis efeitos deles.

Antes da fatia 16: **41% (859 de 2086).** A fatia 15 trouxe o Mo'Creatures (88 pontos): os três ogros, os dois
espectros, o rato infernal, o esqueleto de prata, o lobisomem, o minigolem e o golem gigante, o ent, a mantícora, o
escorpião e a serpe, com os ovos, as essências, as armaduras de quitina e o Covil das Serpes.

Antes da fatia 15: **37% (771 de 2086).** A fatia 14 trouxe o Dwarfs Tyranny (67 pontos): os 6 anões com reputação, loja,
missões e patrulha, os 6 anões esqueletos, o golem toupeira e as duas vilas subterrâneas.

Antes da fatia 14: **34% (704 de 2086).** A fatia 13 trouxe os 16 mortos-vivos do Luminous Overworld (66 pontos): o Oco, os 7
esqueletos e os 7 zumbis de bioma e o esqueleto submerso das praias.

Antes da fatia 13: **31% (638 de 2086).** A fatia 12 terminou os 9 mods já portados: o espantalho do Legendary, as 7 feras
que faltavam do Luminous Beasts (com os dois filhotes de fênix, que viraram criaturas próprias e somaram 4 pontos à
conta, que foi de 2082 para 2086) e os 5 goblins da taverna e da caravana do Goblins Tyranny (o droblin, o bardo, o
taverneiro, o mercador e os gobs bêbados), com a taverna de volta no acampamento goblin e a caravana.

Antes da fatia 12: **27% (560 de 2082).** O pente fino de 20/12/2026 (`docs/PENTE-FINO.md`) leu os 44 mods da pasta
Mobs e achou 254 criaturas míticas fora da lista: 13 nos 9 mods já portados e 241 em 20 mods novos (Ice and Fire,
Mowzie's Mobs, Mo'Creatures, Fangs n' Claws, Alex's Mobs, Primitive Mobs e outros). As fatias 1 a 11 cobriram a
lista de 89; as fatias 12 a 32 trazem as 254 e as bases que elas dividem (1522 pontos), até os 100% da conta geral.

A fatia 1 levou o mod de 16% para 32% (166 de 516). As suas decisões de 19/12/2026 mudaram a lista: o kodama e os
goblins pequenos voltaram a ser uma criatura cada, como no original, e entraram 4 criaturas novas. Isso baixou o mod
para 30% (154 de 520), e a fatia 2 refez base e dados dessas 6, voltando a 32%. A fatia 3 trouxe o comportamento
dos orcs, dos demônios e do halloweed (38 pontos), a fatia 4, o das 7 do Legendary Creatures (22 pontos), e a
fatia 5, a base do Luminous Beasts e as 13 feras de corpo a corpo dele (50 pontos), a fatia 6, as outras 15 feras
dele, com invocação e projétil (50 pontos), e a fatia 7, a base de domar com os fantasmas, o kodama, os gnomos e o
creepling (35 pontos), a fatia 8, a base dos goblins e os 15 goblins e glitterons (63 pontos), e a fatia 9, a base
de montaria e as 14 montarias do Mythic Mounts (66 pontos), e a fatia 10, os itens que vêm junto (17 pontos). Na
fatia 10, os discos com músicas de outros autores saíram da conta, que caiu de 520 para 519.

Depois da fatia 10 entraram os extras que você pediu em 20/12/2026 ("tudo q eu quero é Elfo e homem lagarto"), da
pasta `Mobs/extras`: dos três mods dela, os 5 homens-lagarto do tral e o elfo da floresta do Rich's Races: Wood Elves.
O Tensura tem homens-lagarto (só o comum, sem a mulher, o bruto e o engenheiro) e não tem elfo; o tral era o mais
completo e já é do 26.1. A lista foi de 83 para 89 criaturas e a conta, de 519 para 560 (41 pontos novos, 37 feitos:
fica faltando o acampamento dos homens-lagarto, que vai na fatia 11). Na conta geral, os 41 somam aos 2041 do pente
fino, que não tinha lido a pasta `extras`.

### A conta

Cada criatura vale:

| parte | pontos | o que entra |
|---|---|---|
| base | 1 | registro, modelo, texturas, ovo, nomes em pt_br e en_us |
| dados | 1 | vida, dano, velocidade, caixa, armadura, empurrão, alcance, XP, temperamento, fogo/sol, voo/nado, spawn (biomas, peso, grupo, regra), variantes com peso e saque fiel (ou só à espera dos itens, que contam à parte) |
| comportamento | P = 2, M = 4, G = 6 | IA, ataque, habilidades, sons e animações como no original. O tamanho vem dos levantamentos, contando que a base comum já existe |

Somam-se as peças que vêm junto:

| peça | pontos |
|---|---|
| base de montaria (domar, sela, baú, inventário, voo, nado, comandos, ossos de sela/baú no modelo) | 10 |
| base do Luminous Beasts (ataque em área com atraso, fases por vida, morte segurada) | 4 |
| base dos goblins (facção, alerta, casa e sono, escudo) | 3 |
| base de domar (fantasmas, gnomos, creepling, glitteron) | 3 |
| itens do Luminous Beasts: troféus (3), 4 discos (1; os de outros autores saíram), 10 itens-assinatura (5) | 9 |
| itens dos goblins (couros, tangas, armas, bombas, carne, moeda, maça) | 5 |
| creeping_sprout | 1 |
| cajado de invocação e penas brilhantes das montarias | 2 |
| itens dos homens-lagarto (escamas, cabeça-disfarce, espada envenenada) | 2 |
| Arco Élfico | 1 |
| acampamento orc, acampamento goblin, estátua dos gnomos, acampamento dos homens-lagarto (4 cada) | 16 |

Total: 89 (base) + 89 (dados) + 326 (comportamento) + 20 (bases) + 20 (itens) + 16 (estruturas) = **560**.

O comportamento soma 163 unidades (P = 1, M = 2, G = 3) × 2 = 326.

Pronto hoje: as 83 bases e os 83 dados da lista antiga = 166, mais o comportamento das 12 criaturas da fatia 3 (4 orcs, 7 demônios e
o halloweed) = 38, o das 7 da fatia 4 (devorador M, os dois mojos P, cão G, fogo-fátuo M, os outros dois P) = 22, a
base do Luminous Beasts = 4 e o comportamento das 28 feras dele: 13 na fatia 5 = 46 e 15 na fatia 6 (fornalhas,
headsman, hermit king, executor e feiticeiro G, os outros 10 P) = 50. Na fatia 7, a base de domar = 3 e o
comportamento de fantasma e creepling (G) e de fantasminha, kodama e os 3 gnomos (M) = 32. Na fatia 8, a base dos
goblins = 3 e o comportamento dos 15: xamã, engenheiro, glitteron e o gordo (G), goblin, o das cavernas, cavaleiro,
campeão, líder, engenheira e grobô (M), raider, nanico, ferreiro e andarilho (P) = 60. Na fatia 9, a base de
montaria = 10 e o comportamento das 14: dragão, colelytra e pesadelo (G), grifo, pássaro de fogo, morcego do Nether,
mariposa, acencia, geckotoa, nudibrânquia e archelon (M), pássaro mensageiro, lobo terrível e lagarto de montaria (P)
= 56. Na fatia 10, os itens: os do Luminous Beasts = 9, os dos goblins = 5, o broto = 1, o cajado e as penas = 2;
total 17. Nos extras, as 6 bases e os 6 dados = 12, o comportamento do bruto (G), do engenheiro, da
mulher-lagarto e do elfo (M), do homem-lagarto comum e do guerreiro (P) = 22, e os itens (escamas, cabeça e espada = 2,
Arco Élfico = 1) = 3; total 37. Na fatia 11, as quatro estruturas (o acampamento orc, a estátua dos gnomos, o
acampamento dos homens-lagarto e o acampamento goblin) = 16. Total 560.

Se uma peça sair (por exemplo, se a licença não deixar portar os discos), ela sai da conta e a porcentagem sobe.

## Fatias

| # | fatia | pontos | estado |
|---|---|---|---|
| 1 | **Dados fiéis** das 83 (atributos, caixa, spawn, saque, escala do modelo) e provas | 83 | feita |
| 2 | **Lista nova**: kodama com as 5 variantes e goblin_runt com as 3 (modelo próprio por variante no desenho); saem mossy_kodama, elder_kodama, goblin_brat e goblin_whelp; entram engenheira goblin, Sombra, Sombra do pântano e Cherry Tree Ent (modelo, texturas, ovo, nomes e dados lidos do jar); conversor de modelo em Java, porque o `port.js` precisa de Node | 12 | feita |
| 3 | **Demônios, Creep & Crop e Orcs**: sons do original, imunidades, rugido dos orcs, flecha do ranger, poção do xamã, lacaio temporário, invocação do lorde e o lorde ancestral de 10%, resistência do halloweed (o creepling vai inteiro para a fatia 7) | 38 | feita |
| 4 | **Legendary Creatures**: spawn por evento (devorador e mojos), investida e mordida de raiz do hound, fuga e bolsa de XP dos fogos-fátuos, Doom Fire | 22 | feita |
| 5 | **Base do Luminous Beasts + feras de corpo a corpo**: yeti, ents (com o Cherry), múmias, crocodilos, bone stalkers e as Sombras | 4 + 46 | feita |
| 6 | **Feras com invocação e projétil**: fornalhas e embers, executores, headsman e espantalho com lacaios, hermit kings e caranguejos, feiticeiros | 50 | feita |
| 7 | **Base de domar**: fantasmas, kodama, gnomos, creepling (selvagem e domado) | 3 + 32 | feita |
| 8 | **Goblins**: facção, arqueiros, escudo, xamã, engenheiro, engenheira e grobô, glitterons | 3 + 60 | feita |
| 9 | **Montarias**: base de montaria + as 14 | 10 + 56 | feita |
| 10 | **Itens que vêm junto**: troféus, 4 discos, itens-assinatura, itens dos goblins, creeping_sprout, cajado e penas | 17 | feita |
| 10b | **Extras**: os 5 homens-lagarto do tral (disfarce, mulher-lagarto que cura, choca e vende a espada, escopeta e pá do engenheiro, os quatro golpes, a cauda e o elmo do bruto) e o elfo da floresta (arqueiro, bando que marcha, trocas, Arco Élfico), com os itens deles | 12 + 22 + 3 | feita |
| 11 | **Estruturas**: acampamento orc, acampamento goblin, estátua dos gnomos e acampamento dos homens-lagarto (com o estandarte e o porta-estandarte); aí sai o spawn provisório | 16 | feita |
| 12 | **Restos dos mods já portados**: fênix (com os filhotes), serpentes, reis cogumelo e Sombra domada (Luminous Beasts), o espantalho do Legendary e o droblin, o bardo, o taverneiro, o bêbado e o mercador dos goblins, com a taverna e a caravana de volta | 78 | feita |
| 13 | **Luminous Overworld**: o Oco e os 15 zumbis e esqueletos de bioma | 66 | feita |
| 14 | **Dwarfs Tyranny**: a facção dos anões (reputação, gemas, loja, missões, alarme e patrulha), os esqueletos, o golem toupeira e as vilas subterrâneas | 3 + 64 | feita |
| 15 | **Mo'Creatures**: serpe (12 tipos, montaria), mantícora, escorpião, espectros, ent, lobisomem, ogros e golens, com ovos, essências, armaduras de quitina e o Covil das Serpes | 88 | feita |
| 16 | **Fangs n' Claws**: hobgoblins e ciclope, golens de terra e de gelo, goblin ladrão e dardeiro, imp, ursos-coruja (domáveis, voam), morcego, fantasma de fogo, mímico, planta carnívora e o verme roxo, com os itens e efeitos deles | 92 | feita |
| 17 | **Primitive Mobs, parte 1**: o Trollager, a harpia, os goblins, as gosmas, a lava, os feitiços, o espreitador, o mímico, o colosso e o olho do vazio | 64 | feita |
| 18 | **Primitive Mobs, parte 2**: as aranhas, os três creepers, o esqueleto, os mercadores, o lagarto e o espírito do bosque, com os itens e os baús marcados | 64 | feita |
| 19 | **Mowzie's Mobs, parte 1**: o Forjonauta, a Congedíbula, o Umvuthi, o Escultor e a Naga, com os ataques, as máscaras e as quatro estruturas | 4 + 40 | feita |
| 20 | **Mowzie's Mobs, parte 2**: a Foliata, o Grutáceo, o Lanterno, o Rochedo, a tribo umvuthana e a Elokosa | 48 | feita |
| 21 | **Ice and Fire, parte 1**: a base dos dragões e os 3 dragões; anfíptero, hipogrifo e hipocampo | 10 + 46 | feita |
| 22 | **Ice and Fire, parte 2**: serpente marinha, hidra, ciclope, verme da morte, górgona, sereia, cocatriz, ave estinfália, pixie, troll e fantasma | 74 | feita |
| 23 | **Ice and Fire, parte 3**: a colônia dos myrmex e as 7 criaturas do pavor | 4 + 82 | feita |
| 24 | **Saint's Dragons**: os 9 dragões, a mercadora e o Moop | 6 + 82 | feita |
| 25 | **Mar**: Thalassophobia e o dragão do oceano e o mermorph do Sea Dwellers | 100 | feita |
| 26 | **Alex's Mobs, parte 1**: os 5 grandes, o mosquito carmesim, o abutre das almas, o straddler e o stradpole | 62 | feita |
| 27 | **Alex's Mobs, parte 2**: os do End, o sapo distorcido, os das cavernas e o mungo | 64 | feita |
| 28 | **Alex's Mobs, parte 3**: do bunfungo ao tusklin, com os círculos na areia | 66 | feita |
| 29 | **Creatures and Beasts** e os pequenos (Ribbits, Snuffles, Familiar Fauna, Bee Queen), com a vila do brejo dos ribbits | 72 | feita |
| 30 | **Exotic Birds** e as aranhas (Spider Overhaul, Realistic Spider), com os ninhos das fênix e os das bétulas | 2 + 90 | feita |
| 31 | **Enderman Overhaul, parte 1**: os endermen de cada bioma | 3 + 59 | feita |
| 32 | **Enderman Overhaul, parte 2**: os do End e do Nether, os mascotes, as pérolas e o que se faz com o dente | 63 | feita |

O creepling vai inteiro na fatia 7, porque o que falta nele é quase todo a parte domada.

O plano terminou em 25/12/2026, com a fatia 32. As fatias 12 a 32 (plano de 20/12/2026) contam sobre os pontos da conta geral (2082 no plano, 2048 desde a fatia 18, 2040 desde a 21, 2056 desde a 30); ao fim de cada uma, ela fica
em 30, 34, 37, 41, 45, 49, 53, 56, 58, 61, 65, 69, 73, 78, 81, 84, 87, 90, 94, 97 e 100%. Os pontos são a
estimativa do pente fino; o levantamento de cada mod acerta o número antes da fatia dele. A ordem começa pelo que
já tem base (os restos dos 9 mods, os anões ao lado dos goblins), põe o Ice and Fire depois que a montaria e o voo
já estiverem provados em mais bichos e deixa por último as variantes de monstros do jogo, que são as mais simples.
Dos mods novos vem só o que a criatura precisa para funcionar (o que ela solta, o ovo, a estrutura onde ela nasce);
os itens e estruturas à parte, como as centenas de itens do Ice and Fire, ficam fora, a não ser que você peça.

## Decisões tomadas (19/12/2026)

1. **Kodama** volta a ser uma criatura só, com as 5 variantes do original (as texturas 1 e 3, que não
   tinham vindo, entraram na fatia 2). mossy_kodama e elder_kodama saíram.
2. **Goblins pequenos**: goblin_runt fica, com as 3 texturas e os 3 modelos do `gobs` original. goblin_brat e
   goblin_whelp saíram.
3. **Itens dos mods originais**: portar todos. Os discos só depois de conferir a licença das músicas; se ela não
   deixar, eles saem da conta. Na fatia 10 entraram os 4 discos com faixas do próprio jogo (Aerie, Firebugs, Left to
   Bloom e O's Piano), que tocam o arquivo do jogo; os 7 com músicas de outros autores saíram, e o saque deles ficou vazio.
4. **Estruturas**: portar as três. Quando cada uma existir, o spawn provisório de quem nasce nela sai.
5. **Entram na lista**: a engenheira goblin (invoca os grobôs), a Sombra e a Sombra do pântano (invocadas pelos bone
   stalkers) e o Cherry Tree Ent como criatura própria. Ficam de fora: o drone curandeiro, o bardo, o taverneiro, o
   mercador, os gobs bêbados e a isca dos goblins. A Sombra domada do original (invocada pelo item bone_rattle) vira a
   mesma Sombra com dono, na fatia de itens.

## O que as fatias 1 a 10 decidiram (pode ser revisto)

- **Spawn provisório (acabou na fatia 11).** Os goblins combatentes nasciam no escuro nos biomas do acampamento, e os
  chefes (goblin_champion, goblin_leader), o ferreiro e os glitterons ficavam só no ovo. Com as estruturas da fatia
  11, os orcs, os gnomos, os homens-lagarto e os 13 goblins do acampamento só nascem nelas, como no original.
- **Sem spawn natural, como no original:** gilded_ent, ember, soul_ember, sand_crab, pumpkin_minion, scarecrow_minion,
  demon_minion, ancient_demon_lord, corpse_eater, orc_warlord, grobot, shadow, bogged_shadow. Até a fatia do
  comportamento delas (invocação, evento), aparecem só pelo ovo. O devorador já nasce por evento (fatia 4) e as
  Sombras, invocadas pelos bone stalkers (fatia 5).
- **Teto por região.** O Legendary tem uma categoria de spawn própria (até 5) e as montarias, um teto global. Aqui
  viram um teto por criatura num raio de 128 blocos (`Kind.cap`), e os pesos altos do original (50, 100) viram pesos
  menores, porque vinham junto de chance e frequência por chunk.
- **Ataque à distância provisório (acabou na fatia de cada grupo).** Goblins arqueiros, xamã goblin, engenheiro, feiticeiros e gnomo arqueiro
  usavam o golpe genérico, com o dano do projétil do original (2 ou 3), até a vez do grupo deles.
  A engenheira goblin, que no original não bate (só invoca grobôs), persegue com dano 0.
- **XP.** Onde o levantamento achou o número, ele está em `Kinds`; orcs e goblins dão 0, como a classe-mãe deles. Onde
  não achou, vale o padrão do jogo (5 para hostis, 1 a 3 para os outros).
- **Montarias** sem saque (no original elas só derrubam o inventário) e com velocidade 0,28 (o original sorteia de 0,23
  a 0,34). As que atacam o jogador à vista (dragon, nether_bat, nightmare, riding_lizard) ficaram hostis.
- **Variantes.** Os orcs usam uma textura só no original; o porte sorteia entre as que estão no jar.
- **Água (fatia 3).** Orcs e criaturas do MCreator não têm a meta de boiar no original e afundariam; aqui boiam, para
  não se afogarem num rio.
- **Golpe animado (fatia 3).** Os mods do MCreator têm a animação de golpe no arquivo, mas nunca a tocam; aqui ela
  toca. Nos orcs, o golpe, o rugido e os tiros trocam a animação inteira, como no original.
- **Orcs (fatia 3).** Um alvo dado por fora (comando, prova) vale como jogador visto. O tiro leve do batedor fica com o
  dano padrão da flecha (~3): o modificador de 3,33 do original nunca era aplicado.
- **Lordes demônios (fatia 3).** Invocam quando o alvo muda, ao pegar ou largar, como o evento do Forge que o original
  usa. A recarga e a vida do lacaio são contadores salvos na criatura, sem o efeito "Lord's Influence". O lacaio tem
  ovo (o original não tinha), e quem nasce do ovo também some em 12 s.
- **Imunidades do MCreator (fatia 3).** Os nomes internos foram decifrados pela ordem fixa do molde: demônios só
  fogo (o chort nem isso); lordes também Wither e caveira do Wither; Creep & Crop, cacto.
- **Raiz (fatia 4).** O efeito do original prende só o jogador, a cada tick. No 26.4 o efeito roda só no servidor e
  quem move o jogador é o cliente, então a Raiz virou modificador de atributo (velocidade e pulo −99%), que vale para
  qualquer alvo. O som da mordida longa toca uma vez por mordida (o original o repete no cliente).
- **Bolsa do fogo-fátuo (fatia 4).** É uma entidade própria (`wisp_purse`, uma para as três variantes), desenhada com o
  modelo da bolsa e a textura e o brilho do fogo-fátuo que a deixou. O XP fica na bolsa, como no original.
- **Nascimento por evento (fatia 4).** As chances e a lista de bichos que não fazem nascer o devorador são as padrão
  do original, fixas em `Legendary` (o original lê de um JSON de configuração). Quem nasce de ovo também sai da terra,
  como no original; por comando, não.
- **Tempos do Legendary (fatia 4).** O golpe com tempo conta em ticks de jogo, como a animação; a investida e a mordida
  de raiz do cão rodam a cada 2 ticks, como as metas do original.
- **Partículas próprias (fatia 4).** A areia do mojo do deserto virou a poeira de areia do jogo, e o espirro de carne do
  devorador, pedaços de bloco de verruga do Nether; o rastro do fogo-fátuo ficou de fora (o brilho já o marca). A
  poeira da investida é a nuvem do jogo, e o passo dela usa o som de passo do próprio cão.
- **Golpe em área (fatia 5).** O dano sai sem fonte direta, como no original, e por isso o escudo não o segura pela
  frente: só a checagem própria do golpe (escudo levantado, perde a durabilidade do dano e fica sem uso). Os tipos de
  dano novos não crescem com a dificuldade nem empurram (`scaling` never e a etiqueta `no_knockback`), como no original,
  que não dava autor ao dano; aqui a fera conta como autora, para o revide e a mensagem de morte. A trava de 30 ticks
  depois de cada golpe para a fera com um modificador de velocidade (o original usa um modificador ou Lentidão X).
- **Múmias (fatia 5).** Nascem sempre verdes (veneno), como no original. A textura de cura (`mummy2`, a rosa na
  vermelha) entrou como quarta variante, que só a troca alcança. Cada troca sorteia outra maldição, nunca a mesma.
- **Fôlego do yeti (fatia 5).** Começa quando a vida cai à metade (o original espera o golpe seguinte). As bolas viraram
  um projétil arremessável (`beast_ball`) com a queda de flecha e o dano já multiplicado pela velocidade (6, 10 e 6, nas
  bolas de neve, de terra e assombrada); o segundo dano de 2 das bolas do yeti, que a invulnerabilidade do primeiro
  anulava, ficou de fora. A bola de terra é desenhada como o item `dirt_ball`, que não aparece na aba criativa, como no original.
- **Ent dourado (fatia 5).** O ouro sai pela vida depois do golpe (o original olha a de antes, um golpe atrasado). O
  brilho dourado, uma partícula própria, ficou de fora. O troféu cai sempre (fatia 10). Até 25/12/2026 ele vestia
  `gildedent.png`, que é a textura do troféu (64x64); a dele é `gilded_tree_ent.png`, de 128x128 como o modelo.
- **Stalker e crocodilo (fatia 5).** A Escuridão do stalker pega em todos os atingidos, mas o sumiço (50%) e o salto
  para trás (25%) saem uma vez por golpe, e o veneno ou a lentidão (70%) e o pulo (60%) do crocodilo, só no alvo do
  golpe; o original rola cada um por atingido. As Sombras invocadas não somem longe do jogador, como no original.
- **Fora da fatia 5.** O ent quebrar folhas vem desligado na configuração do original e ficou de fora; a textura
  animada da Sombra segue só com o primeiro quadro.
- **Fases da fatia 6.** Como na fatia 5, as fases contam pela vida a cada tick (o original olha a vida de antes do
  golpe, no dano), menos a concha do hermit king, que fecha no próprio golpe que leva a vida à metade e o anula. A
  pancada lenta do headsman e dos executores sai no primeiro golpe com autor depois da metade, uma vez por vida, e
  fica gravada. Lacaios com dois-pontos no nome (os piglins, os zumbis e as aranhas) são do jogo.
- **Quem o golpe poupa (fatia 6).** As etiquetas próprias `spared_by_furnace_slam`, `spared_by_headsman_axe` e
  `spared_by_executioner_axe` dizem quem fica de fora do golpe em área (a família da fera, e os piglins para os
  executores), no lugar das listas fixas do original.
- **Feitiços (fatia 6).** Os dois feitiços do feiticeiro são a `beast_ball` com um item do jogo como desenho (fruta do
  coro estourada e bola de slime); o original tem uma bola desenhada à parte, sem item, que ficou de fora. O feiticeiro é imune a dano mágico
  direto e indireto (veneno, poções arremessadas e nuvens), como no original.
- **Fornalha (fatia 6).** O original acende e apaga a fornalha no mesmo instante ao nascer; aqui ela só não queima.
  Apagada na morte, ela continua com o brilho, como no original, que desenha sempre o mesmo `furnaceglow`.
- **Brilhos (fatia 6).** As feras da fatia 5 ganharam o delas depois do porte, conferido fera a fera nas camadas do
  original: yetis, ents, múmias (o mesmo `mummyglow` nas quatro caras), stalkers (`bonestalkerglow2` e
  `rarebonestalkerglow`), a Sombra do pântano e os crocodilos. A Sombra comum não brilha, como no original. As
  partículas da morte viraram o estalo do jogo, menos a fumaça e a lava da fornalha e as chamas do ember, que saem como
  no original.
- **Etiquetas do jogo (fatia 6).** Entraram as que o original estende e a fatia 5 deixou de fora: mortos-vivos (as
  Sombras e os lacaios), imunes a veneno e a regeneração, cura invertida e amigos do Wither (stalkers e múmias), e o
  yeti andando na neve fofa.
- **Domar (fatia 7).** Domada ou não, a criatura é a mesma (o original troca o creepling por outra entidade). Dono,
  sentar e modo ficam no próprio `Creature` e vão gravados; domados não somem nem no pacífico. O avanço de domar o
  creepling fica para depois. Os golens de ferro e de neve poupam quem não era monstro no original (kodama, fantasmas,
  gnomos) e os domados.
- **Creepling (fatia 7).** O dono é quem usou a vela; domar enche a vida. Vela e farinha de osso não se gastam no
  criativo. Só o dono manda sentar e seguir; qualquer um cura. A animação de ataque existe, mas o original nunca a toca,
  e aqui também não. Ficam as pequenas diferenças que já vinham: a regra de luz do spawn e a sombra de 0,4 (0,6 lá).
- **Fantasmas (fatia 7).** O chunk do fantasma fica carregado para o totem achá-lo, como no original, mas é solto
  quando ele morre, some ou muda de dimensão (o original deixava preso). Desde a fatia 8 isso usa um ticket próprio dos
  fantasmas, e não o chunk forçado do jogo: soltar o forçado desfazia também o `/forceload` do jogador (e o das
  provas, o que travava a bateria). O totem procura o fantasma em todos os mundos,
  sem a lista do original, que tinha um erro. O fantasminha ganhou a variante da planta, que se enterra de noite em
  terra ou grama. Não vieram: a piscada do fantasma e o brilho pulsante do kodama. O capacete na cabeça do fantasma é
  desenhado como item, e o voo usa o controle do jogo no lugar do `GhostMoveControl`.
- **Kodama (fatia 7).** Nasce de noite, como no original, e também na geração do mundo a qualquer hora.
- **Gnomos (fatia 7).** O original só tem a animação parada: pernas e braços são do desenho procedural, com os dois
  braços à frente para mirar e o direito no golpe. O dono vem com a estátua (fatia 11). O arqueiro não fere de
  perto (só a flecha), o curandeiro segue a 24 blocos e nenhum revida sozinho nem nada (afundam), como no original.
  Falam com a voz do aldeão uma oitava acima.
- **Goblins não são monstros (fatia 8).** Como no original (`PathfinderMob`), ficam no pacífico (só o combate para; a
  cura do xamã não), não impedem o sono, falam no canal neutro e não somem longe, menos o das cavernas e o andarilho.
  Goblin não fere goblin nem com flecha ou bomba (o tiro atravessa); o goblin das cavernas, o andarilho e o grobô sem
  dono contam como goblins, mesmo fora da etiqueta `goblins`. O XP é o da tabela, uma vez só (o original dava em dobro
  por um erro).
- **Dormir e sentar (fatia 8).** Como no original, o goblin dorme e o glitteron senta agachado; o desenho troca a pose.
  De noite, sem alvo, cada um volta para onde nasceu e dorme; quem apanha ou é tocado acorda o grupo (o ferreiro não
  acorda ninguém ao ser tocado).
- **Itens dos goblins (fatias 8 e 10).** A carne, a moeda, a armadura do glitteron e as orelhas entraram nas
  etiquetas que a fatia 8 deixou vazias, e as bombas do engenheiro têm o desenho dos itens de bomba. O andarilho solta a
  moeda e sorteia o prêmio da etiqueta `wanderer_prizes` (os itens do jogo da lista do original, a sucata de engenheiro
  e os 4 couros). O xamã deixa o crânio ao sumir.
- **Efeitos (fatia 8).** As bombas e os feitiços não quebram nada. A bomba comum não empurra (o dano vem sem autor,
  como no original). As partículas próprias da bomba de fogo e da nuvem de gás viraram chamas e pó verde do jogo. Os
  goblins somem em fumaça sem o estalo do jogo; o xamã, numa coluna de fumaça com som próprio; o grobô e os glitterons
  morrem de pé.
- **Sons (fatia 8).** Os sons dos goblins foram refeitos a partir do `sounds.json` original, com os nomes de arquivo de
  lá (o port.js tinha trocado vários: o engenheiro usava os da engenheira, o andarilho os do mercador).
- **Glitterons (fatia 8).** O glitteron domado só junta pilhas que cabem inteiras no bolso e não pega nada a 4 blocos
  de um jogador. O gordo é montado por qualquer um, sem sela (a textura é a com sela, a padrão do original), e abre os
  54 espaços com o jogador agachado. O bolso dos dois cai na morte, menos o que tem Maldição do Desaparecimento.
- **Montarias numa classe própria (fatia 9).** No original elas são cavalos do jogo; aqui, `MountCreature` (filha da
  `Creature`) refaz o que o cavalo dava: sela e armadura de cavalo nos lugares do jogo (etiquetas `can_equip_saddle` e
  `can_wear_horse_armor`; só na domada e adulta, e o dispensador também põe), o baú com o menu e os três fundos do
  original, o pulo carregado e a tecla de inventário montado. Qualquer jogador monta a domada; só guia com sela.
- **Domar só pelo item (fatia 9).** O original também deixava domar montando, como o cavalo (o rodeio); aqui só com o
  item de domar e a chance dele (pesadelo 3%, dragão 5%, as outras 10%). Cada tentativa gasta um item.
- **Atributos sorteados (fatia 9).** Vida, velocidade e pulo saem como no original (a velocidade da tabela é a mínima
  do sorteio). O original sorteia de novo, a cada tick, o bônus de pulo que entra na velocidade máxima de voo e de nado;
  aqui vale a média dele, 0,7.
- **Voo e nado montados (fatia 9).** A conta é a do original: o olhar do cavaleiro sobe e desce, o pulo no ar (ou cair
  mais de 2 blocos) liga o voo e a queda fica lenta; na água, o pulo é uma arrancada. A queda lenta vem da gravidade da
  montaria, sem pôr Queda Lenta nela. Quem voa decide o voo do lado de quem pilota; o servidor só marca o voo (para o
  desenho e o som das asas) depois de 10 ticks no ar.
- **Bravas que não são monstros (fatia 9).** Dragão, morcego do Nether, pesadelo e lagarto de montaria atacam o
  jogador enquanto selvagens, mas, como cavalos do original, não impedem o sono nem somem longe.
- **Rotina (fatia 9).** Como no original: anda de 25 s a 4 min e meio, senta, dorme (curando 0,5 de vida a cada meio
  segundo) e acorda sentada; água, lava ou um alvo a levantam. O graveto do dono alterna seguir, sentar e vagar; o de
  outro jogador só senta e levanta.
- **O que ficou de fora ou diferente (fatia 9).** A
  colelytra reconhece os ingredientes de corante do jogo por uma lista fixa (o original lia as receitas). As armaduras
  de cobre e de netherite usam a textura "outra" do original. Os sons saem a 25%, o volume padrão do original.
- **Troféus e discos (fatia 10).** Os 21 troféus só ficam numa parede e caem quando ela some, como no original. O
  ent dourado solta o troféu sempre. Dos 14 discos do Luminous Beasts, entraram os 4 com músicas do próprio jogo
  (Aerie, Firebugs, Left to Bloom e O's Piano), tocando o arquivo do jogo; Left to Bloom é de uma criatura fora da
  lista e fica só no criativo. Os 7 com músicas de outros autores que caíam das nossas feras saíram, e o saque deles
  ficou vazio; os outros 3 são de criaturas fora da lista.
- **Itens-assinatura (fatia 10).** Os 10 itens têm o nome dourado e a descrição do original. As faixas de múmia
  tiram Veneno e Fraqueza de verdade (o original só dizia que tirava). O capacete de abóbora vale o dia inteiro de lua
  cheia, como no original. O chocalho funciona como um totem na mão e a Sombra que ele chama é a mesma Sombra do porte,
  com dono e vida de 300 s. Os itens-assinatura não têm conserto nem o upgrade de sucata do original. Quatro nomes de
  item mudaram para tirar o `_helmet` repetido: `mummy_wraps`, `pumpkin_helmet`, `shellmet` e `executioner_cowl`.
- **Itens dos goblins (fatia 10).** O machado e a lança são espadas para o jogo (o original também). O martelo
  melhorado minera como ferro. As moedas viram pilhas de 1 a 6 no chão, que precisam de chão firme (o original deixava
  pendurar). Os couros e o crânio seguem a regra do botão do jogo para onde podem ficar. As tangas e as orelhas são
  desenhadas em 3D sobre o jogador, como no original. O efeito de disfarce está registrado e as orelhas o dão na
  cabeça. A bomba do jogador pode ferir quem jogou. O ferreiro forja o lingote no clique de quem está disfarçado, com 1
  barra de ouro, 1 sucata de netherita e 1 sucata de engenheiro (o original abria uma tela com um botão). A isca e a
  receita da bomba ficaram de fora.
- **Broto, cajado e penas (fatia 10).** O broto é comida, vai para a composteira (60%), vira corante verde no forno e
  4 dele viram cipó. O cajado se liga à montaria domada que se clica, chama-a para 1 bloco ao lado (carregada e na mesma
  dimensão; o original não olha o dono) e, na montaria ligada, dá as ordens do graveto. A firebird solta uma pena da
  sua cor a cada 5 a 10 minutos; as 4 penas brilham com luz 15 e soltam faíscas.

## O que os extras decidiram (20/12/2026, pode ser revisto)

Homens-lagarto (tral):

- **Monstros comuns, sem invasão.** Não são `Raider`, não entram em raid nem nas tags `#illager`/`#raiders`. O cerco
  "Revenge of the Reptiles", o efeito e o prêmio dele saem, porque dependem da aldeia eslava do tral, que ficou de
  fora. Caçam jogador, aldeão e golem de ferro.
- **Moeda.** A moeda zlatnik do tral virou pepita de ouro: 1 a 3 (45%) no comum, no guerreiro e no engenheiro, 3 a 7
  (55%) na mulher-lagarto, 20 a 25 no bruto, e 40 pela espada. A maça do bogatyr sai da queda do bruto; o resto fica (8
  escamas, 2 blocos de diamante a 48%, 2 maçãs douradas encantadas a 35%).
- **Onde nascem.** O comum, o guerreiro, o engenheiro e a mulher-lagarto vêm do acampamento (fatia 11), com o
  porta-estandarte. O bruto, que no original vinha com o cerco, segue nascendo raro no escuro em pântano e mangue.
- **Disfarce.** Com a cabeça de lagarto o jogador passa por amigo de todos menos do bruto; bater direto em um lagarto
  acaba com o disfarce por 60 s, para todos.
- **Mulher-lagarto.** Continua monstro (como no original), mas não luta: foge de quem não está disfarçado, dá
  Regeneração aos parentes a cada 2 s e, sozinha, às vezes choca um homem-lagarto (1 em 300 a cada 2 s). Com o
  disfarce, troca 40 pepitas pela espada.
- **Quebra de blocos.** A pá do engenheiro (que cava até o alvo) e o pisão do bruto (que levanta o chão) respeitam
  `mobGriefing`.
- **Variantes** sorteadas e gravadas (o original usava o id da entidade, que muda a cada carga). A cauda do bruto bate
  em quem está atrás, como no original (até no grobô, que se explode), e para quando ele está morrendo.
- **Alcance e animações.** Alcance corpo a corpo padrão do porte (o do original, ~1,2 bloco, é curto para um bicho de 3
  blocos); o bruto alcança 4,7. As animações seguem os papéis do `JsonModel`, com "hit" ao ser ferido, sem a
  transição de 7 ticks do original. Sons que o original não usava ficaram de fora.
- **Itens.** A espada envenenada é espada de verdade (gasta durabilidade, aceita encantos de espada) com o dano e a
  velocidade do original e Veneno II por 13 s. A cabeça é capacete de defesa 0, como no original, e se conserta com
  escamas (a tag do original não existia). A receita da cabeça é a do original (escamas em volta de um capacete de
  couro e linha).

Elfo da floresta (Rich's Races: Wood Elves):

- **Arqueiro e comerciante numa classe própria** (`WoodElf`), neutro com o jogador. Caça os monstros do jogo menos
  creeper, chefes, enderman, piglin zumbi e Warden (o original provocava os três à toa) e, dos bichos do mod, só os
  hostis sem dono. Quem bate num elfo vira alvo do bando.
- **Bando e marcha.** Do ovo sai um elfo só; o que nasce sozinho no mundo traz de 1 a 3 amigos, todos com caras
  diferentes, que marcham juntos na diagonal e param para olhar o jogador. Ele nasce com a mesma frequência do original
  (o original tentava no tique múltiplo de 2400; aqui é a chance de 1 em 2400), na cota dos bichos de ambiente.
- **Trocas.** Por bagas-doces, como no original: flechas, maçã, bagas brilhantes e muda de carvalho, e em 10% dos elfos o
  Arco Élfico. Não reabastecem. Quem troca deixa o elfo fixo no mundo (no original ele sumia longe, com as trocas).
- **Arco Élfico.** Dispara na hora; segurando o botão sai uma rajada; o décimo tiro seguido superaquece por 5 s. Só
  aceita os encantos de durabilidade (no original os de arco apareciam e não faziam nada). Não tem receita, como no
  original. O elfo cai com ele em 10% das mortes.
- **Visual.** As 6 caras, com as orelhas, viraram uma textura de 128×64 cada; os olhos brilham de leve. O ovo não
  existia no original (era o genérico): foi feito do rosto de uma das caras.
- **Licença.** O mod não diz a licença das texturas, e as caras parecem vir de skins da comunidade. Antes de publicar,
  vale conferir, como foi feito com os discos.

## O que a fatia 11 decidiu (20/12/2026, pode ser revisto)

Acampamento orc (The Orcs):

- **O molde é o do original**, com os nossos ids, e o jogo converte sozinho o resto (blocos que mudaram de nome, itens
  encantados, estandartes) pelo DataVersion gravado nele. Os 6 orcs fixos (3 grunts, batedor, xamã e o chefe) e o
  aldeão preso na jaula ficam para sempre; o saque dos baús é o do original (tabelas do jogo, bem acima do normal para a
  superfície, com o barril de 8 diamantes e a picareta Fortuna III e o arco Força V).
- **Onde nasce.** Selva, floresta, taiga, planície e savana, a cada 40 chunks no máximo. A checagem de terreno que o
  original fazia por mixin virou um tipo de estrutura próprio (`mysticalcreatures:camp`, um jigsaw com a opção
  `terrain`): o centro entre Y 65 e 70 e o chão a até 5 blocos dessa altura, sem água, num raio de 32 blocos.
- **Geradores a qualquer luz.** Os 3 geradores (grunt, xamã e batedor) soltam orcs de dia também, como no original,
  onde os orcs não tinham regra de spawn. Fora do acampamento nenhum orc nasce.

Estátua dos gnomos (Gnyfty Gnomes):

- **Uma por peça de aldeia com plantação**, no lugar da primeira plantação, com o tipo sorteado (1/3 cada). Vale para
  as aldeias do jogo (as cinco e as de zumbi). O sorteio sai da semente do mundo e da posição da peça, e a peça é olhada
  inteira: no original, a estátua se perdia quando a plantação caía num chunk diferente do primeiro.
- **Acordar e dormir.** Clicar na estátua acorda o gnomo, domado por quem clicou. O dono agachado clica no gnomo e ele
  vira estátua de novo, guardando tudo dele (vida, nome, dono). A estátua gira com a peça da aldeia (no original
  ficava sempre virada para o norte).
- **Parada, ajuda.** A do curandeiro põe farinha de osso em volta a cada 5 s, a do guerreiro dá Força I aos jogadores a
  até 8 blocos e a do arqueiro atira no monstro mais perto, a até 12 blocos. O arqueiro não atira nos bichos do mod que
  não eram monstros nem nos domados, como o golem de ferro.
- **Sem saque e sem receita**, como no original: quebrada, a estátua some. O gnomo não nasce solto no mundo; os ovos
  continuam.

Acampamento dos homens-lagarto (tral):

- **O molde é o do original**: o chão, que acompanha o terreno, e as torres, presas a ele pelo encaixe, com os nossos
  ids. Ficam para sempre os 6 lagartos (o porta-estandarte, 2 comuns, 2 engenheiros e a mulher-lagarto), com os 4
  estandartes nas torres e os 4 baús.
- **Onde nasce.** Pântano e mangue, a cada 40 chunks no máximo. No original ficava num bioma do próprio tral, que não
  veio; como o pântano é raro, o espaçamento ficou menor que o de lá (70).
- **Saque.** A tabela do original; o zlatnik virou pepita de ouro (1 a 3) e o ovo de dinossauro, ovo de tartaruga (1
  a 2).
- **O estandarte.** Bloco de 3 blocos de altura, desenhado como no original, que solta a si mesmo e não tem receita.
  O porta-estandarte morto por jogador sempre o solta (o molde já gravava isso); vale também para o lagarto que o
  ganhar por comando. Nas costas, o mastro vai inclinado, como no original; no bruto, ele cresce junto.
- **Spawn.** O comum, o guerreiro e o engenheiro não nascem mais soltos. O bruto continua raro no escuro em pântano e
  mangue, porque o cerco, de onde ele vinha, não veio.

Acampamento goblin (Goblins Tyranny):

- **Os moldes são os do original** (35), com os nossos ids: o centro, com 6 goblins miúdos, e em volta as cabanas dos
  caçadores, dos engenheiros, dos xamãs e do ferreiro, a cabana grande do chefe ou do campeão, a torre, o poço, a
  entrada, os currais dos glitterons e os enfeites. Os goblins postos no molde ficam para sempre. A taverna (a terceira
  cabana grande) saiu, com os barris de bebida, a louça dela e os cartazes; a caravana e o ponto de encontro
  (goblins_spot) também não vieram, e nem a conquista do original.
- **Os blocos de outros mods.** As cabanas do engenheiro e do xamã usavam blocos do Create e do Iron's Spellbooks, que
  viraram blocos do jogo: engrenagens, caixa de câmbio e ventilador viram madeira de abeto descascada; a manivela,
  alavanca; a esteira e o depósito, laje de pedra lisa; a bacia, caldeirão; a prensa, pistão; o eixo, corrente; a mesa
  giratória, placa de pressão; a caixa de ferramentas, barril; a vela, lã branca; a mesa de inscrição, mesa de
  cartografia; o caldeirão alquímico, suporte de poções; o pote de vagalumes, lanterna; o pedestal, muro de andesito.
  A prancheta e o relógio somem. Nos suportes de armadura, as roupas de culto viram couro, o peitoral protótipo vira
  cota de malha e o resto (óculos, chave, talismã, colar) some. Os atributos de outros mods gravados nos bichos e nos
  suportes saem.
- **Onde nasce.** Planície, planície nevada, savana e prado, a cada 16 chunks no máximo (no original, 12), a pelo
  menos 6 chunks de aldeia. A checagem de terreno do original, o chão sob a caixa inteira das peças (com 4 blocos de
  folga, olhado de 4 em 4 blocos, entre 5 abaixo e 4 acima do centro, sem água e com no máximo 8 de diferença), virou a
  opção `footprint` do tipo `mysticalcreatures:camp`. O acampamento orc divide biomas com ele, mas uma zona de exclusão
  entre os dois custaria muitos acampamentos, porque o jogo só olha a grade de posições, sem bioma nem terreno; então
  os dois podem, raramente, se encostar.
- **Spawn.** Os 13 goblins do acampamento (todos menos o das cavernas e o andarilho) não nascem mais soltos. O gerador de
  zumbi do poço fica.
- **Saque.** As 13 tabelas do original, sem a caneca, as bebidas, a bola de cura, os discos e o droblin, que não
  vieram. Fornalha e defumador não guardam tabela de saque no jogo: o molde grava a tabela à parte e o processador
  `mysticalcreatures:container_loot` sorteia na hora de pôr a peça (o combustível vai no lugar dele).
- **Os blocos (30).** Podzol goblin e caminho de podzol (soltam terra), as toras e os totens (com eixo, como tronco),
  laje e muros de toras, a estaca da paliçada (fere quem encosta), a tocha da cabana (luz 15, queima quem pisa), a
  janela, a prateleira (só na parede), os 4 banquinhos de couro, o barril de moedas (solta 9 moedas), canecas, pratos e
  garrafas (soltam a si mesmos, porque a caneca, o prato e as bebidas não vieram), o barril armadilha (aberto ou
  quebrado, some e solta um goblin miúdo), o chifre de alarme e a bancada do engenheiro. Nenhum cai como areia; no
  original, a estaca e a tocha caíam.
- **O chifre de alarme.** Toca o chifre de cabra bem alto, acorda os goblins a até 32 blocos e põe todos atrás do
  jogador mais perto (em sobrevivência e sem disfarce); depois descansa 5 s.
- **A bancada do engenheiro** é só enfeite: duas metades, a segunda à direita, que o item põe juntas e que se desfazem
  juntas. A tela de bombas e de drone do original não veio.
- **As pinturas.** Só as duas da cabana do chefe, "Caçadores na floresta" e "O rei goblin", que também saem da pintura
  comum; os cartazes da taverna saíram com ela.
- **Tabelas de saque no formato do 26.4.** O jogo ignora sem aviso as chaves antigas (`functions`, `conditions`), e a
  tabela sai sem quantidades e sem condições. A dos baús dos lagartos e a do estandarte, da primeira metade da fatia,
  estavam assim e foram corrigidas; um teste olha agora todas as tabelas do mod.

## O que a fatia 12 decidiu (20/12/2026, pode ser revisto)

Espantalho do Legendary Creatures (`field_scarecrow`, porque `scarecrow` já é o do Luminous Beasts):

- **Nasce como no original**: 1 vez em 100 ao quebrar plantação (com a ferramenta certa, fora do criativo), saindo da
  terra. Quem usa o **chapéu de palha** não acorda espantalho: o chapéu gasta 1 de durabilidade (220 no
  total) por planta quebrada no lugar dele.
- **Parado até ter alvo**, depois golpeia com 3 a 5 ticks de atraso. Os corvos que saem dele são uma partícula própria
  (12 quadros, rumo novo a cada 5 ticks, somem nos últimos 20% da vida). Sons, modelo (escala 0,65) e saque do
  original; as sementes do saque são as da etiqueta `minecraft:villager_plantable_seeds`.

Feras raras do Luminous Beasts:

- **Fênix.** Voa, paira 4 blocos acima do alvo e atira bolas de fogo de 35 blocos (a do vento, de 40), como no original.
  A bola da fênix explode no chão **sem quebrar bloco** (o original vinha com `Phoenix_Griefing` desligado); a que
  acerta alguém, e as dos filhotes e da fênix do vento, quebram só com `mobGriefing`. A bola de vento joga longe quem
  estiver a 5 blocos; o original usava a inclinação da cabeça como direção, o que jogava para o lado errado, e aqui
  joga para longe da explosão, com 0,3 para cima.
- **Os filhotes viraram criaturas próprias** (`baby_phoenix` e `baby_wind_phoenix`), como no original, com ovo de
  criação: a fênix adulta morta some no 12º tick e deixa o filhote no lugar, com a explosão de luz e o grito (pitch
  0,5). O filhote morre de vez e é quem solta o saque (troféu ou nada, pena de fênix 40%; o do vento, os dois sempre).
  A fênix adulta não solta nada, como no original. O grito é o `eagle-scream` do original, que pelo nome vem do
  Pixabay.
- **Pena de fênix.** Na mão (qualquer uma), quem morre volta com todo o inventário e a experiência, e a pena é gasta.
  O original ligava `keepInventory` e matava o jogador; aqui o inventário vai para um anexo do jogador e volta no
  renascer, sem mexer na regra do mundo. Não age se o mundo já tem `keepInventory` e cede ao totem, que salva antes.
- **Serpentes.** Nadam sempre (a velocidade de 1,7 do original não valia na água, e 0,5 dá o mesmo nado de uns 2 blocos
  por segundo), secam fora d'água (15 de dano por segundo, menos a armadura), dão Fadiga ao atacante (20%) e Cegueira
  na mordida. Com metade da vida e um jogador a 6 blocos, se debatem e rugem: 3 de dano (a de coral, 5), Cegueira e
  empurrão nos jogadores a 7,5 blocos, Graça do Golfinho nelas; descansam 12 s.
- **Reis cogumelo.** No original, 1 em 100 piglins que nascem na floresta carmesim vira o rei (o distorcido, 1 em 100
  endermen da floresta distorcida). Trocar o bicho na hora de nascer pede um mixin e sorteia de novo a cada vez que o
  chunk carrega; aqui o rei nasce solto nessas florestas, com o peso do piglin (do enderman) e 1 chance em 100, o que
  dá quase o mesmo. Ferido, 1 vez em 7 ele para e cospe esporos: Infecção (2 de dano por segundo enquanto a vida for 3
  ou mais) em quem estiver a 3,5 blocos de onde cai; o distorcido infecta por mais tempo e dá Náusea no atingido. Os
  reis não pegam infecção. A textura animada do original (10 quadros) ficou só no primeiro, como a da Sombra.
- **Trouxa de esporos.** Na mão, salva da morte (vida 6, Antídoto por 20 s e Regeneração) e infecta quem estiver a 3,5
  blocos; não salva da morte que passa por invulnerabilidade (`/kill`, o vazio). O **Antídoto** tira infecção, veneno e
  Wither.
- **Presa da serpente.** Na mão secundária, dentro d'água: Resistência e Visão Noturna; gasta 1 a cada 8 s (750 no
  total).
- **Sombra domada.** Virou criatura própria (`tamed_shadow`), a que o chocalho de osso chama: 30 de vida e a bola
  **sem** Escuridão. Antes o chocalho chamava a Sombra selvagem com 30 de vida, e ela atirava a bola com Escuridão. A do
  ovo, sem dono, não caça ninguém; só revida.
- **Ovos e ninhos.** Os 4 ovos são blocos (aceitam água; os de serpente brilham). Quebrados por jogador fora do
  criativo, chocam a fera adulta; com Toque Suave, soltam o ovo. Os ninhos de fênix (palha e folhas, com o ovo no meio)
  aparecem nas badlands (1 em 170 chunks, 30%), os da fênix do vento nos picos acima de Y 120 (1 em 320, 30%), o ovo de
  serpente no fundo dos oceanos frios (1 em 250, 30%) e o de coral sobre blocos de coral no oceano quente, entre Y 40 e
  63 (60% dos chunks). As opções de raridade do original (1 a 3) ficaram na 1, a padrão. A palha do ninho (`hatch` no
  original) é um bloco que pega fogo fácil.
- **Fora:** os discos de outros autores (o lugar deles no saque ficou vazio, como nas outras feras) e as conquistas.

Goblins da taverna e da caravana do Goblins Tyranny:

- **Lojas.** O taverneiro e o mercador vendem pela tela de troca do jogo, no lugar das telas próprias com botões do
  original, sem estoque e sem experiência. O mercador sorteia o catálogo na primeira conversa e o guarda. A marca de
  quem já ganhou o chapéu de cogumelo (ensopado de cogumelos na mão, uma vez por jogador) é uma conquista escondida.
- **Música do bardo.** A faixa do original é de outro autor e ficou fora; no lugar, uma melodia de violão de bloco
  musical, que só toca com um jogador a 24 blocos e para durante a onda, como a do original.
- **Droblin.** Não entra na etiqueta dos goblins (é um bicho domado do jogador). A bola de cura virou um tipo da bola
  das feras; o item `healing_ball` continua no jogo, brilhante e sem uso, como no original, e sai de alguns baús.
- **Gobs bêbados.** Não usam o alerta do jogo (que chamaria todas as criaturas do mod); o ferido chama os bêbados a 16
  blocos e, ao entrar em luta, os goblins a 10, pelo alerta do acampamento. Dormir é o agachar dos outros goblins, e a
  gravação guarda.
- **Caneca.** Gasta o item ao empilhar (menos no criativo). As pilhas soltam as canecas que têm (1 a 4). Os itens de
  prato e de garrafa do original e a pilha `liquor_bottles_4` ficaram fora: os pratos e as garrafas seguem soltando a
  si mesmos.
- **Bebidas.** A ardente e a mortal só se bebem com fome, como no original.
- **Barris.** As bolas de fogo do barril ardente são a bola das feras, não uma entidade própria.
- **Cogumelo-trampolim.** Modelo parado (o original se mexia), sem o encantamento "boing"; o som de cogumelo sai ao
  cair nele, e não a cada passo.
- **Caravana.** Igual à do original (14 biomas, espaçamento 30, separação 15); o mapa do baú (2%) aponta para o
  acampamento goblin. O `goblins_spot` (casa, ruína, tenda e torre) ficou fora.

## O que a fatia 13 decidiu (23/12/2026, pode ser revisto)

- **Refeitos sobre a criatura do mod.** No original cada um estende o zumbi ou o esqueleto do jogo. Aqui a classe
  `Undead` refaz o que eles herdam, para continuar tudo guiado pelos dados do `Kind`: arco, fuga do sol e do lobo e
  virada em errante na neve fofa (esqueletos); aldeões, portas, reforço no difícil, líder, aldeão zumbi e virada em
  afogado (zumbis). A queima ao sol, a pancada sagrada e o veneno que não pega vêm das etiquetas do jogo.
- **Braços que sobem.** O modelo do original traz os dois pares de braços, e a textura esconde um. No primeiro alvo a
  textura troca para a de mira e **não volta mais**, como no original; aqui isso fica gravado.
- **Dois tiros.** Cinco esqueletos (Oco, da floresta escura, gélido, da savana e submerso) atiram no original uma flecha
  simples a cada 2,5 s, a até 10 blocos, sem som e sem olhar a dificuldade; os outros quatro usam o arco do jogo.
- **Submerso.** O golpe e o tiro dele têm a mesma prioridade, e o que entra primeiro fica até o alvo morrer. Quase sempre
  é o tiro, como no original.
- **Nascem sem luz de bloco nenhuma**, com chão embaixo, nos biomas, pesos e grupos do original. Os mineiros ficam nos
  biomas de caverna e usam capacete de ferro, que os protege do sol até gastar.
- **Saque.** O esqueleto da floresta escura não tinha tabela no original e usa a do outonal. O gélido tinha a tabela com
  outro nome (`frost_bitten_skeleton`) e por isso não soltava nada; aqui solta.
- **Fora:** a troca de zumbis da savana (o procedimento está vazio no original), pisar em ovo de tartaruga, a abóbora de
  Halloween, os filhotes (o original os descarta), a lança e o enregelamento, que são novidades do 26. Os lobos não os
  caçam por conta própria (no jogo eles procuram pela classe do esqueleto), mas os esqueletos fogem dos lobos.
- O Oco e o submerso não têm animação de ataque no original e continuam sem.

## O que a fatia 14 decidiu (23/12/2026, pode ser revisto)

- **O mithril fica fora.** Ele puxaria um sistema inteiro (minério, gás, canos, forno, gravação, infusão). Nas trocas,
  missões e saques, a barra vira **diamante**, a pepita vira **esmeralda**, a espada de mithril vira a de netherita e o
  musgo de mithril vira bloco de musgo. A loja não vende o que é desse sistema; as pedras de estimação viram 1 esmeralda, e
  o disco dele, o Relic do jogo.
- **Reputação.** Vai de -5 a 5 e fica gravada no jogador. No original há uma barra fixa na tela; aqui a mudança aparece por
  cima da barra de itens e o número está na loja e no quadro de missões.
- **Telas do jogo.** A loja abre na tela de troca dos aldeões (pedido do usuário em 25/12/2026; antes era o baú do jogo).
  O preço segue em reputação: a casa do pagamento já vem com a do jogador em fichas (`dwarf_reputation`, um item que só
  existe ali), que não saem dela nem voltam para a mochila; sem um ponto inteiro, aparece um aviso vermelho. As ofertas vão
  da mais barata para a mais cara, para a tela não pular de uma para outra quando a reputação não chega. As missões do rei
  usam o baú do jogo, com o que cada casa faz escrito no item, e a tela do golem é a do original.
- **Ferir e matar.** Levar um anão à metade da vida custa 1 ponto, e matá-lo, mais 1; ferir o rei leva a reputação ao
  fundo. O morto deixa um ovo se quem o matou ainda tem zero ou mais depois da primeira perda, e volta como esqueleto se
  tem -4 ou menos, como no original. Os vivos e o golem não soltam nada, também como lá.
- **Golem toupeira.** Montado com bloco de diamante (no original, de mithril) e abóbora esculpida por cima. A runa gasta
  vira 1 quartzo. Com os nomes dos autores do original (Chaosjuju, Paraste, Caillouxe) ele fica dourado, como lá.
- **Vilas.** Os 58 moldes são os do original, com os nossos ids e os blocos do mithril trocados: as lanternas viram a do
  jogo (as azuladas, a de alma), os potes, o pote decorado, o carpete de musgo de mithril, o de musgo, o boneco de treino, o
  suporte de armadura. O pote do jogo guarda uma pilha só; onde o saque original dava duas coisas, sai uma das duas.
- **Caverna.** O original escava um salão em volta da vila; a `DwarfCavern` foi refeita com a mesma margem (32), altura
  (24) e folga de rocha em cima (10). Ela não nasce onde cortaria uma cidade ancestral ou uma câmara de desafio.
- **Anões e golem não são monstros.** No original entram na cota de monstros; aqui na de criaturas, para não sumirem nem
  tirarem o lugar dos monstros. Os esqueletos continuam monstros.
- **Simplificado:** a tática de guarda de se esconder atrás de paredes e de cercar o alvo, o encontro da patrulha e a
  busca de casa (pela caixa da casa, e não bloco a bloco). O cuspe virou partículas, e o tambor toca sem vibrar.
- **Fora:** o corte de inteligência a distância (o jogo já faz o dele) e a cabeça do golem que segue o bloco minerado.

## O que a fatia 15 decidiu (23/12/2026, pode ser revisto)

- **Uma criatura cada, mansa ou selvagem.** No original a mantícora e o escorpião mansos são espécies à parte; aqui é a
  mesma com dono, e os números mudam ao domar.
- **O Covil das Serpes** é uma dimensão própria feita só com dados: ilhas no céu com a grama, a terra, a rocha e as
  árvores dele, névoa fixa e sem nascer nem pôr do sol. O portal de quartzo é construído na primeira visita do cajado, e o
  cajado só traz de volta dali. As serpes também nascem com o terreno. O coelho, a libélula e a cobra que nasciam lá não
  estão no porte.
- **Voo montado.** Pular bate as asas; mergulhar é avançar olhando mais de 45° para baixo (o original usa uma tecla
  própria). A velocidade tem teto de 1 bloco por tique, porque a conta do original dispararia.
- **Tamanho dos filhotes.** A caixa acompanha a idade, de 10% a 100%; no original ela ficava sempre a do adulto.
- **Armadura de cavalo na serpe** vale 5, 7 e 11 pontos (ferro, ouro e diamante), como no cavalo.
- **Escorpião filhote** é carregado pendurado na mão, como no original; agachar o joga. O jogo de hoje não deixa um bicho
  montar em jogador, então ele acompanha a posição.
- **Lobisomem.** A virada dói, mas não mata mais.
- **Golem gigante.** Aceita também as pedras e terras que o jogo ganhou depois, e a fornalha do corpo cai como fornalha
  (no original, como fogo). Sem `mobGriefing` ele se monta com blocos baratos e não mexe no mundo.
- **Mantícora do Nether** não queima, mas o sol tira 1 de vida da selvagem.
- **Ovos e saques.** Ovo de mantícora em 25% e de serpe em 10% (33% da mãe); garra de felino em 25% das mantícoras, porque
  os leões não estão no porte; corações das trevas e dos mortos-vivos em 10% do espectro e do esqueleto de prata, porque
  os cavalos hostis, que os davam, ficaram fora. O "bloco de fogo" que caía virou bola de fogo.
- **Fora:** amuletos, medalhão, pergaminhos, cajado de teleporte, larvas e os blocos do covil dos ogros (o original não os
  usa em nada que as 14 precisem). A receita do cajado com chifre de unicórnio também; ele sai da essência da luz.

## O que a fatia 16 decidiu (23/12/2026, pode ser revisto)

- **Dois erros antigos consertados** (commit `236c1e0`): a fatia 15 tinha deixado invisíveis as criaturas dos outros mods,
  e os 108 modelos vindos do GeckoLib estavam espelhados desde a fatia 2, com textura trocada nos cubos que têm uma imagem
  por face (goblins e orcs). O conversor `tools/Porte.java` já sai certo.
- **Nomes.** Ogre virou hobgoblin, cave_ogre virou ciclope das cavernas (`cave_cyclops`), hell_ogre virou
  `hell_hobgoblin` e golem virou `dirt_golem`, como você pediu. O goblin e o imp têm os ids `fang_goblin` e `fang_imp`,
  porque os nomes curtos já eram de outros mods. Lobisomem, esqueleto de prata, escorpião e fantasma são dos outros mods.
- **O verme roxo vem com o mundo nos desertos e nas planícies**, a seu pedido (25/12/2026; no original ele só sai do ovo). É raro, um a
  cada 250 pedaços do mundo desses biomas, nunca a menos de 400 blocos do centro nem colado a uma vila (`WildBeasts`). Só aparece em
  terreno ainda não explorado. O mímico toma o lugar de baús das masmorras e das estruturas, como lá.
- **Saque do verme roxo**, a seu pedido (25/12/2026; no original ele só dá experiência): duas a quatro garras pesadas, um ou dois frascos do
  ácido dele, três punhados do que engoliu (ouro, ametista, esmeralda ou diamante) e, uma vez em quatro, se um jogador o matou, o molde de
  netherita, que a garra de captura de netherita pede.
- **Corpo do verme.** Cada parte dele leva golpe onde está desenhada. O original fazia o cliente mandar as posições; aqui o
  servidor calcula os ossos pela animação, então ninguém trapaceia. Braços e partes não ficam no disco.
- **Mexer no mundo** depende de `mobGriefing`: o golem arrancar blocos e deixar entulho, o goblin roubar.
- **Goblin ladrão** com coisa roubada não some; morto, devolve. A cada 25 goblins nascidos, um traz um dardeiro.
- **Urso-coruja.** O filhote cresce no lugar; mergulho e nevasca poupam o dono, os outros bichos dele e os filhotes. O uivo
  é parado.
- **Mímico.** Engole o baú sem deixar bloco de marca; o tesouro é sorteado na morte; com tesouro dentro não some no
  pacífico; mastigando, ninguém o empurra.
- **Planta carnívora.** O broto também leva dano.
- **Som.** O passo do golem e do hobgoblin saía com volume 10 a 12, ouvido a mais de 150 blocos; aqui é 2.
- **Congelado** só vem do golem de gelo, do totem de gelo e da nevasca. O imp marca uma vez por investida.
- **Poção de peçonha** leva os ferrões do nosso escorpião (Mo'Creatures), já que os do Fangs ficaram fora.
- **Garra de captura** (25/12/2026, a seu pedido: dar serventia à garra pesada). Três garras pesadas e uma vara de pesca, como no original,
  e a de netherita na bancada de ferraria. O primeiro uso lança o gancho, que fere e prende; o segundo atira o alvo para onde você mira. O
  hobgoblin passou a soltar a garra pesada (zero ou uma), que no original só vem do urso-coruja, do shrike e do lobisomem. Quem nada
  empurra, como os chefes, só leva o golpe. O golpe do gancho é o da garra (3, ou 4 a de netherita), e o puxão vale inteiro: no original o
  golpe, dado depois do empurrão, o enfraquecia. Os dois encantamentos que só servem a ela ficaram fora.
- **Fora:** sela reforçada, machadinha, flecha veloz, armadilha de urso, equipamento de presa, de pelo e de
  escorpião, lanterna vil, bloco fantasma, os encantamentos e as conquistas: nenhum deles é preciso para as 15.

## O que as fatias 17 e 18 decidiram (23/12/2026, pode ser revisto)

- **23 criaturas, e não 31.** O pente fino tinha contado oito que não têm código no jar (veja `docs/PENTE-FINO.md`): a conta
  geral caiu de 2086 para 2048. O camaleão e o dodô são animais de verdade e ficaram fora, com a tinta e a armadura de
  camuflagem, que são do camaleão.
- **Nomes.** O goblin virou `primitive_goblin` e o mímico, `primitive_mimic`: os nomes curtos já eram de outros mods. Em
  português, para não confundir com os outros: goblin da maça e mímico do baú.
- **Nascimento.** Os pesos do original eram de uma lista só dele (MultiMob); somados aos monstros do jogo, ficaram em cerca de um
  quarto. O mineiro perdido conta como bicho de ambiente e some se ninguém o achar, até ser salvo.
- **Domadas** (gosma do tesouro, aranha filhote, creepers dos ovos): mão vazia senta e levanta. A aranha crescida leva o dono
  com a mão vazia; agachado, ela senta. O filhote sem dono e sem mãe segue solto.
- **Harpia.** Agachar não solta a presa: ela larga a 20 blocos, ferida ou com teto em cima.
- **Colosso flamejante.** A voz tem o tom fixo em 0,5, bem grave.
- **Creeper filhote** é desenhado na metade do tamanho, como a caixa dele. No original o desenho era o do adulto.
- **Baús marcados.** Um em cada 25 pedaços de mundo tenta pôr, até a altura 40, um baú que guarda mímico, armadilha ou
  tesouro. O orbe do mímico num baú vazio faz um mímico certo; no criativo, bater com o orbe marca uma surpresa. Depois de
  aberto, a marca some. O mímico olha para onde o baú olhava e usa a textura do baú do jogo, também a de Natal.
- **Mercadores.** Agachado, o clique não abre a loja. As últimas mercadorias de cada lista também são sorteadas (no original, um
  erro as deixava de fora). O homem-ovelha foge também do piglin zumbificado.
- **Espírito do bosque.** Aduba e planta em lugares sorteados, para o bosque se espalhar; plantar depende de `mobGriefing`.
  Ele tem a muda de toda árvore do jogo, até a do álamo, e a cor da árvore em que nasceu.
- **Ferramenta assombrada** criada de mãos vazias sorteia uma ferramenta em vez de sumir; a que perde a sua, some.
- **Maça goblin** aceita encantamento de espada. As aranhas contam como artrópodes (Ruína dos Artrópodes).

## O que as fatias 19 e 20 decidiram (24/12/2026, pode ser revisto)

- **Conta.** A Elokosa e a Uivante contam como uma criatura só nos pontos. Só entraram os itens que as criaturas deixam ou de
  que precisam: ficaram fora a lança, os blocos de palha e de acácia pintada, a Bênção de criativo, as conquistas e a
  brincadeira musical do Grutáceo.
- **Animação.** O passo das criaturas em Java virou fórmula dentro do modelo. As em GeckoLib trocam de gesto sem transição. A
  cauda da Elokosa, a barba e a saia do Escultor usam um atraso simples no lugar da corrente com física.
- **Partículas.** As da mão e da boca saem da posição do corpo (a da Naga, da boca do modelo).
- **Nada solto fica gravado no mundo:** marca de sol, fenda, espinho, rocha e coluna somem ao recarregar.
- **Congedíbula.** Cinco mordidas do sopro congelam. Os biomas estão listados um a um.
- **Umvuthana.** Uma classe só, com papéis. A tribo negocia pela loja do jogo; o Umvuthi recebe os 7 blocos de ouro na mão. As
  mágicas da Bênção saem do clique de mão vazia. A máscara na mão é o ícone plano; na cabeça, o modelo. A Visagem Solar nunca
  quebra. A zarabatana e o dardo ganharam nomes próprios (`umvuthana_blowgun`, `naga_dart`), porque os curtos já tinham dono.
- **Adaga da Naga.** Pelas costas o dano dobra, como diz o texto dela; a conta do original dava o triplo.
- **Naga** nasce só em praia de pedra e o **Lanterno** só na floresta escura. Ela persegue o jogador mesmo sem caminho por terra.
- **Nascimento.** Fora a Elokosa, que nasce nas copas, nenhuma nasce em cima de folha ou tronco. O Rochedo só nasce no mosteiro.
- **Rochedo.** Voando, procura o chão a cada meio segundo.
- **Elokosa.** A Maldição da Lua não tem ícone de efeito, e o Eclipse a impede. O salto sorteia 60 direções e 40 copas, com
  pausas, em vez de varrer 26 blocos em volta. O encantamento de saque aumenta a chance da pata (no original, por um deslize, diminuía).
- **Escultor.** O desafio se paga clicando com a Vara de Rochedo, sem a tela de troca. Recarregar o mundo cancela o desafio e deixa
  recomeçar de graça; quem já passou ainda leva o prêmio. Sair ou morrer reprova. Voar e se teleportar contam como trapaça pelo
  movimento que o servidor conhece (mais de 4 blocos de uma vez).
- **Manopla da Terra.** Dá os poderes direto, sem um efeito à parte; o buraco do túnel espera o jogador sair para fechar; não há
  pose especial de corpo.
- **Mosteiro.** A montagem é a do original, em três passadas (muros e torres, arremates, mobília), com as mesmas listas, pesos e
  regras de altura. Ela para nos oito chunks que o jogo constrói em volta da origem, e não em 140 blocos, para nenhuma ala sair
  cortada. Os barris que saem de um encaixe têm o saque que o molde pede: no original o jogo perdia o pedido e eles vinham
  vazios. O acabamento das escadas, que o original tem e não usa, ficou fora, com dois moldes sem uso. Uma janela aberta depois
  pode levar a mobília da parede, como lá.
- **Areia rastelada.** O rastelo só vem dos baús do mosteiro.

## O que a fatia 21 decidiu (24/12/2026, pode ser revisto)

- **Hipogrifo.** Nasce nas serras, colinas e terras áridas, com a cor do lugar, como no original. Sozinho ele não passa de 24 blocos
  acima do chão (lá subia sem parar) e, ao pousar, volta a ter peso (lá ficava boiando). As duas cores que só o autor usava ficaram
  fora; o dodô, com a fatia de melão reluzente, ficou.
- **Anfíptero.** Dá voltas de verdade em torno de um ponto, do lar ou do dono; no original o centro mudava a cada instante e ele
  tremia no lugar.
- **Hipocampo.** Nasce no oceano, um ou dois por vez, pelo sorteio comum do jogo; no original era uma peça do terreno.
- **Voo montado.** Subir e descer têm um limite de 0,9 bloco por tique, o mesmo de andar para a frente. As teclas do original (descer X,
  golpear G, soprar R) aparecem nas opções do jogo, na seção Montarias do Mystical Creatures.
- **Itens à parte.** A espada de hipogrifo, a de hipocampo, as flechas e o macuahuitl de anfíptero ficaram fora, pela regra de só trazer o
  que a criatura precisa. Dos dragões ficaram fora a forja, o aço de dragão, as armas de osso, as armaduras de escama, o bestiário, os
  cristais de invocação e a ração do modo criativo. Vieram as escamas, os ossos, o sangue, o coração, os crânios, os ensopados, a comida
  de dragão, a flauta, o chifre, o cajado e as armaduras deles.
- **Dragões.** Uma classe só para os três, com a tabela de vida, força e tamanho do original em cada idade. O sopro quebra no máximo um
  bloco por tique, no primeiro ponto em que ele bate; o raio é desenhado inteiro de uma vez. A câmera se afasta sozinha com o tamanho da
  montaria (lá era a tecla F7). Um ovo sem dono choca um filhote selvagem.
- **Medo de dragão.** Animais e aldeões fogem deles, como no original. O dragão de raio dorme de cabeça erguida: é a pose que o autor fez.
- **Prata, safira e cobre.** Não há prata nem safira no jogo: o monte de prata rende pepitas de ferro, a armadura de prata dos baús virou a
  de ferro, o minério de safira das cavernas de gelo virou lápis-lazúli e a safira dos baús, esmeralda. O cobre é o do próprio jogo.
- **Covis.** A caverna do adulto e o ninho do jovem são estruturas de verdade, achadas pelo `/locate`: `dragon_caves` e `dragon_roosts`,
  cada um a pelo menos 300 blocos de outro igual e a mais de 1000 blocos do centro do mundo, como lá. A raridade foi acertada para a mesma
  de lá. As cavernas não nascem em cima das vilas dos anões, das câmaras de desafio nem das cidades ancestrais.
- **Chão estragado.** O do sopro volta ao que era com o tempo; o dos covis fica.
- **Esqueletos e lírios.** Um esqueleto de dragão a cada 301 pedaços de mapa no deserto, na neve e na savana; os três lírios nos mesmos
  climas do original.

## O que a fatia 22 decidiu (24/12/2026, pode ser revisto)

- **Troll.** Nasce nas cavernas, a pelo menos dez blocos da superfície, e vira pedra ao sol, sem saque; a picareta desfaz a estátua. O
  golpe de lado joga a presa para onde ele está virado (no original os eixos saíam trocados).
- **Fantasma do cemitério.** O nome é outro porque já havia um Fantasma. Sai do baú do cemitério e da terra do cemitério, e o do baú
  guarda o tesouro de uma masmorra. Só para e some à luz do sol (o original olhava a luz de tocha por engano). O papel na mão faz as
  vezes do manuscrito do bestiário para virar a lista de compras assombrada.
- **Pixie.** Rouba uma pilha da mochila e larga tudo quando morre, uma vez só. No original ela podia ficar para sempre parada em cima da
  cabeça do jogador, a um fio do alcance; aqui ela alcança.
- **Cocatriz.** Vai até onde a presa a veja quando o caminho está livre (o teste do original estava ao contrário). Quem mexe com uma galinha
  arranja briga com as cocatrizes de perto, e quem mexe com um aldeão, com os anfípteros.
- **Górgona.** Petrifica quem cruza o olhar com o dela a até quinze blocos; quem está cego, vendado ou de costas escapa, e com esses ela
  luta de perto. Persegue qualquer criatura, como no original. O jogador morre e deixa a própria estátua, a não ser que um totem o salve.
  A cabeça serve uma vez.
- **Sereia.** O feitiço fica preso a cada ouvinte e cede a outra sereia; o do jogador só ele recebe. Um só caminho de andar e nadar, no
  lugar dos dois que o original trocava a todo momento. A vista avermelhada usa as mesmas cores do original, descontada a saturação que
  o jogo hoje tem fixa.
- **Ave estinfália.** A prova da linha de visão do original estava ao contrário (só atirava através de paredes), e a do voo também; aqui
  as duas estão certas. Quem mata uma passa a ser temido pelo bando inteiro.
- **Aparições na tela.** A do fantasma e a da sereia contam com a câmera do jogo de hoje, que olha para o outro lado.
- **Ciclope.** Só escolhe um golpe quando está parado de fazer outro, e não vira o corpo enquanto come. Uma flecha no olho o cega para
  sempre: daí em diante só percebe quem está a até seis blocos. Quem fere uma ovelha perto dele arranja briga.
- **Verme da morte.** A dinamite engolida explode uma vez e o mata (no original explodia a cada tick). A areia que ele levanta continua
  sendo o bloco que era, e fica firme enquanto alguém o monta. Dentro dela ele não pesa nada.
- **Serpente marinha.** O salto tem mesmo um intervalo, as bolhas funcionam e perseguem o alvo, e escamas e presas saem conforme o
  tamanho dela. O barco que ela parte devolve três tábuas da madeira dele e dois gravetos.
- **Hidra.** As cabeças abrem em leque por uma conta só, de uma a nove. Enquanto tiver mais de uma, golpe nenhum a mata; o corte
  queimado não cresce de volta, e a última cabeça sempre brota em duas.
- **Olho e coração.** Na mão, o olho do ciclope enfraquece os monstros a até quinze blocos e se gasta aos poucos. O coração da hidra
  cura da barra de atalhos, mais depressa quanto mais ferido está o dono.
- **Estátua.** Fica com a textura da própria criatura, preenchida de pedra; no original era uma pedra lisa esticada. O troll e a hidra
  usam a textura de pedra que o autor fez para eles.
- **Onde moram.** As seis moradas têm planta própria deste mod, feita em código (`BeastLair` e `BeastHome`), e não os arquivos de
  estrutura do original: a caverna do ciclope, com curral e tesouro; a toca da hidra, no pântano; a vila das pixies, no bosque; a
  ilha das sereias; o templo da górgona, com a cripta e gente de pedra; e o cemitério, com o jazigo do baú amaldiçoado. O que há nos
  baús também foi escolhido aqui.
- **As que nascem com o mundo.** O verme no deserto, a serpente no mar, o bando de aves no pântano e o ciclope com as ovelhas dele nos
  campos vêm com o pedaço do mundo em que moram (`WildBeasts`), e não somem. Nem elas nem as moradas perigosas ficam a menos de 400
  blocos do centro do mundo.

## O que a fatia 23 decidiu (24/12/2026, pode ser revisto)

- **Os do pavor obedecem.** Cada um segue quem o chamou, briga por ele e volta ao pó quando a rainha morre. O lich e a rainha não passam
  de um limite de servos, e quem eles chamam nasce à vista deles, nunca do outro lado de uma parede. Saem da terra com o gesto do
  original, e nenhum briga com outro morto do pavor.
- **Rainha.** No original ela não tinha luta nenhuma: só o corpo, a barra e a espada. Aqui ela dorme no mausoléu até alguém encostar a
  chave nela, e a luta é deste mod: a espada em arco, a saraivada de caveiras, a fileira de cravos de gelo, o chamado e, da metade da vida
  para baixo, a nevasca, que só gela quem ela enxerga. Um golpe tira no máximo um décimo da vida dela. Sem ninguém para enfrentar, ela
  volta ao trono e se refaz.
- **Chave.** O lich a larga quando um jogador o mata (no original, uma vez em dez, e não servia para nada); também se faz com oito cacos
  e uma safira.
- **Cavaleiro.** Um em cada três já vem montado, e um dos dois do mausoléu também pode vir. O cavalo só existe com ele.
- **Lich.** Solta caveiras que perseguem o alvo e chama reforços; o cajado dele faz o mesmo na mão de quem o tomar, contra os monstros.
- **Mausoléu.** Planta própria, como as outras moradas: uma nave de ardósia e gelo azul nos campos de neve, com seis túmulos e o trono.
- **Colônia.** O que uma colônia sabe (a planta, os moradores, quanto confia em cada jogador e contra quem está brigando) fica gravado com o
  mundo. Ela começa odiando todo mundo; de 25 pontos em diante tolera, de 50 em diante negocia e de 75 em diante obedece ao cajado. Resina
  largada perto de uma operária vale cinco pontos; bater e matar custam caro. Essa conta é a do original. Lá o cajado abria uma tela para mexer
  nas salas; aqui ele conta como a colônia anda e manda a rainha parar ou voltar a pôr.
- **Trabalho.** Elas andam pela planta do formigueiro, de ponto em ponto, em vez de procurar caminho às cegas. A operária carrega ovos e
  larvas para o berçário, colhe plantas de dia, junta o que está largado e enche os casulos do celeiro; o soldado escolta uma operária;
  a sentinela sai, se enterra e agarra quem passa; a princesa toma sol e voa. Nada disso quebra bloco com `mobGriefing` desligado.
  Elas escalam paredes; no teto, ou quando desistem de aonde iam, largam a parede (até 25/12/2026 podiam ficar presas lá em cima).
- **Infância.** O ovo só choca debaixo de um teto. Larva e pupa duram dez minutos cada uma e não saem do lugar.
- **Rainha myrmex.** Duas princesas de voo se casam longe de outra colônia, uma vira rainha e cava um formigueiro pequeno, com a planta
  deste mod. A que sai do ovo que um jogador pôs no chão já nasce obedecendo a ele.
- **Trocas.** Cada casta tem a sua lista, e a moeda é a resina da raça dela. As listas e os preços são deste mod.
- **Voadora.** É o enxame em item: cinco delas brigam um minuto e meio por quem as soltou.
- **Formigueiro.** O grande vem com o mundo, no deserto e na selva: o salão da rainha, quatro salas, duas rampas até a superfície, quinze
  moradores, quatro ovos, uma larva, uma pupa e os casulos cheios.

## O que a fatia 24 decidiu (24/12/2026, pode ser revisto)

- **Doma.** Atroxiia, Raevyx, Volitans e Ignivorus não aceitam comida de pé: com pouca vida caem no chão (60 pontos; o Ignivorus, 150), e
  aí é que comem da mão. Quem demora vê o dragão se levantar. Os outros quatro se rendem à comida que cada um gosta. Selvagens, só o
  Varasuchus e o Volitans atacam quem passa; os outros se defendem.
- **Ordens e montaria.** Agachado e de mão vazia, o dono troca entre ficar, seguir e andar solto; de mão vazia, monta. O Atroxiia, o
  Cindervane e o Stegonaut precisam de sela e levam baú; no Cindervane cabem dois. As teclas são as três das outras montarias mais uma
  nova, V, o golpe especial.
- **Golpes.** Todo golpe tem o tempo da animação do original. O dragão solto escolhe pela distância e por onde está (chão, ar, água).
- **Ovos.** Macho e fêmea põem um ovo, que racha duas vezes antes de chocar; o do Raevyx anda mais depressa na trovoada. O Nulljaw não põe
  ovo, o filhote nasce pronto. A comida faz o filhote crescer mais cedo.
- **Raridade.** Os grandes nascem com cerca de um terço do peso do original, que contava com um mundo só deles; aqui dividem os biomas com
  mais duzentas criaturas. O Ignivorus e o Varasuchus não nascem soltos: cada um tem o seu ninho.
- **Moradas.** A cratera do Ignivorus nos campos, o charco do Varasuchus na beira d'água e a casa da Ivy na mata, com a planta deste mod.
  Nos ninhos há um baú e, às vezes, um ovo.
- **Ivy.** No original ela era recrutada numa conversa por telas e tinha um inventário próprio. Aqui conta a confiança: depois de oito
  negócios, quem se agacha e a chama tem companhia. Ela luta com os punhos ou com a espada que receber, esquiva, come o que lhe dão, e
  quando cai espera o dono levantá-la por um minuto e meio. Quem bate nela fica dois minutos sem negócio. As listas, os preços e as falas
  são deste mod.
- **Mossback.** Vai na mão e pode ser atirado; onde cai solta a nuvem que envenena, enjoa e cega. O filhote não aguenta a queda. Come grãos
  de cacau, escolha deste mod.
- **Moop.** Peixe de cardume, vai no balde.
- **Voo dos bichos de montaria.** O servidor que não permite voar expulsava quem pairasse montado; todas as montarias voadoras do Ice and
  Fire e do Saint's Dragons agora se declaram como tal.
- **Giros.** A conta do jogo que vira um ângulo aos poucos derruba o servidor quando parte do zero negativo. O mod todo passou a usar a
  dele (`Nudge`), inclusive nos anões, nos goblins, na Naga, na sereia, nos myrmex e nos dragões mortos.
- **Crédito.** O Saint's Dragons é de Leon Saint, com licença MIT (https://github.com/LilRicefield/saints-dragons). Modelos, texturas e
  sons são dele; o comportamento foi reescrito.

## O que a fatia 25 decidiu (24/12/2026, pode ser revisto)

- **Sea Dwellers.** O mod reserva todos os direitos, então dele ficou só a ideia de um dragão do oceano que faz pedidos e de um povo do mar
  que troca coisas. Os modelos, as texturas, as animações, os pedidos, as trocas e as moradas são deste mod, desenhados por programa.
- **Thalassophobia.** O próprio jar declara a Academic Free License 3.0. Vieram os modelos, as texturas e os sons das catorze; o
  comportamento foi reescrito. Os outros animais marinhos dele (peixes, baleias e répteis reais) não são míticos e ficaram fora.
- **Leviatãs.** Os três rondam o fundo, um a cada 192 blocos e nunca a menos de 400 do centro do mundo. Eles cercam a presa, investem, mordem
  todos os que couberem na boca, passam reto e voltam. Partem barcos e, onde o mundo deixa, quebram vidro e coisas fracas. Quem mata uma
  presa fica um minuto sem caçar.
- **Colossoteus.** O sonar só anda dentro d'água. Perto da tona ele salta. Quem fere o filhote fica marcado, e a mãe ouve de longe. No
  original o filhote era outra criatura; aqui é o mesmo bicho, que cresce em três dias de jogo.
- **Seco.** Quem é peixe perde o fôlego fora d'água. O dragão e o mermorfo aguentam, e o mermorfo se arrasta.
- **Maka maka, megastar, bathotrap e lesma** nascem no fundo, e não no meio da água. No original várias delas tinham uma criatura à parte só
  para nascer ou para outra pose; aqui é uma só, que muda de forma.
- **Fantasma do mar.** Some de dia quando não há ninguém perto, a não ser que tenha nome ou já seja de alguém.
- **Dragão do oceano.** Dez pedidos, um depois do outro, cada um pago. Quem cumpre todos vira amigo: ele não o ataca mais e lhe dá o poder do
  canal enquanto estiver perto.
- **Mermorfos.** Três povos (água quente, temperada e fria) e seis ofícios. Cada um compra uma coisa e vende outras, até
  dezesseis vezes seguidas, e recupera uma por minuto.
  Bater num deles ou quebrar o que é da vila deixa os de perto com raiva por cinco minutos. O Coração do Mar transforma um aldeão em
  mermorfo, e um mermorfo em aldeão.
- **Moradas.** A vila dos mermorfos, com as quatro cúpulas, e a gruta do dragão, as duas com a planta deste mod. Querem o fundo quase plano e
  onze blocos de água por cima.
- **Raridade.** Como na fatia 24, os pesos são um terço dos do original.
- **Ficaram fora** os fósseis e os crânios de enfeite que o Thalassophobia põe no mundo como criaturas; aqui eles são só itens.
- **Volitans.** O dragão do mar da fatia 24 nunca nascia sozinho, porque o jogo procurava chão firme para ele. Corrigido: toda criatura cuja
  regra é a água agora nasce dentro dela.

## O que a fatia 26 decidiu (24/12/2026, pode ser revisto)

- **Alex's Mobs.** O próprio jar declara a LGPL. Vieram os modelos, as texturas e os sons; o comportamento foi reescrito. As 31 criaturas
  míticas dele somam 192 pontos e foram divididas em três fatias de 62, 64 e 66.
- **Vidente.** No original ele só nasce encostado na borda do mundo, a trinta milhões de blocos. Aqui nasce, raro, a partir de dois mil
  blocos do começo do mundo. Fica escondido num rasgo, sem poder ser tocado, e sai quando alguém chega a nove blocos.
- **Verme do vazio.** Não nasce sozinho: o verme misterioso, jogado abaixo do End, o chama. Cada pedaço do corpo tem a própria vida; quebrado
  um, o que vinha atrás vira outro verme, com metade da vida e sem despojos. O que o verme solta fica parado no ar.
- **Talhador dimensional.** Cinco segundos talhando o ar abrem um rasgo que leva ao lugar onde o jogador renasce.
- **Laviatã.** Leva quatro na carapaça e só obedece com o cabresto. A sela e o cabresto são feitos com o que o straddler solta. Quinze segundos
  de água o endurecem para sempre, e aí ele aguenta mais e solta obsidiana. As larvas de mosquito o põem para namorar.
- **Mosquito e mosco.** A mistura distorcida adoece o mosquito, que oito segundos depois vira um mosco; beber de um enderman também o adoece.
  No original quem o adoece é o mungo com cogumelos distorcidos, que chega na fatia 27.
- **Receitas próprias.** O original usa a mosca, a larva dela e o creme do mimicube, que não existem aqui ou chegam depois: a larva de
  mosquito, a mistura distorcida, o verme misterioso, a sela e o canhão de hemolinfa têm receitas deste mod.
- **Armas de bolsa.** O borrifador de sangue e o canhão de hemolinfa não quebram: vazios, enchem de novo com a bolsa certa do inventário.
- **Ficaram fora**, como itens à parte, a prancha de straddler, a mesa de transmutação e a efígie do vidente.
- **Raridade.** Como nas fatias 24 e 25, os pesos são menores que os do original, para caber com as outras criaturas do Nether.

## O que a fatia 27 decidiu (24/12/2026, pode ser revisto)

- **Enderiófago.** Prende-se à presa e passa a gripe do End, que estoura em filhotes dele quando acaba. O capsídeo é um item, não um bloco: as
  trocas que ele fazia pousado no chão do End viraram receitas.
- **Mimicreme.** Na outra mão, devolve um quarto da resistência do item gasto. É o que o canhão de hemolinfa da fatia 26 passou a pedir, e o
  verme misterioso agora leva o capsídeo, a larva de mosquito e um olho de ender.
- **Skreecher e guardião.** Pendurado no teto, bate palmas até o guardião vir, uma vez só na vida. A alma dele vira um gritador de sculk, e o
  tendão do murmur vira guias: são receitas deste mod.
- **Minerador fantasma.** Bate na pedra que esconde o minério e as rachaduras aparecem de verdade, mas a pedra nunca quebra. A picareta que ele
  solta guarda o que não cabe no inventário.
- **Mungo.** Estourado, muda também o bioma em volta, e a batata venenosa desfaz. O dos cogumelos distorcidos é quem adoece o mosquito
  carmesim, como no original; a mistura distorcida da fatia 26 continua servindo.
- **Cosmaw.** Quem ele apanha no vazio é solto pendurado logo abaixo dele, no chão firme, e não em cima do lombo.
- **Ficaram fora**, como itens à parte, o chicote de tendão, o foguete de enderiófago e o bumerangue de sculk; e também as duas texturas de
  brincadeira, a do sapo e a dos sapatos do mungo.

## O que a fatia 28 decidiu (25/12/2026, pode ser revisto)

- **Bunfungo.** Nasce de vez em quando na ilha dos cogumelos, e também de um coelho que recebe os esporos do mungo e cresce.
- **Centopeia.** É uma cabeça e de cinco a oito pedaços, como a serpente de ossos: ferir qualquer pedaço dói nela inteira.
- **Guster.** No deserto só nasce com o tempo fechado. O item que soprava, o gustmaker, ficou de fora; a areia de bolso veio.
- **Urso-do-mar.** Nasce no oceano, mas é muito raro. O círculo se risca na areia com um graveto, em qualquer dia do ano, e o sombreiro tem uma
  receita deste mod (trigo e corante vermelho).
- **Tusklin.** Corcoveia depois de três segundos, ou de oito com os sapatos; no Nether vira hoglin.
- **Pássaro do sol.** A maldição só cai em quem o fere, e o brilho dele soma luz ao que está atrás em vez de cobrir.
- **Ficaram fora**, como itens à parte, o chapéu de novidade e o gustmaker; e também a textura de brincadeira do guster e a do sombreiro.
- **Consertos nas fatias de antes.** Os filhotes de laviatã, endergrade, cosmaw, mungo e sapo distorcido eram desenhados do tamanho dos adultos: agora
  encolhem e têm a cabeça maior, como no original. O minerador fantasma, com o presente na mão, às vezes subia até o teto da caverna e não achava
  o minério: agora atravessa a pedra até ele.

## O que a fatia 29 decidiu (25/12/2026, pode ser revisto)

- **Baleia do End.** Só o dono monta nela e tira a sela.
- **Yeti das Geleiras.** Leva esse nome para não se confundir com o yeti do Luminous Beasts, que já estava aqui.
- **Ribbits.** Só nascem na vila do brejo. A planta da vila é deste mod, não os arquivos do original: seis casas de cogumelo em volta de uma praça
  de tábuas sobre estacas, com horta e tanque, longe das vilas do jogo, e baús com conteúdo próprio. A distância entre elas é a do original. Da banda se ouvem
  só os instrumentos que alguém está tocando ali perto, e a maraca do jogador entra junto.
- **Abelhas do Bee Queen.** O mod reserva os direitos, então a guardiã e a domada têm modelo, animações e texturas feitos aqui, por script. O
  feromônio da rainha tem receita deste mod (favo, garrafa de mel e uma flor), e um ninho cheio de mel derrubado pode soltar uma guardiã.
- **Pesos de nascimento** foram trazidos para a medida das tabelas daqui, para essas criaturas não tomarem o lugar das outras.
- **Ficaram fora** as peles de brincadeira do sporeling, a variante e o chapéu comemorativos dos ribbits e os blocos e itens que nenhuma criatura
  usa (portas, cercas, escadas, vitória-régia gigante e outros). O mergulhão e o lagarto do Creatures and Beasts são bichos comuns, não míticos.
- **Consertos nas fatias de antes.** O jogo não deixa nada subir num jogador, então a gosma-cérebro (fatia 17) nunca grudava na cabeça dele: agora gruda.
  O lagarto larápio e as montarias que buscam comida no chão às vezes paravam a um bloco do item e ficavam olhando: agora vão até ele. E o ovo de
  criatura usado num adulto não fazia nada nas criaturas que cruzam: agora dá um filhote da mesma cor.

## O que a fatia 30 decidiu (25/12/2026, pode ser revisto)

- **As quatro aranhas que faltavam na conta.** A da taiga, a da bétula, a da savana e a do brejo também são do Spider Overhaul e entraram: mais 16
  pontos na conta geral.
- **As fênix.** A do Luminous Beasts continua sendo outra ave. As daqui são mansas, põem-se à sela, voam com quem monta e têm filhote com
  ambrosia. Só há fênix onde há ninho, e o ninho é raro. O ovo adormecido está no
  ninho, ou sai da bancada, de qualquer ovo de fênix; a que nasce dele depende do lugar em que choca, e a do crepúsculo só sai na noite de lua cheia.
- **As aranhas do jogo ficam.** O original troca as aranhas comuns pelas dele em cada bioma; aqui as novas nascem ao lado das comuns, com peso
  menor. O modelo com cara de aranha do jogo, que é opção de configuração lá, ficou fora.
- **Ninho na bétula.** No original vem em árvores prontas; aqui ele se crava nos troncos de bétula que o mundo já tem.
- **Aranha realista.** Vem adulta. O estágio de filhote, os sacos de ovos e a versão de brincadeira ficaram fora.
- **Ícone da necrose** e as receitas da poção do escorregão são deste mod.

## O que as fatias 31 e 32 decidiram (25/12/2026, pode ser revisto)

- **Duas fatias de uma vez.** Os dezoito dividem quase tudo (o olhar, o teleporte, o bloco na mão), então as duas partes foram feitas juntas.
- **Os endermen do jogo ficam.** O original tira o enderman comum dos biomas que têm um dele; aqui os novos nascem ao lado dos comuns.
- **O escaravelho e o espírito** ganharam ovo gerador, como no original, e entram na contagem de criaturas (343), mas não somam pontos: o pente fino contava 21.
- **Flechas.** Os que não se teleportam (o do End e o das ilhas do End) levam a flecha; no original eles são imunes a ela.
- **Mascotes.** Saem da pérola ancestral, já com dono, e voltam para dentro dela com um toque do dono, com a vida, o nome e o que mais tinham. O que sai
  do ovo gerador fica com o primeiro que encostar nele. A pérola ancestral vem do enderman das ilhas do End.
- **Pérolas.** As oito são uma entidade só, e o item diz o que ela faz. Não seguram pedaços do mundo carregados enquanto voam, como a do jogo faz.
- **Quem não sai do lugar.** Chefes, e tudo o que o jogo e os outros mods marcam como "não se teleporta", não são atirados longe por nada daqui.
- **Peles que se mexem.** As do vale das almas e a do espírito, que lá são texturas animadas, viram quadros trocados pelo desenho.
- **O escudo dos goblins** (fatia 10) ficava torto em primeira pessoa ao aparar, porque o jogo só poupa do gesto de espada os itens da classe de escudo dele. Os
  dois escudos do mod agora são dessa classe.

## Licenças dos mods de origem (lidas em 23/12/2026)

O `fabric.mod.json` diz "porte particular, sem distribuição", mas o repositório no GitHub é **público**, então as texturas,
os modelos e os sons ficam à vista de qualquer um. O que cada mod declara no próprio jar:

| licença | mods |
|---|---|
| todos os direitos reservados | Luminous Beasts, Luminous Overworld, The Orcs, Imps & Demons, Creep & Crop, Goblins Tyranny, Dwarfs Tyranny, Gnyfty Gnomes, Mythic Mounts, Enderman Overhaul, Exotic Birds, Sea Dwellers, Bee Queen, Realistic Spider, Spider Overhaul |
| própria do autor | Mowzie's Mobs |
| não declara | Mo'Creatures, Primitive Mobs, Familiar Fauna, tral, Rich's Races: Wood Elves |
| livre (MIT, LGPL, GPL, AFL) | Legendary Creatures, Ghosts, Fangs n' Claws, Ice and Fire, Alex's Mobs, Saint's Dragons, Thalassophobia, Creatures and Beasts, Ribbits, Snuffles |

Fechar o repositório ou pedir permissão aos autores é decisão sua; o porte não muda por causa disso.

## Inventário

Legenda do tamanho do comportamento: **P** pequeno, **M** médio, **G** grande (ver a conta). "Fazer" é o que falta além
dos dados, que as fatias 1 e 2 já trouxeram para todas.

### Luminous Beasts (NeoForge 1.21.1, MCreator + GeckoLib; todas `Monster`) — 37 (13 feitas na fatia 5, 15 na 6, 9 na 12)

Todas: ataque especial em área com atraso (18 delas), fases por vida, morte com animação segurada, textura de brilho
(`*glow.png`), que o porte usa nas feras da fatia 6. Saque: troféu ou disco + item-assinatura 40% (fatia 10). Spawn de noite,
peso 1 a 3, grupo 1.

| criatura | original | fazer | tam. |
|---|---|---|---|
| yeti | Yeti | área (17 t, raio 4), combo no 4º golpe, fase 50% com bolas de neve congelantes; anda em neve fofa | G |
| arid_yeti | Arid Yeti | igual ao yeti, bola de terra (lentidão) | P |
| tree_ent | Tree Ent | área (17 t, raio 4), quebra folhas (desligado no original) | M |
| cherry_tree_ent | Cherry Tree Ent | igual ao tree_ent, no bosque de cerejeiras; só na sombra (luz do céu até 7), a qualquer hora; textura `raretreeent` | P |
| gilded_ent | Gilded Tree Ent | golpe próprio de 12; solta ouro a cada 25 de vida; textura certa é `gilded_tree_ent` | M |
| mummy | Mummy | maldição pela textura, 2 fases "change" (cura 20, troca a maldição) | M |
| red_mummy | Red Mummy | igual à mummy | P |
| bone_stalker | Bone Stalker | área rápida + Escuridão, invisível e salto, invoca 2 Sombras duas vezes | G |
| bogged_bone_stalker | Bogged Bone Stalker | igual, com Sombra do pântano; modelo certo é `rarebonestalker` | M |
| shadow | Shadow | voadora, 20 de vida, atira bola assombrada (Escuridão por 7 s); só invocada; modelo `stalker`; a textura é animada (8 quadros), por enquanto só o primeiro | M |
| bogged_shadow | Bogged Shadow | igual à Sombra | P |
| ember | Ember | golpe com 40% de fogo; só invocado | P |
| soul_ember | Soul Ember | igual ao ember | P |
| the_furnace | The Furnace | pancada lenta (35 t, raio 5,5), 3 fases invocando embers, imune a flechas, sons próprios | G |
| soul_furnace | Soul Furnace | igual, com soul embers | P |
| horseless_headsman | Horseless Headsman | área (25 t), pancada lenta a 50%, regeneração, lacaios sem parar; lua fase 1 | G |
| scarecrow | The Scarecrow | igual ao headsman, lacaios espantalho | P |
| pumpkin_minion | Pumpkin Minion | só invocado (morto-vivo) | P |
| scarecrow_minion | Scarecrow Minion | só invocado | P |
| hermit_king | Hermit King | área (10 t), fase escondida invulnerável + 2 caranguejos | G |
| golden_hermit_king | Golden Hermit King | igual, 4 caranguejos | P |
| sand_crab | Sand Crab | só invocado | P |
| piglin_executioner | Piglin Executioner | área (25 t), pancada lenta, 4 piglins | G |
| basalt_executioner | Basalt Executioner | igual, 5 piglins | P |
| vile_gator | Vile Gator | área curta + veneno e pulo, Golfinho na água | M |
| frigid_gator | Frigid Gator | igual, com lentidão | P |
| witch_doctor | Witch Doctor | feitiço (veneno) a cada 60 t, fuga invisível, 2 fases com zumbis e aranhas | G |
| woodland_witch_doctor | Woodland Witch Doctor | feitiço verde (veneno + lentidão), mais lacaios | P |
| phoenix | Phoenix | voa e atira bolas de fogo de longe; renasce filhote; só do ovo e do ninho (fatia 12) | G |
| baby_phoenix | Baby Phoenix | igual, mais fraco; morre de vez e solta o saque | (na fênix) |
| wind_phoenix | Wind Phoenix | igual, bola de vento que joga longe | M |
| baby_wind_phoenix | Baby Wind Phoenix | igual ao filhote | (na fênix do vento) |
| sea_viper | Sea Viper | nada, seca fora d'água, rugido a 50%, cegueira na mordida | M |
| coral_sea_viper | Coral Sea Viper | igual, rugido mais forte | P |
| crimson_mushlin_king | Crimson Mushlin King | cospe esporos (infecção) quando ferido; floresta carmesim | G |
| warped_mushlin_king | Warped Mushlin King | igual, infecção distorcida e náusea; floresta distorcida | M |
| tamed_shadow | Tamed Shadow | a Sombra do chocalho de osso, bola sem Escuridão | P |

### Luminous Overworld (NeoForge 1.21.1, MCreator + GeckoLib; zumbi e esqueleto do jogo) — 16 (feitas na fatia 13)

As feras que ele repete do Luminous Beasts ficam como estão; só entra o que é dele. Todas têm 25 de vida, 2 de armadura e
0,22 de velocidade; os esqueletos batem 4 e os zumbis 3.

| criatura | original | comportamento (feito) | tam. |
|---|---|---|---|
| hollow | HollowEntity | molde do esqueleto; flecha simples, a até 10 blocos | M |
| auburn_skeleton | AuburnSkeletonEntity | arco do jogo | P |
| auburn_zombie | AuburnZombieEntity | zumbi do jogo | P |
| cherry_skeleton | CherrySkeletonEntity | arco do jogo | P |
| cherry_zombie | CherryZombieEntity | zumbi do jogo | P |
| dark_oak_skeleton | DarkOakSkeletonEntity | flecha simples | P |
| dark_oak_zombie | DarkOakZombieEntity | zumbi do jogo; boia | P |
| frigid_skeleton | FrigidSkeletonEntity | flecha simples | P |
| frigid_zombie | FrigidZombieEntity | zumbi do jogo | P |
| miner_skeleton | MinerSkeletonEntity | arco do jogo; capacete de ferro, só em caverna | P |
| miner_zombie | MinerZombieEntity | zumbi do jogo; capacete de ferro, só em caverna | P |
| savannah_skeleton | SavannahSkeletonEntity | flecha simples | P |
| savannah_zombie | SavannahZombieEntity | zumbi do jogo | P |
| swamp_skeleton | SwampSkeletonEntity | arco do jogo | P |
| swamp_zombie | SwampZombieEntity | zumbi do jogo; boia | P |
| sunken_skeleton | SunkenSkeletonEntity | 3 cores; flecha simples ou soco de perto | P |

### Dwarfs Tyranny (NeoForge 1.21.1, MCreator + GeckoLib) — 13 (feitas na fatia 14)

Todos andam a 0,2. Os esqueletos têm 80% dos números dos vivos.

| criatura | original | comportamento (feito) | tam. |
|---|---|---|---|
| dwarf_king | DwarfKingEntity | 80 de vida, 12 de dano; soco no chão, missões, líder da patrulha | G |
| dwarf_guard | DwarfGuardEntity | 40 de vida, 7 de dano; caça monstros e odiados, pedra em quem não alcança | G |
| dwarf_blacksmith | DwarfBlacksmithEntity | loja de runas e armaduras; trabalha na forja | M |
| dwarf_villager | DwarfVillagerEntity | pede gema, conversa, leva o alarme ao tambor; 68 aparências | M |
| dwarf_innkeeper | DwarfInnkeeperEntity | loja de comida, corantes e materiais | P |
| dwarf_jeweler | DwarfJewelerEntity | loja de gemas; pede gema | P |
| skeleton_dwarf_king | SkeletonDwarfKingEntity | na metade da vida chama 2 guardas e se fortalece; ronda noturna | G |
| skeleton_dwarf_guard | SkeletonDwarfGuardEntity | segue o rei ou o dono da coroa | M |
| skeleton_dwarf_blacksmith | SkeletonDwarfBlacksmithEntity | arremessa o martelo | M |
| skeleton_dwarf_villager | SkeletonDwarfVillagerEntity | corpo a corpo | P |
| skeleton_dwarf_innkeeper | SkeletonDwarfInnkeeperEntity | acende o barril e explode | M |
| skeleton_dwarf_jeweler | SkeletonDwarfJewelerEntity | só foge | P |
| golem_mole | GolemMoleEntity | do jogador; runas de minerar, coletar e lutar, 12 casas | G |

### Mo'Creatures (Forge 1.12, modelos em Java) — 14 (feitas na fatia 15)

| criatura | original | comportamento (feito) | tam. |
|---|---|---|---|
| green_ogre, cave_ogre, fire_ogre | MoCEntityGreenOgre, CaveOgre, FireOgre | uma ou duas cabeças; a pancada no chão racha os blocos fracos (o de fogo incendeia); só caçam no escuro | M, M, M |
| wraith, flame_wraith | MoCEntityWraith, FlameWraith | pairam entre 3 e 10 blocos; o de fogo incendeia e definha ao sol | M, M |
| hell_rat | MoCEntityHellRat | escala; chama a matilha | P |
| mini_golem | MoCEntityMiniGolem | arranca um bloco, ergue e arremessa | P |
| silver_skeleton | MoCEntitySilverSkeleton | corre com alvo, duas espadas | M |
| werewolf | MoCEntityWerewolf | gente de dia, lobo à noite; só prata fere de verdade; o de fogo incendeia | G |
| big_golem | MoCEntityGolem | monta-se com 23 blocos do mundo, atira os braços, só se fere de peito aberto, explode | G |
| ent | MoCEntityEnt | só machado e fogo o ferem; planta flores e mudas, atrai bichos pequenos | M |
| manticore | MoCEntityManticore, PetManticore | 4 tipos pelo bioma, ferroada de fogo, lentidão ou veneno; mansa: sela, baú de 18, voo, fantasma | G |
| scorpion | MoCEntityScorpion, PetScorpion | 5 tipos; mãe com filhotes, carregado na mão, montaria que pula, essências | M |
| wyvern | MoCEntityWyvern | 12 tipos; mansa: sela, baú, armadura, voo, transformação da mãe pelas essências, fantasma | G |

### Fangs n' Claws (NeoForge 1.21.1, GeckoLib) — 15 (feitas na fatia 16)

| criatura | original | comportamento (feito) | tam. |
|---|---|---|---|
| hobgoblin, cave_cyclops | OgreEntity, CaveOgreEntity | pancada que fere em volta e quebra blocos; três em dez têm duas cabeças; queimam ao sol | M, M |
| hell_hobgoblin | HellOgreEntity | o mesmo, com sopro de fogo | M |
| dirt_golem, ice_golem | GolemEntity, IceGolemEntity | dormem amontoados; os golpes descascam o corpo e só caídos se ferem; atiram a mão esquerda e a refazem com blocos do chão; o de gelo congela e guarda peixe | G, G |
| fang_goblin | GoblinEntity | cerca o jogador em bando; rouba um item da mochila e foge até levar um golpe | M |
| dart_goblin | DartGoblinEntity | dardo envenenado a 14 blocos; foge de quem o fere | P |
| fang_imp | ImpEntity | voa em volta e investe com o forcado; a terceira marca de fogo explode | M |
| owlbear, shrike | OwlbearEntity, ShrikeEntity | levantam voo se o alvo foge; um mergulha e atordoa, o outro sopra a nevasca e atira penas; o filhote é domado com salmão, cresce, usa coleira e defende o dono | G, G |
| evil_bat | EvilBatEntity | dorme no teto, dá o bote e recua | P |
| fire_ghost | FireGhostEntity | atravessa paredes e põe fogo em quem toca | P |
| mimic | MimicEntity | 1 em 20 baús de masmorra e estrutura; mastiga quem abre e guarda o tesouro | M |
| carnivorous_plant | CarnivorousPlantEntity | escondida, brota com algo vivo a 3 blocos; o broto é armadilha e, alimentado, vira a planta | M |
| purple_worm | PurpleWormEntity | chefe de 300 de vida e 12 blocos: sai do chão, sete partes que se ferem, mordida, garra, braços, salva e, na segunda fase, sopro de ácido | G |

### Primitive Mobs (Forge 1.12.2, modelos em Java) — 23 (feitas nas fatias 17 e 18)

| criatura | original | comportamento (feito) | tam. |
|---|---|---|---|
| trollager | EntityTrollager | pancada, martelada que abre buraco e arremesso do chão; o sol o vira pedra, que só picareta fere; às vezes traz um goblin montado | G |
| primitive_goblin | EntityGoblin | bando de três com a maça que gasta a armadura | M |
| harpy | EntityHarpy | agarra, sobe 20 blocos e larga | M |
| brain_slime | EntityBrainSlime | senta na cabeça e suga; capacete segura; de barriga cheia, cresce | M |
| treasure_slime | EntityTreasureSlime | leva um item dentro e tem a cor dele; vazia, se doma com bola de gosma | P |
| flame_spewer | EntityFlameSpewer | na lava, carrega e solta nove cuspes; aceso, nada o fere; no seco, agoniza | M |
| haunted_tool | EntityHauntedTool | a vida, o dano e a velocidade são os da ferramenta, que cai gasta | M |
| bewitched_tome | EntityBewitchedTome | persegue o jogador flutuando e escala paredes | M |
| lily_lurker | EntityLilyLurker | disfarçado de vitória-régia; morde quem chega perto | M |
| primitive_mimic | EntityMimic | sai dos baús marcados; um em dez dos de surpresa vem de pavio aceso | M |
| blazing_juggernaut | EntityBlazingJuggernaut | investe voando | M |
| void_eye | EntityVoidEye | um raio atravessa paredes; no fim, dano, cegueira, fadiga e fome | M |
| mother_spider, baby_spider | EntityMotherSpider, EntityBabySpider | a mãe carrega e vinga os filhotes; o filhote domado cresce em cinco olhos fermentados e vira montaria | M, P |
| rocket_creeper, festive_creeper, support_creeper | EntityRocketCreeper, EntityFestiveCreeper, EntitySupportCreeper | voa e explode ao cair; atira dinamite; fortalece os monstros e carrega os creepers | P, P, P |
| skeleton_warrior | EntitySkeletonWarrior | arco de longe, espada de perto; a flecha enfraquece | P |
| lost_miner, traveling_merchant, sheepman | EntityLostMiner, EntityTravelingMerchant, EntitySheepman | lojas com níveis; o mineiro segue o jogador até a luz do dia; o homem-ovelha se tosquia | M, M, M |
| filch_lizard | EntityFilchLizard | furta coisas brilhantes do chão e do bolso e foge em pé | M |
| grovesprite | EntityGroveSprite | cuida da sua árvore, dá seiva por farinha de osso; queimado, vira brasa | M |

### Mowzie's Mobs (NeoForge 1.21.1, LLibrary e GeckoLib) — 14 (feitas nas fatias 19 e 20)

| criatura | original | comportamento (feito) | tam. |
|---|---|---|---|
| ferrous_wroughtnaut | EntityWroughtnaut | dorme na câmara; só sangra pelas costas; o pisão levanta o chão | G |
| frostmaw | EntityFrostmaw | dorme na neve; tapas, pancada, salto, bola de gelo e o sopro que congela; dá para furtar o cristal dela dormindo | G |
| umvuthi | EntityUmvuthi | o chefe do bosque: raio solar, clarão, supernova e nativos cuspidos; por ouro, dá a Bênção do Sol | G |
| umvuthana, umvuthana_raptor, umvuthana_crane | EntityUmvuthana e os dela | quatro máscaras de luta, o bando do falcão e a garça que protege e cura; poupam quem usa máscara e negociam | M |
| sculptor | EntitySculptor | o desafio da coluna e a luta no alto dela, com rochas atiradas e a guarda | G |
| naga | EntityNaga | plana, mergulha, cospe veneno, se desvia de flecha e cai se for interrompida | M |
| foliaath | EntityFoliaath, EntityBabyFoliaath | recolhida nada a fere; morde e se cura da presa; a semente vira broto e o broto cresce com carne | M |
| grottol | EntityGrottol | foge e cava; só a picareta o quebra; dá para levar no carrinho | M |
| lantern | EntityLantern | flutua com sopros e deixa geleia que ilumina | P |
| bluff | EntityBluff | espreita como pedra; pancada, fenda e voo aonde não se anda | M |
| elokosa, elokosa_howler | EntityElokosa, EntityElokosaHowler | de dia cochila e foge; à noite cerca, salta, se agarra a paredes e copas; a Uivante chama o bando | G |

### Ice and Fire (Forge 1.20.1, Citadel e modelos em poses) — 30 (6 feitas na fatia 21, 11 na 22, 13 na 23)

| criatura | original | comportamento (feito) | tam. |
|---|---|---|---|
| fire_dragon, ice_dragon, lightning_dragon | EntityFireDragon, EntityIceDragon, EntityLightningDragon | cinco fases em 125 dias; fome, sono, voo, sopro contínuo e bola; quebram paredes, caçam e fazem ninho; montaria com armadura e baú; mortos, são esfolados até o osso | G |
| hippogryph | EntityHippogryph | fica de quem lhe der pés de coelho; de sela, voa e bate com o bico e as garras; a cor é a do lugar; o ovo se atira | G |
| amphithere | EntityAmphithere | foge de gente e voa em círculos; a flechada o derruba, e quem aguenta vinte segundos montado fica com ele | G |
| troll | EntityTroll | três raças (floresta, gelo, montanha) com seis armas; golpe de lado e de cima, que abre o chão; vira pedra ao sol | M |
| graveyard_ghost | EntityGhost | atravessa paredes, assusta e investe; some de dia; o do baú guarda um tesouro | M |
| pixie | EntityPixie | rouba da mochila, larga pó com efeito, mora em casas e no jarro; domada com bolo | M |
| cockatrice | EntityCockatrice | o olhar definha a presa; galo, galinha e pintinho; nasce de ovo podre; domada por quem aguenta o olhar dela | M |
| gorgon | EntityGorgon | o olhar petrifica; de perto, veneno; a cabeça cai na hora e petrifica de novo | M |
| siren | EntitySiren | canta em três poses e puxa quem ouve; nada, sobe na margem; três cabelos e o rosto furioso | M |
| stymphalian_bird | EntityStymphalianBird | bando com líder; atira penas em voo e bica de perto; teme quem matou uma delas | M |
| cyclops | EntityCyclops | pisa, chuta, urra e ergue a presa para morder; uma flecha no olho o cega; guarda as ovelhas | G |
| death_worm | EntityDeathWorm | vive dentro da areia e salta de baixo; choca, cresce e se deixa montar com a vara; engole dinamite | G |
| sea_serpent | EntitySeaSerpent | nada com o corpo em cadeia, salta, morde, sopra bolhas e parte barcos; sete cores e a anciã | G |
| hydra | EntityHydra | de uma a nove cabeças que mordem e cospem; a cortada volta em duas, a queimada não | G |
| dread_thrall | EntityDreadThrall | esqueleto do pavor, com pedaços de armadura de oito feitios | M |
| dread_ghoul | EntityDreadGhoul | arranha com um braço e depois com o outro; a boca abre quando ataca | M |
| dread_beast | EntityDreadBeast | corre baixo e morde | M |
| dread_scuttler | EntityDreadScuttler | aranha do pavor, sobe pela parede | M |
| dread_knight | EntityDreadKnight | espada e, às vezes, escudo; pode vir a cavalo | M |
| dread_lich | EntityDreadLich | chama os outros e atira caveiras | M |
| dread_queen | EntityDreadQueen | chefe: dorme no mausoléu até a chave; espada, caveiras, cravos, chamado e nevasca | G |
| myrmex_worker | EntityMyrmexWorker | carrega ovos e larvas, colhe, junta e guarda; só briga se a atacam | M |
| myrmex_soldier | EntityMyrmexSoldier | escolta uma operária; morde e ferroa | M |
| myrmex_sentinel | EntityMyrmexSentinel | enterra-se à espera; agarra, rói, corta e ferroa | M |
| myrmex_royal | EntityMyrmexRoyal | voa, casa-se e vira rainha | M |
| myrmex_queen | EntityMyrmexQueen | põe os ovos e cava a colônia | G |
| myrmex_swarmer | EntityMyrmexSwarmer | o enxame em item, do lado de quem o soltou | M |
| hippocampus | EntityHippocampus | come alga da mão e fica de quem a deu; de sela, nada depressa e deixa o dono respirar debaixo d'água | M |

### Saint's Dragons (Fabric 1.20.1, GeckoLib) — 11 (feitas na fatia 24)

Todos: animação própria para cada golpe, brilho, e uma hora de dormir. Os grandes têm sexo, ovo, filhote e montaria.

| criatura | original | o que tem de seu | tam. |
|---|---|---|---|
| atroxiia | Atroxiia | neve; congela a água onde pisa, estoca com a ponta de gelo e abala o chão | G |
| cindervane | Cindervane | montanha; voa com dois, cospe brasas e se acende, queimando quem chega perto | G |
| ignivorus | Ignivorus | o maior; sopro de fogo, pilares, chuva de fogo, e se ergue nas duas patas quando ferido | G |
| nulljaw | Nulljaw | End; paira, leva o dono pendurado, salta no espaço e some | G |
| raevyx | Raevyx | raio que salta de um para outro, feixe, e a tempestade que o carrega | G |
| stegonaut | Stegonaut | couraça; pilares de pedra, e protege o dono que está perto | G |
| varasuchus | Varasuchus | beira d'água; apara com a cauda e devolve, e fica em pé na segunda fase | G |
| volitans | Volitans | mar; nada, voa e anda, espinhos venenosos, e se enterra para sair embaixo da presa | G |
| ivy | Ivy | mercadora e companheira | M |
| mossback | Mossback | vai na mão, é atirado e solta uma nuvem | G |
| moop | Moop | peixe de cardume, vai no balde | P |

### Thalassophobia (Forge 1.20.1, MCreator + GeckoLib) — 14 (feitas na fatia 25)

| criatura | original | o que tem de seu | tam. |
|---|---|---|---|
| colossoteus | Colossoteus | leviatã; sonar, salto fora d'água, e o filhote que chama a mãe | G |
| gran_maja | El Gran Maja | leviatã; a mordida empurra para o fundo | G |
| alpha_reaverfish | Alpha Reaverfish | leviatã; fortalece e cura os reaverfish em volta | M |
| reaverfish | Reaverfish | caçador das águas abertas, duas cores | P |
| bathotrap | Bathotrap | preso no fundo; suga quem passa e morde | M |
| cnidaria | Cnidaria | água-viva; queima e dá choque em quem encosta | M |
| maka_maka | Maka Maka | enterrado, de pé e nadando; sara quando se enterra | M |
| megastar | Megastar | estrela gigante; fecha os braços em quem a toca, seis cores | M |
| octus | Octus | foge ferido e solta tinta; vai no balde | M |
| riffhead | Riffhead | leva um recife nas costas, manso | M |
| sea_phantom | Sea Phantom | sai de noite, choque forte | M |
| sea_sludge | Sea Sludge | troca capim-do-mar por bola de slime; vai no balde | M |
| vertebrat | Vertebrat | cardume que caça junto; vai no balde | M |
| zapfin | Zapfin | peixe elétrico, revida com choque; vai no balde | M |

### Sea Dwellers (NeoForge 1.21.1) — 2 (feitas na fatia 25, com modelos próprios)

| criatura | original | o que tem de seu | tam. |
|---|---|---|---|
| ocean_dragon | Ocean Dragon | os dez pedidos e a amizade | G |
| mermorph | Mermorph | três povos, seis ofícios, as trocas e a raiva da maré | M |

### Alex's Mobs (Forge 1.20.1, Citadel) — 31 (feitas nas fatias 26, 27 e 28)

| criatura | original | o que tem de seu | tam. |
|---|---|---|---|
| bone_serpent | Bone Serpent | nada na lava e salta dela; o corpo é uma fila de pedaços | G |
| farseer | Farseer | escondido num rasgo; o raio de longe e as quatro mãos de perto | G |
| laviathan | Laviathan | montaria da lava, para quatro; endurece na água | G |
| void_worm | Void Worm | chefe do End; parte-se em dois, abre rasgos, cai de boca aberta | G |
| warped_mosco | Warped Mosco | voa até a presa; soco, pancada no chão, agarra e suga, cospe | G |
| crimson_mosquito | Crimson Mosquito | agarra-se, bebe e cospe o sangue; adoece e vira mosco | M |
| soul_vulture | Soul Vulture | pousa em ossos; cada bicada é uma alma, e três acendem o coração | M |
| straddler | Straddler | anda por cima da lava e atira os filhotes | M |
| stradpole | Stradpole | nada na lava, cabe no balde e cresce com larvas | P |
| enderiophage | Enderiophage | prende-se à presa, passa a gripe e rouba o olho do enderman | M |
| endergrade | Endergrade | come flores de coro; com sela, voa para onde o dono olha | M |
| cosmaw | Cosmaw | engole bacalhaus e apanha o dono que cai no vazio | M |
| cosmic_cod | Cosmic Cod | cardume que some inteiro quando um se fere | P |
| spectre | Spectre | atravessa as ilhas; a guia puxa quem a segura | M |
| warped_toad | Warped Toad | língua de sete blocos; engole mosquitos e nada na lava | M |
| mimicube | Mimicube | copia o elmo e as armas de quem o fere e luta com eles | M |
| murmur | Murmur | a cabeça se solta do corpo na ponta do pescoço | M |
| underminer | Underminer | mostra onde há minério; some de quem chega perto | M |
| skreecher | Skreecher | pendurado no teto, bate palmas e chama o guardião | M |
| mungus | Mungus | cria cogumelos, incha, estoura e muda o bioma | M |
| bunfungus | Bunfungus | coelho crescido com esporos; guarda os mungos e pede cenoura | M |
| centipede | Cave Centipede | corpo em pedaços; foge da luz e envenena | M |
| dropbear | Dropbear | anda pelo teto do Nether e cai em cima da presa | M |
| flutter | Flutter | domado com flores diferentes; atira pólen e cabe no vaso | M |
| froststalker | Froststalker | caça em bando; os espinhos de gelo crescem e derretem | M |
| guster | Guster | levanta e gira a presa; cospe areia | M |
| rocky_roller | Rocky Roller | rola em cima da presa e treme a caverna | M |
| sea_bear | Sea Bear | odeia sombreiros; o círculo na areia o detém | M |
| skelewag | Skelewag | investe com a espada; às vezes traz um afogado | M |
| sunbird | Sunbird | abençoa quem fica embaixo e queima os mortos-vivos | M |
| tusklin | Tusklin | montaria que corcoveia; no Nether vira hoglin | M |

### Creatures and Beasts (Forge 1.19, GeckoLib) — 7 (feitas na fatia 29)

| daqui | no original | o que faz | tamanho |
|---|---|---|---|
| end_whale | End Whale | montaria voadora do End, domada com fruta do coro | G |
| cactem | Cactem | tribo do deserto; atira a lança, e o ancião cura e troca por um totem | M |
| cindershell | Cindershell | anda na lava e leva uma fornalha no casco | M |
| lilytad | Lilytad | assenta na água, floresce e dá a flor na tesoura | M |
| minipad | Minipad | boia e brilha de noite | P |
| sporeling | Sporeling | os da superfície tiram a maldição dos itens e viajam na mochila; os do Nether mordem | M |
| glacier_yeti | Yeti | guarda os filhotes; criado de pequeno, confia no jogador | M |

### Ribbits, Snuffles, Familiar Fauna e Bee Queen — 5 (feitas na fatia 29)

| daqui | no original | o que faz | tamanho |
|---|---|---|---|
| ribbit | Ribbit (Ribbits) | cinco ofícios, trocas, banda e guarda-chuva | G |
| snuffle | Snuffle (Snuffles) | penteados, tosquia e pelo que congela | M |
| meadow_pixie | Pixie (Familiar Fauna) | voa pelas flores e mora no viveiro | M |
| bee_guard | Queen Bee Guard (Bee Queen) | paira sobre as flores e defende as abelhas e os ninhos cheios de mel; a ferroada envenena e murcha | M |
| tamed_bee | Queen Bee Tamed (Bee Queen) | a abelha comum que cheirou o feromônio; segue o dono, usa flor e armadura | P |

### Exotic Birds (Forge 1.20.1, modelo codificado) — 9 (feitas na fatia 30)

As nove dividem o corpo, a sela, o voo e o ninho; muda o que cada uma larga, solta de partícula e suporta.

| daqui | no original | o que faz | tamanho |
|---|---|---|---|
| fire_phoenix | Fire Phoenix | a base das nove: nasce no ninho de qualquer lugar sem dona própria; não queima e sofre na água | M |
| cloud_phoenix | Cloud Phoenix | a do alto das montanhas; respira debaixo d'água | P |
| desert_phoenix | Desert Phoenix | a do deserto; não queima | P |
| ender_phoenix | Ender Phoenix | a do End; sofre na água, e foge dela teleportando | P |
| nether_phoenix | Nether Phoenix | a do Nether; não queima e sofre na água | P |
| skeleton_phoenix | Skeleton Phoenix | a das cavernas; não queima e respira debaixo d'água | P |
| snowy_phoenix | Snowy Phoenix | a da neve; deixa neve onde pisa e não congela | P |
| twilight_phoenix | Twilight Phoenix | a do ovo adormecido que choca na noite de lua cheia | P |
| water_phoenix | Water Phoenix | a do mar; mergulha com quem monta | P |

### Spider Overhaul e Realistic Spider — 12 (feitas na fatia 30)

| daqui | no original | o que faz | tamanho |
|---|---|---|---|
| cavern_spider | Cavern Spider | três cores de pedra, que ela solta; às vezes enreda | M |
| desert_spider | Desert Spider | espeta quem bate nela; morta, solta espinhos em volta | P |
| ice_spider | Ice Spider | o chão fica escorregadio para quem ela pica | P |
| jungle_spider | Jungle Spider | envenena; o pólen dela engrossa o bambu | P |
| mushroom_spider | Mushroom Spider | mansa; planta cogumelos onde morre | P |
| spider_crab | Ocean Spider | pula na presa e tira o fôlego debaixo d'água | P |
| sculk_spider | Sculk Spider | pende de um fio no fundo escuro e cai em quem faz barulho duas vezes | P |
| taiga_spider | Taiga Spider | caça em bando, e o bando bate mais forte | P |
| birch_spider | Birch Spider | mora no ninho da bétula e sai de noite | P |
| savanna_spider | Savanna Spider | a mais veloz | P |
| swamp_spider | Swamp Spider | esconde-se debaixo da vitória-régia; afunda quem ela pica | P |
| realistic_spider | Realistic Spider | chama as outras aranhas, faz teias e necrosa | M |

### Enderman Overhaul (NeoForge 1.21.1, GeckoLib) — 23 (feitas nas fatias 31 e 32)

O fundo é o do enderman do jogo: o olhar que ofende, o teleporte, a água que queima. Quem treme, corre, abre a boca ou leva blocos segue o original, espécie por
espécie (em `RiftBreed`).

| daqui | no original | o que faz | tamanho |
|---|---|---|---|
| badlands_enderman | Badlands Enderman | a base de todos; às vezes larga o craniozinho e o capuz | M |
| cave_enderman | Cave Enderman | leva pedra e minério, foge da luz e arde no sol | M |
| coral_enderman | Coral Enderman | nada atrás da presa e seca fora da água | M |
| crimson_forest_enderman | Crimson Forest Enderman | abre a boca de raiva; não queima | M |
| dark_oak_enderman | Dark Oak Enderman | escurece a vista de quem ele caça | M |
| desert_enderman | Desert Enderman | morto, solta três escaravelhos | M |
| end_enderman | End Enderman | não se teleporta: morde, e metade das mordidas atira longe | M |
| end_islands_enderman | End Islands Enderman | ataca sem ser encarado, comanda os outros endermen e lança projéteis | M |
| flower_fields_enderman | Flower Fields Enderman | manso e miúdo; ferido, some | M |
| ice_spikes_enderman | Ice Spikes Enderman | alto, abre a boca de raiva | M |
| mushroom_fields_enderman | Mushroom Fields Enderman | manso | M |
| nether_wastes_enderman | Nether Wastes Enderman | braços compridos; não queima | M |
| savanna_enderman | Savanna Enderman | larga o capuz da savana | M |
| snowy_enderman | Snowy Enderman | gela a presa e a água por onde anda | M |
| soulsand_valley_enderman | Soulsand Valley Enderman | morde; morto, solta três espíritos | M |
| swamp_enderman | Swamp Enderman | envenena e não liga para a água | M |
| warped_forest_enderman | Warped Forest Enderman | abre a boca de raiva; não queima | M |
| windswept_hills_enderman | Windswept Hills Enderman | o mais alto dos que andam na superfície; deixa a presa lenta | M |
| pet_enderman, hammerhead_pet_enderman, axolotl_pet_enderman | Pet, Hammerhead e Axolotl Pet Enderman | os três que saem da pérola ancestral | M, P, P |
| scarab, spirit | Scarab, Spirit | saem do do deserto e do das almas | na conta deles |

### The Orcs (Fabric 1.20, GeckoLib; `PathfinderMob`) — 4

Todos: máquina de estados própria (vagar, rugido "aggro", perseguir), só miram jogador, imunes a veneno, caixa
1,5 × 2,25, velocidade 0,30. Spawn só no acampamento orc. Saque original convertido.

| criatura | original | fazer | tam. |
|---|---|---|---|
| orc_grunt | orc_grunt | rugido antes de perseguir; imune a veneno (feito na fatia 3) | M |
| orc_ranger | orc_ranger | flecha leve (até 16 blocos) e pesada (mais longe), nunca corpo a corpo; animações de tiro (feito) | M |
| orc_shaman | orc_shaman | golpe fraco + poção de veneno arremessada (feito) | M |
| orc_warlord | orc_boss | rugido; chefe sem barra (feito); saque de 1 a 3 totens | P |

### Imps & Demons (Forge 1.20.1, MCreator + GeckoLib; `Monster`) — 7

| criatura | original | fazer | tam. |
|---|---|---|---|
| imp | ImpEntity | sons do saqueador; imune a fogo (feito na fatia 3) | P |
| imp_guard | ImpGuardEntity | idem, ferido com som de blaze (feito) | P |
| chort | ChortEntity | sons do saqueador (feito) | P |
| demon | DemonEntity | sons do saqueador (feito) | P |
| demon_minion | DemonMinionEntity | some 12 s depois de nascer, sem passear; brilho `demon_glow` (feito) | M |
| demon_lord | DemonLordEntity | invoca 2 lacaios ao trocar de alvo (recarga 10 s); 10% vira o ancestral; sons do Wither; imune ao Wither (feito) | G |
| ancient_demon_lord | AncientDemonLordEntity | mesma invocação (feito) | P |

### Creep & Crop (Forge 1.20.1, MCreator + GeckoLib; `Monster`) — 2

| criatura | original | fazer | tam. |
|---|---|---|---|
| creepling | CreeplingEntity (+ CreeplingTamedEntity) | domar com vela, seguir/sentar, curar com farinha de osso; só o domado brilha; sons de creeper (feito na fatia 7) | G |
| halloweed | HalloweedEntity | Resistência II permanente, tirada por golpe de enxada; sons de creeper; imune a cacto (feito na fatia 3) | M |

### Goblins Tyranny (NeoForge 1.21.1, GeckoLib; `PathfinderMob`) — 20 (15 feitos na fatia 8, 5 na 12)

Todos: `GoblinCombatGoal` com papéis, facção (só miram jogador, avisam aliados), casa e sono à noite. Spawn: só no
acampamento (o mercador, na caravana; o droblin, pelo item), menos o goblin das cavernas e o andarilho. Os da taverna
não dormem à noite: o bardo, o taverneiro e o mercador ficam parados, e os bêbados dormem quando querem.

| criatura | original | fazer | tam. |
|---|---|---|---|
| goblin | GoblinHunterEntity | arqueiro (arco com Impacto I, flecha 2) | M |
| goblin_raider | GoblinHuntsmanEntity | igual ao goblin | P |
| goblin_runt | GobsEntity (3 variantes, cada uma com modelo e textura) | golpe "bonk", corre quando tem alvo; saque por textura (tangas, fatia 10) | P |
| cave_goblin | CaveGoblinEntity | foge de tudo; saque por textura (feito) | M |
| goblin_knight | KnightGoblinEntity | corpo a corpo + escudo | M |
| goblin_champion | ChampionGoblinEntity | corpo a corpo + escudo | M |
| goblin_leader | LeaderGoblinEntity | lança (alcance 3) + escudo | M |
| goblin_shaman | ShamanGoblinEntity | fogo e veneno em área, cura aliados | G |
| goblin_blacksmith | BlacksmithGoblinEntity | corpo a corpo; forja fica fora | P |
| goblin_engineer | EngineerGoblinEntity | bombas comum, de fogo e de gás | G |
| goblin_engineeress | EngineeressGoblinEntity | invoca até 2 grobôs (recarga 160 t); modelo `goblin_engineer_2` | M |
| goblin_wanderer | WandererGoblinEntity | troca moeda por prêmio | P |
| grobot | GrobotEntity | fusível e explosão, vive ~10 s; invocado pela engenheira ou pela maça goblin | M |
| glitteron | GlitteronEntity | domar, sentar, inventário 2 + armadura | G |
| chubby_glitteron | ChubbyGlitteronEntity | montaria com inventário de 54 | G |
| droblin | DroblinEntity | domado pelo item; atira a bola de cura no dono ferido (fatia 12) | M |
| goblin_bard | BardEntity | onda que empurra, aura de Força e Resistência, melodia (fatia 12) | M |
| goblin_bartender | BartenderGoblinEntity | loja de bebidas, aceno (fatia 12) | P |
| goblin_merchant | MerchantEntity | loja com 2 catálogos, chapéu de cogumelo, vira cogumelo na morte (fatia 12) | M |
| drunk_goblin_runt | DrunkGobsEntity (3 variantes) | dorme, bebe, acorda os outros (fatia 12) | P |

### Legendary Creatures (Forge 1.20.1, GeckoLib; `PathfinderMob`) — 8 (7 feitas na fatia 4, o espantalho na 12)

| criatura | original | fazer | tam. |
|---|---|---|---|
| corpse_eater | CorpseEaterEntity | nasce com 0,5% quando o jogador mata algo; Doom Fire ao morrer | M |
| forest_mojo | ForestMojoEntity | nasce com 1% ao quebrar flores | P |
| desert_mojo | DesertMojoEntity | nasce com 1% ao quebrar cacto ou arbusto seco | P |
| hound | HoundEntity | mordida, investida e mordida de raiz que prende | G |
| wisp | WispEntity | foge; bolsa de 30 XP | M |
| nether_wisp | NetherWispEntity | bolsa de 80 XP | P |
| ender_wisp | EnderWispEntity | bolsa de 240 XP | P |
| field_scarecrow | ScarecrowEntity | nasce ao quebrar plantação, parado até ter alvo, corvos; chapéu de palha | M |

### Ghosts (Fabric 1.21.1, GeckoLib; `TamableAnimal`) — 3 (feitas na fatia 7)

| criatura | original | fazer | tam. |
|---|---|---|---|
| ghost | GhostEntity | domar com baga brilhante, modos, atravessa blocos, desencantar por XP, tochas, salva o dono com totem (feito) | G |
| small_ghost | SmallGhostEntity | pega, arranca e planta mudas; foge; a variante da planta se enterra de noite (feito) | M |
| kodama | KodamaEntity (5 variantes, cada uma com modelo e textura; a 1 só sem sorteio) | troca ametista por muda, chocalho no crepúsculo (feito) | M |

### Gnyfty Gnomes (Fabric 1.21.1, GeckoLib + SmartBrainLib; `TamableAnimal`) — 3 (feitos na fatia 7)

Sem spawn natural nem ovo no original: vêm da estátua nas fazendas da vila. Só têm a animação `idle`.

| criatura | original | fazer | tam. |
|---|---|---|---|
| warrior_gnome | WarriorGnomeEntity | defende o dono, ataca monstros (feito; o dono vem com a estátua) | M |
| archer_gnome | ArcherGnomeEntity | flecha, recuando como o esqueleto (feito) | M |
| healing_gnome | HealingGnomeEntity | joga poção de cura em jogador e aldeão; todos curam os domados perto (feito) | M |

### tral (NeoForge 26.1.2; `Raider` no original) — 5 homens-lagarto (feitos nos extras)

Todos: disfarce com a cabeça de lagarto, revide que avisa os da mesma espécie, sons do original, animação de ferido.

| criatura | original | fazer | tam. |
|---|---|---|---|
| lizard | Lizard | corpo a corpo (feito) | P |
| lizard_warrior | LizardWarrior | corpo a corpo, duas pinturas; o porta-estandarte vem com o acampamento (feito) | P |
| lizard_engineer | LizardEngineer | escopeta (projétil com clarão), coronhada de perto, cava até o alvo (feito) | M |
| lizard_brute | LizardBrute | golpe de maça, pisão, esmagada e giro; cauda; elmo que cai na metade da vida; ignora o disfarce (feito) | G |
| lizard_woman | LizardWoman | foge, cura, choca, vende a espada (feito) | M |

### Rich's Races: Wood Elves (Forge 1.20.1; `PathfinderMob` + `Merchant`) — 1 (feito nos extras)

| criatura | original | fazer | tam. |
|---|---|---|---|
| wood_elf | WoodElfEntity | arqueiro, bando que marcha, trocas por bagas-doces, Arco Élfico (feito) | M |

### Mythic Mounts (Fabric 1.20.1, GeckoLib; cavalo vanilla) — 14 (feitas na fatia 9)

Todas: domar por item, sela e armadura de cavalo, baú e inventário, comandos com graveto, rotina de sentar e dormir.
Os modelos mostram sela, rédea, baús e as placas da archelon só quando ela os tem, e a armadura de cavalo vai por cima
com a textura do original. Sem saque (o original só soltava o que ela levava).

| criatura | original | fazer | tam. |
|---|---|---|---|
| griffon | GriffonEntity | voo; caça ovelha e coelho | M |
| dragon | DragonEntity | voo, rajada de empurrão voando, hostil | G |
| firebird | FirebirdEntity | voo, brilho, solta pena brilhante | M |
| courier_bird | CourierBirdEntity | só anda; foge do jogador | P |
| nether_bat | NetherBatEntity | voo, hostil | M |
| giant_moth | MothEntity | voo; procura tochas | M |
| colelytra | ColelytraEntity | voo; cor procedural e filhote que mistura cores | G |
| nightmare | NightmareEntity | anda na lava, textura animada (8 quadros), hostil | G |
| dire_wolf | DireWolfEntity | caça ovelha e esqueleto | P |
| acencia | AcenciaEntity | escala paredes montada, anda em neve fofa | M |
| riding_lizard | RidingLizardEntity | hostil; caça coelho e galinha | P |
| ground_lizard | GroundLizardEntity | foge; persegue quem leva abóbora ou comida | M |
| nudibranch | NudibranchEntity | nada; cura a si e aos passageiros | M |
| archelon | ArchelonEntity | nada (lenta em terra); baú de 54; armadura extra | M |

## Ferramentas

- `tools/ConverteSaque.java` + `tools/saques.txt`: converte as tabelas de saque originais para o formato do 26.4.
  Rodar na raiz: `java -cp <gson.jar> tools/ConverteSaque.java tools/saques.txt`.
- `tools/port.js`: gerou modelos, texturas e sons. **Não rodar de novo** (apagaria os dados e as tabelas da fatia 1).
  Ele precisa de Node.
- `tools/Porte.java`: o conversor de modelos (`modelo`), o gerador de ovos (`ovo`) e o recorte do primeiro quadro de
  textura animada (`quadro`), refeitos em Java a partir do port.js, com o mesmo resultado. Rodar na raiz:
  `java -cp <gson.jar> tools/Porte.java modelo <geo.json> <animation.json> <saída.json> [escala] [papel=animação]`.

- `tools/EstruturaNbt.java`: lê e regrava os moldes de estrutura (.nbt) sem o jogo. `mostra` lista tamanho, paleta,
  baús com tabela de saque, geradores e entidades; `troca` muda ids por um mapa (`velho=novo`) e falha se sobrar
  algum id de um mod proibido (`proibido=<mod>`); a linha `tira=<chave>` apaga essa chave em todo o molde (os dados do
  NeoForge e de outros mods nos bichos). `textos <mod> <arq.nbt...>` conta os textos que citam o mod, para montar o
  mapa. A linha `estado=<bloco>[prop=valor] > <bloco>[prop=valor]` troca o bloco junto com o estado (`*` vale qualquer
  trecho do nome, e `prop=@` copia o valor antigo). Rodar na raiz: `java tools/EstruturaNbt.java mostra <arq.nbt>`.
- `tools/ModeloJava.js`: lê o modelo e a animação do GeckoLib escritos em Java (o caso do Dwarfs Tyranny) e gera o JSON que
  o mod usa. Precisa de Node.
- `tools/ModelRendererJava.js`: lê os modelos antigos em Java (`ModelRenderer`, até a 1.12, o caso do Mo'Creatures) e gera
  o mesmo JSON; as poses são refeitas à mão em `client/moc`. Precisa de Node.
- `tools/ModeloMowzie.js` e `tools/PassosMowzie.js` (LLibrary), `tools/ModeloCitadel.js` (Citadel: Ice and Fire, Alex's Mobs) e
  `tools/Tabula.js` (modelos `.tbl` com poses, os dos dragões): geram o JSON e um rascunho da classe de poses, que se acerta à mão.
  `tools/CompactaModelo.js` encolhe os JSON grandes. Precisam de Node.

## Provas

- `MobAttributesGameTest`: todo goal tem o atributo que lê; todas as criaturas pensam sem derrubar o servidor (o grobô pode se
  explodir, se a cauda do bruto o acertar).
- `CreatureDataGameTest`: tipo, ovo, saque, nomes e texturas de cada criatura; saque no formato do 26.4; todo spawn
  natural cai em algum bioma.
- `CreatureBaseGameTest`: só as hostis agem como monstro, menos os goblins.
- `ShowcaseClientTest` (cliente): foto de cada criatura.
- `BeastGameTest` e `BeastClientTest`: as onze feras da fatia 22, golpe a golpe, e as fotos de cada pose.
- `HomeClientTest` (cliente): as seis moradas num mundo de semente fixa, cada uma com quem mora nela; fotos de fora, de cima e de dentro.
- `AbilitiesGameTest`: imunidade a veneno dos orcs; rugido e golpe do grunt; flecha do batedor; poção do xamã;
  lacaios do lorde com recarga; lacaio que some em 12 s; lorde que nasce ancestral (uns 10%); Resistência do halloweed
  que a enxada tira; imunidades e alcance fixo do MCreator.
- `ActionsClientTest` (cliente): rugido, tiros e arremesso dos orcs chegam ao cliente; fotos de cada pose e do lacaio
  com brilho.
- `LegendaryGameTest`: imunidades do Legendary; o golpe do mojo acerta no tick da animação; o devorador morto deixa
  Doom Fire, que só fica em chão firme e queima; chances dos eventos e nascimento saindo da terra (evento e ovo, não
  comando); a mordida de raiz prende, fere 3 por cima de armadura de diamante e firma o cão; a investida de longe acerta
  e levanta o jogador; as três bolsas guardam 30, 80 e 240 de XP e o soltam.
- `LegendaryClientTest` (cliente): nascimento, golpes, investida e mordida de raiz chegam ao cliente; fotos das poses,
  do Doom Fire e das bolsas de dia e de noite; o fogo-fátuo foge de um jogador no modo sobrevivência.
- `LuminousGameTest`: o golpe do ent acerta todos a até 4 blocos 17 ticks depois e para o ent; o escudo segura e perde
  12 de durabilidade; três golpes leves e a pancada do yeti, que joga longe; o fôlego com 3 bolas de neve e a cara que
  volta; as bolas congelam e escurecem; as maldições e a troca da múmia (cura 20); as 4 Sombras do stalker; a
  Escuridão e o tempo do golpe do stalker; a mordida rápida do crocodilo; o ouro do ent dourado; a morte segurada; o
  tiro da Sombra.
- `LuminousBossesGameTest`: o pisão da fornalha 35 ticks depois, poupando o ember; a fornalha imune a flecha, com os
  3 embers da primeira fase e apagada na morte segurada; o machado do headsman 25 ticks depois, poupando o lacaio; a
  pancada lenta (16 de dano e o pulo, 4 lacaios e a regeneração); os 4 piglins do executor; a concha do hermit king
  (o golpe que a fecha e os seguintes não passam, 2 caranguejos, saída a 310 ticks); o feitiço atirado e o veneno
  somado; o capuz, os 3 zumbis e as 2 aranhas e a fuga invisível do feiticeiro; o fogo do ember; as etiquetas do jogo.
- `LuminousBossesClientTest` (cliente): pisão, invocação, machado, pancada lenta, concha, volta, capuz e feitiço chegam
  ao cliente; fotos das poses, dos brilhos de noite e de dia (a fornalha apagada também) e dos dois feitiços.
- `LuminousClientTest` (cliente): golpes sorteados, pancada, troca, golpes do stalker, do crocodilo e da Sombra chegam
  ao cliente; fotos das poses, da cara de fôlego, das quatro maldições, da morte em pé e das bolas.
- `VariantModelsClientTest` (cliente): kodama e gobs desenhados com o modelo de cada variante; fotos das variantes e
  das criaturas novas da fatia 2.
- `PetsGameTest`: o golem poupa o kodama e o creepling domado e caça o selvagem; domar o creepling com vela (vida cheia,
  vela gasta, farinha de osso cura 3, sentar); dono e pose gravados; o fantasma domado com baga e os 3 modos; o
  desencanto que tira um encanto e paga o XP; o totem do fantasma salva o dono e o chunk é solto; o fantasminha pega e
  planta a muda e se enterra de noite; o kodama troca e pega ametista, e a variante vem do lugar onde nasce; o guerreiro ataca o
  inimigo do dono; o arqueiro atira; o curandeiro joga a poção; o gnomo cura os domados.
- `PetsClientTest` (cliente): fotos dos fantasmas (sentado com tocha e cogumelo, desencantando, de abóbora, o
  fantasminha com muda e o enterrado), dos 5 kodamas (chocalho e troca), dos gnomos com o arqueiro mirando, de lado, e
  dos creeplings de dia e de noite (só o domado brilha).
- `GoblinsGameTest`: goblin não fere goblin (golpe nem flecha) e larga o criativo; o grupo acorda contra quem fere;
  o caçador atira; o cavaleiro golpeia 6; o escudo segura de frente, o machado o quebra e de costas passa; o xamã cura
  8 e enfeitiça; o engenheiro joga bomba; a engenheira monta grobô e para em dois; o grobô explode colado no alvo e
  perde vida andando; o goblin dorme em casa de noite e acorda de dia; o das cavernas foge; o andarilho troca a moeda
  (com recarga) por prêmio 75 ticks depois; o ferreiro recusa; o glitteron domado com carne cura, senta e levanta,
  junta o diamante do chão; bolso, sentar e casa gravados; o bolso do glitteron só deixa tirar o que ele juntou; o
  gordo leva qualquer um, abre os 54 espaços e solta o bolso na morte.
  Elas rodam em lotes próprios (ambientes `goblins`, `goblins_wake`, `goblins_night` e `goblins_items`) e, ao passar,
  somem com tudo o que criaram: o servidor de provas não limpa a área entre lotes, e o engenheiro, o caçador, a
  engenheira e o glitteron seguiriam agindo ao lado das provas seguintes.
  Pelo mesmo motivo, `everyCreatureThinksWithoutCrashing` (as 83 juntas) roda no lote `every_creature`, a conta de
  caranguejos do hermit king olha só a área da prova e a do XP do fantasma soma os orbes que se juntaram.
- `GoblinsClientTest` (cliente): o sono e o escudo chegam ao cliente; fotos dos guerreiros, dos magos e engenhosos e
  dos glitterons (sentado, com armadura e o gordo).
- `MountsGameTest`: domar pelo item (a carne errada não doma; o grifo acaba domado e senta); sela e armadura de
  cavalo só na domada e adulta, montar e guiar com sela, a armadura que protege; sem sela monta mas não guia, e a mini
  não leva jogador alto; baú, carinho e menu no 2º clique agachado (4 colunas no grifo, 9 na geckotoa, 54 espaços na
  archelon; sela e armadura no lugar certo; o atalho), a tesoura que tira o baú e o derruba; os três gravetos do dono e
  os dois de outro jogador; filhote do mesmo dono, sem baú e a 40%; fungo distorcido e carmesim (mini a 30%); vida,
  velocidade e pulo sorteados dentro do original; baú, seguir, mini, idade e cores gravados; a conta do voo e do nado
  pelo olhar; decolar e voltar ao chão quando alguém monta; o pesadelo sem Wither, de pé na lava e mais rápido na
  areia das almas; a queda da acencia (35%, nada na neve) e a neve em pó; a nudibrânquia que cura quem vai montado; a
  rajada do dragão; as cores da colelytra e as misturas de corante; sela, armadura, baú e carga caindo na morte.
  Rodam no lote `mounts`.
- `LizardsGameTest`: a cabeça engana até o jogador bater num lagarto; o bruto vê através do disfarce e o comum não
  (lote `lizards_disguise`, com um jogador de sobrevivência de verdade no mundo); a mulher-lagarto só vende a espada
  com disfarce e 40 pepitas, cura os parentes e choca um lagarto, guerreiro ou engenheiro; o engenheiro atira; o elmo
  do bruto cai na metade da vida; a maça acerta depois de levantada; a espada dá Veneno II e a cabeça vai na cabeça.
  Rodam no lote `lizards`.
- `ElfGameTest`: quem o elfo caça (e quem não); o do ovo vem só, com o arco e sem marcha, e o natural traz o bando com
  caras diferentes e a mesma marcha; ele mira o monstro e atira; as trocas abrem, custam bagas-doces e ficam gravadas,
  e trocar o deixa fixo; sem flecha o arco não dispara, com flecha gasta uma e um de durabilidade, e o décimo tiro
  seguido superaquece; ele só aceita os encantos de durabilidade. Rodam no lote `elves`.
- `LizardsClientTest` (cliente): o tiro do engenheiro e o bruto sem elmo chegam ao cliente; fotos dos lagartos, dos
  brutos (o sem elmo golpeando), dos seis elfos (um mirando) e da cabeça, da espada e do arco num suporte, com o
  projétil.
- `StructuresGameTest`: o acampamento orc tem os 3 geradores (a qualquer luz), as tabelas de saque, o barril do
  tesouro com a picareta Fortuna III, os blocos convertidos e os 6 orcs fixos com o aldeão na jaula; ele só nasce no
  chão plano na faixa de altura e não nasce com degrau. A fazenda da aldeia, posta em dois pedaços, fica com uma
  estátua só; a estátua acorda o gnomo domado, que dorme e volta igual (nome, vida e dono); as estátuas fazem o trigo
  crescer, dão Força e acertam o zumbi sem tocar no gnomo domado (que fica fora da linha de tiro, para uma flecha
  desviada não o pegar). O acampamento dos lagartos tem os 4 estandartes
  virados para fora, os 4 baús com a tabela dele e os 6 lagartos fixos (o porta-estandarte com o estandarte nas
  costas); a estrutura só aceita pântano e mangue e puxa as torres pelo encaixe; o estandarte quebrado se solta, e o
  porta-estandarte morto por jogador o solta. Os 36 moldes do acampamento goblin, lidos crus e passados pelo
  conversor do jogo, só citam blocos, bichos, pinturas, tabelas e pools que existem; o acampamento tem o espaçamento
  e os biomas certos, nasce no chão plano com o centro e as peças em volta e não nasce solto no ar; as fornalhas do
  ferreiro recebem só carvão no combustível, e o ferreiro fica; o chifre ignora o criativo e põe os goblins atrás do
  jogador, o barril armadilha solta o goblin miúdo, a bancada sai e some em par e o barril de moedas dá 9 moedas.
  Toda tabela de saque do mod está no formato do 26.4. Rodam no lote `structures`.
- `StructuresClientTest` (cliente): fotos das três estátuas no trigo, do acampamento orc inteiro, com os 6 orcs, das
  torres dos lagartos, com os 6 lagartos, do estandarte de perto, no bloco e nas costas do porta-estandarte, e do
  acampamento goblin montado pelas peças do jigsaw, do alto e de perto, com os goblins.
- `MountsClientTest` (cliente): arreios e baús chegam ao cliente; fotos das pequenas e médias com as quatro armaduras
  (a de couro tingida), das grandes (colelytra em camadas, o fogo do pesadelo, a archelon de armadura, a geckotoa com os
  dois baús), sentada e dormindo, e do menu com o bicho no quadro.
- `RareBeastsGameTest`: a fênix renasce filhote e atira; a serpente seca fora d'água e ruge; os reis cogumelo cospem
  a infecção; a Sombra domada do chocalho; a pena de fênix guarda o inventário; a trouxa de esporos salva da morte;
  os ovos chocam (com Toque Suave, caem) e os ninhos nascem nos biomas certos. A pena e os ovos olham só a área da
  própria prova: no lote padrão, as provas vizinhas ficam a menos de 16 blocos.
- `RareBeastsClientTest` (cliente): fotos das fênix e filhotes atirando, das serpentes, dos reis cogumelo, da Sombra
  domada, do espantalho com os corvos, do chapéu de palha, dos ovos e de um ninho.
- `TavernGameTest`: o droblin do item nasce domado e cura o dono ferido com a bola; o bardo empurra o jogador sem
  ferir e anima os goblins por perto; o taverneiro vende as bebidas; o mercador sorteia e grava o catálogo, dá o chapéu
  uma vez só (que na cabeça dá Super Pulo II), não leva dano de nuvem e vira cogumelo na morte; o bêbado ferido acorda
  e põe os outros atrás de quem bateu, e o sono fica gravado; as canecas se empilham até 4 e soltam o que têm; as
  bebidas; os barris estouram (o ardente, também com flecha); a taverna está no pool com peso 2, com os goblins dela, e
  a caravana tem o espaçamento, o mercador, o baú e o mapa certos. Rodam nos lotes `tavern`, `tavern_bard`,
  `tavern_drunk` e `tavern_barrels`.
- `TavernClientTest` (cliente): fotos do droblin atirando, do bardo na onda, do taverneiro acenando, do mercador, dos
  três bêbados (bebendo e dormindo), do chapéu num suporte e dos blocos novos.
- `OverworldUndeadGameTest`: os números, o equipamento e as etiquetas dos 16; o primeiro alvo sobe os braços da mesma cor,
  e eles ficam gravados; o arco atira e, sem ele, vem o soco; a flecha simples sai a cada 50 ticks; o submerso bate só de
  perto; o sol queima o esqueleto e o zumbi e poupa o mineiro de capacete; a neve fofa vira errante e a água vira
  afogado; não nasce ao lado de uma tocha; some no 20º tick da morte; no difícil, o aldeão morto pelo zumbi vira aldeão
  zumbi e o zumbi ferido chama outro. Rodam nos lotes `undead_night`, `undead_day` e `undead_hard`.
- `OverworldUndeadClientTest` (cliente): fotos dos 16 em fileiras, os esqueletos calmos e mirando, com as três cores do
  submerso.

- `DwarfsGameTest`: os números e o equipamento das 13, as 23 gemas e as 85 missões só com ids que existem; reputação presa
  entre -5 e 5; a gema pedida vale reputação e volta como recompensa; a loja, na tela dos aldeões, vende a
  troca escolhida, cobra, não vende fiado, não solta as fichas, compra com shift só o que cabe e recusa o malvisto; aceitar, abandonar e cumprir missão; o ferido senta e se cura; dois anões
  conversam; o morto deixa o ovo ou volta como esqueleto; cada ovo choca o anão dele; o guarda só ataca monstro e odiado; o
  soco do rei no chão; o mensageiro soa o alarme; o tambor reúne; a patrulha segue e defende o rei; os esqueletos saem do
  chão antes de lutar; martelo, barril e fuga; o rei esqueleto chama 2 guardas uma vez só; a coroa quebrada; a ronda some de
  dia; o golem é montado dormindo, acorda, minera, junta, luta e desliga. Rodam nos lotes `dwarfs*`.
- `DwarfVillagesGameTest`: os 58 moldes só citam ids, saques e conjuntos que existem, com os moradores contados; num
  gerador com o relevo do jogo, 24 de 36 lugares servem, sempre com as 19 peças dentro da caverna e 10 blocos de rocha em
  cima; no mundo raso não nascem. Rodam no lote `dwarf_villages`.
- `DwarfsClientTest` (cliente): fotos dos vivos e dos esqueletos (saindo do chão, parados e agindo), das aparências, da
  gema pedida, dos golens, dos ovos, do tambor, das duas armaduras e das telas da loja, das missões e do golem.
- `DwarfVillagesClientTest` (cliente): num mundo comum de semente fixa, acha a vila e a abandonada mais próximas, vai até a
  praça de cada uma, conta os moradores e tira fotos.

- `MocGameTest`: os números das 14 e de cada tipo de serpe; a pancada do ogro fere, racha terra e poupa ogros e
  obsidiana; só prata fere o lobo e a virada à noite não mata; o minigolem ergue e acerta a pedra; o golem gigante se
  monta, ignora o golpe de peito fechado, leva até 5 com ele aberto e explode; o ent só teme machado e fogo; a matilha de
  ratos; o espectro sobe; a serpe obedece só ao dono, veste sela, baú e armadura, volta igual do disco e larga tudo ao
  morrer; a essência muda a mãe e tira ovo da comum; os três ovos chocam mansos; a mãe escorpião solta filhotes; os saques
  de cada tipo; as armaduras, espadas e ferrões; o chicote. Rodam nos lotes `moc*`.
- `MocClientTest` (cliente): fotos das 14 em cada textura e estado, dos itens, dos blocos e das armaduras; o voo na serpe
  com as teclas do jogador; e a viagem ao Covil, com o chão, as árvores e as serpes de lá, e a volta só pelo portal.

- `FangGameTest`: os números das 15 e os saques; a pancada e o sopro dos hobgoblins; as fases do golem de terra e a mão que
  volta; o golem de gelo congela e larga peixe; o goblin rouba e foge; o dardo; a marca do imp; domar o
  urso-coruja e a pancada dele; a nevasca e as penas; o morcego, o olho maligno e o fantasma de fogo; o mímico engole, guarda e devolve; a
  planta e o broto comem; o verme sai, ataca, cospe e larga o que engoliu; o ácido gasta a armadura; as poções; o forcado, a zarabatana, o totem e as
  armaduras; a garra de captura prende, atira e poupa quem nada empurra; o verme roxo nasce nos biomas dele, longe das vilas. Rodam nos
  lotes `fangs*`.
- `ClawClientTest` (cliente): fotos da garra de captura guardada, com o gancho cravado num hobgoblin, por dentro e por fora, e do puxão.
- `FangClientTest` (cliente): fotos das 15 paradas, atacando, dormindo e voando, dos itens na mão, das armaduras e dos
  efeitos; e confere que os ossos do verme calculados no servidor caem onde o modelo é desenhado.

- `PrimGameTest`: os números e os saques das 23 e o que elas lembram depois de gravadas; o troll vira pedra ao sol, arremessa,
  bate e martela; a maça gasta a armadura; a harpia sobe e larga; as duas gosmas; a rajada do cuspidor; a ferramenta e as vidas
  dela; o disfarce do espreitador; o raio do olho; o tomo e o colosso; os baús marcados e o pavio; a mãe vinga os filhotes e o
  filhote vira montaria; os três creepers, o raio e os ovos atirados; o esqueleto troca de arma; as três lojas; o lagarto furta; o
  espírito planta, dá seiva e queima. Rodam nos lotes `prim*`.
- `PrimClientTest` (cliente): fotos das 23 nos seus estados, do raio, das garupas, dos arremessos, dos itens e da maça na mão.

- `MowzGameTest`: os números, os saques, a memória e os golpes das 14; o machado, o cristal, as máscaras, a Bênção, as patas, a
  manopla, o cajado, a armadura geomante, o gongo e o rastelo; a câmara, o covil, o bosque e o mosteiro construídos e conferidos
  por dentro, e doze mosteiros desenhados sobre montanhas de verdade. Rodam nos lotes `mowz*`.
- `MowzClientTest`, `TribeClientTest`, `WildClientTest`, `SculptorClientTest` e `MonasteryClientTest` (cliente): fotos das 14 nos
  gestos, dos itens na mão e no corpo, e de um mosteiro nascido sozinho num mundo comum.

- `IceGameTest`: os números, os saques, a memória e os golpes das montarias; os dragões em cada idade, a fome, o ninho, o choco (o de
  raio, na chuva), os três sopros, as paredes, a caça, o sono, o corpo esfolado, o chifre, a flauta, os crânios, os blocos e as receitas;
  quem foge deles. Rodam nos lotes `ice*`.
- `DragonLairGameTest`: as três cavernas e os três ninhos construídos numa ordem e na outra (têm de sair iguais), sem vazar, com dono,
  moedas e baús; onde cada covil nasce no mundo de verdade, sem cortar outra estrutura; os nove baús; os esqueletos e os lírios.
- `IceClientTest`, `DragonClientTest` e `LairClientTest` (cliente): fotos das montarias e dos dragões em todos os estados, dos itens, da
  tela e dos blocos, e dos seis covis nascidos sozinhos num mundo comum.
- `BeastGameTest`: os números, os saques, a memória, os golpes e os olhares das outras criaturas do Ice and Fire; a estátua, a venda, os
  ovos podres, a casa e o jarro da pixie, o baú e a terra do cemitério. As que dependem do sol esperam a luz do céu chegar à arena.
- `BeastClientTest` (cliente): fotos delas em todos os estados, das estátuas, das casas, dos crânios e dos itens.

- `DreadGameTest`: os golpes, os gestos e os saques dos sete, o limite de servos, a chave, a rainha ferida e o que some com ela.
- `DreadClientTest` (cliente): fotos dos sete em cada pose, do cavaleiro montado, das caveiras e dos itens.
- `MyrmexGameTest`: as fases, os ovos, a confiança, os golpes, o trabalho da operária, a parede que ela larga, o casamento, o enxame, as trocas, a rainha que
  cava e o formigueiro grande, com todo ponto da planta conferido.
- `MyrmexClientTest` (cliente): fotos das castas das duas raças, da infância, do enxame, dos blocos e dos itens.
- `DwellingClientTest` (cliente): as moradas da fatia 23 num mundo de semente fixa, como em `HomeClientTest`.

- `SaintGameTest`: cada golpe de cada raça contra um alvo parado e a caçada de cada uma, a doma, as ordens, a montaria, os ovos, o sono, o
  voo em volta do lar, o que cada raça tem de seu, a Ivy, o Mossback, o Moop, os saques e as três moradas em oito sementes.
- `SaintClientTest` (cliente): fotos das onze em cada pose, dos filhotes, de quem monta, dos golpes, dos ovos e dos itens.
- `SaintHomeClientTest` (cliente): as três moradas num mundo de semente fixa, como em `HomeClientTest`.

- `SeaGameTest`: onde nascem, a caçada de cada uma, o barco, o sonar, o filhote e a mãe, o salto, a matilha, os blocos fracos, o fôlego, as
  formas do maka maka, os baldes, os dez pedidos, as trocas de cada ofício, a raiva, o Coração do Mar, os itens, os saques e as duas
  moradas em seis sementes.
- `SeaClientTest` (cliente): fotos das dezesseis paradas e nadando, dos golpes, dos itens, e de várias delas dentro d'água.
- `SeaHomeClientTest` (cliente): as duas moradas num mundo de semente fixa, como em `HomeClientTest`.

- `AlexGameTest`: números, onde nascem, os saques, o salto e o corpo da serpente, o rasgo e o raio do vidente, os quatro assentos, a água, a
  isca e o filhote do laviatã, o gole, a doença e a troca do mosquito, os quatro golpes e o voo do mosco, as almas e o poleiro do abutre, a
  atiradeira e a lava do straddler, o balde e o crescimento do stradpole, e, do verme, a isca, a partida em dois, os rasgos, a luta e a morte;
  e o talhador, as armas de bolsa e os tiros.
- `AlexClientTest` (cliente): fotos das nove paradas e nos golpes, do rasgo e do raio, do lago de lava, do verme inteiro, dos tiros e dos itens.

- `AlexGameTest` ganhou, dos onze: números, onde nascem e os saques; a gripe, o olho roubado e os filhotes do enderiófago; o pasto, o namoro e a vara
  do endergrade; a amizade, o resgate e a caça do cosmaw; o sumiço do cardume e o balde do bacalhau; a isca e a guia do espectro; os mosquitos e a
  lava do sapo; as cópias e o escudo do mimicubo; a cabeça do murmur e o quimono; o minério, o sumiço e o presente do minerador, e a picareta; o
  guardião e a subida do skreecher; o raio, o estouro e o namoro do mungo.
- `AlexOthersClientTest` (cliente): fotos dos onze parados, da cabeça do murmur, da língua do sapo, do mungo estourando, da guia do espectro, do
  skreecher no teto, do quimono e dos itens.

- `AlexGameTest` ganhou, dos onze: números, onde nascem e os saques; os esporos, a cenoura e a guarda do bunfungo; o veneno da centopeia; a queda e
  a volta ao teto do drop bear; as flores, o pólen e as azaleias do flutter; os espinhos, o bando e o elmo do espreitador; o giro, a chuva e a
  seca do guster; o rolar, a caverna que treme e o peitoral; o círculo e o graveto; a estocada, o corte e a espada do skelewag; a bênção, a
  queima e o farol do pássaro do sol; o corcoveio, a investida e os filhotes do tusklin; a areia de bolso.
- `AlexLastClientTest` (cliente): fotos dos onze parados, dos golpes, da centopeia na curva, do rolador e do guster em ação, do brilho, do fundo do
  mar com o círculo, dos tiros, das armaduras, dos itens, do jogador rolando e montado no tusklin, e dos filhotes que encolheram.

- `SmallGameTest`: das doze, números, onde nascem, saques e o que guardam ao salvar; a doma, o voo e a fruta do coro da baleia; a lança, a cura, o
  totem e a troca de ancião dos cactems; a fornalha, a lava e a ninhada do cindershell; as flores do lilytad e do minipad; a mochila, a maldição tirada e
  a mordida do sporeling; o filhote que o yeti guarda; a banda, os ofícios, as trocas, a bênção e o guarda-chuva dos ribbits; a vila de pé, com todos
  chegando à praça; o pelo e o gelo do snuffle; o viveiro da fada; a guarda e a companhia das abelhas; a bigorna, os livros de cura, a espada de
  brasa, as receitas e o ovo usado num adulto. `PrimGameTest` ganhou a gosma-cérebro num jogador.
- `SmallClientTest` (cliente): fotos de todas paradas, dos golpes, dos filhotes, dos ofícios e dos instrumentos, dos blocos e itens, do sporeling na
  mochila, da baleia montada, e a banda tocando as faixas certas. `SmallHomeClientTest`: a vila do brejo nascida no mundo.

- `BroodGameTest`: das 21, números, saques, receitas e o que guardam ao salvar; os ovos que chocam conforme o lugar, a sela, o voo, a ambrosia, a água e a
  neve das fênix; o que cada picada deixa, a caça no escuro, os espinhos, os cogumelos, o bando da taiga, as pedras das aranhas das grutas, o pólen no
  bambu, a teia, o escorregão e o lodo; a do sculk pendurada, o pulo do caranguejo, as regras da realista; os ninhos das fênix e das bétulas e a
  vitória-régia.
- `BroodClientTest` (cliente): fotos de todas, dos golpes, dos olhos no escuro, dos ovos, itens e projéteis, do jogador enredado por fora e por dentro,
  da fênix montada e do ninho em sete lugares.

- `RiftGameTest`: das 23, números; dos endermen, os saques; as receitas; o olhar (com e sem capuz), a flecha, o bloco na mão, a raiva que passa de dia; a luz e o
  sol do das cavernas, o nado e a sede do dos corais, o que sai do do deserto e do das almas, a mordida do End, o comando e os projéteis do das ilhas, os
  mansos, o veneno, o frio, a escuridão e o peso; os mascotes, as oito pérolas, a lâmina, o escudo e o craniozinho.
- `RiftClientTest` (cliente): fotos de todos, da raiva, dos blocos na mão, dos golpes, da posse, da corrida, dos brilhos no escuro, do projétil, dos
  capuzes, do escudo e da lâmina, do clarão de quem é atirado longe e do dos corais nadando.

- `SkinClientTest` (cliente): a textura de cada variante de cada criatura medida contra o modelo com que é desenhada (o defeito do ent dourado), o
  tamanho do brilho, e fotos dos três ents de dia e das feras da fatia 5 brilhando à noite.

Filtros: `./gradlew runGameTest -PtestesServidor=MobAttributes` e `./gradlew runClientGameTest -PtestesCliente=Showcase`.
