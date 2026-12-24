package net.mysticalcreatures.test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.mowz.*;
import net.mysticalcreatures.item.MowzItems;

/** As criaturas do Mowzie's Mobs no cliente: fotos dos golpes, dos efeitos e dos itens. Fotos em {@code build/run/clientGameTest/screenshots}. */
public class MowzClientTest implements FabricClientGameTest {
    protected static final int Y = 200;

    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
            TestServerContext server = singleplayer.getServer();
            singleplayer.getConnection().waitForChunksRender();
            server.runCommand("time set 12600");
            server.runCommand("gamerule advance_time false");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamerule mob_griefing false");
            server.runOnServer(s -> {
                for (int x = -20; x <= 20; x++) for (int z = -20; z <= 20; z++) for (int y = 1; y <= 3; y++) s.overworld().setBlock(new BlockPos(x, Y - y, z), (y == 1 ? Blocks.GRASS_BLOCK : Blocks.STONE).defaultBlockState(), Block.UPDATE_CLIENTS);
            });
            server.runCommand("gamemode creative @a");
            this.fly(server, true);
            context.runOnClient(minecraft -> { if (!minecraft.gui.hud.isHidden()) minecraft.gui.hud.toggle(); });
            context.waitTicks(20);

            this.photos(context, server);
        }
    }

    protected void photos(ClientGameTestContext context, TestServerContext server) {
        this.bosses(context, server);
        this.items(context, server);
    }

    /** Uma pose por criatura: a animação no tick pedido, todas fotografadas juntas. */
    protected record Pose(String id, MowzAnim anim, int tick, float yaw, BiConsumer<MowzieCreature, ServerLevel> setup) {
        Pose(String id, MowzAnim anim, int tick, float yaw) {
            this(id, anim, tick, yaw, (mob, level) -> {});
        }
    }

    private void bosses(ClientGameTestContext context, TestServerContext server) {
        BiConsumer<MowzieCreature, ServerLevel> awake = (mob, level) -> call(mob, "mark", 1, true);
        String naut = "ferrous_wroughtnaut", maw = "frostmaw";
        this.row(context, server, "naut_1", 4.5, 11.0, List.of(new Pose(naut, MowzAnim.NONE, 0, 180), new Pose(naut, MowzAnim.NONE, 0, 180, awake), new Pose(naut, MowzAnim.NAUT_ATTACK, 20, 180, awake), new Pose(naut, MowzAnim.NAUT_ATTACK, 28, 180, awake)));
        this.row(context, server, "naut_2", 4.5, 11.0, List.of(new Pose(naut, MowzAnim.NAUT_VERTICAL_ATTACK, 24, 180, awake), new Pose(naut, MowzAnim.NAUT_VERTICAL_ATTACK, 40, 215, awake), new Pose(naut, MowzAnim.NAUT_STOMP_ATTACK, 18, 180, awake), new Pose(naut, MowzAnim.NAUT_DIE, 100, 180, awake)));
        this.row(context, server, "naut_3", 4.5, 11.0, List.of(new Pose(naut, MowzAnim.NAUT_ATTACK_TWICE, 16, 180, awake), new Pose(naut, MowzAnim.NAUT_ATTACK_THRICE, 30, 180, awake), new Pose(naut, MowzAnim.NONE, 0, 0, awake), new Pose(naut, MowzAnim.NAUT_ACTIVATE, 15, 180, awake)));
        this.row(context, server, "congedibula_1", 6.5, 14.0, List.of(new Pose(maw, MowzAnim.NONE, 0, 215), new Pose(maw, MowzAnim.NONE, 0, 215, awake), new Pose(maw, MowzAnim.FROST_ROAR, 30, 180, awake)));
        this.row(context, server, "congedibula_2", 6.5, 14.0, List.of(new Pose(maw, MowzAnim.FROST_SWIPE, 10, 180, awake), new Pose(maw, MowzAnim.FROST_ICE_BREATH, 60, 215, awake), new Pose(maw, MowzAnim.FROST_ICE_BALL, 24, 180, awake)));
        this.row(context, server, "congedibula_3", 6.5, 14.0, List.of(new Pose(maw, MowzAnim.FROST_SLAM, 80, 200, awake), new Pose(maw, MowzAnim.FROST_DODGE, 6, 215, awake), new Pose(maw, MowzAnim.NONE, 0, 180, (mob, level) -> { awake.accept(mob, level); ((Frostmaw) mob).setCrystal(false); }), new Pose(maw, MowzAnim.FROST_DIE, 80, 180, awake)));
    }

    private void items(ClientGameTestContext context, TestServerContext server) {
        server.runOnServer(s -> {
            List<ItemStack> all = new ArrayList<>();
            for (Item item : MowzItems.ALL) all.add(new ItemStack(item));
            for (Kind kind : Kind.all()) if (kind.mowz != Kind.Mowz.NONE) all.add(new ItemStack(BuiltInRegistries.ITEM.getValue(MysticalCreatures.id(kind.id + "_spawn_egg"))));
            SimpleContainer chest = new SimpleContainer(54);
            for (int i = 0; i < all.size(); i++) chest.setItem(i, all.get(i));
            s.getPlayerList().getPlayers().getFirst().openMenu(new SimpleMenuProvider((id, inventory, player) -> ChestMenu.sixRows(id, inventory, chest), net.minecraft.network.chat.Component.literal("Mowzie's Mobs")));
        });
        context.waitTicks(10);
        context.takeScreenshot("mowz_itens");
        server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().closeContainer());
        context.waitTicks(3);
        this.fly(server, false);
        server.runCommand("tp @a 0 " + Y + " 0 0 5");
        this.held(context, server, "machado", MowzItems.WROUGHT_AXE, MowzItems.WROUGHT_HELMET, player -> AxeAttack.swing(player.level(), player, player.getMainHandItem(), false));
        this.held(context, server, "cristal", MowzItems.ICE_CRYSTAL, null, player -> IceBreath.of(player));
    }

    /** O item na mão, visto por dentro e por fora, no meio do uso. */
    protected void held(ClientGameTestContext context, TestServerContext server, String name, Item item, @org.jspecify.annotations.Nullable Item hat, java.util.function.Consumer<ServerPlayer> use) {
        server.runOnServer(s -> {
            ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
            player.setItemSlot(EquipmentSlot.HEAD, hat == null ? ItemStack.EMPTY : new ItemStack(hat));
        });
        context.runOnClient(minecraft -> minecraft.gui.hud.toggle());
        context.waitTicks(20);
        context.takeScreenshot("mowz_" + name + "_dentro");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        server.runOnServer(s -> use.accept(s.getPlayerList().getPlayers().getFirst()));
        context.waitTicks(12);
        context.takeScreenshot("mowz_" + name + "_fora");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        context.runOnClient(minecraft -> minecraft.gui.hud.toggle());
        this.clear(context, server);
    }

    /** Quanto esperar antes da foto, além do golpe: quem senta ou voa leva um tempo para chegar à pose. */
    protected int settling() {
        return 4;
    }

    protected void row(ClientGameTestContext context, TestServerContext server, String name, double spacing, double distance, List<Pose> poses) {
        server.runCommand("tp @a 0 " + (Y + (distance > 8 ? 2.2 : 1.2)) + " " + (1.0 - distance) + " 0 " + (distance > 8 ? 4 : 6));
        int last = poses.stream().mapToInt(Pose::tick).max().orElse(0) + this.settling();
        List<MowzieCreature> mobs = new ArrayList<>();
        server.runOnServer(s -> {
            for (int i = 0; i < poses.size(); i++) {
                Pose pose = poses.get(i);
                MowzieCreature mob = (MowzieCreature) Kind.byId(pose.id).type().create(s.overworld(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                mob.snapTo((poses.size() - 1) * spacing / 2.0 - i * spacing, Y, 1.0, pose.yaw, 0.0F);
                turn(mob, pose.yaw);
                mob.setNoAi(true);
                pose.setup.accept(mob, s.overworld());
                s.overworld().addFreshEntity(mob);
                mobs.add(mob);
            }
        });
        // cada uma começa a tempo de chegar ao seu tick na hora da foto
        for (int tick = 0; tick < last; tick++) {
            int now = tick;
            if (poses.stream().anyMatch(pose -> pose.anim != MowzAnim.NONE && last - pose.tick == now)) server.runOnServer(s -> {
                for (int i = 0; i < poses.size(); i++) if (poses.get(i).anim != MowzAnim.NONE && last - poses.get(i).tick == now) mobs.get(i).animate(poses.get(i).anim);
            });
            context.waitTick();
        }
        long seen = context.computeOnClient(minecraft -> {
            long count = 0;
            for (Entity entity : minecraft.level.entitiesForRendering()) if (entity instanceof MowzieCreature) count++;
            return count;
        });
        if (seen != poses.size()) throw new AssertionError("o cliente viu " + seen + " criaturas em vez de " + poses.size() + " em " + name);
        context.takeScreenshot("mowz_" + name);
        this.clear(context, server);
    }

    /** Um instante de um efeito solto no mundo, visto desta distância. */
    protected void effect(ClientGameTestContext context, TestServerContext server, String name, double distance, double high, int ticks, java.util.function.Consumer<ServerLevel> start) {
        server.runCommand("tp @a 0 " + (Y + high) + " " + (1.0 - distance) + " 0 10");
        server.runOnServer(s -> start.accept(s.overworld()));
        context.waitTicks(ticks);
        context.takeScreenshot("mowz_" + name);
        this.clear(context, server);
    }

    protected static void call(Object target, String name, Object... args) {
        for (Class<?> type = target.getClass(); type != null; type = type.getSuperclass()) {
            for (var method : type.getDeclaredMethods()) {
                if (!method.getName().equals(name) || method.getParameterCount() != args.length || method.isBridge()) continue;
                try {
                    method.setAccessible(true);
                    method.invoke(target, args);
                    return;
                } catch (ReflectiveOperationException e) {
                    throw new AssertionError(name, e);
                }
            }
        }
        throw new AssertionError("não há " + name + " em " + target.getClass());
    }

    protected static void turn(Mob mob, float yaw) {
        mob.setYRot(yaw);
        mob.setYBodyRot(yaw);
        mob.setYHeadRot(yaw);
    }

    protected void fly(TestServerContext server, boolean flying) {
        server.runOnServer(s -> {
            ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
            player.getAbilities().flying = flying;
            player.onUpdateAbilities();
        });
    }

    protected void clear(ClientGameTestContext context, TestServerContext server) {
        server.runOnServer(s -> {
            List<Entity> all = new ArrayList<>();
            for (Entity entity : s.overworld().getAllEntities()) if (!(entity instanceof Player)) all.add(entity);
            all.forEach(Entity::discard);
        });
        context.waitTicks(3);
    }
}
