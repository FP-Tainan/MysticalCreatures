package net.mysticalcreatures.test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.Undead;

/**
 * Os mortos-vivos do Luminous Overworld (fatia 13): os números do original, o arco e o tiro do molde, os braços que sobem
 * no primeiro alvo, o soco curto do submerso, o sol que queima (menos o mineiro de capacete), a virada em errante e
 * em afogado, o aldeão que vira zumbi, o reforço no difícil e a regra de luz.
 */
public class OverworldUndeadGameTest {
    /** De noite, para ninguém queimar no meio da prova. */
    private static final String NIGHT = "mysticalcreatures:undead_night";
    private static final String DAY = "mysticalcreatures:undead_day";
    /** No difícil e com o nascimento de monstros ligado: o reforço precisa dos dois. */
    private static final String HARD = "mysticalcreatures:undead_hard";

    private static List<Kind> undead(Kind.Undead type) {
        return Kind.all().stream().filter(kind -> kind.undead == type).toList();
    }

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x <= 7; x++) {
            for (int z = 0; z <= 7; z++) helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        }
    }

    /** Nasce com o equipamento e o sorteio de quem nasce sozinho. */
    private static Undead born(GameTestHelper helper, String id, double x, double z) {
        return (Undead) helper.spawn(Kind.byId(id).type(), new Vec3(x, 1, z), EntitySpawnReason.NATURAL);
    }

    private static Undead still(GameTestHelper helper, String id, double x, double z) {
        Undead undead = born(helper, id, x, z);
        undead.removeFreeWill();
        return undead;
    }

    /** Um aldeão parado e duro de matar, para servir de alvo. */
    private static Villager target(GameTestHelper helper, double x, double z) {
        Villager villager = helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, new Vec3(x, 1, z));
        villager.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500.0);
        villager.setHealth(500.0F);
        villager.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
        return villager;
    }

    private static List<Arrow> arrows(GameTestHelper helper, LivingEntity owner) {
        return helper.getLevel().getEntitiesOfClass(Arrow.class, helper.getBounds().inflate(16.0), arrow -> arrow.getOwner() == owner);
    }

    /** Grava, mexe na gravação e lê de volta por cima da mesma criatura. */
    private static CompoundTag save(Undead undead) {
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, undead.level().registryAccess());
        undead.saveWithoutId(output);
        return output.buildResult();
    }

    private static void load(Undead undead, CompoundTag tag) {
        undead.load(TagValueInput.create(ProblemReporter.DISCARDING, undead.level().registryAccess(), tag));
    }

    @GameTest(environment = NIGHT)
    public void numbersAndGearMatchTheOriginal(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        if (undead(Kind.Undead.SKELETON).size() != 9 || undead(Kind.Undead.ZOMBIE).size() != 7) wrong.add("eram 9 esqueletos e 7 zumbis");
        for (Kind kind : Kind.all()) {
            if (kind.undead == Kind.Undead.NONE) continue;
            boolean skeleton = kind.undead == Kind.Undead.SKELETON;
            Undead undead = still(helper, kind.id, 3.5, 3.5);
            if (undead.getAttributeBaseValue(Attributes.MAX_HEALTH) != 25.0) wrong.add(kind.id + ": vida");
            if (undead.getAttributeBaseValue(Attributes.ARMOR) != 2.0) wrong.add(kind.id + ": armadura");
            if (undead.getAttributeBaseValue(Attributes.MOVEMENT_SPEED) != 0.22) wrong.add(kind.id + ": velocidade");
            if (undead.getAttributeBaseValue(Attributes.ATTACK_DAMAGE) != (skeleton ? 4.0 : 3.0)) wrong.add(kind.id + ": dano");
            if (undead.getAttributeBaseValue(Attributes.FOLLOW_RANGE) != (skeleton ? 16.0 : 32.0)) wrong.add(kind.id + ": alcance");
            if (skeleton != undead.getMainHandItem().is(Items.BOW)) wrong.add(kind.id + ": arco");
            if (kind.id.startsWith("miner_") && !undead.getItemBySlot(EquipmentSlot.HEAD).is(Items.IRON_HELMET)) wrong.add(kind.id + ": capacete");
            if (!undead.is(EntityTypeTags.UNDEAD)) wrong.add(kind.id + ": fora dos mortos-vivos");
            if (skeleton != undead.is(EntityTypeTags.SKELETONS)) wrong.add(kind.id + ": etiqueta de esqueleto");
            if (!undead.is(EntityTypeTags.BURN_IN_DAYLIGHT)) wrong.add(kind.id + ": não queima no sol");
            // quem mira só sai depois do primeiro alvo
            if (skeleton && undead.getVariant() >= kind.variants.size() / 2) wrong.add(kind.id + ": nasceu mirando");
            undead.discard();
        }
        if (!wrong.isEmpty()) helper.fail(String.join("; ", wrong));
        helper.succeed();
    }

    /** O primeiro alvo sobe os braços da mesma cor, e eles ficam de pé sem alvo e depois de gravar. */
    @GameTest(environment = NIGHT)
    public void firstTargetRaisesTheArms(GameTestHelper helper) {
        floor(helper);
        Undead hollow = still(helper, "hollow", 1.5, 1.5);
        Undead sunken = still(helper, "sunken_skeleton", 3.5, 1.5);
        Undead zombie = still(helper, "auburn_zombie", 5.5, 1.5);
        sunken.setVariant(2);
        Villager villager = target(helper, 3.5, 6.5);
        helper.assertTrue(hollow.getSkin() == -1, "nasceu mirando");
        for (Undead undead : List.of(hollow, sunken, zombie)) undead.setTarget(villager);
        helper.runAfterDelay(3, () -> {
            helper.assertValueEqual(hollow.getSkin(), 1, "a textura do Oco com alvo");
            helper.assertValueEqual(sunken.getSkin(), 5, "a textura do submerso azul com alvo");
            helper.assertValueEqual(zombie.getSkin(), -1, "a textura do zumbi, que não muda");
            sunken.setTarget(null);
            CompoundTag tag = save(sunken);
            sunken.setSkin(-1);
            load(sunken, tag);
            helper.assertValueEqual(sunken.getSkin(), 5, "a textura do submerso depois de gravar");
            helper.succeed();
        });
    }

    /** O outonal atira com o arco do jogo; sem arco, vai no soco. */
    @GameTest(environment = NIGHT, maxTicks = 200)
    public void bowSkeletonShootsAndFallsBackToFists(GameTestHelper helper) {
        floor(helper);
        Undead skeleton = born(helper, "auburn_skeleton", 1.5, 1.5);
        Villager villager = target(helper, 6.5, 6.5);
        skeleton.setTarget(villager);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertFalse(arrows(helper, skeleton).isEmpty(), "não atirou"))
                .thenExecute(() -> {
                    skeleton.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                    skeleton.setTarget(villager);
                    arrows(helper, skeleton).forEach(Arrow::discard);
                    villager.setHealth(500.0F);
                    skeleton.setPos(helper.absoluteVec(new Vec3(5.5, 1, 6.5)));
                })
                .thenWaitUntil(() -> helper.assertTrue(villager.getLastHurtByMob() == skeleton && villager.getHealth() < 500.0F && arrows(helper, skeleton).isEmpty(), "não bateu de mão vazia"))
                .thenSucceed();
    }

    /** O tiro do molde: um a cada 50 ticks, no lugar do arco. */
    @GameTest(environment = NIGHT, maxTicks = 200)
    public void volleyShootsEveryFiftyTicks(GameTestHelper helper) {
        floor(helper);
        Undead skeleton = born(helper, "savannah_skeleton", 1.5, 1.5);
        skeleton.setTarget(target(helper, 6.5, 6.5));
        Set<Integer> seen = new HashSet<>();
        List<Long> ticks = new ArrayList<>();
        helper.onEachTick(() -> {
            for (Arrow arrow : arrows(helper, skeleton)) if (seen.add(arrow.getId())) ticks.add(helper.getTick());
        });
        helper.runAfterDelay(170, () -> {
            helper.assertValueEqual(ticks.size(), 3, "flechas em 170 ticks (" + ticks + ")");
            helper.assertTrue(Math.abs(ticks.get(1) - ticks.get(0) - 50) <= 1 && Math.abs(ticks.get(2) - ticks.get(1) - 50) <= 1, "intervalo errado: " + ticks);
            helper.succeed();
        });
    }

    /** O submerso também bate: quando o golpe entra antes do tiro, ele vai até o alvo e a mão tem de chegar a menos de um bloco. */
    @GameTest(environment = NIGHT, maxTicks = 200)
    public void sunkenHitsFromUpClose(GameTestHelper helper) {
        floor(helper);
        Undead sunken = born(helper, "sunken_skeleton", 1.5, 3.5);
        Villager villager = target(helper, 6.5, 3.5);
        // os dois têm a mesma prioridade e o tiro costuma ganhar; sem ele, sobra o golpe
        sunken.removeAllGoals(goal -> goal instanceof net.minecraft.world.entity.ai.goal.RangedAttackGoal);
        helper.runAfterDelay(5, () -> sunken.setTarget(villager));
        helper.succeedWhen(() -> {
            helper.assertTrue(villager.getHealth() < 500.0F, "ainda não bateu");
            helper.assertTrue(sunken.distanceToSqr(villager) < 1.0, "bateu de longe");
        });
    }

    /** O sol acende o esqueleto e o zumbi; o capacete do mineiro segura. */
    @GameTest(environment = DAY, maxTicks = 1500, skyAccess = true)
    public void sunBurnsAllButTheHelmet(GameTestHelper helper) {
        floor(helper);
        Undead skeleton = still(helper, "cherry_skeleton", 1.5, 1.5);
        Undead zombie = still(helper, "frigid_zombie", 3.5, 1.5);
        Undead miner = still(helper, "miner_zombie", 5.5, 1.5);
        for (Undead undead : List.of(skeleton, zombie)) undead.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        helper.onEachTick(() -> helper.assertFalse(miner.isOnFire(), "o mineiro queimou de capacete"));
        helper.startSequence()
                .thenWaitUntil(() -> {
                    Skylight.settle(helper);
                    helper.assertTrue(skeleton.isOnFire() && zombie.isOnFire(), "não pegaram fogo: " + Skylight.describe(helper));
                })
                .thenIdle(60)
                .thenSucceed();
    }

    /** O esqueleto na neve fofa vira errante e o zumbi de cabeça na água vira afogado, os dois tremendo antes. */
    @GameTest(environment = NIGHT, maxTicks = 100)
    public void snowAndWaterTurnThem(GameTestHelper helper) {
        floor(helper);
        for (int y = 1; y <= 3; y++) {
            helper.setBlock(new BlockPos(1, y, 1), Blocks.POWDER_SNOW);
            for (int x = 4; x <= 6; x++) {
                for (int z = 0; z <= 2; z++) helper.setBlock(new BlockPos(x, y, z), x == 5 && z == 1 ? Blocks.WATER : Blocks.GLASS);
            }
        }
        Undead skeleton = still(helper, "swamp_skeleton", 1.5, 1.5);
        Undead zombie = still(helper, "cherry_zombie", 5.5, 1.5);
        for (EquipmentSlot slot : EquipmentSlot.values()) if (slot.isArmor()) skeleton.setItemSlot(slot, ItemStack.EMPTY);
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    hurry(skeleton, "FreezingTime", Undead.FREEZE_TICKS);
                    hurry(zombie, "InWaterTime", Undead.DROWN_TICKS);
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    helper.assertTrue(skeleton.isConverting() && zombie.isConverting(), "não começaram a virar");
                    hurry(skeleton, "StrayConversionTime", 1);
                    hurry(zombie, "DrownedConversionTime", 1);
                })
                .thenWaitUntil(() -> {
                    helper.assertTrue(skeleton.isRemoved() && zombie.isRemoved(), "ainda não viraram");
                    helper.assertEntityPresent(EntityTypes.STRAY);
                    helper.assertEntityPresent(EntityTypes.DROWNED);
                })
                .thenSucceed();
    }

    private static void hurry(Undead undead, String key, int time) {
        CompoundTag tag = save(undead);
        tag.putInt(key, time);
        load(undead, tag);
    }

    /** Sem luz de bloco nasce de noite; ao lado de uma luz, não. */
    @GameTest(environment = NIGHT, maxTicks = 200)
    public void bornOnlyWithoutBlockLight(GameTestHelper helper) {
        floor(helper);
        BlockPos pos = helper.absolutePos(new BlockPos(3, 1, 3));
        ServerLevel level = helper.getLevel();
        Kind kind = Kind.byId("dark_oak_zombie");
        helper.assertTrue(SpawnPlacements.checkSpawnRules(kind.type(), level, EntitySpawnReason.NATURAL, pos, level.getRandom()), "não nasce no escuro");
        helper.setBlock(new BlockPos(5, 1, 3), Blocks.TORCH);
        // a luz da tocha chega quando o servidor consegue fazer a conta
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(level.getBrightness(LightLayer.BLOCK, pos) > 0, "a tocha não acendeu")).thenExecute(() ->
                helper.assertFalse(SpawnPlacements.checkSpawnRules(kind.type(), level, EntitySpawnReason.NATURAL, pos, level.getRandom()), "nasceu ao lado da tocha")).thenSucceed();
    }

    /** Morto, solta a nuvem e some no 20º tick. */
    @GameTest(environment = NIGHT, maxTicks = 60)
    public void diesInOneSecond(GameTestHelper helper) {
        floor(helper);
        Undead zombie = still(helper, "savannah_zombie", 3.5, 3.5);
        zombie.kill(helper.getLevel());
        helper.runAfterDelay(15, () -> helper.assertFalse(zombie.isRemoved(), "sumiu cedo demais"));
        helper.runAfterDelay(25, () -> {
            helper.assertTrue(zombie.isRemoved(), "não sumiu");
            helper.succeed();
        });
    }

    /** No difícil todo aldeão morto por um zumbi vira aldeão zumbi; morto por esqueleto, só morre. */
    @GameTest(environment = HARD)
    public void zombieTurnsTheVillager(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        Undead skeleton = still(helper, "hollow", 1.5, 1.5);
        Undead zombie = still(helper, "swamp_zombie", 5.5, 1.5);
        Villager first = helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, new Vec3(1.5, 1, 3.5));
        first.hurtServer(level, level.damageSources().mobAttack(skeleton), 1000.0F);
        AABB bounds = helper.getBounds().inflate(1.0);
        helper.assertTrue(level.getEntities(EntityTypes.ZOMBIE_VILLAGER, bounds, e -> true).isEmpty(), "o esqueleto transformou o aldeão");
        Villager second = helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, new Vec3(5.5, 1, 3.5));
        second.hurtServer(level, level.damageSources().mobAttack(zombie), 1000.0F);
        helper.assertTrue(level.getEntities(EntityTypes.ZOMBIE_VILLAGER, bounds, e -> true).size() == 1, "o aldeão não virou zumbi");
        level.getEntities(EntityTypes.ZOMBIE_VILLAGER, bounds, e -> true).forEach(net.minecraft.world.entity.Entity::discard);
        helper.succeed();
    }

    /** No difícil o zumbi ferido chama outro igual, a 7 blocos ou mais, já com o mesmo alvo. */
    @GameTest(environment = HARD, maxTicks = 400)
    public void hurtZombieCallsAnother(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        floor(helper);
        Undead zombie = still(helper, "dark_oak_zombie", 3.5, 3.5);
        Villager villager = target(helper, 6.5, 6.5);
        // o céu só escurece alguns ticks depois de o ambiente marcar meia-noite
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(level.getSkyDarken() >= 10, "o céu ainda está claro: " + Skylight.describe(helper))).thenExecute(() -> {
            // uma laje larga na altura dele, para o sorteio achar chão
            List<BlockPos> slab = new ArrayList<>();
            for (int x = -16; x <= 16; x++) {
                for (int z = -16; z <= 16; z++) {
                    BlockPos pos = zombie.blockPosition().offset(x, -1, z);
                    if (level.getBlockState(pos).isAir()) {
                        level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
                        slab.add(pos);
                    }
                }
            }
            zombie.becomeLeader();
            zombie.getAttribute(Attributes.SPAWN_REINFORCEMENTS_CHANCE).setBaseValue(1.0);
            AABB area = new AABB(zombie.blockPosition()).inflate(48.0);
            List<Creature> called = new ArrayList<>();
            for (int i = 0; i < 40 && called.isEmpty(); i++) {
                zombie.damageCooldownTime = 0;
                zombie.setHealth(zombie.getMaxHealth());
                zombie.getAttribute(Attributes.SPAWN_REINFORCEMENTS_CHANCE).setBaseValue(5.0);
                zombie.hurtServer(level, level.damageSources().mobAttack(villager), 1.0F);
                level.getEntities(zombie.getType(), area, other -> other != zombie).forEach(other -> called.add((Creature) other));
            }
            slab.forEach(pos -> level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()));
            helper.assertTrue(zombie.canBreakDoors() && zombie.getMaxHealth() >= 50.0F, "o líder não ficou mais forte");
            helper.assertFalse(called.isEmpty(), "ninguém veio");
            double distance = Math.sqrt(called.getFirst().distanceToSqr(zombie));
            helper.assertTrue(distance >= 6.0, "o reforço nasceu perto demais: " + distance);
            helper.assertTrue(called.getFirst().getTarget() == villager, "o reforço veio sem o alvo");
            called.forEach(Creature::discard);
        }).thenSucceed();
    }
}
