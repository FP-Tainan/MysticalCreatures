# Porte das criaturas para o 26.4

O Mystical Creatures junta 83 criaturas de 9 mods (lista em `lista-criaturas.md`) numa entidade só, `Creature`,
guiada pelos dados de cada `Kind` (lista em `Kinds.java`). Este arquivo diz de onde vem cada uma, o que já está pronto,
o que falta e em que ordem o trabalho vai.

Os levantamentos completos de cada mod (com bytecode lido por `javap`, nada executado) ficaram nas notas da sessão:
`levantamento-luminous-beasts.md`, `levantamento-orcs-demonios-creep.md`, `levantamento-goblins.md`,
`levantamento-legendary-ghosts-gnomes.md` e `levantamento-mythic-mounts.md`. O resumo que importa está aqui.

## Onde estamos

**32% (166 de 516 pontos)**, depois da fatia 1. Antes dela, o mod estava em 16% (83 de 516).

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
| itens do Luminous Beasts: 19 troféus (3), 10 discos (2), 10 itens-assinatura (5) | 10 |
| itens dos goblins (couros, tangas, armas, bombas, carne, moeda, maça) | 5 |
| creeping_sprout | 1 |
| cajado de invocação e penas brilhantes das montarias | 2 |
| acampamento orc, acampamento goblin, estátua dos gnomos (4 cada) | 12 |

Total: 83 (base) + 83 (dados) + 300 (comportamento) + 20 (bases) + 18 (itens) + 12 (estruturas) = **516**.

Pronto hoje: as 83 bases e os 83 dados = 166. Nenhum comportamento conta ainda: mesmo os demônios mais simples
(molde do MCreator, igual à IA genérica) ainda têm sons e imunidades do original por fazer.

Se você decidir tirar uma peça (por exemplo, não portar os discos), ela sai da conta e a porcentagem sobe.

## Fatias

| # | fatia | pontos | estado |
|---|---|---|---|
| 1 | **Dados fiéis** das 83 (atributos, caixa, spawn, saque, escala do modelo) e provas | 83 | feita |
| 2 | **Demônios, Creep & Crop e Orcs**: sons do original, imunidades, rugido dos orcs, flecha do ranger, poção do xamã, lacaio temporário, invocação do lorde e o lorde ancestral de 10%, resistência do halloweed (o creepling vai inteiro para a fatia 6) | 38 | próxima |
| 3 | **Legendary Creatures**: spawn por evento (devorador e mojos), investida e mordida de raiz do hound, fuga e bolsa de XP dos fogos-fátuos, Doom Fire | 22 |  |
| 4 | **Base do Luminous Beasts + feras de corpo a corpo**: yeti, ents, múmias, crocodilos, bone stalkers | 4 + 38 |  |
| 5 | **Feras com invocação e projétil**: fornalhas e embers, executores, headsman e espantalho com lacaios, hermit kings e caranguejos, feiticeiros | 50 |  |
| 6 | **Base de domar**: fantasmas, kodamas, gnomos, creepling (selvagem e domado) | 3 + 36 |  |
| 7 | **Goblins**: facção, arqueiros, escudo, xamã, engenheiro, grobô, glitterons | 3 + 60 |  |
| 8 | **Montarias**: base de montaria + as 14 | 10 + 56 |  |
| 9 | **Itens que vêm junto** (se você confirmar) | 18 |  |
| 10 | **Estruturas**: acampamentos e estátua (se você confirmar); aí sai o spawn provisório | 12 |  |

O creepling vai inteiro na fatia 6, porque o que falta nele é quase todo a parte domada.

## Decisões que são suas

1. **Kodama.** No original é **um** kodama com 5 variantes (peso 25). O porte o dividiu em três espécies (kodama,
   mossy_kodama, elder_kodama); duas são invenção, e 2 das 5 texturas originais não vieram. Juntar num só, como no
   original, ou manter os três?
2. **Gobs.** goblin_runt, goblin_brat e goblin_whelp são **uma** criatura no original (`gobs`, 3 texturas). Juntar
   ou manter os três?
3. **Itens que vêm junto.** O saque de 19 feras do Luminous Beasts e de 10 goblins é só de itens do mod original
   (troféus, discos de música feitos por fãs, itens-assinatura com armaduras; couros, tangas, armas, bombas, carne e
   moeda). Portar esses itens? Os discos trazem músicas de terceiros: antes de copiar, é preciso conferir a licença.
   Até lá, essas 29 criaturas ficam com o saque provisório do porte.
4. **Estruturas.** Os orcs e 14 dos 16 goblins só nascem nos acampamentos; os gnomos só na estátua da vila. Portar
   as estruturas (e aí tirar o spawn provisório) ou ficar com o spawn natural?
5. **Quem ficou de fora.** Os mods têm criaturas que o porte não trouxe e de que algumas das 83 dependem: a
   engenheira goblin (é ela quem invoca o grobô), o drone curandeiro, bardo, taverneiro e mercador dos goblins; as
   Sombras do bone stalker; o Cherry Tree Ent (hoje é a variante 2 do tree_ent). Entram na lista?

## O que a fatia 1 decidiu (pode ser revisto)

- **Spawn provisório.** Orcs e goblins combatentes nascem no escuro nos biomas do acampamento; gnomos, perto de
  aldeão. Chefes do acampamento (orc_warlord, goblin_champion, goblin_leader), ferreiro e glitterons ficam só no ovo
  até a estrutura existir, porque no original há um por acampamento.
- **Sem spawn natural, como no original:** gilded_ent, ember, soul_ember, sand_crab, pumpkin_minion, scarecrow_minion,
  demon_minion, ancient_demon_lord, corpse_eater, orc_warlord, grobot. Até a fatia do comportamento delas (invocação,
  evento), aparecem só pelo ovo.
- **Teto por região.** O Legendary tem uma categoria de spawn própria (até 5) e as montarias, um teto global. Aqui
  viram um teto por criatura num raio de 128 blocos (`Kind.cap`), e os pesos altos do original (50, 100) viram pesos
  menores, porque vinham junto de chance e frequência por chunk.
- **Ataque à distância provisório.** Ranger, goblins arqueiros, xamãs, engenheiro, feiticeiros e gnomo arqueiro ainda
  usam o golpe genérico, com o dano do projétil do original (2 ou 3).
- **XP.** Onde o levantamento achou o número, ele está em `Kinds`; orcs e goblins dão 0, como a classe-mãe deles. Onde
  não achou, vale o padrão do jogo (5 para hostis, 1 a 3 para os outros).
- **Montarias** sem saque (no original elas só derrubam o inventário) e com velocidade 0,28 (o original sorteia de 0,23
  a 0,34). As que atacam o jogador à vista (dragon, nether_bat, nightmare, riding_lizard) ficaram hostis.
- **Variantes.** Os orcs usam uma textura só no original; o porte sorteia entre as que estão no jar. O tree_ent tem a
  variante 2 (Cherry Tree Ent) com peso 1 contra 9.

## Inventário

Legenda do tamanho do comportamento: **P** pequeno, **M** médio, **G** grande (ver a conta). "Fazer" é o que falta além
dos dados, que a fatia 1 já trouxe para todas.

### Luminous Beasts (NeoForge 1.21.1, MCreator + GeckoLib; todas `Monster`) — 25

Todas: ataque especial em área com atraso (18 delas), fases por vida, morte com animação segurada, textura de brilho
(`*glow.png`) que o porte não usa. Saque: troféu ou disco + item-assinatura 40% (à espera dos itens). Spawn de noite,
peso 1 a 3, grupo 1.

| criatura | original | fazer | tam. |
|---|---|---|---|
| yeti | Yeti | área (17 t, raio 4), combo no 4º golpe, fase 50% com bolas de neve congelantes; anda em neve fofa | G |
| arid_yeti | Arid Yeti | igual ao yeti, bola de terra (lentidão) | P |
| tree_ent | Tree Ent (+ Cherry Tree Ent na variante 2) | área (17 t, raio 4), quebra folhas (desligado no original) | M |
| gilded_ent | Gilded Tree Ent | golpe próprio de 12; solta ouro a cada 25 de vida; textura certa é `gilded_tree_ent` | M |
| mummy | Mummy | maldição pela textura, 2 fases "change" (cura 20, troca a maldição) | M |
| red_mummy | Red Mummy | igual à mummy | P |
| bone_stalker | Bone Stalker | área rápida + Escuridão, invisível e salto, invoca 2 Sombras duas vezes | G |
| bogged_bone_stalker | Bogged Bone Stalker | igual, com Sombra do pântano; modelo certo é `rarebonestalker` | M |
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

### The Orcs (Fabric 1.20, GeckoLib; `PathfinderMob`) — 4

Todos: máquina de estados própria (vagar, rugido "aggro", perseguir), só miram jogador, imunes a veneno, caixa
1,5 × 2,25, velocidade 0,30. Spawn só no acampamento orc. Saque original convertido.

| criatura | original | fazer | tam. |
|---|---|---|---|
| orc_grunt | orc_grunt | rugido antes de perseguir; imune a veneno | M |
| orc_ranger | orc_ranger | flecha leve (até 16 blocos) e pesada (mais longe), nunca corpo a corpo; animações de tiro | M |
| orc_shaman | orc_shaman | golpe fraco + poção de veneno arremessada | M |
| orc_warlord | orc_boss | rugido; chefe sem barra; saque de 1 a 3 totens | P |

### Imps & Demons (Forge 1.20.1, MCreator + GeckoLib; `Monster`) — 7

| criatura | original | fazer | tam. |
|---|---|---|---|
| imp | ImpEntity | sons do saqueador; imunidades a dano a confirmar | P |
| imp_guard | ImpGuardEntity | idem, ferido com som de blaze | P |
| chort | ChortEntity | sons do saqueador | P |
| demon | DemonEntity | sons do saqueador | P |
| demon_minion | DemonMinionEntity | some 12 s depois de nascer, sem passear; brilho `demon_glow` | M |
| demon_lord | DemonLordEntity | invoca 2 lacaios ao pegar alvo (recarga 10 s); 10% vira o ancestral; sons do Wither | G |
| ancient_demon_lord | AncientDemonLordEntity | mesma invocação | P |

### Creep & Crop (Forge 1.20.1, MCreator + GeckoLib; `Monster`) — 2

| criatura | original | fazer | tam. |
|---|---|---|---|
| creepling | CreeplingEntity (+ CreeplingTamedEntity) | domar com vela, seguir/sentar, curar com farinha de osso; só o domado brilha; sons de creeper | G |
| halloweed | HalloweedEntity | Resistência II permanente, tirada por golpe de enxada; sons de creeper | M |

### Goblins Tyranny (NeoForge 1.21.1, GeckoLib; `PathfinderMob`) — 16

Todos: `GoblinCombatGoal` com papéis, facção (só miram jogador, avisam aliados), casa e sono à noite. Spawn: só no
acampamento, menos o goblin das cavernas e o andarilho.

| criatura | original | fazer | tam. |
|---|---|---|---|
| goblin | GoblinHunterEntity | arqueiro (arco com Impacto I, flecha 2) | M |
| goblin_raider | GoblinHuntsmanEntity | igual ao goblin | P |
| goblin_runt / goblin_brat / goblin_whelp | GobsEntity (uma só, 3 texturas) | golpe "bonk", corre quando tem alvo | P cada |
| cave_goblin | CaveGoblinEntity | foge de tudo; saque por textura (feito) | M |
| goblin_knight | KnightGoblinEntity | corpo a corpo + escudo | M |
| goblin_champion | ChampionGoblinEntity | corpo a corpo + escudo | M |
| goblin_leader | LeaderGoblinEntity | lança (alcance 3) + escudo | M |
| goblin_shaman | ShamanGoblinEntity | fogo e veneno em área, cura aliados | G |
| goblin_blacksmith | BlacksmithGoblinEntity | corpo a corpo; forja fica fora | P |
| goblin_engineer | EngineerGoblinEntity | bombas comum, de fogo e de gás | G |
| goblin_wanderer | WandererGoblinEntity | troca moeda por prêmio | P |
| grobot | GrobotEntity | fusível e explosão, vive ~10 s | M |
| glitteron | GlitteronEntity | domar, sentar, inventário 2 + armadura | G |
| chubby_glitteron | ChubbyGlitteronEntity | montaria com inventário de 54 | G |

### Legendary Creatures (Forge 1.20.1, GeckoLib; `PathfinderMob`) — 7

| criatura | original | fazer | tam. |
|---|---|---|---|
| corpse_eater | CorpseEaterEntity | nasce com 0,5% quando o jogador mata algo; Doom Fire ao morrer | M |
| forest_mojo | ForestMojoEntity | nasce com 1% ao quebrar flores | P |
| desert_mojo | DesertMojoEntity | nasce com 1% ao quebrar cacto ou arbusto seco | P |
| hound | HoundEntity | mordida, investida e mordida de raiz que prende | G |
| wisp | WispEntity | foge; bolsa de 30 XP | M |
| nether_wisp | NetherWispEntity | bolsa de 80 XP | P |
| ender_wisp | EnderWispEntity | bolsa de 240 XP | P |

### Ghosts (Fabric 1.21.1, GeckoLib; `TamableAnimal`) — 5

| criatura | original | fazer | tam. |
|---|---|---|---|
| ghost | GhostEntity | domar com baga brilhante, modos, atravessa blocos, desencantar por XP, tochas, salva o dono com totem | G |
| small_ghost | SmallGhostEntity | pega, arranca e planta mudas; foge | M |
| kodama | KodamaEntity (variantes 0, 1, 3) | troca ametista por muda, chocalho no crepúsculo | M |
| mossy_kodama | (variante 2 do kodama) | segue o kodama | P |
| elder_kodama | (variante 4 do kodama) | segue o kodama | P |

### Gnyfty Gnomes (Fabric 1.21.1, GeckoLib + SmartBrainLib; `TamableAnimal`) — 3

Sem spawn natural nem ovo no original: vêm da estátua nas fazendas da vila. Só têm a animação `idle`.

| criatura | original | fazer | tam. |
|---|---|---|---|
| warrior_gnome | WarriorGnomeEntity | defende o dono, ataca monstros | M |
| archer_gnome | ArcherGnomeEntity | flecha | M |
| healing_gnome | HealingGnomeEntity | joga poção de cura em jogador e aldeão | M |

### Mythic Mounts (Fabric 1.20.1, GeckoLib; cavalo vanilla) — 14

Todas: domar por item, sela e armadura de cavalo, baú e inventário, comandos com graveto, rotina de sentar e dormir.
Hoje os modelos mostram sela, rédea e baús sempre (os ossos precisam ligar e desligar). Sem saque.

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

## Provas

- `MobAttributesGameTest`: todo goal tem o atributo que lê; todas as 83 pensam sem derrubar o servidor.
- `CreatureDataGameTest`: tipo, ovo, saque, nomes e texturas de cada criatura; saque no formato do 26.4; todo spawn
  natural cai em algum bioma.
- `CreatureBaseGameTest`: só as hostis agem como monstro.
- `ShowcaseClientTest` (cliente): foto de cada criatura.

Filtros: `./gradlew runGameTest -PtestesServidor=MobAttributes` e `./gradlew runClientGameTest -PtestesCliente=Showcase`.
