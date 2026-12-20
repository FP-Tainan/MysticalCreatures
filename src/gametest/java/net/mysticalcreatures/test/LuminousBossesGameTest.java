package net.mysticalcreatures.test;

import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Beast;
import net.mysticalcreatures.entity.BeastBall;
import net.mysticalcreatures.entity.Creature;

/**
 * As feras da fatia 6: o pisão da fornalha, que poupa os embers, e os embers das fases; o machado do headsman, que poupa
 * os lacaios, e a pancada lenta com os lacaios; os piglins do executor; a concha do hermit king com os caranguejos; o
 * feitiço e a fuga do feiticeiro; a fornalha apagada na morte; as etiquetas do jogo que o original usa.
 */
public class LuminousBossesGameTest {
    private static void floor(GameTestHelper helper) {
        for (int x = 0; x <= 6; x++) {
            for (int z = 0; z <= 6; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        }
    }

    /** Fera parada no lugar (velocidade 0), com a IA ligada para golpear o que estiver ao alcance. */
    private static Creature still(GameTestHelper helper, String id, double x, double z) {
        Creature creature = helper.spawn(Kind.byId(id).type(), new Vec3(x, 2, z));
        creature.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
        return creature;
    }

    private static <T extends Mob> T dummy(GameTestHelper helper, EntityType<T> type, double x, double z) {
        return helper.spawnWithNoFreeWill(type, new Vec3(x, 2, z));
    }

    private static boolean hurt(LivingEntity entity) {
        return entity.getHealth() < entity.getMaxHealth();
    }

    /** Conta só na área da prova (as vizinhas ficam a 5 blocos e também criam caranguejos e lacaios). */
    private static int count(GameTestHelper helper, EntityType<?> type) {
        AABB area = helper.getBounds().inflate(4.0);
        return helper.getLevel().getEntities(type, area, e -> e.isAlive()).size();
    }

    /** O pisão sai 35 ticks depois de começar, pega quem está a 4 blocos e poupa o ember. */
    @GameTest(maxTicks = 200)
    public void furnaceStompSparesEmbers(GameTestHelper helper) {
        floor(helper);
        Creature furnace = still(helper, "the_furnace", 1.5, 1.5);
        ArmorStand target = helper.spawn(EntityTypes.ARMOR_STAND, new Vec3(3.5, 2, 1.5));
        Villager near = dummy(helper, EntityTypes.VILLAGER, 1.5, 5.5);
        Creature ember = dummy(helper, Kind.byId("ember").type(), 4.5, 4.5);
        furnace.setTarget(target);
        long[] started = {-1};
        long[] hit = {-1};
        helper.onEachTick(() -> {
            long now = helper.getLevel().getGameTime();
            if (started[0] < 0 && furnace.action() == Creature.Action.ATTACK) started[0] = now;
            if (hit[0] < 0 && hurt(near)) hit[0] = now;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(started[0] >= 0 && hit[0] >= 0, "o pisão não acertou quem estava a 4 blocos");
            long delay = hit[0] - started[0];
            helper.assertTrue(delay >= 34 && delay <= 36, "o pisão saiu " + delay + " ticks depois do começo, não 35");
            helper.assertFalse(hurt(ember), "o pisão acertou o ember");
        });
    }

    /** Flecha não fere a fornalha, que tem os sons próprios do original (ferida, passo e pisão). */
    @GameTest
    public void furnaceIgnoresArrows(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        Creature furnace = dummy(helper, Kind.byId("the_furnace").type(), 3.5, 3.5);
        DamageSource arrow = new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(DamageTypes.ARROW));
        helper.assertFalse(furnace.hurtServer(level, arrow, 10.0F), "a flecha feriu a fornalha");
        helper.assertTrue(furnace.getHealth() == furnace.getMaxHealth(), "a fornalha perdeu vida para a flecha");
        for (String id : List.of("the_furnace", "soul_furnace")) {
            for (String type : List.of("hurt", "step", "slam")) {
                helper.assertTrue(MysticalCreatures.sound(Kind.byId(id), type) != null, id + " sem o som próprio " + type);
            }
        }
        helper.succeed();
    }

    /** Com 150 de vida, a fornalha toca a invocação e chama 3 embers, um a cada 10 ticks. */
    @GameTest(maxTicks = 100)
    public void furnaceCallsEmbers(GameTestHelper helper) {
        floor(helper);
        Creature furnace = dummy(helper, Kind.byId("the_furnace").type(), 3.5, 3.5);
        furnace.setHealth(140.0F);
        boolean[] spawning = {false};
        helper.onEachTick(() -> {
            if (furnace.action() == Creature.Action.SPAWN) spawning[0] = true;
        });
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(spawning[0], "a fornalha não tocou a invocação");
            int embers = count(helper, Kind.byId("ember").type());
            helper.assertTrue(embers == 3, "a fornalha chamou " + embers + " embers, não 3");
            helper.succeed();
        });
    }

    /** Morta, a fornalha se apaga (textura 1) e segura 50 ticks antes de sumir. */
    @GameTest(maxTicks = 100)
    public void furnaceGoesOutWhenDead(GameTestHelper helper) {
        floor(helper);
        Creature furnace = dummy(helper, Kind.byId("the_furnace").type(), 3.5, 3.5);
        furnace.kill(helper.getLevel());
        helper.runAfterDelay(5, () -> helper.assertTrue(furnace.getSkin() == 1, "a fornalha morta não se apagou"));
        helper.runAfterDelay(45, () -> helper.assertFalse(furnace.isRemoved(), "a fornalha sumiu antes de 50 ticks"));
        helper.runAfterDelay(55, () -> {
            helper.assertTrue(furnace.isRemoved(), "a fornalha não sumiu depois de 50 ticks");
            helper.succeed();
        });
    }

    /** O machado do headsman sai 25 ticks depois de começar e poupa o lacaio abóbora. */
    @GameTest(maxTicks = 200)
    public void headsmanAxeSparesMinions(GameTestHelper helper) {
        floor(helper);
        Creature headsman = still(helper, "horseless_headsman", 1.5, 1.5);
        Villager victim = dummy(helper, EntityTypes.VILLAGER, 3.5, 1.5);
        Creature minion = dummy(helper, Kind.byId("pumpkin_minion").type(), 1.5, 4.5);
        headsman.setTarget(victim);
        long[] started = {-1};
        long[] hit = {-1};
        helper.onEachTick(() -> {
            long now = helper.getLevel().getGameTime();
            if (started[0] < 0 && headsman.action() == Creature.Action.ATTACK) started[0] = now;
            if (hit[0] < 0 && hurt(victim)) hit[0] = now;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(started[0] >= 0 && hit[0] >= 0, "o machado não acertou");
            long delay = hit[0] - started[0];
            helper.assertTrue(delay >= 24 && delay <= 26, "o machado saiu " + delay + " ticks depois do começo, não 25");
            helper.assertFalse(hurt(minion), "o machado acertou o lacaio");
        });
    }

    /**
     * Com metade da vida, o primeiro golpe com autor dispara a pancada lenta: o chão treme 30 ticks depois (16 de dano em
     * quem está perto, e o pulo), e depois vêm 4 lacaios abóbora e a regeneração.
     */
    @GameTest(maxTicks = 200)
    public void headsmanSlowSlamCallsMinions(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        Creature headsman = dummy(helper, Kind.byId("horseless_headsman").type(), 3.5, 3.5);
        Villager attacker = dummy(helper, EntityTypes.VILLAGER, 5.5, 3.5);
        headsman.setHealth(140.0F);
        double[] rose = {0.0};
        helper.runAfterDelay(2, () -> {
            headsman.hurtServer(level, level.damageSources().mobAttack(attacker), 1.0F);
            Beast beast = headsman.beast();
            helper.assertTrue(beast != null && beast.slamming(), "o golpe não disparou a pancada lenta");
            helper.assertTrue(headsman.action() == Creature.Action.SLAM, "o headsman não tocou a pancada lenta");
        });
        helper.onEachTick(() -> rose[0] = Math.max(rose[0], attacker.getDeltaMovement().y));
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(attacker.getHealth() == attacker.getMaxHealth() - 16.0F, "a pancada tirou " + (attacker.getMaxHealth() - attacker.getHealth()) + ", não 16");
            helper.assertTrue(rose[0] > 0.8, "a pancada não jogou o aldeão para cima");
        });
        helper.runAfterDelay(110, () -> {
            int minions = count(helper, Kind.byId("pumpkin_minion").type());
            helper.assertTrue(minions == 4, "o headsman chamou " + minions + " lacaios, não 4");
            helper.assertTrue(headsman.hasEffect(MobEffects.REGENERATION), "o headsman não se regenera depois da pancada");
            helper.succeed();
        });
    }

    /** O executor chama 4 piglins depois da pancada lenta. */
    @GameTest(maxTicks = 200)
    public void executionerCallsPiglins(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        Creature executioner = dummy(helper, Kind.byId("piglin_executioner").type(), 3.5, 3.5);
        Villager attacker = dummy(helper, EntityTypes.VILLAGER, 5.5, 3.5);
        executioner.setHealth(100.0F);
        helper.runAfterDelay(2, () -> executioner.hurtServer(level, level.damageSources().mobAttack(attacker), 1.0F));
        helper.runAfterDelay(110, () -> {
            int piglins = count(helper, EntityTypes.PIGLIN);
            helper.assertTrue(piglins == 4, "o executor chamou " + piglins + " piglins, não 4");
            helper.succeed();
        });
    }

    /** Ferido com metade da vida, o hermit king entra na concha: nada o fere, chegam 2 caranguejos, e ele sai a 310 ticks. */
    @GameTest(maxTicks = 400)
    public void hermitKingHidesInHisShell(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        Creature king = dummy(helper, Kind.byId("hermit_king").type(), 3.5, 3.5);
        king.setHealth(80.0F);
        helper.runAfterDelay(2, () -> {
            helper.assertFalse(king.hurtServer(level, level.damageSources().generic(), 5.0F), "o golpe que fecha a concha passou");
            Beast beast = king.beast();
            helper.assertTrue(beast != null && beast.hiding(), "o hermit king não entrou na concha");
            helper.assertFalse(king.hurtServer(level, level.damageSources().generic(), 5.0F), "a concha não segurou o golpe");
        });
        helper.runAfterDelay(40, () -> {
            int crabs = count(helper, Kind.byId("sand_crab").type());
            helper.assertTrue(crabs == 2, "o hermit king chamou " + crabs + " caranguejos, não 2");
        });
        helper.runAfterDelay(300, () -> helper.assertTrue(king.beast().hiding(), "o hermit king saiu da concha antes de 310 ticks"));
        helper.runAfterDelay(320, () -> {
            helper.assertFalse(king.beast().hiding(), "o hermit king não saiu da concha");
            helper.succeed();
        });
    }

    /** O feiticeiro atira o feitiço roxo em quem caça. */
    @GameTest(maxTicks = 200)
    public void witchDoctorCastsSpells(GameTestHelper helper) {
        floor(helper);
        Creature witch = helper.spawn(Kind.byId("witch_doctor").type(), new Vec3(1.5, 2, 1.5));
        Villager victim = dummy(helper, EntityTypes.VILLAGER, 5.5, 5.5);
        witch.setTarget(victim);
        boolean[] cast = {false};
        boolean[] shot = {false};
        helper.onEachTick(() -> {
            if (witch.action() == Creature.Action.CAST) cast[0] = true;
            AABB area = new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(16.0);
            if (!helper.getLevel().getEntitiesOfClass(BeastBall.class, area, b -> b.type() == BeastBall.Type.SPELL).isEmpty()) shot[0] = true;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(shot[0], "o feiticeiro não atirou");
            helper.assertTrue(cast[0], "o feiticeiro não tocou o feitiço");
        });
    }

    /** O feitiço envenena (somando 3 segundos ao que havia) e deixa lento o jogador por onde passa; o verde, mais. */
    @GameTest(maxTicks = 100)
    public void spellsPoison(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        Creature witch = dummy(helper, Kind.byId("witch_doctor").type(), 1.5, 1.5);
        Villager victim = dummy(helper, EntityTypes.VILLAGER, 5.5, 1.5);
        victim.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 0));
        BeastBall spell = new BeastBall(level, witch, BeastBall.Type.SPELL);
        spell.shoot(victim.getX() - spell.getX(), victim.getY() + 1.0 - spell.getY(), victim.getZ() - spell.getZ(), 2.0F, 0.0F);
        level.addFreshEntity(spell);
        helper.succeedWhen(() -> {
            MobEffectInstance poison = victim.getEffect(MobEffects.POISON);
            helper.assertTrue(poison != null && poison.getDuration() > 100, "o feitiço não somou veneno (" + (poison == null ? 0 : poison.getDuration()) + " ticks)");
        });
    }

    /** Com 130 de vida, o feiticeiro põe o capuz, chama 3 zumbis e 2 aranhas e foge invisível por 4 segundos. */
    @GameTest(maxTicks = 200)
    public void witchDoctorCallsHelpAndFlees(GameTestHelper helper) {
        floor(helper);
        Creature witch = dummy(helper, Kind.byId("witch_doctor").type(), 3.5, 3.5);
        witch.setHealth(120.0F);
        boolean[] hood = {false};
        helper.onEachTick(() -> {
            if (witch.action() == Creature.Action.HOOD) hood[0] = true;
        });
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(hood[0], "o feiticeiro não pôs o capuz");
            int zombies = count(helper, EntityTypes.ZOMBIE);
            int spiders = count(helper, EntityTypes.CAVE_SPIDER);
            helper.assertTrue(zombies == 3 && spiders == 2, "o feiticeiro chamou " + zombies + " zumbis e " + spiders + " aranhas, não 3 e 2");
            helper.assertTrue(witch.hasEffect(MobEffects.INVISIBILITY) && witch.beast().retreating(), "o feiticeiro não fugiu invisível");
        });
        helper.runAfterDelay(110, () -> {
            helper.assertFalse(witch.beast().retreating(), "a fuga não acabou em 4 segundos");
            helper.succeed();
        });
    }

    /** O ember põe fogo em parte dos golpes (40% no original). */
    @GameTest
    public void embersSetFire(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        Creature ember = dummy(helper, Kind.byId("ember").type(), 1.5, 1.5);
        int burning = 0;
        for (int i = 0; i < 20; i++) {
            Villager victim = dummy(helper, EntityTypes.VILLAGER, 1.5 + i % 5, 3.5 + i / 5);
            ember.doHurtTarget(level, victim);
            if (victim.isOnFire()) burning++;
        }
        helper.assertTrue(burning > 0 && burning < 20, "o ember pôs fogo em " + burning + " de 20, longe de 40%");
        helper.succeed();
    }

    /** As etiquetas do jogo que o original estende: mortos-vivos, imunes a veneno, amigos do Wither, neve fofa. */
    @GameTest
    public void luminousTags(GameTestHelper helper) {
        floor(helper);
        List<String> wrong = new java.util.ArrayList<>();
        for (String id : List.of("shadow", "bogged_shadow", "pumpkin_minion", "scarecrow_minion")) {
            if (!Kind.byId(id).type().builtInRegistryHolder().is(EntityTypeTags.UNDEAD)) wrong.add(id + " não é morto-vivo");
        }
        for (String id : List.of("bone_stalker", "bogged_bone_stalker", "mummy", "red_mummy")) {
            EntityType<?> type = Kind.byId(id).type();
            if (!type.builtInRegistryHolder().is(EntityTypeTags.IMMUNE_TO_POISON) || !type.builtInRegistryHolder().is(EntityTypeTags.INVERTED_HEALING_AND_HARM) || !type.builtInRegistryHolder().is(EntityTypeTags.WITHER_FRIENDS)) {
                wrong.add(id + " fora das etiquetas de veneno, cura e Wither");
            }
        }
        if (!Kind.byId("yeti").type().builtInRegistryHolder().is(EntityTypeTags.POWDER_SNOW_WALKABLE_MOBS)) wrong.add("o yeti afunda na neve fofa");
        Creature stalker = dummy(helper, Kind.byId("bone_stalker").type(), 3.5, 3.5);
        if (stalker.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 0))) wrong.add("o bone stalker aceitou veneno");
        helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        helper.succeed();
    }
}
