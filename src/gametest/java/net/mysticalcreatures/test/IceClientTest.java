package net.mysticalcreatures.test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.ice.*;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.entity.mowz.MowzieCreature;
import net.mysticalcreatures.item.IceItems;

/** As montarias do Ice and Fire no cliente: as poses, o que vestem, as telas e o voo com alguém em cima. */
public class IceClientTest extends MowzClientTest {
    @Override
    protected void photos(ClientGameTestContext context, TestServerContext server) {
        String bird = "hippogryph", snake = "amphithere", horse = "hippocampus";
        this.row(context, server, "gelo_hipogrifo_1", 3.2, 9.0, List.of(pose(bird, MowzAnim.NONE, 0, 215, color(0)), pose(bird, MowzAnim.HIPPOGRYPH_BITE, 8, 215, color(3)), pose(bird, MowzAnim.HIPPOGRYPH_SCRATCH, 6, 215, color(6)), pose(bird, MowzAnim.HIPPOGRYPH_SPEAK, 7, 145, color(7))));
        this.row(context, server, "gelo_hipogrifo_2", 3.2, 9.0, List.of(pose(bird, MowzAnim.NONE, 0, 215, geared(1, 1)), pose(bird, MowzAnim.NONE, 0, 145, geared(4, 3)), pose(bird, MowzAnim.NONE, 0, 215, (mob, level) -> ((IceMount) mob).setAge(-20000)), pose(bird, MowzAnim.NONE, 0, 215, lean(Lean.SIT, 20))));
        this.row(context, server, "gelo_hipogrifo_3", 5.0, 11.0, List.of(pose(bird, MowzAnim.NONE, 0, 180, aloft(5)), pose(bird, MowzAnim.NONE, 0, 215, aloft(2)), pose(bird, MowzAnim.NONE, 0, 0, aloft(6))));
        this.row(context, server, "gelo_anfiptero_1", 5.0, 13.0, List.of(pose(snake, MowzAnim.NONE, 0, 215, color(0)), pose(snake, MowzAnim.AMPHITHERE_BITE, 6, 215, color(1)), pose(snake, MowzAnim.AMPHITHERE_WING_BLAST, 14, 180, color(3))));
        this.row(context, server, "gelo_anfiptero_2", 5.0, 13.0, List.of(pose(snake, MowzAnim.AMPHITHERE_TAIL_WHIP, 12, 180, color(4)), pose(snake, MowzAnim.NONE, 0, 215, (mob, level) -> ((IceMount) mob).setAge(-20000)), pose(snake, MowzAnim.NONE, 0, 215, lean(Lean.SIT, 20))));
        this.row(context, server, "gelo_anfiptero_3", 6.0, 13.0, List.of(pose(snake, MowzAnim.NONE, 0, 180, aloft(2)), pose(snake, MowzAnim.NONE, 0, 215, aloft(0)), pose(snake, MowzAnim.NONE, 0, 215, dive())));
        this.row(context, server, "gelo_hipocampo_1", 3.2, 9.0, List.of(pose(horse, MowzAnim.NONE, 0, 215, color(0)), pose(horse, MowzAnim.HIPPOCAMPUS_SPEAK, 7, 145, geared(2, 2)), pose(horse, MowzAnim.NONE, 0, 215, (mob, level) -> ((IceMount) mob).setAge(-20000)), pose(horse, MowzAnim.NONE, 0, 215, lean(Lean.SIT, 20))));
        this.pool(context, server);
        this.chest(context, server);
        this.ride(context, server);
    }

    @Override
    protected int settling() {
        return 45;
    }

    protected static Pose pose(String id, MowzAnim anim, int tick, float yaw, BiConsumer<MowzieCreature, ServerLevel> setup) {
        return new Pose(id, anim, tick, yaw, setup);
    }

    protected static BiConsumer<MowzieCreature, ServerLevel> color(int variant) {
        return (mob, level) -> mob.setVariant(variant);
    }

    private static BiConsumer<MowzieCreature, ServerLevel> geared(int variant, int armor) {
        return (mob, level) -> {
            mob.setVariant(variant);
            IceMount mount = (IceMount) mob;
            mount.pack().setItem(0, new ItemStack(Items.SADDLE));
            mount.pack().setItem(1, new ItemStack(Items.CHEST));
            Item[] set = mob instanceof Hippocampus ? new Item[] {Items.IRON_HORSE_ARMOR, Items.GOLDEN_HORSE_ARMOR, Items.DIAMOND_HORSE_ARMOR}
                    : new Item[] {IceItems.IRON_HIPPOGRYPH_ARMOR, IceItems.GOLDEN_HIPPOGRYPH_ARMOR, IceItems.DIAMOND_HIPPOGRYPH_ARMOR};
            mount.pack().setItem(2, new ItemStack(set[armor - 1]));
        };
    }

    /** Com a pose já completa: o cliente a refaz pelas marcas, e aqui sobra tempo para isso. */
    private static BiConsumer<MowzieCreature, ServerLevel> lean(Lean lean, int amount) {
        return (mob, level) -> mob.setInSittingPose(lean == Lean.SIT);
    }

    private static BiConsumer<MowzieCreature, ServerLevel> aloft(int variant) {
        return (mob, level) -> {
            mob.setVariant(variant);
            mob.setNoGravity(true);
            mob.setPos(mob.getX(), mob.getY() + 1.5, mob.getZ());
            call(mob, "setFlying", true);
        };
    }

    private static BiConsumer<MowzieCreature, ServerLevel> dive() {
        return (mob, level) -> {
            aloft(4).accept(mob, level);
            call(mob, "mark", 16 << 5, true);
        };
    }

    /** O hipocampo dentro d'água, vestido e sem nada, e o que se chama "Rainbow". */
    private void pool(ClientGameTestContext context, TestServerContext server) {
        server.runOnServer(s -> {
            for (int x = -6; x <= 6; x++) for (int y = 0; y <= 4; y++) for (int z = 0; z <= 6; z++) {
                boolean wall = x == -6 || x == 6 || z == 0 || z == 6;
                s.overworld().setBlock(new BlockPos(x, Y + y, z), (wall ? Blocks.GLASS : y == 4 ? Blocks.AIR : Blocks.WATER).defaultBlockState(), 2);
            }
        });
        context.waitTicks(10);
        server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
        List<Pose> poses = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            int own = i;
            poses.add(pose("hippocampus", MowzAnim.NONE, 0, 215, (mob, level) -> {
                (own == 1 ? geared(4, 3) : color(own + 3)).accept(mob, level);
                mob.setPos(mob.getX(), Y + 1.5, 3.0);
                mob.setNoGravity(true);
                if (own == 2) mob.setCustomName(Component.literal("Rainbow"));
            }));
        }
        this.row(context, server, "gelo_hipocampo_2", 3.4, 7.0, poses);
        server.runOnServer(s -> {
            for (int x = -6; x <= 6; x++) for (int y = 4; y >= 0; y--) for (int z = 0; z <= 6; z++) s.overworld().setBlock(new BlockPos(x, Y + y, z), Blocks.AIR.defaultBlockState(), 2);
        });
        context.waitTicks(5);
    }

    protected void chest(ClientGameTestContext context, TestServerContext server) {
        this.chest(context, server, 0, "mowz_gelo_itens");
    }

    /** Um baú com 54 dos itens do Ice and Fire, a partir de tal um. */
    protected void chest(ClientGameTestContext context, TestServerContext server, int from, String name) {
        server.runOnServer(s -> {
            List<ItemStack> all = new ArrayList<>();
            for (Item item : IceItems.ALL) all.add(new ItemStack(item));
            for (Kind kind : Kind.all()) if (kind.ice != Kind.Ice.NONE) all.add(new ItemStack(BuiltInRegistries.ITEM.getValue(MysticalCreatures.id(kind.id + "_spawn_egg"))));
            SimpleContainer chest = new SimpleContainer(54);
            for (int i = from; i < Math.min(from + 54, all.size()); i++) chest.setItem(i - from, all.get(i));
            s.getPlayerList().getPlayers().getFirst().openMenu(new SimpleMenuProvider((id, inventory, player) -> ChestMenu.sixRows(id, inventory, chest), Component.literal("Ice and Fire")));
        });
        context.waitTicks(10);
        context.takeScreenshot(name);
        server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().closeContainer());
        context.waitTicks(3);
    }

    /** Monta de verdade: decola segurando o pulo, voa para a frente, desce com a tecla e abre o inventário. */
    private void ride(ClientGameTestContext context, TestServerContext server) {
        this.fly(server, false);
        server.runCommand("gamemode survival @a");
        server.runCommand("tp @a 0 " + Y + " -6 0 5");
        Hippogryph[] own = new Hippogryph[1];
        server.runOnServer(s -> {
            ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
            Hippogryph bird = (Hippogryph) Kind.byId("hippogryph").type().create(s.overworld(), EntitySpawnReason.COMMAND);
            bird.snapTo(0.0, Y, -4.0, 0.0F, 0.0F);
            s.overworld().addFreshEntity(bird);
            bird.tame(player);
            geared(4, 2).accept(bird, s.overworld());
            own[0] = bird;
            call(bird, "openPack", player);
        });
        context.waitTicks(12);
        context.takeScreenshot("mowz_gelo_tela");
        server.runOnServer(s -> {
            ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
            player.closeContainer();
            player.startRiding(own[0]);
        });
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        context.waitTicks(10);
        context.takeScreenshot("mowz_gelo_montado_1");
        context.getInput().holdKey(options -> options.keyJump);
        context.waitTicks(40);
        double high = server.computeOnServer(s -> own[0].getY());
        check(high > Y + 3.0, "não subiu com o pulo: " + (high - Y));
        context.getInput().releaseKey(options -> options.keyJump);
        context.getInput().holdKey(options -> options.keyUp);
        context.waitTicks(15);
        context.takeScreenshot("mowz_gelo_montado_2");
        context.getInput().releaseKey(options -> options.keyUp);
        double far = server.computeOnServer(s -> own[0].getZ());
        check(far > 2.0, "não voou para a frente: " + far);
        check(server.computeOnServer(s -> own[0].isFlying() || own[0].isHovering()), "não está no ar");
        context.getInput().holdKey(options -> key(options, "key.mysticalcreatures.down"));
        context.waitTicks(60);
        context.getInput().releaseKey(options -> key(options, "key.mysticalcreatures.down"));
        double low = server.computeOnServer(s -> own[0].getY());
        check(low < high - 2.0, "não desceu com a tecla: " + low);
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        server.runCommand("gamemode creative @a");
        this.clear(context, server);
        this.fly(server, true);
    }

    protected static void check(boolean right, String message) {
        if (!right) throw new AssertionError(message);
    }

    protected static KeyMapping key(Options options, String name) {
        return Arrays.stream(options.keyMappings).filter(key -> key.getName().equals(name)).findFirst().orElseThrow();
    }
}
