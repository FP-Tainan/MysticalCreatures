package net.mysticalcreatures.test;

import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.Legendary;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.block.DoomFireBlock;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.WispPurse;
import net.mysticalcreatures.item.LegendaryItems;

/**
 * As criaturas do Legendary Creatures na fatia 4: imunidades, golpe com tempo, Doom Fire do devorador, nascimento por
 * evento e de ovo saindo da terra, investida e mordida de raiz do cão e a bolsa de XP do fogo-fátuo.
 */
public class LegendaryGameTest {
    private static final List<String> LEGENDARY = List.of("corpse_eater", "forest_mojo", "desert_mojo", "hound", "wisp", "nether_wisp", "ender_wisp",
            "field_scarecrow");

    private static Player playerAt(GameTestHelper helper, double x, double z) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        Vec3 at = helper.absoluteVec(new Vec3(x, 2, z));
        player.setPos(at.x, at.y, at.z);
        return player;
    }

    /** Chão de pedra em y = 1, de (x0, z0) a (x1, z1). */
    private static void floor(GameTestHelper helper, int x0, int z0, int x1, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        }
    }

    @GameTest
    public void legendaryShrugOffFallDrowningAndCactus(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (String id : LEGENDARY) {
            Creature creature = helper.spawnWithNoFreeWill(Kind.byId(id).type(), new BlockPos(1, 2, 1));
            helper.assertFalse(creature.hurtServer(level, level.damageSources().fall(), 4.0F), id + " sentiu a queda");
            helper.assertFalse(creature.hurtServer(level, level.damageSources().drown(), 4.0F), id + " se afogou");
            helper.assertFalse(creature.hurtServer(level, level.damageSources().cactus(), 4.0F), id + " sentiu o cacto");
            helper.assertTrue(creature.getHealth() == creature.getMaxHealth(), id + " perdeu vida");
            creature.discard();
        }
        helper.succeed();
    }

    /** O mojo começa o golpe ao alcançar o jogador e o dano sai 6 ticks depois, no tick da animação. */
    @GameTest(maxTicks = 200)
    public void mojoStrikeLandsOnItsTick(GameTestHelper helper) {
        floor(helper, 0, 0, 3, 4);
        Creature mojo = helper.spawn(Kind.byId("forest_mojo").type(), new BlockPos(1, 2, 1));
        mojo.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
        Player player = playerAt(helper, 1.5, 3.0);
        mojo.setTarget(player);
        long[] started = {-1};
        long[] hit = {-1};
        helper.onEachTick(() -> {
            long now = helper.getLevel().getGameTime();
            if (started[0] < 0 && mojo.action() == Creature.Action.ATTACK) started[0] = now;
            if (hit[0] < 0 && player.getHealth() < player.getMaxHealth()) hit[0] = now;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(started[0] >= 0, "o mojo não começou o golpe");
            helper.assertTrue(hit[0] >= 0, "o golpe não acertou");
            long delay = hit[0] - started[0];
            helper.assertTrue(delay >= 5 && delay <= 7, "o dano saiu " + delay + " ticks depois do começo, não 6");
        });
    }

    /** O devorador morto põe Doom Fire em volta, no chão firme. */
    @GameTest(maxTicks = 100)
    public void corpseEaterLeavesDoomFire(GameTestHelper helper) {
        floor(helper, 0, 0, 6, 6);
        Creature eater = helper.spawnWithNoFreeWill(Kind.byId("corpse_eater").type(), new BlockPos(3, 2, 3));
        eater.kill(helper.getLevel());
        helper.succeedWhen(() -> {
            int fires = 0;
            for (int x = 1; x <= 5; x++) {
                for (int z = 1; z <= 5; z++) {
                    if (helper.getBlockState(new BlockPos(x, 2, z)).getBlock() instanceof DoomFireBlock) fires++;
                }
            }
            helper.assertTrue(fires > 0, "nenhum Doom Fire em volta do devorador");
        });
    }

    /** O Doom Fire só fica em chão firme e queima quem entra. */
    @GameTest(maxTicks = 100)
    public void doomFireNeedsGroundAndBurns(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        floor(helper, 1, 1, 1, 1);
        helper.assertFalse(Legendary.placeDoomFire(level, helper.absolutePos(new BlockPos(4, 4, 4))), "pôs fogo no ar");
        helper.assertTrue(Legendary.placeDoomFire(level, helper.absolutePos(new BlockPos(1, 2, 1))), "não pôs fogo no chão de pedra");
        Creature hound = helper.spawnWithNoFreeWill(Kind.byId("hound").type(), new BlockPos(1, 2, 1));
        helper.succeedWhen(() -> helper.assertTrue(hound.getHealth() < hound.getMaxHealth() || hound.getRemainingFireTicks() > 0, "o fogo não queimou o cão"));
    }

    /** As chances do original e o nascimento saindo da terra, por evento e de ovo, que acaba sozinho. */
    @GameTest(maxTicks = 100)
    public void eventSpawnsComeOutOfTheGround(GameTestHelper helper) {
        Kind eater = Kind.byId("corpse_eater"), forest = Kind.byId("forest_mojo"), desert = Kind.byId("desert_mojo");
        helper.assertTrue(Legendary.killChance(eater, EntityTypes.ZOMBIE) == 0.005F, "devorador ao matar zumbi não é 0,5%");
        helper.assertTrue(Legendary.killChance(eater, EntityTypes.COW) == 0.0F, "a vaca devia estar fora da lista do devorador");
        helper.assertTrue(Legendary.killChance(forest, EntityTypes.ZOMBIE) == 0.0F, "o mojo não nasce de morte");
        helper.assertTrue(Legendary.breakChance(forest, Blocks.POPPY.defaultBlockState()) == 0.01F, "papoula não dá mojo da floresta");
        helper.assertTrue(Legendary.breakChance(desert, Blocks.CACTUS.defaultBlockState()) == 0.01F, "cacto não dá mojo do deserto");
        helper.assertTrue(Legendary.breakChance(desert, Blocks.DEAD_BUSH.defaultBlockState()) == 0.01F, "arbusto seco não dá mojo do deserto");
        helper.assertTrue(Legendary.breakChance(desert, Blocks.STONE.defaultBlockState()) == 0.0F, "pedra deu mojo");
        helper.assertTrue(Legendary.breakChance(forest, Blocks.CACTUS.defaultBlockState()) == 0.0F, "cacto deu mojo da floresta");

        floor(helper, 0, 0, 4, 4);
        Vec3 at = helper.absoluteVec(new Vec3(1.5, 2, 1.5));
        Creature fromEvent = Legendary.spawnFromEvent(helper.getLevel(), forest, at.x, at.y, at.z);
        helper.assertTrue(fromEvent != null && fromEvent.action() == Creature.Action.SPAWN, "o mojo do evento não saiu da terra");
        Creature fromEgg = eater.type().spawn(helper.getLevel(), helper.absolutePos(new BlockPos(3, 2, 3)), EntitySpawnReason.SPAWN_ITEM_USE);
        helper.assertTrue(fromEgg != null && fromEgg.action() == Creature.Action.SPAWN, "o devorador do ovo não saiu da terra");
        Creature fromCommand = eater.type().spawn(helper.getLevel(), helper.absolutePos(new BlockPos(3, 2, 1)), EntitySpawnReason.COMMAND);
        helper.assertTrue(fromCommand != null && fromCommand.action() == Creature.Action.NONE, "o devorador do comando saiu da terra");
        helper.succeedWhen(() -> {
            helper.assertFalse(fromEvent.isBeingBorn() || fromEgg.isBeingBorn(), "o nascimento não acabou");
            helper.assertTrue(fromEvent.action() != Creature.Action.SPAWN && fromEgg.action() != Creature.Action.SPAWN, "a animação de nascimento não acabou");
        });
    }

    /**
     * O espantalho sai de plantação quebrada (1%), menos de quem usa o chapéu de palha, que gasta 1 de durabilidade a cada
     * plantação, sem sorteio.
     */
    @GameTest(maxTicks = 100)
    public void scarecrowComesFromCropsUnlessHatted(GameTestHelper helper) {
        Kind scarecrow = Kind.byId("field_scarecrow");
        helper.assertTrue(Legendary.breakChance(scarecrow, Blocks.WHEAT.defaultBlockState()) == 0.01F, "trigo não dá espantalho");
        helper.assertTrue(Legendary.breakChance(scarecrow, Blocks.POTATOES.defaultBlockState()) == 0.01F, "batata não dá espantalho");
        helper.assertTrue(Legendary.breakChance(scarecrow, Blocks.POPPY.defaultBlockState()) == 0.0F, "papoula deu espantalho");
        floor(helper, 0, 0, 4, 4);
        ServerLevel level = helper.getLevel();
        BlockPos crop = helper.absolutePos(new BlockPos(2, 2, 2));
        Player player = playerAt(helper, 1.5, 1.5);
        ItemStack hat = new ItemStack(LegendaryItems.STRAW_HAT);
        player.setItemSlot(EquipmentSlot.HEAD, hat);
        helper.assertTrue(hat.getMaxDamage() == 220, "o chapéu devia durar 220, dura " + hat.getMaxDamage());
        for (int i = 0; i < 200; i++) {
            helper.assertTrue(Legendary.onBlockBroken(level, player, crop, Blocks.WHEAT.defaultBlockState()) == null, "nasceu espantalho de quem usa o chapéu");
        }
        helper.assertTrue(player.getItemBySlot(EquipmentSlot.HEAD).getDamageValue() == 200, "o chapéu não gastou 1 por plantação");
        player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        int born = 0;
        for (int i = 0; i < 1000; i++) {
            Creature creature = Legendary.onBlockBroken(level, player, crop, Blocks.WHEAT.defaultBlockState());
            if (creature == null) continue;
            helper.assertTrue(creature.kind().id.equals("field_scarecrow") && creature.action() == Creature.Action.SPAWN, "o espantalho não saiu da terra");
            born++;
            creature.discard();
        }
        helper.assertTrue(born > 0 && born < 40, "de 1000 plantações saíram " + born + " espantalhos, longe de 1%");
        helper.succeed();
    }

    /** Sem alvo o espantalho fica parado; com alvo, o dano sai 4 ticks depois do começo do golpe. */
    @GameTest(maxTicks = 200)
    public void scarecrowStandsStillThenStrikes(GameTestHelper helper) {
        floor(helper, 0, 0, 3, 4);
        Creature scarecrow = helper.spawn(Kind.byId("field_scarecrow").type(), new BlockPos(1, 2, 1));
        Vec3 start = scarecrow.position();
        long[] started = {-1};
        long[] hit = {-1};
        Player[] player = {null};
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(scarecrow.position().distanceTo(start) < 0.05, "o espantalho andou sem alvo");
            scarecrow.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
            player[0] = playerAt(helper, 1.5, 2.8);
            scarecrow.setTarget(player[0]);
        });
        helper.onEachTick(() -> {
            if (player[0] == null) return;
            long now = helper.getLevel().getGameTime();
            if (started[0] < 0 && scarecrow.action() == Creature.Action.ATTACK) started[0] = now;
            if (hit[0] < 0 && player[0].getHealth() < player[0].getMaxHealth()) hit[0] = now;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(started[0] >= 0, "o espantalho não começou o golpe");
            helper.assertTrue(hit[0] >= 0, "o golpe não acertou");
            long delay = hit[0] - started[0];
            helper.assertTrue(delay >= 3 && delay <= 5, "o dano saiu " + delay + " ticks depois do começo, não 4");
        });
    }

    /** A mordida de raiz prende o jogador (Raiz, sem andar), fere 3 por cima da armadura de diamante e firma o cão. */
    @GameTest(maxTicks = 200)
    public void houndRootHoldsThroughArmor(GameTestHelper helper) {
        floor(helper, 0, 0, 3, 4);
        Creature hound = helper.spawn(Kind.byId("hound").type(), new BlockPos(1, 2, 1));
        hound.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
        Player player = playerAt(helper, 1.5, 3.5);
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
        player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
        hound.setTarget(player);
        float[] firstLoss = {-1.0F};
        helper.onEachTick(() -> {
            if (firstLoss[0] < 0.0F && player.getHealth() < player.getMaxHealth()) firstLoss[0] = player.getMaxHealth() - player.getHealth();
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(player.hasEffect(Legendary.ROOT), "o jogador não ficou preso");
            helper.assertTrue(firstLoss[0] >= 2.99F, "a mordida feriu " + firstLoss[0] + ", não 3 por cima da armadura");
            helper.assertTrue(player.getAttributeValue(Attributes.MOVEMENT_SPEED) < 0.01, "o jogador preso ainda anda");
            helper.assertTrue(hound.getAttribute(Attributes.KNOCKBACK_RESISTANCE).hasModifier(MysticalCreatures.id("root_hold")), "o cão não ficou firme");
        });
    }

    /** De longe, o cão dispara, morde com a força da corrida e joga o jogador para cima. */
    @GameTest(maxTicks = 300)
    public void houndChargesFromAfar(GameTestHelper helper) {
        // na diagonal da área da prova, que tem parede em 7: 8,5 blocos, além dos 8 que a investida pede
        floor(helper, 0, 0, 6, 6);
        Creature hound = helper.spawn(Kind.byId("hound").type(), new BlockPos(0, 2, 0));
        Player player = playerAt(helper, 6.5, 6.5);
        hound.setTarget(player);
        boolean[] charged = {false};
        helper.onEachTick(() -> {
            if (hound.action() == Creature.Action.CHARGE) charged[0] = true;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(charged[0], "o cão não investiu");
            helper.assertTrue(player.getHealth() < player.getMaxHealth(), "a investida não acertou");
            helper.assertTrue(player.getDeltaMovement().y > 0.5, "a investida não levantou o jogador");
        });
    }

    /** O fogo-fátuo morto pelo jogador deixa a bolsa com o XP dele (30, 80, 240), que sai quando o jogador a estoura. */
    @GameTest(maxTicks = 120)
    public void wispLeavesPurseWithXp(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        floor(helper, 0, 0, 6, 2);
        Player player = playerAt(helper, 3.5, 4.5);
        int[] xp = {30, 80, 240};
        String[] ids = {"wisp", "nether_wisp", "ender_wisp"};
        Creature[] wisps = new Creature[3];
        for (int i = 0; i < 3; i++) {
            wisps[i] = helper.spawnWithNoFreeWill(Kind.byId(ids[i]).type(), new BlockPos(1 + 2 * i, 2, 1));
            helper.assertTrue(wisps[i].isNoGravity(), ids[i] + " não flutua");
            wisps[i].hurtServer(level, level.damageSources().playerAttack(player), 50.0F);
        }
        boolean[] popped = {false};
        helper.succeedWhen(() -> {
            for (int i = 0; i < 3; i++) {
                int variant = i;
                List<WispPurse> purses = level.getEntitiesOfClass(WispPurse.class, new AABB(wisps[i].blockPosition()).inflate(1.5), p -> p.getVariant() == variant);
                helper.assertTrue(purses.size() == 1, ids[i] + " deixou " + purses.size() + " bolsas");
                helper.assertTrue(purses.getFirst().xp() == xp[i], "a bolsa de " + ids[i] + " guarda " + purses.getFirst().xp() + " de XP");
            }
            if (!popped[0]) {
                popped[0] = true;
                for (WispPurse purse : level.getEntitiesOfClass(WispPurse.class, new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(10.0))) {
                    purse.hurtServer(level, level.damageSources().playerAttack(player), 5.0F);
                }
            }
            helper.assertTrue(!level.getEntitiesOfClass(ExperienceOrb.class, new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(10.0)).isEmpty(), "as bolsas não soltaram XP");
        });
    }
}
