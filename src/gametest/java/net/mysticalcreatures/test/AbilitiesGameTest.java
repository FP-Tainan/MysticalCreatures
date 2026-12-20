package net.mysticalcreatures.test;

import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.entity.Creature;

/**
 * Habilidades que vieram dos mods originais na fatia 3: os orcs (rugido, golpe, flecha, poção, imunidade a veneno),
 * os lordes demônios (lacaios com recarga, lacaio que some, lorde que nasce ancestral), o halloweed (Resistência que a
 * enxada tira) e as imunidades e o alcance fixo do molde do MCreator.
 */
public class AbilitiesGameTest {
    private static Creature spawn(GameTestHelper helper, String id, int x, int z) {
        return helper.spawn(Kind.byId(id).type(), new BlockPos(x, 2, z));
    }

    /** Jogador de teste fora do mundo, parado num ponto da área da prova. */
    private static Player playerAt(GameTestHelper helper, double x, double z) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        Vec3 at = helper.absoluteVec(new Vec3(x, 2, z));
        player.setPos(at.x, at.y, at.z);
        return player;
    }

    private static void standStill(Creature creature) {
        creature.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
    }

    private static <T extends Entity> List<T> around(GameTestHelper helper, Class<T> type, Creature center) {
        return helper.getLevel().getEntitiesOfClass(type, new AABB(center.blockPosition()).inflate(32.0));
    }

    /** Só bem perto: quem nasce no lugar da criatura, sem pegar o que as provas vizinhas fazem nascer. */
    private static <T extends Entity> List<T> beside(GameTestHelper helper, Class<T> type, Creature center) {
        return helper.getLevel().getEntitiesOfClass(type, new AABB(center.blockPosition()).inflate(3.0));
    }

    @GameTest
    public void orcsShrugOffPoison(GameTestHelper helper) {
        for (String id : List.of("orc_grunt", "orc_ranger", "orc_shaman", "orc_warlord")) {
            Creature orc = helper.spawnWithNoFreeWill(Kind.byId(id).type(), new BlockPos(1, 2, 1));
            orc.addEffect(new MobEffectInstance(MobEffects.POISON, 200));
            helper.assertFalse(orc.hasEffect(MobEffects.POISON), id + " pegou veneno");
            orc.discard();
        }
        helper.succeed();
    }

    /** O grunt ruge parado antes da primeira perseguição e depois acerta o jogador ao lado. */
    @GameTest(maxTicks = 200)
    public void gruntRoarsThenHits(GameTestHelper helper) {
        Creature grunt = spawn(helper, "orc_grunt", 1, 1);
        standStill(grunt);
        Player player = playerAt(helper, 1.5, 3.5);
        grunt.setTarget(player);
        boolean[] roared = {false};
        helper.succeedWhen(() -> {
            if (grunt.action() == Creature.Action.ROAR) roared[0] = true;
            helper.assertTrue(roared[0], "o grunt não rugiu");
            helper.assertTrue(player.getHealth() < player.getMaxHealth(), "o grunt não acertou o jogador");
        });
    }

    /** O batedor ruge e atira flecha de verdade no jogador a 8 blocos, sem chegar perto. */
    @GameTest(maxTicks = 260)
    public void rangerShootsArrows(GameTestHelper helper) {
        Creature ranger = spawn(helper, "orc_ranger", 1, 1);
        standStill(ranger);
        Player player = playerAt(helper, 1.5, 9.5);
        ranger.setTarget(player);
        boolean[] roared = {false};
        helper.succeedWhen(() -> {
            if (ranger.action() == Creature.Action.ROAR) roared[0] = true;
            helper.assertTrue(roared[0], "o batedor não rugiu");
            boolean shot = around(helper, Arrow.class, ranger).stream().anyMatch(arrow -> arrow.getOwner() == ranger);
            helper.assertTrue(shot, "o batedor não atirou");
        });
    }

    /** O xamã, longe do jogador, uma hora joga a poção de veneno. */
    @GameTest(maxTicks = 900)
    public void shamanThrowsPoison(GameTestHelper helper) {
        Creature shaman = spawn(helper, "orc_shaman", 1, 1);
        standStill(shaman);
        Player player = playerAt(helper, 1.5, 11.5);
        shaman.setTarget(player);
        boolean[] thrown = {false};
        helper.succeedWhen(() -> {
            if (around(helper, ThrownSplashPotion.class, shaman).stream().anyMatch(potion -> potion.getOwner() == shaman)) thrown[0] = true;
            helper.assertTrue(thrown[0], "o xamã não jogou a poção");
        });
    }

    /** Pegar um alvo invoca 2 lacaios; largar logo depois não invoca de novo (recarga de 10 s). */
    @GameTest
    public void lordSummonsTwoMinionsWithCooldown(GameTestHelper helper) {
        Creature lord = helper.spawnWithNoFreeWill(Kind.byId("demon_lord").type(), new BlockPos(1, 2, 1));
        Player player = playerAt(helper, 1.5, 4.5);
        lord.setTarget(player);
        List<Creature> minions = beside(helper, Creature.class, lord).stream().filter(c -> c.kind().id.equals("demon_minion")).toList();
        helper.assertTrue(minions.size() == 2, "o lorde invocou " + minions.size() + " lacaios, não 2");
        lord.setTarget(null);
        long again = beside(helper, Creature.class, lord).stream().filter(c -> c.kind().id.equals("demon_minion")).count();
        helper.assertTrue(again == 2, "o lorde invocou de novo dentro da recarga");
        minions.forEach(Entity::discard);
        lord.discard();
        helper.succeed();
    }

    /** O lacaio some sozinho 12 s (240 ticks) depois de nascer, sem morrer. */
    @GameTest(maxTicks = 300)
    public void minionVanishesAfterTwelveSeconds(GameTestHelper helper) {
        Creature minion = helper.spawn(Kind.byId("demon_minion").type(), new BlockPos(1, 2, 1), EntitySpawnReason.MOB_SUMMONED);
        helper.runAfterDelay(225, () -> helper.assertFalse(minion.isRemoved(), "o lacaio sumiu antes da hora"));
        helper.runAfterDelay(250, () -> {
            helper.assertTrue(minion.isRemoved() && minion.getRemovalReason() == Entity.RemovalReason.DISCARDED, "o lacaio não sumiu em 12 s");
            helper.succeed();
        });
    }

    /** Uns 10% dos lordes nascem ancestrais: o lorde some no primeiro tick e o ancestral fica no lugar. */
    @GameTest(maxTicks = 40)
    public void someLordsRiseAncient(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int rising = 0;
        Creature chosen = null;
        for (int i = 0; i < 400; i++) {
            Creature lord = Kind.byId("demon_lord").type().create(level, EntitySpawnReason.SPAWN_ITEM_USE);
            lord.finalizeSpawn(level, level.getCurrentDifficultyAt(lord.blockPosition()), EntitySpawnReason.SPAWN_ITEM_USE, null);
            if (lord.willBecomeOther()) rising++;
        }
        helper.assertTrue(rising >= 15 && rising <= 75, rising + " de 400 lordes nasceriam ancestrais (esperado perto de 40)");
        for (int i = 0; i < 400 && chosen == null; i++) {
            Creature lord = helper.spawn(Kind.byId("demon_lord").type(), new BlockPos(1, 2, 1), EntitySpawnReason.SPAWN_ITEM_USE);
            if (lord.willBecomeOther()) chosen = lord;
            else lord.discard();
        }
        Creature lord = chosen;
        helper.assertTrue(lord != null, "nenhum lorde nasceu ancestral em 400");
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(lord.isRemoved(), "o lorde que nasceu ancestral continuou lorde");
            List<Creature> ancient = beside(helper, Creature.class, lord).stream().filter(c -> c.kind().id.equals("ancient_demon_lord")).toList();
            helper.assertTrue(ancient.size() == 1, "apareceram " + ancient.size() + " lordes ancestrais, não 1");
            ancient.forEach(Entity::discard);
            helper.succeed();
        });
    }

    /** O halloweed nasce com Resistência II; espada não tira, enxada tira. */
    @GameTest
    public void halloweedLosesResistanceToHoe(GameTestHelper helper) {
        Creature weed = helper.spawnWithNoFreeWill(Kind.byId("halloweed").type(), new BlockPos(1, 2, 1), EntitySpawnReason.SPAWN_ITEM_USE);
        MobEffectInstance resistance = weed.getEffect(MobEffects.RESISTANCE);
        helper.assertTrue(resistance != null && resistance.getAmplifier() == 1, "o halloweed não nasceu com Resistência II");
        Player player = playerAt(helper, 1.5, 2.5);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WOODEN_SWORD));
        weed.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 1.0F);
        helper.assertTrue(weed.hasEffect(MobEffects.RESISTANCE), "a espada tirou a Resistência");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_HOE));
        weed.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 1.0F);
        helper.assertFalse(weed.hasEffect(MobEffects.RESISTANCE), "a enxada não tirou a Resistência");
        weed.discard();
        helper.succeed();
    }

    /** Imunidades do MCreator: Creep & Crop a cacto, lordes ao Wither; e o golpe a distância fixa, medida entre os pés. */
    @GameTest
    public void mcreatorImmunitiesAndReach(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Creature weed = helper.spawnWithNoFreeWill(Kind.byId("halloweed").type(), new BlockPos(1, 2, 1));
        helper.assertFalse(weed.hurtServer(level, level.damageSources().cactus(), 5.0F), "o halloweed se feriu no cacto");
        Creature lord = helper.spawnWithNoFreeWill(Kind.byId("demon_lord").type(), new BlockPos(3, 2, 1));
        helper.assertFalse(lord.hurtServer(level, level.damageSources().wither(), 5.0F), "o lorde se feriu com o Wither");
        Creature imp = helper.spawnWithNoFreeWill(Kind.byId("imp").type(), new BlockPos(5, 2, 5));
        helper.assertTrue(imp.hurtServer(level, level.damageSources().cactus(), 1.0F), "o imp devia se ferir no cacto");

        Creature demon = helper.spawnWithNoFreeWill(Kind.byId("demon").type(), new BlockPos(1, 2, 5));
        Player near = playerAt(helper, 1.5, 5.5 + 1.7), far = playerAt(helper, 1.5, 5.5 + 1.9);
        helper.assertTrue(demon.isWithinMeleeAttackRange(near), "o demônio não alcança a 1,7 bloco");
        helper.assertFalse(demon.isWithinMeleeAttackRange(far), "o demônio alcança a 1,9 bloco");
        Player weedNear = playerAt(helper, 1.5, 1.5 + 2.5), weedFar = playerAt(helper, 1.5, 1.5 + 2.7);
        helper.assertTrue(weed.isWithinMeleeAttackRange(weedNear), "o halloweed não alcança a 2,5 blocos");
        helper.assertFalse(weed.isWithinMeleeAttackRange(weedFar), "o halloweed alcança a 2,7 blocos");
        for (Creature c : List.of(weed, lord, imp, demon)) c.discard();
        helper.succeed();
    }
}
