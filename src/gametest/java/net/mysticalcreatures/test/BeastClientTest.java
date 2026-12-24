package net.mysticalcreatures.test;

import java.util.List;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.block.GraveyardBlocks;
import net.mysticalcreatures.block.PixieBlocks;
import net.mysticalcreatures.block.PixieKeeper;
import net.mysticalcreatures.entity.ice.*;
import net.mysticalcreatures.entity.ice.IceEntities;
import net.mysticalcreatures.entity.ice.Siren;
import net.mysticalcreatures.entity.ice.StymphalianFeather;
import net.mysticalcreatures.entity.ice.TintParticle;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.entity.mowz.MowzieCreature;
import net.mysticalcreatures.item.BeastItems;

/** As outras criaturas do Ice and Fire em fotos: poses, armas, o raio da cocatriz, as estátuas e as moradas das pixies. */
public class BeastClientTest extends IceClientTest {
    protected static final int Y = MowzClientTest.Y;

    @Override
    protected void photos(ClientGameTestContext context, TestServerContext server) {
        server.runCommand("time set 6000");
        this.wanderers(context, server);
        this.maidens(context, server);
        this.giants(context, server);
        this.statues(context, server);
        this.homes(context, server);
        this.skulls(context, server);
        this.chest(context, server, 54, "mowz_fera_itens_1");
        this.chest(context, server, 108, "mowz_fera_itens_2");
        this.fly(server, false);
        server.runCommand("tp @a 0 " + Y + " 0 0 5");
        this.held(context, server, "fera_cabeca", BeastItems.GORGON_HEAD, null, player -> player.startUsingItem(InteractionHand.MAIN_HAND));
        this.held(context, server, "fera_arma", BeastItems.TROLL_WEAPONS.get(Troll.Weapon.AXE), BeastItems.BLINDFOLD, player -> {});
        this.held(context, server, "fera_casa", PixieBlocks.HOUSES.get(1).asItem(), BeastItems.EARPLUGS, player -> {});
    }

    private static BiConsumer<MowzieCreature, ServerLevel> armed(int breed, Troll.Weapon weapon) {
        return color(breed).andThen((mob, level) -> ((Troll) mob).setWeapon(weapon));
    }

    private static BiConsumer<MowzieCreature, ServerLevel> floating(int variant, double high) {
        return color(variant).andThen((mob, level) -> {
            mob.setNoGravity(true);
            mob.setPos(mob.getX(), mob.getY() + high, mob.getZ());
        });
    }

    private void wanderers(ClientGameTestContext context, TestServerContext server) {
        String troll = "troll", ghost = "graveyard_ghost", pixie = "pixie", bird = "cockatrice";
        MowzAnim none = MowzAnim.NONE;
        this.row(context, server, "fera_troll_1", 3.0, 10.0, List.of(pose(troll, none, 0, 215, armed(0, Troll.Weapon.TRUNK)), pose(troll, none, 0, 215, armed(1, Troll.Weapon.COLUMN_FROST)), pose(troll, none, 0, 145, armed(2, Troll.Weapon.HAMMER)), pose(troll, none, 0, 145, armed(0, Troll.Weapon.AXE))));
        this.row(context, server, "fera_troll_2", 4.0, 10.0, List.of(pose(troll, MowzAnim.TROLL_STRIKE_VERTICAL, 9, 215, armed(0, Troll.Weapon.COLUMN_FOREST)), pose(troll, MowzAnim.TROLL_STRIKE_HORIZONTAL, 10, 180, armed(1, Troll.Weapon.TRUNK_FROST)), pose(troll, MowzAnim.TROLL_ROAR, 12, 180, armed(2, Troll.Weapon.COLUMN))));
        server.runCommand("time set 18000");
        server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
        this.row(context, server, "fera_fantasma", 2.0, 6.0, List.of(pose(ghost, none, 0, 215, floating(0, 0.2)), pose(ghost, MowzAnim.GHOST_SCARE, 14, 180, floating(1, 0.2)), pose(ghost, MowzAnim.GHOST_HIT, 4, 180, floating(2, 0.2)), pose(ghost, none, 0, 180, floating(0, 0.2).andThen((mob, level) -> ((Ghost) mob).setShoppingList(true)))));
        server.runCommand("effect clear @a");
        server.runCommand("time set 6000");
        this.row(context, server, "fera_pixie", 1.0, 3.6, List.of(pose(pixie, none, 0, 215, floating(0, 0.6)), pose(pixie, none, 0, 180, floating(1, 0.6)), pose(pixie, none, 0, 145, floating(2, 0.6).andThen((mob, level) -> mob.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD)))),
                pose(pixie, none, 0, 180, floating(3, 0.6).andThen((mob, level) -> mob.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GRASS_BLOCK)))), pose(pixie, none, 0, 215, color(4).andThen((mob, level) -> mob.setInSittingPose(true)))));
        BiConsumer<MowzieCreature, ServerLevel> hen = (mob, level) -> ((Cockatrice) mob).setHen(true);
        this.row(context, server, "fera_cocatriz_1", 2.0, 6.0, List.of(pose(bird, none, 0, 215, color(0)), pose(bird, none, 0, 215, hen), pose(bird, none, 0, 215, (mob, level) -> ((IceMount) mob).setAge(-20000)), pose(bird, none, 0, 145, hen.andThen((mob, level) -> ((IceMount) mob).setAge(-20000))), pose(bird, none, 0, 215, (mob, level) -> mob.setInSittingPose(true))));
        this.row(context, server, "fera_cocatriz_2", 2.4, 6.0, List.of(pose(bird, MowzAnim.COCKATRICE_BITE, 6, 215, color(0)), pose(bird, MowzAnim.COCKATRICE_JUMPAT, 9, 215, color(0)), pose(bird, MowzAnim.COCKATRICE_WATTLESHAKE, 10, 180, color(0)), pose(bird, MowzAnim.COCKATRICE_EAT, 10, 145, color(0))));
        this.effect(context, server, "fera_raio", 7.0, 1.6, 50, level -> {
            Cockatrice one = spawn(level, Kind.byId("cockatrice").type(), 3.0, 90.0F);
            Mob bear = spawn(level, EntityTypes.POLAR_BEAR, -3.0, 270.0F);
            call(one, "mark", 16 << 10, true);
            one.getEntityData().set(seen(), bear.getId());
        });
    }

    private static BiConsumer<MowzieCreature, ServerLevel> marked(int variant, int mark, int song) {
        return color(variant).andThen((mob, level) -> {
            call(mob, "mark", mark, true);
            mob.setOnGround(true);
            if (mob instanceof Siren siren) siren.setSong(song);
        });
    }

    /** A górgona viva e a decapitada, a sereia cantando, nadando e furiosa, e a ave no chão e no ar. */
    private void maidens(ClientGameTestContext context, TestServerContext server) {
        String gorgon = "gorgon", siren = "siren", bird = "stymphalian_bird";
        MowzAnim none = MowzAnim.NONE;
        this.row(context, server, "fera_gorgona", 2.0, 5.5, List.of(pose(gorgon, none, 0, 215, color(0)), pose(gorgon, MowzAnim.GORGON_SCARE, 14, 180, color(0)), pose(gorgon, MowzAnim.GORGON_HIT, 5, 145, color(0))));
        this.effect(context, server, "fera_gorgona_morta", 5.0, 1.2, 60, level -> {
            for (int i = 0; i < 2; i++) ((LivingEntity) spawn(level, Kind.byId("gorgon").type(), 1.2 - i * 2.4, i == 0 ? 215.0F : 145.0F)).setHealth(0.0F);
        });
        BiConsumer<MowzieCreature, ServerLevel> angry = (mob, level) -> mob.setAggressive(true);
        this.row(context, server, "fera_sereia_1", 2.6, 6.0, List.of(pose(siren, none, 0, 215, marked(0, 16, 0)), pose(siren, none, 0, 180, marked(1, 16, 1)), pose(siren, none, 0, 145, marked(2, 16, 2))));
        this.row(context, server, "fera_sereia_2", 2.6, 6.0, List.of(pose(siren, none, 0, 215, floating(0, 0.8).andThen((mob, level) -> call(mob, "mark", 32, true))), pose(siren, MowzAnim.SIREN_BITE, 6, 215, angry), pose(siren, MowzAnim.SIREN_PULL, 6, 145, color(1).andThen(angry))));
        BiConsumer<MowzieCreature, ServerLevel> flying = floating(0, 1.2).andThen((mob, level) -> call(mob, "mark", 16, true));
        this.row(context, server, "fera_ave", 2.4, 7.0, List.of(pose(bird, none, 0, 215, marked(0, 0, 0)), pose(bird, none, 0, 215, flying), pose(bird, MowzAnim.STYMPHALIAN_SHOOT_ARROWS, 8, 180, flying), pose(bird, MowzAnim.STYMPHALIAN_PECK, 7, 145, marked(0, 0, 0)), pose(bird, MowzAnim.STYMPHALIAN_SPEAK, 5, 145, marked(0, 0, 0))));
        this.effect(context, server, "fera_penas", 3.0, 1.0, 6, level -> {
            for (int i = 0; i < 3; i++) {
                StymphalianFeather feather = new StymphalianFeather(IceEntities.STYMPHALIAN_FEATHER, level);
                feather.setNoGravity(true);
                feather.setPos(1.0 - i, Y + 0.7, 1.0);
                feather.shoot(i - 1.0, 0.2, 0.6, 0.01F, 0.0F);
                level.addFreshEntity(feather);
            }
        });
        // o canto só pega quem joga de verdade
        server.runCommand("gamemode survival @a");
        server.runCommand("tp @a 0 " + Y + " -14 0 0");
        server.runOnServer(s -> {
            Siren singer = spawn(s.overworld(), Kind.byId(siren).type(), 0.0, 180.0F);
            singer.setNoAi(false);
            singer.removeFreeWill();
        });
        context.waitTicks(40);
        context.takeScreenshot("mowz_fera_canto_1");
        context.runOnClient(game -> {
            if (Siren.charmer(game.player) == null) throw new AssertionError("a sereia não enfeitiçou quem joga");
            game.level.addParticle(new TintParticle(TintParticle.SIREN_FACE, 1), game.player.getX(), game.player.getY(), game.player.getZ(), 0.0, 0.0, 0.0);
        });
        context.waitTicks(14);
        context.takeScreenshot("mowz_fera_canto_2");
        server.runCommand("gamemode creative @a");
        this.clear(context, server);
        this.fly(server, true);
        for (int i = 0; i < 2; i++) {
            context.runOnClient(game -> game.level.addParticle(new TintParticle(TintParticle.GHOST_SCARE, 1), game.player.getX(), game.player.getY(), game.player.getZ(), 0.0, 0.0, 0.0));
            context.waitTicks(6 + i * 3);
            context.takeScreenshot("mowz_fera_susto_" + (i + 1));
            context.waitTicks(20);
        }
    }

    private static BiConsumer<MowzieCreature, ServerLevel> worm(int variant, float size, double high) {
        return color(variant).andThen((mob, level) -> ((DeathWorm) mob).grow(size, 5)).andThen(floating(variant, high));
    }

    private static BiConsumer<MowzieCreature, ServerLevel> serpent(int variant, float size, boolean ancient, int marks) {
        return floating(variant, 1.2).andThen((mob, level) -> {
            ((SeaSerpent) mob).grow(size, ancient);
            // sem isto ela se arqueia, como no salto para fora da água
            mob.setOnGround(marks == 0);
            if (marks != 0) call(mob, "mark", marks, true);
        });
    }

    private static BiConsumer<MowzieCreature, ServerLevel> heads(int variant, int heads) {
        return marked(variant, 0, 0).andThen((mob, level) -> ((Hydra) mob).setHeads(heads));
    }

    /** O ciclope com o que faz e cego, o verme de três cores, a serpente de cada feitio e a hidra de uma a nove cabeças. */
    private void giants(ClientGameTestContext context, TestServerContext server) {
        String cyclops = "cyclops", worm = "death_worm", serpent = "sea_serpent", hydra = "hydra";
        MowzAnim none = MowzAnim.NONE;
        this.row(context, server, "fera_ciclope_1", 5.0, 17.0, List.of(pose(cyclops, none, 0, 215, color(0)), pose(cyclops, none, 0, 180, color(1)), pose(cyclops, none, 0, 145, color(2).andThen((mob, level) -> call(mob, "mark", 16, true)))));
        this.row(context, server, "fera_ciclope_2", 5.0, 17.0, List.of(pose(cyclops, MowzAnim.CYCLOPS_STOMP, 10, 215, color(3)), pose(cyclops, MowzAnim.CYCLOPS_KICK, 10, 215, color(0)), pose(cyclops, MowzAnim.CYCLOPS_ROAR, 14, 145, color(1))));
        this.effect(context, server, "fera_ciclope_3", 20.0, 5.5, 24, level -> {
            Cyclops one = spawn(level, Kind.byId(cyclops).type(), 0.0, 215.0F);
            Mob husk = spawn(level, EntityTypes.HUSK, 3.0, 90.0F);
            husk.startRiding(one, true, true);
            one.animate(MowzAnim.CYCLOPS_EATPLAYER);
        });
        this.row(context, server, "fera_verme", 3.0, 7.0, List.of(pose(worm, none, 0, 235, worm(0, 1.0F, 0.0)), pose(worm, MowzAnim.DEATHWORM_BITE, 5, 235, worm(1, 1.0F, 0.0)), pose(worm, none, 0, 125, worm(2, 2.0F, 0.0))));
        this.row(context, server, "fera_serpente_1", 5.0, 13.0, List.of(pose(serpent, none, 0, 250, serpent(0, 2.0F, false, 0)), pose(serpent, MowzAnim.SERPENT_BITE, 8, 250, serpent(3, 2.0F, false, 0)), pose(serpent, MowzAnim.SERPENT_ROAR, 20, 110, serpent(5, 2.0F, false, 0))));
        this.row(context, server, "fera_serpente_2", 7.0, 15.0, List.of(pose(serpent, none, 0, 250, serpent(6, 3.0F, true, 0)), pose(serpent, none, 0, 110, serpent(1, 2.5F, false, 32))));
        this.row(context, server, "fera_hidra_1", 6.0, 13.0, List.of(pose(hydra, none, 0, 215, heads(0, 3)), pose(hydra, none, 0, 180, heads(1, 9)), pose(hydra, none, 0, 145, heads(2, 1))));
        this.effect(context, server, "fera_hidra_2", 9.0, 2.0, 12, level -> {
            Hydra one = spawn(level, Kind.byId(hydra).type(), 0.0, 180.0F);
            one.setHeads(5);
            call(one, "act", 0, 0, true);
            call(one, "act", 9, 2, true);
            call(one, "setSevered", 4);
        });
        this.effect(context, server, "fera_estatuas_3", 20.0, 5.0, 12, level -> {
            Stone.turn(level, spawn(level, Kind.byId(hydra).type(), 4.0, 180.0F));
            Stone.turn(level, spawn(level, Kind.byId(cyclops).type(), -3.0, 180.0F));
        });
    }

    @SuppressWarnings("unchecked")
    private static net.minecraft.network.syncher.EntityDataAccessor<Integer> seen() {
        try {
            var field = Cockatrice.class.getDeclaredField("SEEN");
            field.setAccessible(true);
            return (net.minecraft.network.syncher.EntityDataAccessor<Integer>) field.get(null);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @SuppressWarnings("unchecked")
    protected static <T extends LivingEntity> T spawn(ServerLevel level, EntityType<?> type, double x, float yaw) {
        T body = (T) type.create(level, EntitySpawnReason.COMMAND);
        body.snapTo(x, Y, 1.0, yaw, 0.0F);
        if (body instanceof Mob mob) {
            turn(mob, yaw);
            mob.setNoAi(true);
        }
        level.addFreshEntity(body);
        return body;
    }

    /** Uma estátua de cada feitio: de osso novo, de GeckoLib, do jogo, com rachaduras e a de um jogador. */
    private void statues(ClientGameTestContext context, TestServerContext server) {
        String[] own = {"troll", "hippogryph", "dirt_golem", "frostmaw", "goblin_raider"};
        EntityType<?>[] game = {EntityTypes.COW, EntityTypes.CREEPER, EntityTypes.SHEEP, EntityTypes.VILLAGER, EntityTypes.SPIDER};
        this.effect(context, server, "fera_estatuas_1", 11.0, 2.4, 12, level -> {
            for (int i = 0; i < own.length; i++) if (Kind.byId(own[i]) != null) Stone.turn(level, spawn(level, Kind.byId(own[i]).type(), 7.0 - i * 3.5, 215.0F));
        });
        this.effect(context, server, "fera_estatuas_2", 6.0, 1.4, 12, level -> {
            for (int i = 0; i < game.length; i++) {
                StoneStatue statue = Stone.turn(level, spawn(level, game[i], 4.0 - i * 1.7, 215.0F));
                ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
                for (int n = 0; n < i * 2; n++) statue.skipAttackInteraction(player);
            }
            ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            StoneStatue twin = StoneStatue.of(player);
            twin.snapTo(-4.4, Y, 1.0, 180.0F, 0.0F);
            level.addFreshEntity(twin);
        });
    }

    /** As seis casas, com e sem gente, os jarros, o baú amaldiçoado simples e duplo e a terra do cemitério. */
    private void homes(ClientGameTestContext context, TestServerContext server) {
        this.blocks(context, server, "fera_casas", 5.0, 1.2, level -> {
            for (int i = 0; i < 6; i++) {
                BlockPos pos = new BlockPos(3 - i, Y, 1);
                level.setBlock(pos, PixieBlocks.HOUSES.get(i).defaultBlockState(), Block.UPDATE_CLIENTS);
                if (i < 5 && level.getBlockEntity(pos) instanceof PixieKeeper keeper) keeper.put(i);
            }
        });
        this.blocks(context, server, "fera_jarros", 4.5, 1.2, level -> {
            level.setBlock(new BlockPos(3, Y, 1), PixieBlocks.EMPTY_JAR.defaultBlockState(), Block.UPDATE_CLIENTS);
            for (int i = 0; i < 5; i++) level.setBlock(new BlockPos(2 - i, Y, 1), PixieBlocks.JARS.get(i).defaultBlockState(), Block.UPDATE_CLIENTS);
        });
        this.blocks(context, server, "fera_cemiterio", 5.0, 1.6, level -> {
            var chest = GraveyardBlocks.GHOST_CHEST.defaultBlockState().setValue(ChestBlock.FACING, net.minecraft.core.Direction.NORTH);
            level.setBlock(new BlockPos(3, Y, 1), chest, Block.UPDATE_CLIENTS);
            level.setBlock(new BlockPos(1, Y, 1), chest.setValue(ChestBlock.TYPE, ChestType.RIGHT), Block.UPDATE_CLIENTS);
            level.setBlock(new BlockPos(0, Y, 1), chest.setValue(ChestBlock.TYPE, ChestType.LEFT), Block.UPDATE_CLIENTS);
            level.setBlock(new BlockPos(-2, Y, 1), GraveyardBlocks.GRAVEYARD_SOIL.defaultBlockState(), Block.UPDATE_CLIENTS);
        });
    }

    /** Uma fileira de blocos no lugar das criaturas, tirada depois da foto. */
    protected void blocks(ClientGameTestContext context, TestServerContext server, String name, double distance, double high, java.util.function.Consumer<ServerLevel> build) {
        this.effect(context, server, name, distance, high, 14, build);
        server.runOnServer(s -> {
            for (int x = -8; x <= 8; x++) for (int y = 0; y <= 4; y++) for (int z = 0; z <= 2; z++) s.overworld().setBlock(new BlockPos(x, Y + y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            s.overworld().getEntitiesOfClass(Pixie.class, new net.minecraft.world.phys.AABB(-20, Y - 5, -20, 20, Y + 20, 20)).forEach(Entity::discard);
        });
        context.waitTicks(3);
    }

    /** Os crânios novos, no chão e na parede. */
    private void skulls(ClientGameTestContext context, TestServerContext server) {
        for (boolean wall : new boolean[] {false, true}) {
            this.blocks(context, server, "fera_cranios_" + (wall ? 2 : 1), 6.0, 1.4, level -> {
                if (wall) for (int x = -8; x <= 8; x++) for (int y = 0; y <= 4; y++) level.setBlock(new BlockPos(x, Y + y, 2), Blocks.STONE_BRICKS.defaultBlockState(), Block.UPDATE_CLIENTS);
                Trophy.Head[] heads = Trophy.Head.values();
                for (int i = 5; i < heads.length; i++) DragonClientTest.skull(level, heads[i], 5.0 - (i - 5) * 2.0, wall);
            });
        }
    }
}
