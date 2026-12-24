package net.mysticalcreatures.test;

import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.Pets;

/**
 * A fatia 7: os golens poupam quem não era monstro no original e os bichos domados; o creepling domado com vela, que
 * senta, segue e se cura com farinha de osso; o dono e o sentar gravados; o fantasma domado com baga, os três modos, o
 * desencantar e o totem; o fantasminha que pega e planta muda e se enterra à noite; a troca do kodama e a variante pela
 * posição; os gnomos que atacam o alvo do dono, atiram, jogam poção e curam os bichos domados.
 */
public class PetsGameTest {
    private static void floor(GameTestHelper helper, net.minecraft.world.level.block.Block block) {
        for (int x = 0; x <= 6; x++) {
            for (int z = 0; z <= 6; z++) helper.setBlock(new BlockPos(x, 1, z), block);
        }
    }

    private static Player player(GameTestHelper helper, double x, double z) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(helper.absoluteVec(new Vec3(x, 2, z)));
        return player;
    }

    /** O XP do orbe: orbes de mesmo valor que se encostam viram um só, com a quantidade gravada nele. */
    private static int xpOf(GameTestHelper helper, ExperienceOrb orb) {
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
        orb.saveWithoutId(output);
        return orb.getValue() * output.buildResult().getIntOr("Count", 1);
    }

    /** O espaço desta prova, com folga de um bloco e meio (as provas vizinhas também soltam mudas e itens). */
    private static AABB area(GameTestHelper helper) {
        return new AABB(Vec3.atCenterOf(helper.absolutePos(BlockPos.ZERO)), Vec3.atCenterOf(helper.absolutePos(new BlockPos(6, 5, 6)))).inflate(1.5);
    }

    // ---------------------------------------------------------------- golens

    /** O golem de ferro não caça o kodama (que no original é animal) nem o creepling domado. */
    @GameTest(maxTicks = 100)
    public void golemSparesKodamaAndTamedCreepling(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        IronGolem golem = helper.spawn(EntityTypes.IRON_GOLEM, new Vec3(1.5, 2, 1.5));
        helper.spawnWithNoFreeWill(Kind.byId("kodama").type(), new Vec3(4.5, 2, 4.5));
        Creature creepling = helper.spawnWithNoFreeWill(Kind.byId("creepling").type(), new Vec3(4.5, 2, 1.5));
        creepling.tame(player(helper, 3.5, 3.5));
        helper.runAfterDelay(80, () -> {
            helper.assertTrue(golem.getTarget() == null, "o golem pegou alvo: " + golem.getTarget());
            helper.succeed();
        });
    }

    /** O creepling selvagem era monstro no original: o golem caça. */
    @GameTest(maxTicks = 100)
    public void golemHuntsWildCreepling(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        IronGolem golem = helper.spawn(EntityTypes.IRON_GOLEM, new Vec3(1.5, 2, 1.5));
        Creature creepling = helper.spawnWithNoFreeWill(Kind.byId("creepling").type(), new Vec3(4.5, 2, 4.5));
        helper.succeedWhen(() -> helper.assertTrue(golem.getTarget() == creepling, "o golem não caçou o creepling selvagem"));
    }

    // ---------------------------------------------------------------- creepling

    /** Vela doma na hora, com vida cheia; farinha de osso cura 3; o dono agachado manda sentar e de pé manda seguir. */
    @GameTest(maxTicks = 60)
    public void creeplingTamedWithCandle(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        Creature creepling = helper.spawn(Kind.byId("creepling").type(), new Vec3(3.5, 2, 3.5));
        Player player = player(helper, 1.5, 1.5);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CANDLE, 2));
        creepling.setHealth(4.0F);
        creepling.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
        helper.assertTrue(creepling.isTame() && creepling.isOwnedBy(player), "a vela não domou");
        helper.assertTrue(creepling.getHealth() == creepling.getMaxHealth(), "domado novo sem a vida cheia");
        helper.assertTrue(player.getMainHandItem().getCount() == 1, "a vela não foi gasta");
        helper.assertTrue(creepling.isPersistenceRequired(), "o domado pode sumir");
        creepling.setHealth(4.0F);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BONE_MEAL));
        creepling.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
        helper.assertTrue(creepling.getHealth() == 7.0F, "a farinha de osso não curou 3: " + creepling.getHealth());
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setShiftKeyDown(true);
        creepling.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
        helper.assertTrue(creepling.isOrderedToSit(), "agachado não mandou sentar");
        helper.succeedWhen(() -> helper.assertTrue(creepling.isInSittingPose(), "não sentou (vivo " + creepling.isAlive() + ", no chão " + creepling.onGround() + ", sentar " + creepling.isOrderedToSit() + ", dano " + creepling.getLastDamageSource() + ")"));
    }

    /** O dono, o sentar e o modo voltam do disco, e o domado volta com as metas de estimação. */
    @GameTest
    public void ownerAndSittingAreSaved(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        Creature ghost = helper.spawn(Kind.byId("ghost").type(), new Vec3(3.5, 2, 3.5));
        Player player = player(helper, 1.5, 1.5);
        ghost.tame(player);
        ghost.setOrderedToSit(true);
        ghost.setPetMode(0);
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
        ghost.saveWithoutId(output);
        CompoundTag tag = output.buildResult();
        Creature copy = Kind.byId("ghost").type().create(helper.getLevel(), EntitySpawnReason.LOAD);
        copy.load(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), tag));
        helper.assertTrue(copy.isTame() && copy.getOwnerReference().matches(player), "o dono não voltou");
        helper.assertTrue(copy.isOrderedToSit() && copy.isInSittingPose(), "o sentar não voltou");
        ghost.discard();
        helper.succeed();
    }

    // ---------------------------------------------------------------- fantasma

    /** Baga doma 1 vez em 3 (e é gasta sempre); domado, fica sentado; o clique do dono troca o modo 0 → 1 → 2 → 0. */
    @GameTest
    public void ghostTamedWithBerriesCyclesModes(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        Creature ghost = helper.spawn(Kind.byId("ghost").type(), new Vec3(3.5, 3, 3.5));
        Player player = player(helper, 1.5, 1.5);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLOW_BERRIES, 64));
        int tries = 0;
        while (!ghost.isTame() && tries < 60) {
            ghost.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
            tries++;
        }
        helper.assertTrue(ghost.isTame() && ghost.isOwnedBy(player), "60 bagas e não domou");
        helper.assertTrue(player.getMainHandItem().getCount() == 64 - tries, "cada baga devia ser gasta");
        helper.assertTrue(ghost.isOrderedToSit() && ghost.petMode() == 0, "domado novo devia ficar sentado");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        ghost.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
        helper.assertTrue(ghost.petMode() == 1 && !ghost.isOrderedToSit() && ghost.followsOwner(), "o modo 1 não segue");
        ghost.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
        helper.assertTrue(ghost.petMode() == 2 && !ghost.followsOwner(), "o modo 2 ainda segue");
        ghost.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
        helper.assertTrue(ghost.petMode() == 0 && ghost.isOrderedToSit(), "o modo 0 não senta");
        helper.succeed();
    }

    /**
     * Item encantado dado ao fantasma: 72 ticks depois sai XP pelo custo mínimo dos encantamentos, sai um encantamento,
     * o custo de reparo sobe e o item cai.
     */
    @GameTest(maxTicks = 140)
    public void ghostUnenchants(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        Creature ghost = helper.spawn(Kind.byId("ghost").type(), new Vec3(3.5, 3, 3.5));
        Player player = player(helper, 1.5, 1.5);
        ghost.tame(player);
        var enchantments = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        Holder<Enchantment> sharpness = enchantments.getOrThrow(Enchantments.SHARPNESS);
        Holder<Enchantment> unbreaking = enchantments.getOrThrow(Enchantments.UNBREAKING);
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.enchant(sharpness, 5);
        sword.enchant(unbreaking, 3);
        int expected = sharpness.value().getMinCost(5) + unbreaking.value().getMinCost(3);
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        player.setShiftKeyDown(true);
        ghost.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
        helper.assertTrue(ghost.getMainHandItem().is(Items.IRON_SWORD) && player.getMainHandItem().isEmpty(), "o fantasma não pegou a espada");
        helper.assertTrue(ghost.action() == Creature.Action.UNENCHANT, "não começou a desencantar");
        helper.runAfterDelay(70, () -> helper.assertTrue(ghost.getMainHandItem().is(Items.IRON_SWORD), "soltou antes dos 72 ticks"));
        helper.succeedWhen(() -> {
            List<ItemEntity> items = helper.getLevel().getEntitiesOfClass(ItemEntity.class, area(helper), e -> e.getItem().is(Items.IRON_SWORD));
            helper.assertTrue(items.size() == 1, "a espada não caiu");
            ItemStack dropped = items.getFirst().getItem();
            ItemEnchantments left = dropped.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
            helper.assertTrue(left.size() == 1, "devia sobrar um encantamento: " + left);
            helper.assertTrue(dropped.getOrDefault(DataComponents.REPAIR_COST, 0) == 1, "o custo de reparo não subiu");
            int xp = helper.getLevel().getEntitiesOfClass(ExperienceOrb.class, area(helper), e -> true).stream().mapToInt(orb -> xpOf(helper, orb)).sum();
            helper.assertTrue(xp == expected, "XP " + xp + " em vez de " + expected);
            helper.assertTrue(ghost.getMainHandItem().isEmpty(), "a mão não esvaziou");
        });
    }

    /** O totem na mão do fantasma salva o dono (e é gasto); o fantasma domado mantém o chunk carregado e o solta ao sumir. */
    @GameTest
    public void ghostTotemSavesOwner(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        Creature ghost = helper.spawn(Kind.byId("ghost").type(), new Vec3(3.5, 3, 3.5));
        Player player = player(helper, 1.5, 1.5);
        ghost.tame(player);
        ghost.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
        long chunk = ghost.chunkPosition().pack();
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(Pets.holdsChunk(helper.getLevel(), chunk), "o domado não mantém o chunk");
            player.setHealth(2.0F);
            helper.assertTrue(Pets.saveWithGhostTotem(player), "o totem não salvou");
            helper.assertTrue(player.getHealth() == 1.0F && player.hasEffect(MobEffects.REGENERATION) && player.hasEffect(MobEffects.ABSORPTION)
                    && player.hasEffect(MobEffects.FIRE_RESISTANCE), "o dono não recebeu o efeito do totem");
            helper.assertTrue(ghost.getMainHandItem().isEmpty(), "o totem não foi gasto");
            helper.assertFalse(Pets.saveWithGhostTotem(player), "salvou duas vezes com um totem");
            ghost.discard();
            // na arena do lado pode haver outro fantasma domado no mesmo chunk, e aí ele continua preso, como deve
            boolean shared = !helper.getLevel().getEntitiesOfClass(Creature.class, ghost.getBoundingBox().inflate(32.0), other -> other != ghost && other.isAlive()
                    && other.kind().pet == Kind.Pet.GHOST && other.getOwnerReference() != null && other.chunkPosition().pack() == chunk).isEmpty();
            helper.assertTrue(shared || !Pets.holdsChunk(helper.getLevel(), chunk), "o chunk ficou preso depois que o fantasma sumiu");
            // o chunk da prova é forçado pelo servidor de provas: o fantasma não pode desfazer isso ao sumir
            helper.assertTrue(helper.getLevel().getForceLoadedChunks().contains(chunk), "o fantasma desfez o chunk forçado da prova");
            helper.succeed();
        });
    }

    // ---------------------------------------------------------------- fantasminha

    /** Pega a muda do chão e planta na grama. */
    @GameTest(maxTicks = 700)
    public void smallGhostPicksAndPlantsSapling(GameTestHelper helper) {
        floor(helper, Blocks.GRASS_BLOCK);
        Creature ghost = helper.spawn(Kind.byId("small_ghost").type(), new Vec3(1.5, 3, 1.5));
        ghost.setVariant(0);
        Vec3 at = helper.absoluteVec(new Vec3(4.5, 2, 4.5));
        ItemEntity sapling = new ItemEntity(helper.getLevel(), at.x, at.y, at.z, new ItemStack(Items.OAK_SAPLING));
        sapling.setDeltaMovement(Vec3.ZERO);
        helper.getLevel().addFreshEntity(sapling);
        boolean[] held = {false};
        helper.onEachTick(() -> held[0] |= ghost.getMainHandItem().is(ItemTags.SAPLINGS));
        helper.succeedWhen(() -> {
            helper.assertTrue(held[0], "não pegou a muda");
            boolean planted = false;
            for (int x = 0; x <= 6; x++) {
                for (int z = 0; z <= 6; z++) planted |= helper.getBlockState(new BlockPos(x, 2, z)).is(BlockTags.SAPLINGS);
            }
            helper.assertTrue(planted, "não plantou");
        });
    }

    /** O da planta se enterra à noite sobre a grama e acorda de dia. */
    @GameTest(maxTicks = 120)
    public void smallGhostBuriesAtNight(GameTestHelper helper) {
        floor(helper, Blocks.GRASS_BLOCK);
        // terra sob a grama, como no mundo: enterrado, o bloco de baixo dele passa a ser o de baixo da grama
        for (int x = 0; x <= 6; x++) {
            for (int z = 0; z <= 6; z++) helper.setBlock(new BlockPos(x, 0, z), Blocks.DIRT);
        }
        helper.setTime(18000);
        Creature ghost = helper.spawn(Kind.byId("small_ghost").type(), new Vec3(3.5, 2.05, 3.5));
        ghost.setVariant(1);
        helper.runAfterDelay(50, () -> {
            helper.assertTrue(ghost.isInSittingPose(), "não se enterrou à noite (escuro " + helper.getLevel().isDarkOutside() + ", chão " + helper.getLevel().getBlockState(ghost.blockPosition().below()) + ", variante " + ghost.getVariant() + ", y " + ghost.getY() + ", ferido por " + ghost.getLastDamageSource() + ")");
            helper.assertTrue(ghost.getY() < helper.absolutePos(new BlockPos(0, 2, 0)).getY(), "não desceu no bloco");
            helper.setTime(1000);
        });
        helper.runAfterDelay(60, () -> {
            helper.assertFalse(ghost.isInSittingPose(), "não acordou de dia");
            helper.succeed();
        });
    }

    // ---------------------------------------------------------------- kodama

    /** Ametista vira uma muda da tag (não azaleia) 49 ticks depois; a do chão também. */
    @GameTest(maxTicks = 200)
    public void kodamaBartersAmethyst(GameTestHelper helper) {
        floor(helper, Blocks.GRASS_BLOCK);
        Creature kodama = helper.spawn(Kind.byId("kodama").type(), new Vec3(1.5, 2, 1.5));
        kodama.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
        Player player = player(helper, 2.5, 2.5);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.AMETHYST_SHARD, 3));
        kodama.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
        kodama.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
        helper.assertTrue(player.getMainHandItem().getCount() == 2, "devia gastar uma ametista só (a segunda é recusada na troca)");
        helper.assertTrue(kodama.getMainHandItem().is(Items.AMETHYST_SHARD), "o kodama não segurou a ametista");
        helper.runAfterDelay(45, () -> helper.assertTrue(kodama.getMainHandItem().is(Items.AMETHYST_SHARD), "trocou antes da hora"));
        helper.succeedWhen(() -> {
            List<ItemEntity> saplings = helper.getLevel().getEntitiesOfClass(ItemEntity.class, area(helper), e -> e.getItem().is(ItemTags.SAPLINGS));
            helper.assertTrue(saplings.size() == 1, "a muda não saiu");
            helper.assertFalse(saplings.getFirst().getItem().is(Items.AZALEA) || saplings.getFirst().getItem().is(Items.FLOWERING_AZALEA), "saiu azaleia");
            helper.assertTrue(kodama.getMainHandItem().isEmpty(), "a mão não esvaziou");
        });
    }

    /** Kodama pega ametista do chão sozinho e troca. */
    @GameTest(maxTicks = 200)
    public void kodamaPicksUpAmethyst(GameTestHelper helper) {
        floor(helper, Blocks.GRASS_BLOCK);
        Creature kodama = helper.spawn(Kind.byId("kodama").type(), new Vec3(3.5, 2, 3.5));
        kodama.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
        Vec3 at = helper.absoluteVec(new Vec3(3.5, 2, 3.5));
        ItemEntity shard = new ItemEntity(helper.getLevel(), at.x, at.y, at.z, new ItemStack(Items.AMETHYST_SHARD, 2));
        shard.setDeltaMovement(Vec3.ZERO);
        shard.setNoPickUpDelay();
        helper.getLevel().addFreshEntity(shard);
        // quando ele pega, a pilha de 2 fica com 1
        int[] leftWhenTaken = {-1};
        helper.onEachTick(() -> {
            if (leftWhenTaken[0] < 0 && kodama.getMainHandItem().is(Items.AMETHYST_SHARD)) leftWhenTaken[0] = shard.isAlive() ? shard.getItem().getCount() : 0;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(leftWhenTaken[0] == 1, "devia tirar só uma da pilha: sobrou " + leftWhenTaken[0]);
            helper.assertFalse(helper.getLevel().getEntitiesOfClass(ItemEntity.class, area(helper), e -> e.getItem().is(ItemTags.SAPLINGS)).isEmpty(),
                    "a muda não saiu");
        });
    }

    /** A variante de quem nasce sai da posição e da semente do mundo: no mesmo lugar, a mesma, entre a 2 e a 5. */
    @GameTest
    public void kodamaVariantFollowsPosition(GameTestHelper helper) {
        floor(helper, Blocks.GRASS_BLOCK);
        BlockPos pos = helper.absolutePos(new BlockPos(3, 2, 3));
        Creature first = Kind.byId("kodama").type().spawn(helper.getLevel(), pos, EntitySpawnReason.SPAWN_ITEM_USE);
        Creature second = Kind.byId("kodama").type().spawn(helper.getLevel(), pos, EntitySpawnReason.SPAWN_ITEM_USE);
        helper.assertTrue(first.getVariant() == second.getVariant(), "no mesmo lugar saíram variantes diferentes");
        helper.assertTrue(first.getVariant() >= 1 && first.getVariant() <= 4, "variante fora da 2 a 5: " + (first.getVariant() + 1));
        helper.succeed();
    }

    // ---------------------------------------------------------------- gnomos

    /** O guerreiro ataca o monstro que o dono feriu, e não o aldeão que o dono feriu. */
    @GameTest(maxTicks = 200)
    public void warriorGnomeAttacksOwnersEnemy(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        Creature gnome = helper.spawn(Kind.byId("warrior_gnome").type(), new Vec3(1.5, 2, 1.5));
        Player player = player(helper, 1.5, 3.5);
        gnome.tame(player);
        Villager villager = helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, new Vec3(5.5, 2, 1.5));
        player.setLastHurtMob(villager);
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(gnome.getTarget() == null, "o gnomo foi atrás do aldeão");
            Zombie zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new Vec3(4.5, 2, 4.5));
            zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
            player.setLastHurtMob(zombie);
            helper.succeedWhen(() -> helper.assertTrue(gnome.getTarget() == zombie && zombie.getHealth() < zombie.getMaxHealth(), "o gnomo não bateu no zumbi"));
        });
    }

    /** O arqueiro atira flechas no monstro que o dono feriu. */
    @GameTest(maxTicks = 200)
    public void archerGnomeShoots(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        Creature gnome = helper.spawn(Kind.byId("archer_gnome").type(), new Vec3(1.5, 2, 1.5));
        Player player = player(helper, 1.5, 3.5);
        gnome.tame(player);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new Vec3(5.5, 2, 5.5));
        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        player.setLastHurtMob(zombie);
        boolean[] shot = {false};
        helper.onEachTick(() -> shot[0] |= !helper.getLevel().getEntitiesOfClass(Arrow.class, area(helper), a -> a.getOwner() == gnome).isEmpty());
        helper.succeedWhen(() -> helper.assertTrue(shot[0] && gnome.getTarget() == zombie, "o arqueiro não atirou"));
    }

    /** O curandeiro joga poção de cura no aldeão ferido. */
    @GameTest(maxTicks = 800)
    public void healingGnomeThrowsPotion(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        Creature healer = helper.spawn(Kind.byId("healing_gnome").type(), new Vec3(1.5, 2, 1.5));
        Villager villager = helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, new Vec3(4.5, 2, 4.5));
        villager.setHealth(10.0F);
        helper.succeedWhen(() -> helper.assertTrue(villager.getHealth() > 10.0F, "a poção não curou o aldeão: alvo " + healer.getTarget() + " em " + healer.position() + " indo " + healer.getNavigation().getPath() + " aldeão " + villager.position()));
    }

    /** Todo gnomo cura 1 de vida dos bichos domados por perto a cada 200 ticks. */
    @GameTest(maxTicks = 260)
    public void gnomeHealsTamedPets(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        Creature gnome = helper.spawn(Kind.byId("warrior_gnome").type(), new Vec3(1.5, 2, 1.5));
        gnome.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
        Creature creepling = helper.spawnWithNoFreeWill(Kind.byId("creepling").type(), new Vec3(3.5, 2, 1.5));
        creepling.tame(player(helper, 3.5, 3.5));
        creepling.setHealth(5.0F);
        helper.succeedWhen(() -> helper.assertTrue(creepling.getHealth() == 6.0F, "o gnomo não curou o creepling: " + creepling.getHealth()));
    }
}
