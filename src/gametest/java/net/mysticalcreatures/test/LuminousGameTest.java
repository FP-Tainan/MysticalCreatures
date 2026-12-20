package net.mysticalcreatures.test;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.entity.Beast;
import net.mysticalcreatures.entity.BeastBall;
import net.mysticalcreatures.entity.Creature;

/**
 * As feras do Luminous Beasts na fatia 5: o golpe em área com atraso e o escudo, a pancada do yeti no 4º golpe e o
 * fôlego com bolas de neve, as maldições e trocas da múmia, as Sombras e a Escuridão do stalker, a mordida do
 * crocodilo, o ouro do ent dourado, a morte segurada e os tiros.
 */
public class LuminousGameTest {
    /** Chão de pedra em y = 1, de (x0, z0) a (x1, z1). */
    private static void floor(GameTestHelper helper, int x0, int z0, int x1, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        }
    }

    /** Fera parada no lugar (velocidade 0), com a IA ligada para golpear o que estiver ao alcance. */
    private static Creature still(GameTestHelper helper, String id, double x, double z) {
        Creature creature = helper.spawn(Kind.byId(id).type(), new Vec3(x, 2, z));
        creature.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
        return creature;
    }

    private static <T extends Mob> T dummy(GameTestHelper helper, net.minecraft.world.entity.EntityType<T> type, double x, double z) {
        return helper.spawnWithNoFreeWill(type, new Vec3(x, 2, z));
    }

    private static ArmorStand stand(GameTestHelper helper, double x, double z) {
        return helper.spawn(EntityTypes.ARMOR_STAND, new Vec3(x, 2, z));
    }

    private static boolean hurt(LivingEntity entity) {
        return entity.getHealth() < entity.getMaxHealth();
    }

    /** O ent acerta todo ser vivo a até 4 blocos 17 ticks depois de começar o golpe, e fica parado durante a trava. */
    @GameTest(maxTicks = 200)
    public void entAreaLandsOnItsTick(GameTestHelper helper) {
        floor(helper, 0, 0, 6, 6);
        Creature ent = still(helper, "tree_ent", 1.5, 1.5);
        ArmorStand target = stand(helper, 3.5, 1.5);
        LivingEntity near = dummy(helper, EntityTypes.HUSK, 1.5, 4.5);
        LivingEntity far = dummy(helper, EntityTypes.HUSK, 6.5, 6.5);
        ent.setTarget(target);
        long[] started = {-1};
        long[] hit = {-1};
        boolean[] stopped = {false};
        helper.onEachTick(() -> {
            long now = helper.getLevel().getGameTime();
            Creature.Action action = ent.action();
            if (started[0] < 0 && (action == Creature.Action.ATTACK2 || action == Creature.Action.ATTACK3)) started[0] = now;
            if (hit[0] < 0 && hurt(near)) hit[0] = now;
            if (started[0] >= 0 && hit[0] < 0 && ent.getAttribute(Attributes.MOVEMENT_SPEED).hasModifier(Beast.STOP)) stopped[0] = true;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(started[0] >= 0, "o ent não começou o golpe");
            helper.assertTrue(hit[0] >= 0, "o golpe não acertou quem estava a 3 blocos");
            long delay = hit[0] - started[0];
            helper.assertTrue(delay >= 16 && delay <= 18, "o dano saiu " + delay + " ticks depois do começo, não 17");
            helper.assertTrue(stopped[0], "o ent não ficou parado durante o golpe");
            helper.assertFalse(hurt(far), "o golpe acertou quem estava a 5 blocos");
        });
    }

    /** O escudo levantado segura o golpe em área, mas perde a durabilidade do dano. */
    @GameTest(maxTicks = 200)
    public void shieldHoldsTheAreaBlow(GameTestHelper helper) {
        floor(helper, 0, 0, 6, 6);
        Creature ent = still(helper, "tree_ent", 1.5, 1.5);
        Mob guard = dummy(helper, EntityTypes.HUSK, 3.5, 1.5);
        guard.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHIELD));
        guard.startUsingItem(InteractionHand.MAIN_HAND);
        ent.setTarget(guard);
        helper.succeedWhen(() -> {
            ItemStack shield = guard.getMainHandItem();
            helper.assertTrue(shield.getDamageValue() == 12, "o escudo perdeu " + shield.getDamageValue() + " de durabilidade, não 12");
            helper.assertFalse(hurt(guard), "o golpe passou pelo escudo");
        });
    }

    /** Três golpes leves e, no 4º, a pancada do yeti, que joga longe quem está a até 5 blocos. */
    @GameTest(maxTicks = 300)
    public void yetiFourthBlowSlams(GameTestHelper helper) {
        floor(helper, 0, 0, 6, 6);
        Creature yeti = still(helper, "yeti", 1.5, 1.5);
        ArmorStand target = stand(helper, 3.5, 1.5);
        yeti.setTarget(target);
        int[] light = {0};
        Creature.Action[] last = {Creature.Action.NONE};
        double[] fastest = {0.0};
        helper.onEachTick(() -> {
            Creature.Action action = yeti.action();
            if (action != last[0] && (action == Creature.Action.ATTACK2 || action == Creature.Action.ATTACK3)) light[0]++;
            last[0] = action;
            fastest[0] = Math.max(fastest[0], target.getDeltaMovement().horizontalDistance());
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(light[0] == 3, "o yeti deu " + light[0] + " golpes leves antes da pancada, não 3");
            helper.assertTrue(fastest[0] > 1.0, "a pancada não jogou o alvo longe (velocidade " + fastest[0] + ")");
        });
    }

    /** Com metade da vida, o yeti muda de cara e atira 3 bolas de neve; depois a cara volta. */
    @GameTest(maxTicks = 200)
    public void yetiBreathThrowsThreeSnowballs(GameTestHelper helper) {
        floor(helper, 0, 0, 6, 6);
        Creature yeti = still(helper, "yeti", 1.5, 1.5);
        ArmorStand target = stand(helper, 5.5, 5.5);
        yeti.setTarget(target);
        yeti.setHealth(90.0F);
        Set<UUID> balls = new HashSet<>();
        boolean[] breathFace = {false};
        helper.onEachTick(() -> {
            if (yeti.getSkin() == 1) breathFace[0] = true;
            for (BeastBall ball : helper.getLevel().getEntitiesOfClass(BeastBall.class, new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(16.0))) {
                // só as desse yeti: outra prova perto também atira bola de neve
                if (ball.type() == BeastBall.Type.SNOW && ball.getOwner() == yeti) balls.add(ball.getUUID());
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(breathFace[0], "o yeti não mudou de cara");
            helper.assertTrue(balls.size() == 3, "o yeti atirou " + balls.size() + " bolas de neve, não 3");
            helper.assertTrue(yeti.getSkin() == -1, "a cara de fôlego não voltou");
        });
    }

    /** A bola de neve congela e deixa lento; a assombrada da Sombra escurece. */
    @GameTest(maxTicks = 100)
    public void beastBallsCurseWhoTheyHit(GameTestHelper helper) {
        floor(helper, 0, 0, 6, 6);
        ServerLevel level = helper.getLevel();
        Creature shooter = dummy(helper, Kind.byId("yeti").type(), 1.5, 1.5);
        Villager cold = dummy(helper, EntityTypes.VILLAGER, 4.5, 1.5);
        Villager dark = dummy(helper, EntityTypes.VILLAGER, 1.5, 4.5);
        BeastBall snow = new BeastBall(level, shooter, BeastBall.Type.SNOW);
        snow.shoot(cold.getX() - snow.getX(), cold.getY() + 1.0 - snow.getY(), cold.getZ() - snow.getZ(), 2.0F, 0.0F);
        level.addFreshEntity(snow);
        BeastBall haunt = new BeastBall(level, shooter, BeastBall.Type.HAUNT);
        haunt.shoot(dark.getX() - haunt.getX(), dark.getY() + 1.0 - haunt.getY(), dark.getZ() - haunt.getZ(), 2.0F, 0.0F);
        level.addFreshEntity(haunt);
        helper.succeedWhen(() -> {
            helper.assertTrue(cold.hasEffect(MobEffects.SLOWNESS) && cold.getTicksFrozen() > 0, "a bola de neve não congelou");
            helper.assertTrue(dark.hasEffect(MobEffects.DARKNESS), "a bola assombrada não escureceu");
        });
    }

    /** A múmia verde envenena; a de cura se cura ao bater. */
    @GameTest(maxTicks = 100)
    public void mummyCursesByItsWraps(GameTestHelper helper) {
        floor(helper, 0, 0, 6, 6);
        ServerLevel level = helper.getLevel();
        Creature mummy = dummy(helper, Kind.byId("mummy").type(), 1.5, 1.5);
        Villager victim = dummy(helper, EntityTypes.VILLAGER, 2.5, 1.5);
        mummy.setVariant(1);
        mummy.doHurtTarget(level, victim);
        helper.assertTrue(victim.hasEffect(MobEffects.POISON), "a múmia verde não envenenou");
        mummy.setVariant(3);
        mummy.setHealth(100.0F);
        Villager other = dummy(helper, EntityTypes.VILLAGER, 1.5, 2.5);
        helper.assertTrue(mummy.doHurtTarget(level, other), "o segundo golpe da múmia não acertou");
        helper.assertTrue(mummy.getHealth() == 110.0F, "a múmia de cura ficou com " + mummy.getHealth() + " de vida, não 110");
        helper.succeed();
    }

    /** Com 75 de vida, a múmia para, se cura em 20 e troca de maldição. */
    @GameTest(maxTicks = 100)
    public void mummyChangesItsCurse(GameTestHelper helper) {
        floor(helper, 0, 0, 6, 6);
        Creature mummy = dummy(helper, Kind.byId("mummy").type(), 1.5, 1.5);
        mummy.setVariant(1);
        mummy.setHealth(70.0F);
        boolean[] changing = {false};
        helper.onEachTick(() -> {
            if (mummy.action() == Creature.Action.CHANGE) changing[0] = true;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(changing[0], "a múmia não tocou a troca");
            helper.assertTrue(mummy.getHealth() == 90.0F, "a múmia ficou com " + mummy.getHealth() + " de vida, não 90");
            helper.assertTrue(mummy.getVariant() != 1, "a múmia não trocou de maldição");
        });
    }

    /** O stalker chama duas Sombras com 128 de vida e mais duas com 64. */
    @GameTest(maxTicks = 60)
    public void stalkerCallsTheShadows(GameTestHelper helper) {
        floor(helper, 0, 0, 6, 6);
        Creature stalker = dummy(helper, Kind.byId("bone_stalker").type(), 3.5, 3.5);
        AABB around = stalker.getBoundingBox().inflate(4.0);
        stalker.setHealth(120.0F);
        helper.runAfterDelay(5, () -> {
            int shadows = helper.getLevel().getEntities(Kind.byId("shadow").type(), around, e -> true).size();
            helper.assertTrue(shadows == 2, "o stalker chamou " + shadows + " Sombras, não 2");
            stalker.setHealth(60.0F);
        });
        helper.runAfterDelay(10, () -> {
            int shadows = helper.getLevel().getEntities(Kind.byId("shadow").type(), around, e -> true).size();
            helper.assertTrue(shadows == 4, "com 60 de vida, havia " + shadows + " Sombras, não 4");
            helper.succeed();
        });
    }

    /** O golpe rápido do stalker sai 4 ticks depois e deixa quem acerta na Escuridão. */
    @GameTest(maxTicks = 200)
    public void stalkerDarkensWhoItHits(GameTestHelper helper) {
        floor(helper, 0, 0, 6, 6);
        Creature stalker = still(helper, "bone_stalker", 1.5, 1.5);
        Villager victim = dummy(helper, EntityTypes.VILLAGER, 3.5, 1.5);
        stalker.setTarget(victim);
        long[] started = {-1};
        long[] hit = {-1};
        helper.onEachTick(() -> {
            long now = helper.getLevel().getGameTime();
            if (started[0] < 0 && stalker.action() == Creature.Action.ATTACK) started[0] = now;
            if (hit[0] < 0 && hurt(victim)) hit[0] = now;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(hit[0] >= 0 && started[0] >= 0, "o stalker não acertou");
            long delay = hit[0] - started[0];
            helper.assertTrue(delay >= 3 && delay <= 5, "o dano saiu " + delay + " ticks depois do começo, não 4");
            helper.assertTrue(victim.hasEffect(MobEffects.DARKNESS), "o golpe não deu Escuridão");
        });
    }

    /** A mordida do crocodilo sai 3 ticks depois, a até 2 blocos. */
    @GameTest(maxTicks = 200)
    public void gatorBiteIsQuick(GameTestHelper helper) {
        floor(helper, 0, 0, 6, 6);
        Creature gator = still(helper, "vile_gator", 1.5, 1.5);
        Villager victim = dummy(helper, EntityTypes.VILLAGER, 3.5, 1.5);
        gator.setTarget(victim);
        long[] started = {-1};
        long[] hit = {-1};
        helper.onEachTick(() -> {
            long now = helper.getLevel().getGameTime();
            if (started[0] < 0 && gator.action() == Creature.Action.ATTACK) started[0] = now;
            if (hit[0] < 0 && hurt(victim)) hit[0] = now;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(hit[0] >= 0 && started[0] >= 0, "o crocodilo não mordeu");
            long delay = hit[0] - started[0];
            helper.assertTrue(delay >= 2 && delay <= 4, "a mordida saiu " + delay + " ticks depois do começo, não 3");
        });
    }

    /** O ent dourado solta ouro a cada faixa de 25 de vida em que cai. */
    @GameTest(maxTicks = 40)
    public void gildedEntDropsGold(GameTestHelper helper) {
        floor(helper, 0, 0, 6, 6);
        ServerLevel level = helper.getLevel();
        Creature gilded = dummy(helper, Kind.byId("gilded_ent").type(), 3.5, 3.5);
        for (int i = 0; i < 3; i++) {
            gilded.damageCooldownTime = 0;
            gilded.hurtServer(level, level.damageSources().generic(), 30.0F);
        }
        helper.succeedWhen(() -> {
            int items = level.getEntitiesOfClass(ItemEntity.class, gilded.getBoundingBox().inflate(3.0)).size();
            helper.assertTrue(items > 0, "o ent dourado não soltou nada em três faixas de vida");
        });
    }

    /** A fera morta segura a animação de morte (35 ticks no ent) antes de sumir. */
    @GameTest(maxTicks = 100)
    public void beastsHoldTheirDeath(GameTestHelper helper) {
        floor(helper, 0, 0, 6, 6);
        Creature ent = dummy(helper, Kind.byId("tree_ent").type(), 3.5, 3.5);
        ent.kill(helper.getLevel());
        helper.runAfterDelay(30, () -> helper.assertFalse(ent.isRemoved(), "o ent sumiu antes de 35 ticks"));
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(ent.isRemoved(), "o ent não sumiu depois de 35 ticks");
            helper.succeed();
        });
    }

    /** A Sombra atira bolas assombradas em quem caça. */
    @GameTest(maxTicks = 200)
    public void shadowShootsHauntBalls(GameTestHelper helper) {
        floor(helper, 0, 0, 6, 6);
        Creature shadow = helper.spawn(Kind.byId("shadow").type(), new Vec3(1.5, 3, 1.5));
        Villager victim = dummy(helper, EntityTypes.VILLAGER, 5.5, 5.5);
        shadow.setTarget(victim);
        boolean[] shot = {false};
        helper.onEachTick(() -> {
            if (!helper.getLevel().getEntitiesOfClass(BeastBall.class, new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(16.0), b -> b.type() == BeastBall.Type.HAUNT).isEmpty()) {
                shot[0] = true;
            }
        });
        helper.succeedWhen(() -> helper.assertTrue(shot[0], "a Sombra não atirou"));
    }
}
