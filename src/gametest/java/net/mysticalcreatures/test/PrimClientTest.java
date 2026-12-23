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
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.prim.*;
import net.mysticalcreatures.item.PrimItems;

/** As criaturas do Primitive Mobs no cliente: fotos de todas nos seus estados, dos arremessos e dos itens. Fotos em {@code build/run/clientGameTest/screenshots}. */
public class PrimClientTest implements FabricClientGameTest {
    private static final int Y = 200;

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
                for (int x = -14; x <= 14; x++) for (int z = -16; z <= 16; z++) s.overworld().setBlock(new BlockPos(x, Y - 1, z), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
            });
            server.runCommand("gamemode creative @a");
            this.fly(server, true);
            context.runOnClient(minecraft -> { if (!minecraft.gui.hud.isHidden()) minecraft.gui.hud.toggle(); });
            context.waitTicks(20);

            this.row(context, server, "trolls", 3.4, 8.0, 12, List.of("trollager", "trollager", "trollager", "trollager"), (mob, i) -> {
                if (i < 3) call(mob, "setState", i == 0 ? Trollager.IDLE : i == 1 ? Trollager.LIFT : Trollager.RAISE);
                else ((Trollager) mob).setStone(true);
            });
            this.row(context, server, "trolls_golpes", 3.6, 8.0, 14, List.of("trollager", "trollager", "trollager"), (mob, i) -> call(mob, "setState", new int[] {Trollager.TOSS, Trollager.SMASH, Trollager.SWING}[i]));
            this.row(context, server, "guerreiros", 1.5, 4.2, 8, List.of("primitive_goblin", "skeleton_warrior", "skeleton_warrior", "skeleton_warrior", "blazing_juggernaut"), (mob, i) -> {
                if (i < 4) finish(mob);
                if (i == 2) mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
                if (i == 3) {
                    mob.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
                    mob.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
                    mob.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.GOLDEN_BOOTS));
                }
                if (i == 2 || i == 3) mob.setAggressive(true);
            });
            this.row(context, server, "guerreiros_costas", 1.5, 4.2, 8, List.of("primitive_goblin", "skeleton_warrior", "skeleton_warrior", "lost_miner", "blazing_juggernaut"), (mob, i) -> {
                if (i < 4) finish(mob);
                if (i == 2) mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
                turn(mob, 0.0F);
            });
            this.row(context, server, "gosmas", 1.9, 5.2, 20, List.of("brain_slime", "brain_slime", "treasure_slime", "treasure_slime", "treasure_slime"), (mob, i) -> {
                ((PrimSlime) mob).setSize(i == 0 ? 2 : i == 1 ? 3 : 2, true);
                if (mob instanceof TreasureSlime slime) slime.setTreasure(i == 2 ? new ItemStack(Items.DIAMOND_SWORD) : i == 3 ? new ItemStack(Items.GOLDEN_APPLE) : ItemStack.EMPTY);
            });
            server.runOnServer(s -> s.overworld().setBlock(new BlockPos(-4, Y, 1), Blocks.CHEST.defaultBlockState(), Block.UPDATE_CLIENTS));
            this.row(context, server, "emboscadas", 1.7, 4.6, 12, List.of("flame_spewer", "flame_spewer", "lily_lurker", "lily_lurker", "primitive_mimic"), (mob, i) -> {
                if (i == 1) {
                    call(mob, "setHeat", 0);
                    call(mob, "setSignal", 0.3F);
                }
                if (i == 3) ((LilyLurker) mob).setDisguised(true);
            });
            server.runOnServer(s -> s.overworld().setBlock(new BlockPos(-4, Y, 1), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS));
            this.row(context, server, "feiticos", 1.4, 3.8, 12, List.of("haunted_tool", "haunted_tool", "bewitched_tome", "void_eye", "harpy"), (mob, i) -> {
                if (mob instanceof HauntedTool tool) tool.possess(new ItemStack(i == 0 ? Items.DIAMOND_PICKAXE : Items.GOLDEN_SWORD));
                if (i == 3) mob.setPos(mob.getX(), mob.getY() + 0.8, mob.getZ());
            });
            this.row(context, server, "aranhas", 2.1, 5.0, 12, List.of("mother_spider", "baby_spider", "baby_spider", "baby_spider"), (mob, i) -> {
                if (!(mob instanceof BabySpider baby)) return;
                baby.setGrowth(new int[] {0, 0, 3, 5}[i]);
                if (i > 1) baby.setEyes(i == 2 ? DyeColor.LIME : DyeColor.CYAN);
                turn(mob, 160.0F);
            });
            this.row(context, server, "creepers", 1.4, 4.4, 8, List.of("rocket_creeper", "festive_creeper", "support_creeper", "support_creeper", "rocket_creeper"), (mob, i) -> {
                if (i == 3) ((PrimCreeper) mob).setPowered(true);
                if (i == 4) ((PrimCreeper) mob).setBaby(true);
            });
            this.row(context, server, "mercadores", 1.4, 4.8, 8, List.of("traveling_merchant", "lost_miner", "sheepman", "sheepman", "sheepman", "sheepman"), (mob, i) -> {
                if (i == 1) finish(mob);
                if (mob instanceof Sheepman sheepman) sheepman.setCareer(i - 2);
                if (i == 5) {
                    ServerPlayer player = mob.level().getServer().getPlayerList().getPlayers().getFirst();
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHEARS));
                    player.interactOn(mob, InteractionHand.MAIN_HAND, mob.position());
                    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                }
            });
            this.row(context, server, "bosque", 1.2, 3.2, 12, List.of("filch_lizard", "filch_lizard", "grovesprite", "grovesprite", "grovesprite"), (mob, i) -> {
                if (i == 1) mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.EMERALD));
                if (!(mob instanceof GroveSprite sprite)) return;
                if (i == 3) sprite.setTree(Blocks.CHERRY_LOG.defaultBlockState(), Blocks.CHERRY_LEAVES.defaultBlockState(), sprite.blockPosition());
                sprite.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(GroveSprite.saplingOf(sprite.leaves())));
                if (i == 4) sprite.burnToCinder();
            });
            this.scenes(context, server);
            this.items(context, server);
        }
    }

    /** O nascimento de sempre: arma, elmo, profissão. */
    private static void finish(Mob mob) {
        ServerLevel level = (ServerLevel) mob.level();
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(mob.blockPosition()), EntitySpawnReason.COMMAND, null);
    }

    private static void call(Object target, String name, Object... args) {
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

    /** O que só se vê com duas criaturas ou em movimento. */
    private void scenes(ClientGameTestContext context, TestServerContext server) {
        // o olho mirando, com o raio
        server.runCommand("tp @a 0 " + (Y + 1.6) + " -5.5 0 12");
        server.runOnServer(s -> {
            Mob pig = pig(s.overworld(), -2.5, 1.0), hidden = pig(s.overworld(), -2.5, 4.0);
            pig.setNoAi(true);
            hidden.setNoAi(true);
            s.overworld().addFreshEntity(pig);
            s.overworld().addFreshEntity(hidden);
            for (int i = 0; i < 2; i++) {
                PrimCreature eye = create(s.overworld(), "void_eye", 2.5, 1.0 + i * 3.0);
                eye.setPos(2.5, Y + 1.0, 1.0 + i * 3.0);
                s.overworld().addFreshEntity(eye);
                eye.setTarget(i == 0 ? pig : hidden);
            }
        });
        context.waitTicks(45);
        context.takeScreenshot("prim_olho_mirando");
        context.waitTicks(25);
        context.takeScreenshot("prim_olho_quase");
        this.clear(context, server);
        // a harpia com a presa, a gosma na cabeça, a aranha-mãe com o filhote e o goblin no troll
        server.runCommand("tp @a 0 " + (Y + 2.0) + " -7 0 5");
        server.runOnServer(s -> {
            ServerLevel level = s.overworld();
            PrimCreature harpy = create(level, "harpy", 5.0, 1.0), brain = create(level, "brain_slime", 2.4, 1.0), mother = create(level, "mother_spider", 0.0, 1.0), troll = create(level, "trollager", -4.0, 1.0), rider = create(level, "primitive_goblin", -4.0, 1.0);
            Mob prey = pig(level, 5.0, 1.0), villager = EntityTypes.VILLAGER.create(level, EntitySpawnReason.COMMAND);
            villager.snapTo(2.4, Y, 1.0, 180.0F, 0.0F);
            turn(villager, 180.0F);
            for (Mob mob : List.of(prey, villager, troll)) {
                mob.setNoAi(true);
                level.addFreshEntity(mob);
            }
            for (PrimCreature mob : List.of(harpy, brain, mother)) {
                mob.removeFreeWill();
                level.addFreshEntity(mob);
            }
            call(harpy, "grab", prey);
            ((PrimSlime) brain).setSize(2, true);
            call(brain, "latch", villager);
            finish(mother);
            finish(rider);
            level.addFreshEntity(rider);
            rider.startRiding(troll, true, false);
        });
        context.waitTicks(8);
        context.takeScreenshot("prim_montados");
        this.clear(context, server);
        // de perto e de lado: a mãe com o filhote nas costas e o goblin no troll
        server.runCommand("tp @a 0 " + (Y + 1.5) + " -3.4 0 15");
        server.runOnServer(s -> {
            ServerLevel level = s.overworld();
            PrimCreature mother = create(level, "mother_spider", 1.8, 0.5), troll = create(level, "trollager", -3.4, 2.5), rider = create(level, "primitive_goblin", -3.4, 2.5);
            turn(mother, 120.0F);
            turn(troll, 100.0F);
            finish(mother);
            finish(rider);
            mother.setNoAi(true);
            troll.setNoAi(true);
            level.addFreshEntityWithPassengers(mother);
            level.addFreshEntity(troll);
            level.addFreshEntity(rider);
            rider.startRiding(troll, true, false);
            for (Entity entity : level.getAllEntities()) if (entity instanceof BabySpider baby && !baby.isPassenger()) baby.discard();
        });
        context.waitTicks(8);
        context.takeScreenshot("prim_garupa");
        this.clear(context, server);
        // o bloco do troll, a dinamite do creeper e o foguete no ar
        server.runCommand("tp @a 0 " + (Y + 2.5) + " -7 0 0");
        server.runOnServer(s -> {
            ServerLevel level = s.overworld();
            PrimCreature troll = create(level, "trollager", 5.0, 1.0), festive = create(level, "festive_creeper", 0.5, 1.0), rocket = create(level, "rocket_creeper", -3.0, 1.0);
            turn(troll, 90.0F);
            turn(festive, 90.0F);
            for (PrimCreature mob : List.of(troll, festive, rocket)) {
                mob.removeFreeWill();
                level.addFreshEntity(mob);
            }
        });
        context.waitTicks(8);
        server.runOnServer(s -> {
            ServerLevel level = s.overworld();
            for (Entity entity : level.getAllEntities()) {
                Mob target = pig(level, entity.getX() - 3.0, 1.0);
                if (entity instanceof RocketCreeper) call(entity, "launch", target);
                else if (entity instanceof PrimCreature) call(entity, "toss", level, target);
            }
        });
        context.waitTicks(9);
        context.takeScreenshot("prim_arremessos");
        this.clear(context, server);
    }

    private void items(ClientGameTestContext context, TestServerContext server) {
        server.runOnServer(s -> {
            List<ItemStack> all = new ArrayList<>();
            for (Item item : List.of(PrimItems.GOBLIN_MACE, PrimItems.SPIDER_EGG, PrimItems.SPIDER_EGGSHELL, PrimItems.MYSTERY_EGG_1, PrimItems.MYSTERY_EGG_2, PrimItems.MYSTERY_EGG_3, PrimItems.MIMIC_ORB, PrimItems.WONDER_SAP)) all.add(new ItemStack(item));
            for (Block log : List.of(Blocks.OAK_LOG, Blocks.BIRCH_LOG, Blocks.SPRUCE_LOG, Blocks.CHERRY_LOG, Blocks.CRIMSON_STEM, Blocks.WARPED_STEM)) all.add(PrimItems.sapOf(log.defaultBlockState()));
            for (Kind kind : Kind.all()) if (kind.prim != Kind.Prim.NONE) all.add(new ItemStack(BuiltInRegistries.ITEM.getValue(MysticalCreatures.id(kind.id + "_spawn_egg"))));
            SimpleContainer chest = new SimpleContainer(54);
            for (int i = 0; i < all.size(); i++) chest.setItem(i, all.get(i));
            s.getPlayerList().getPlayers().getFirst().openMenu(new SimpleMenuProvider((id, inventory, player) -> ChestMenu.sixRows(id, inventory, chest), net.minecraft.network.chat.Component.literal("Primitive Mobs")));
        });
        context.waitTicks(10);
        context.takeScreenshot("prim_itens");
        server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().closeContainer());
        context.waitTicks(3);
        // a maça na mão, por dentro e por fora
        this.fly(server, false);
        server.runCommand("tp @a 0 " + Y + " 0 0 5");
        server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PrimItems.GOBLIN_MACE)));
        context.runOnClient(minecraft -> minecraft.gui.hud.toggle());
        context.waitTicks(30);
        context.takeScreenshot("prim_maca_dentro");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        context.waitTicks(3);
        context.takeScreenshot("prim_maca_fora");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        context.runOnClient(minecraft -> minecraft.gui.hud.toggle());
    }

    private static void turn(Mob mob, float yaw) {
        mob.setYRot(yaw);
        mob.setYBodyRot(yaw);
        mob.setYHeadRot(yaw);
    }

    private void fly(TestServerContext server, boolean flying) {
        server.runOnServer(s -> {
            ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
            player.getAbilities().flying = flying;
            player.onUpdateAbilities();
        });
    }

    private static PrimCreature create(ServerLevel level, String id, double x, double z) {
        PrimCreature mob = (PrimCreature) Kind.byId(id).type().create(level, EntitySpawnReason.COMMAND);
        mob.snapTo(x, Y, z, 180.0F, 0.0F);
        turn(mob, 180.0F);
        return mob;
    }

    /** Uma fileira de frente para a câmera, que fica a {@code distance} blocos. */
    private void row(ClientGameTestContext context, TestServerContext server, String name, double spacing, double distance, int wait, List<String> ids, BiConsumer<PrimCreature, Integer> setup) {
        server.runCommand("tp @a 0 " + (Y + 1.2) + " " + (1.0 - distance) + " 0 " + (distance > 8 ? 0 : 6));
        server.runOnServer(s -> {
            for (int i = 0; i < ids.size(); i++) {
                PrimCreature mob = create(s.overworld(), ids.get(i), (ids.size() - 1) * spacing / 2.0 - i * spacing, 1.0);
                mob.setNoAi(true);
                s.overworld().addFreshEntity(mob);
                setup.accept(mob, i);
            }
        });
        context.waitTicks(wait);
        long seen = context.computeOnClient(minecraft -> {
            long count = 0;
            for (Entity entity : minecraft.level.entitiesForRendering()) if (entity instanceof PrimCreature) count++;
            return count;
        });
        if (seen != ids.size()) throw new AssertionError("o cliente viu " + seen + " criaturas em vez de " + ids.size() + " em " + name);
        context.takeScreenshot("prim_" + name);
        this.clear(context, server);
    }

    private static Mob pig(ServerLevel level, double x, double z) {
        Mob pig = EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND);
        pig.snapTo(x, Y, z, 180.0F, 0.0F);
        turn(pig, 180.0F);
        return pig;
    }

    private void clear(ClientGameTestContext context, TestServerContext server) {
        server.runOnServer(s -> {
            List<Entity> all = new ArrayList<>();
            for (Entity entity : s.overworld().getAllEntities()) if (!(entity instanceof Player)) all.add(entity);
            all.forEach(Entity::discard);
        });
        context.waitTicks(3);
    }
}
