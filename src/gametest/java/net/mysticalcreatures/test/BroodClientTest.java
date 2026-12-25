package net.mysticalcreatures.test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.block.BroodBlocks;
import net.mysticalcreatures.entity.brood.*;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.entity.mowz.MowzieCreature;
import net.mysticalcreatures.item.BroodItems;
import net.mysticalcreatures.item.IceItems;
import net.mysticalcreatures.world.BroodNests;

/** As criaturas da fatia 30 em fotos: as nove fênix, as doze aranhas, os olhos no escuro, a teia no jogador, os ovos, os ninhos e os itens. */
public class BroodClientTest extends AlexClientTest {
    private static final BiConsumer<MowzieCreature, ServerLevel> PLAIN = (mob, level) -> {}, BABY = (mob, level) -> ((Phoenix) mob).setBaby(true), SADDLE = (mob, level) -> ((Phoenix) mob).saddle(true);

    @Override
    protected void photos(ClientGameTestContext context, TestServerContext server) {
        server.runCommand("time set 6000");
        fill(server, 40, -1, -1, Blocks.GRASS_BLOCK.defaultBlockState());
        context.waitTicks(20);
        this.rows(context, server);
        this.dark(context, server);
        this.blocks(context, server);
        this.items(context, server);
        this.webbed(context, server);
        this.riding(context, server);
        this.roosts(context, server);
    }

    private static BiConsumer<MowzieCreature, ServerLevel> skin(int variant) {
        return (mob, level) -> mob.setVariant(variant);
    }

    private static final BiConsumer<MowzieCreature, ServerLevel> HANGING = high(1.6).andThen((mob, level) -> call(mob, "still", true));

    private void rows(ClientGameTestContext context, TestServerContext server) {
        List<Pose> birds = new ArrayList<>();
        for (Phoenix.Plume plume : Phoenix.Plume.values()) birds.add(pose(plume.id, NONE, 0, 215, PLAIN));
        for (int i = 0; i < 3; i++) this.row(context, server, "brood_fenix_" + (i + 1), 3.4, 7.5, birds.subList(i * 3, i * 3 + 3));
        this.row(context, server, "brood_fenix_4", 3.2, 8.0, List.of(pose("fire_phoenix", NONE, 0, 270, PLAIN), pose("fire_phoenix", NONE, 0, 215, BABY), pose("fire_phoenix", NONE, 0, 235, SADDLE), pose("fire_phoenix", NONE, 0, 180, high(1.0))));
        this.row(context, server, "brood_aranha_1", 2.2, 5.5, List.of(pose("desert_spider", NONE, 0, 215, PLAIN), pose("ice_spider", NONE, 0, 215, PLAIN), pose("jungle_spider", NONE, 0, 215, PLAIN), pose("mushroom_spider", NONE, 0, 215, PLAIN)));
        this.row(context, server, "brood_aranha_2", 2.2, 5.5, List.of(pose("taiga_spider", NONE, 0, 215, PLAIN), pose("birch_spider", NONE, 0, 215, PLAIN), pose("savanna_spider", NONE, 0, 215, PLAIN), pose("swamp_spider", NONE, 0, 215, PLAIN)));
        this.row(context, server, "brood_gruta", 2.2, 5.5, List.of(pose("cavern_spider", NONE, 0, 215, skin(0)), pose("cavern_spider", NONE, 0, 215, skin(1)), pose("cavern_spider", NONE, 0, 215, skin(2)), pose("cavern_spider", NONE, 0, 270, skin(0))));
        this.row(context, server, "brood_picada", 2.4, 5.5, List.of(pose("desert_spider", MowzAnim.SPIDER_ATTACK, 5, 270, PLAIN), pose("desert_spider", MowzAnim.SPIDER_ATTACK, 9, 270, PLAIN), pose("desert_spider", MowzAnim.SPIDER_ATTACK, 13, 270, PLAIN)));
        this.row(context, server, "brood_caranguejo", 3.0, 6.5, List.of(pose("spider_crab", NONE, 0, 215, PLAIN), pose("spider_crab", NONE, 0, 270, PLAIN), pose("spider_crab", MowzAnim.CRAB_LEAP, 12, 235, PLAIN), pose("spider_crab", MowzAnim.CRAB_ATTACK, 8, 235, PLAIN)));
        this.row(context, server, "brood_sculk", 2.4, 5.5, List.of(pose("sculk_spider", NONE, 0, 215, PLAIN), pose("sculk_spider", NONE, 0, 215, (mob, level) -> call(mob, "startle")), pose("sculk_spider", NONE, 0, 215, HANGING), pose("sculk_spider", NONE, 0, 270, HANGING)));
        this.row(context, server, "brood_realista_1", 3.6, 7.0, List.of(pose("realistic_spider", NONE, 0, 215, PLAIN), pose("realistic_spider", NONE, 0, 270, PLAIN), pose("realistic_spider", NONE, 0, 180, PLAIN)));
        this.row(context, server, "brood_realista_2", 3.6, 7.0, List.of(pose("realistic_spider", MowzAnim.ARACHNE_BITE, 4, 235, PLAIN), pose("realistic_spider", MowzAnim.ARACHNE_SPELL_SHOT, 3, 235, PLAIN), pose("realistic_spider", NONE, 0, 0, PLAIN)));
    }

    /** De noite, só os olhos (e a fênix de fogo). */
    private void dark(ClientGameTestContext context, TestServerContext server) {
        server.runCommand("time set 18000");
        this.row(context, server, "brood_noite", 2.4, 6.5, List.of(pose("cavern_spider", NONE, 0, 200, skin(1)), pose("ice_spider", NONE, 0, 200, PLAIN), pose("sculk_spider", NONE, 0, 200, PLAIN), pose("swamp_spider", NONE, 0, 200, PLAIN), pose("realistic_spider", NONE, 0, 200, PLAIN), pose("fire_phoenix", NONE, 0, 200, PLAIN)));
        server.runCommand("time set 6000");
    }

    private void blocks(ClientGameTestContext context, TestServerContext server) {
        server.runCommand("tp @a 0 " + (Y + 2) + " -5 0 20");
        server.runOnServer(s -> {
            ServerLevel level = s.overworld();
            int x = 5;
            for (Phoenix.Plume plume : Phoenix.Plume.values()) level.setBlock(new BlockPos(x--, Y, 0), BroodBlocks.EGGS.get(plume).defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(new BlockPos(x, Y, 0), BroodBlocks.DORMANT_EGG.defaultBlockState(), Block.UPDATE_CLIENTS);
            BlockState nest = BroodBlocks.BIRCH_NEST.defaultBlockState().setValue(BroodBlocks.BirchNest.FACING, Direction.NORTH);
            level.setBlock(new BlockPos(5, Y, 3), nest, Block.UPDATE_CLIENTS);
            level.setBlock(new BlockPos(3, Y, 3), nest.setValue(BroodBlocks.BirchNest.ACTIVE, false), Block.UPDATE_CLIENTS);
            for (int y = 0; y < 3; y++) {
                level.setBlock(new BlockPos(1, Y + y, 3), BroodBlocks.GIANT_BAMBOO_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
                level.setBlock(new BlockPos(-1, Y + y, 3), BroodBlocks.SCULK_STRING.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            for (int i = 0; i < 2; i++) {
                level.setBlock(new BlockPos(-2 - i, Y - 1, 2), Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
                level.setBlock(new BlockPos(-2 - i, Y, 2), (i == 0 ? BroodBlocks.SPIDER_LILY_PAD : Blocks.LILY_PAD).defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        });
        context.waitTicks(12);
        context.takeScreenshot("mowz_brood_blocos");
        fill(server, 8, 0, 4, Blocks.AIR.defaultBlockState());
        fill(server, 8, -1, -1, Blocks.GRASS_BLOCK.defaultBlockState());
        this.clear(context, server);
    }

    private void items(ClientGameTestContext context, TestServerContext server) {
        this.chest(context, server, IceItems.ALL.indexOf(BroodItems.AMBROSIA), "mowz_brood_itens");
        // o espinho e a bola de gelo no ar, e o pólen no chão
        this.fly(server, true);
        server.runCommand("tp @a 0 " + (Y + 0.4) + " -3.0 0 0");
        server.runOnServer(s -> {
            ServerLevel level = s.overworld();
            for (int i = 0; i < 2; i++) {
                CactusSpine spine = new CactusSpine(level, 1.4 - i * 1.2, Y + 2.0, -0.6);
                spine.shoot(i == 0 ? 1.0 : 0.4, 0.0, i == 0 ? 0.1 : 1.0, 0.001F, 0.0F);
                spine.setNoGravity(true);
                level.addFreshEntity(spine);
            }
            IceSnowball ball = new IceSnowball(level, -1.2, Y + 2.0, -0.6, new ItemStack(BroodItems.ICE_SNOWBALL));
            ball.setNoGravity(true);
            level.addFreshEntity(ball);
            call(Pollen.class, level);
        });
        context.waitTicks(6);
        context.takeScreenshot("mowz_brood_projeteis");
        this.clear(context, server);
    }

    /** Derrama o pólen na frente da câmera. */
    private static void call(Class<?> pollen, ServerLevel level) {
        try {
            var spill = pollen.getDeclaredMethod("spill", ServerLevel.class, net.minecraft.world.phys.Vec3.class);
            spill.setAccessible(true);
            spill.invoke(null, level, new net.minecraft.world.phys.Vec3(0.0, Y, 0.5));
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    /** Preso na teia: por fora, e de dentro com os quatro efeitos no canto. */
    private void webbed(ClientGameTestContext context, TestServerContext server) {
        this.fly(server, false);
        server.runCommand("tp @a 0 " + Y + " 0 0 5");
        server.runOnServer(s -> {
            ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
            for (var effect : List.of(BroodEffects.WEBBED, BroodEffects.ICY, BroodEffects.BOG, BroodEffects.NECROSIS)) player.addEffect(new MobEffectInstance(effect, 1200));
        });
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        context.waitTicks(10);
        context.takeScreenshot("mowz_brood_teia_1");
        // a teia da tela faz parte do que as outras fotos escondem
        context.runOnClient(minecraft -> {
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            minecraft.gui.hud.toggle();
        });
        context.waitTicks(4);
        context.takeScreenshot("mowz_brood_teia_2");
        context.runOnClient(minecraft -> minecraft.gui.hud.toggle());
        server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().removeAllEffects());
        this.clear(context, server);
    }

    private void riding(ClientGameTestContext context, TestServerContext server) {
        server.runCommand("tp @a 0 " + Y + " 0 0 5");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        server.runOnServer(s -> {
            ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
            Phoenix bird = spawn(s.overworld(), Kind.byId("twilight_phoenix").type(), 0.0, player.getYRot());
            bird.setPos(0.0, Y + 3.0, 0.0);
            bird.setNoAi(false);
            bird.saddle(true);
            player.startRiding(bird, true, true);
        });
        context.waitTicks(10);
        double[] from = context.computeOnClient(minecraft -> new double[] {minecraft.player.getX(), minecraft.player.getY(), minecraft.player.getZ()});
        context.runOnClient(minecraft -> {
            minecraft.options.keyUp.setDown(true);
            minecraft.options.keyJump.setDown(true);
            minecraft.player.setYRot(minecraft.player.getYRot() + 40.0F);
        });
        context.waitTicks(16);
        context.takeScreenshot("mowz_brood_montado");
        double[] to = context.computeOnClient(minecraft -> new double[] {minecraft.player.getX(), minecraft.player.getY(), minecraft.player.getZ()});
        context.runOnClient(minecraft -> {
            minecraft.options.keyUp.setDown(false);
            minecraft.options.keyJump.setDown(false);
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
        });
        server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().stopRiding());
        this.clear(context, server);
        this.fly(server, true);
        if (Math.hypot(to[0] - from[0], to[2] - from[2]) < 2.0 || to[1] - from[1] < 1.0) throw new AssertionError("a fênix não voou: " + (to[0] - from[0]) + " " + (to[1] - from[1]) + " " + (to[2] - from[2]));
    }

    /** O ninho em cada lugar, com a fênix de lá. */
    private void roosts(ClientGameTestContext context, TestServerContext server) {
        for (String biome : List.of("plains", "desert", "snowy_plains", "ocean", "lush_caves", "nether_wastes", "end_highlands")) {
            server.runCommand("fillbiome -12 " + (Y - 4) + " -12 12 " + (Y + 8) + " 12 minecraft:" + biome);
            server.runCommand("tp @a 0 " + (Y + 4) + " -7 0 32");
            server.runOnServer(s -> {
                try {
                    var roost = BroodNests.class.getDeclaredMethod("roost", net.minecraft.world.level.WorldGenLevel.class, RandomSource.class, BlockPos.class);
                    roost.setAccessible(true);
                    if (!(boolean) roost.invoke(null, s.overworld(), RandomSource.create(11L), new BlockPos(0, Y, 0))) throw new AssertionError("sem ninho em " + biome);
                } catch (ReflectiveOperationException e) {
                    throw new AssertionError(biome, e);
                }
            });
            context.waitTicks(16);
            context.takeScreenshot("mowz_brood_ninho_" + biome);
            fill(server, 6, 0, 5, Blocks.AIR.defaultBlockState());
            fill(server, 6, -4, -1, Blocks.GRASS_BLOCK.defaultBlockState());
            this.clear(context, server);
        }
        server.runCommand("fillbiome -12 " + (Y - 4) + " -12 12 " + (Y + 8) + " 12 minecraft:plains");
    }
}
