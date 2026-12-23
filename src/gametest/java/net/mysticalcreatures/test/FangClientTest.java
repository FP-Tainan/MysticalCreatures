package net.mysticalcreatures.test;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.client.CreatureRenderer;
import net.mysticalcreatures.client.fangs.FangModel;
import net.mysticalcreatures.entity.Creature.Action;
import net.mysticalcreatures.entity.fangs.AcidCloud;
import net.mysticalcreatures.entity.fangs.DirtGolem;
import net.mysticalcreatures.entity.fangs.EvilBat;
import net.mysticalcreatures.entity.fangs.FangCreature;
import net.mysticalcreatures.entity.fangs.FangEffects;
import net.mysticalcreatures.entity.fangs.GiantFeather;
import net.mysticalcreatures.entity.fangs.Mimic;
import net.mysticalcreatures.entity.fangs.Owlbear;
import net.mysticalcreatures.entity.fangs.PoisonousDart;
import net.mysticalcreatures.entity.fangs.PurpleWorm;
import net.mysticalcreatures.entity.fangs.ThrownPitchfork;
import net.mysticalcreatures.entity.fangs.WormPart;
import net.mysticalcreatures.item.FangItems;
import org.joml.Vector3f;

/**
 * As criaturas do Fangs n' Claws no cliente: fotos de todas nos seus estados e golpes, os efeitos, as armaduras, os
 * itens e o verme roxo inteiro, com os ossos do servidor comparados aos do desenho. Fotos em {@code build/run/clientGameTest/screenshots}.
 */
public class FangClientTest implements FabricClientGameTest {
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

            this.row(context, server, "hobgoblins", 2.8, 7.0, 8, List.of("hobgoblin", "hobgoblin", "cave_cyclops", "cave_cyclops", "hell_hobgoblin"), (mob, i) -> mob.setVariant(i < 4 ? i % 2 : 0));
            this.row(context, server, "hobgoblins_golpes", 3.6, 6.5, 14, List.of("hobgoblin", "cave_cyclops", "hell_hobgoblin"), (mob, i) -> mob.act(i == 0 ? Action.SLAM : i == 1 ? Action.ATTACK : Action.BREATH, 80));
            this.row(context, server, "golens", 3.2, 6.5, 8, List.of("dirt_golem", "dirt_golem", "ice_golem", "ice_golem"), (mob, i) -> {
                if (i % 2 == 1) asleep(mob);
            });
            this.row(context, server, "golens_golpes", 3.4, 6.5, 14, List.of("dirt_golem", "ice_golem", "dirt_golem"), (mob, i) -> mob.act(i == 0 ? Action.ATTACK : i == 1 ? Action.UPPERCUT : Action.THROW, 80));
            this.golemFalls(context, server);
            this.row(context, server, "goblins", 1.4, 3.6, 8, List.of("fang_goblin", "fang_goblin", "dart_goblin", "fang_imp", "fang_imp"), (mob, i) -> {
                if (i == 1) mob.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.DIAMOND_PICKAXE));
                if (i == 4) turn(mob, 225.0F);
            });
            this.row(context, server, "goblins_golpes", 1.6, 3.6, 9, List.of("fang_goblin", "fang_goblin", "dart_goblin", "fang_imp"), (mob, i) -> mob.act(new Action[] {Action.ATTACK, Action.STEAL, Action.ATTACK, Action.DASH}[i], 40));
            this.row(context, server, "goblins_perto", 1.1, 2.4, 8, List.of("fang_goblin", "fang_goblin", "dart_goblin", "fang_imp"), (mob, i) -> {
                if (i < 2) mob.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.DIAMOND_PICKAXE));
                if (i == 1) turn(mob, 90.0F);
            });
            this.row(context, server, "ursos", 2.7, 6.0, 8, List.of("owlbear", "owlbear", "owlbear", "shrike", "shrike"), (mob, i) -> {
                if (i == 1 || i == 4) mob.setVariant(Owlbear.CUB);
                if (i == 2) mob.tame(mob.level().players().getFirst());
            });
            this.row(context, server, "ursos_golpes", 3.2, 6.0, 12, List.of("owlbear", "owlbear", "shrike", "owlbear"), (mob, i) -> {
                if (i < 3) mob.act(new Action[] {Action.ATTACK, Action.ROAR, Action.ATTACK2}[i], 40);
                else ((Owlbear) mob).setNapping(true);
            });
            this.row(context, server, "ursos_voando", 5.5, 8.5, 12, List.of("owlbear", "shrike", "shrike"), (mob, i) -> {
                flag((Owlbear) mob, 2 | (i == 2 ? 8 : 4));
                mob.setPos(mob.getX(), mob.getY() + 1.5, mob.getZ());
            });
            this.row(context, server, "voadores", 1.6, 3.6, 8, List.of("evil_bat", "evil_bat", "fire_ghost", "fire_ghost"), (mob, i) -> {
                mob.setPos(mob.getX(), mob.getY() + 0.8, mob.getZ());
                if (mob instanceof EvilBat bat) bat.setResting(i == 0);
                if (i == 3) mob.setAggressive(true);
            });
            server.runOnServer(s -> s.overworld().setBlock(new BlockPos(-3, Y, 1), Blocks.CHEST.defaultBlockState(), Block.UPDATE_CLIENTS));
            this.row(context, server, "mimicos", 1.8, 4.2, 12, List.of("mimic", "mimic", "mimic"), (mob, i) -> {
                if (i > 0) ((Mimic) mob).reveal();
                if (i == 2) mob.act(Action.CHEW, 35);
            });
            server.runOnServer(s -> s.overworld().setBlock(new BlockPos(-3, Y, 1), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS));
            this.plants(context, server);
            this.frozen(context, server);
            this.armor(context, server);
            this.hands(context, server);
            this.projectiles(context, server);
            this.items(context, server);
            this.effects(context, server);
            this.worm(context, server);
        }
    }

    private static void turn(Mob mob, float yaw) {
        mob.setYRot(yaw);
        mob.setYBodyRot(yaw);
        mob.setYHeadRot(yaw);
    }

    /** O golem que nasce pelo caminho de sempre dorme. */
    private static void asleep(Mob golem) {
        ServerLevel level = (ServerLevel) golem.level();
        golem.finalizeSpawn(level, level.getCurrentDifficultyAt(golem.blockPosition()), EntitySpawnReason.COMMAND, null);
    }

    /** Os interruptores do voo (2 = voando, 4 = batendo as asas, 8 = na nevasca), que só a própria criatura mexe. */
    private static void flag(Owlbear owlbear, int bits) {
        try {
            var call = Owlbear.class.getDeclaredMethod("setFlag", int.class, boolean.class);
            call.setAccessible(true);
            call.invoke(owlbear, bits, true);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private void fly(TestServerContext server, boolean flying) {
        server.runOnServer(s -> {
            ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
            player.getAbilities().flying = flying;
            player.onUpdateAbilities();
        });
    }

    private static FangCreature create(ServerLevel level, String id, double x, double z) {
        FangCreature mob = (FangCreature) Kind.byId(id).type().create(level, EntitySpawnReason.COMMAND);
        mob.snapTo(x, Y, z, 180.0F, 0.0F);
        turn(mob, 180.0F);
        return mob;
    }

    /** Uma fileira de frente para a câmera, que fica a {@code distance} blocos. */
    private void row(ClientGameTestContext context, TestServerContext server, String name, double spacing, double distance, int wait, List<String> ids, BiConsumer<FangCreature, Integer> setup) {
        server.runCommand("tp @a 0 " + (Y + 1.2) + " " + (1.0 - distance) + " 0 " + (distance > 8 ? 0 : 6));
        server.runOnServer(s -> {
            for (int i = 0; i < ids.size(); i++) {
                FangCreature mob = create(s.overworld(), ids.get(i), (ids.size() - 1) * spacing / 2.0 - i * spacing, 1.0);
                mob.setNoAi(true);
                s.overworld().addFreshEntity(mob);
                setup.accept(mob, i);
            }
        });
        context.waitTicks(wait);
        long seen = context.computeOnClient(minecraft -> {
            long count = 0;
            for (Entity entity : minecraft.level.entitiesForRendering()) if (entity instanceof FangCreature) count++;
            return count;
        });
        if (seen != ids.size()) throw new AssertionError("o cliente viu " + seen + " criaturas em vez de " + ids.size() + " em " + name);
        context.takeScreenshot("fangs_" + name);
        this.clear(context, server);
    }

    /** Um golem de terra despertando e, depois da surra, caído. */
    private void golemFalls(ClientGameTestContext context, TestServerContext server) {
        server.runCommand("tp @a 0 " + (Y + 1.4) + " -5 0 8");
        server.runOnServer(s -> {
            FangCreature golem = create(s.overworld(), "dirt_golem", 0.0, 1.0);
            asleep(golem);
            golem.removeFreeWill();
            s.overworld().addFreshEntity(golem);
            ((DirtGolem) golem).wake();
        });
        context.waitTicks(40);
        context.takeScreenshot("fangs_golem_despertando");
        context.waitTicks(40);
        this.golem(server, golem -> {
            if (golem.golemState() != DirtGolem.STANDING) throw new AssertionError("o golem não acordou: " + golem.golemState());
            golem.hurtServer((ServerLevel) golem.level(), golem.damageSources().generic(), 40.0F);
        });
        context.waitTicks(40);
        this.golem(server, golem -> {
            if (golem.golemState() != DirtGolem.DOWN) throw new AssertionError("o golem não caiu: " + golem.golemState());
        });
        context.takeScreenshot("fangs_golem_caido");
        this.clear(context, server);
    }

    private void golem(TestServerContext server, java.util.function.Consumer<DirtGolem> action) {
        server.runOnServer(s -> {
            for (Entity entity : s.overworld().getAllEntities()) if (entity instanceof DirtGolem golem) action.accept(golem);
        });
    }

    /** A planta de pé, mordendo um porco, e os brotos aberto e fechado. */
    private void plants(ClientGameTestContext context, TestServerContext server) {
        server.runCommand("tp @a 0 " + (Y + 1.6) + " -3.2 0 18");
        server.runOnServer(s -> {
            for (int i = 0; i < 3; i++) {
                FangCreature plant = create(s.overworld(), "carnivorous_plant", 2.6 - i * 2.6, 1.0);
                s.overworld().addFreshEntity(plant);
                if (i > 0) plant.setVariant(1);
                if (i == 1) continue;
                Mob prey = i == 0 ? pig(s.overworld(), 2.6, 3.0) : EntityTypes.CHICKEN.create(s.overworld(), EntitySpawnReason.COMMAND);
                prey.snapTo(plant.getX(), Y, i == 0 ? 3.2 : 1.0, 90.0F, 0.0F);
                prey.setNoAi(true);
                s.overworld().addFreshEntity(prey);
            }
        });
        context.waitTicks(27);
        context.takeScreenshot("fangs_plantas");
        this.clear(context, server);
    }

    private static Mob pig(ServerLevel level, double x, double z) {
        Mob pig = EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND);
        pig.snapTo(x, Y, z, 180.0F, 0.0F);
        turn(pig, 180.0F);
        return pig;
    }

    /** Presos no gelo, atordoado e com a marca de fogo. */
    private void frozen(ClientGameTestContext context, TestServerContext server) {
        server.runCommand("tp @a 0 " + (Y + 1.4) + " -5 0 8");
        server.runOnServer(s -> {
            List<EntityType<? extends Mob>> types = List.of(EntityTypes.PIG, EntityTypes.ZOMBIE, EntityTypes.COW, EntityTypes.VILLAGER);
            for (int i = 0; i < types.size(); i++) {
                Mob mob = types.get(i).create(s.overworld(), EntitySpawnReason.COMMAND);
                mob.snapTo(3.3 - i * 2.2, Y, 1.0, 180.0F, 0.0F);
                turn(mob, 180.0F);
                s.overworld().addFreshEntity(mob);
                if (i < 2) FangEffects.freeze(mob);
                else if (i == 2) mob.addEffect(new MobEffectInstance(FangEffects.STUNNED, 200));
                else for (int mark = 0; mark < 2; mark++) FangEffects.brand(mob, null, true);
            }
        });
        context.waitTicks(20);
        context.takeScreenshot("fangs_efeitos_nos_bichos");
        this.clear(context, server);
    }

    /** As duas armaduras em suportes, de frente e de costas, e o peitoral da neve planando. */
    private void armor(ClientGameTestContext context, TestServerContext server) {
        server.runCommand("tp @a 0 " + (Y + 0.6) + " -3 0 5");
        server.runOnServer(s -> {
            for (int i = 0; i < 4; i++) {
                var stand = EntityTypes.ARMOR_STAND.create(s.overworld(), EntitySpawnReason.COMMAND);
                stand.snapTo(2.1 - i * 1.4, Y, 0.5, i % 2 == 0 ? 180.0F : 0.0F, 0.0F);
                EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
                for (int piece = 0; piece < 4; piece++) stand.setItemSlot(slots[piece], new ItemStack((i < 2 ? FangItems.OWL_ARMOR : FangItems.SHRIKE_ARMOR)[piece]));
                stand.setShowArms(true);
                s.overworld().addFreshEntity(stand);
            }
        });
        context.waitTicks(8);
        context.takeScreenshot("fangs_armaduras");
        this.clear(context, server);
        this.fly(server, false);
        server.runCommand("tp @a 0 " + (Y + 30) + " -14 0 0");
        server.runOnServer(s -> {
            ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
            player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(FangItems.SHRIKE_ARMOR[1]));
            player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(FangItems.SHRIKE_ARMOR[0]));
        });
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        context.waitTicks(5);
        context.getInput().holdKeyFor(options -> options.keyJump, 3);
        context.waitTicks(8);
        context.takeScreenshot("fangs_planando");
        boolean gliding = context.computeOnClient(minecraft -> minecraft.player.isFallFlying());
        if (!gliding) throw new AssertionError("o peitoral da neve não plana");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        server.runOnServer(s -> {
            ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
            player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
            player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        });
        this.fly(server, true);
        this.clear(context, server);
    }

    /** O forcado e a zarabatana na mão, por dentro e por fora, parados e em uso. */
    private void hands(ClientGameTestContext context, TestServerContext server) {
        List<Item> held = List.of(FangItems.FIRE_PITCHFORK, FangItems.HELLFIRE_PITCHFORK, FangItems.BLOWGUN);
        this.fly(server, false);
        server.runCommand("tp @a 0 " + Y + " 0 0 5");
        // a mão só aparece com a interface à vista
        context.runOnClient(minecraft -> minecraft.gui.hud.toggle());
        for (int i = 0; i < held.size(); i++) {
            Item item = held.get(i);
            server.runOnServer(s -> {
                ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
                player.getInventory().setItem(9, new ItemStack(FangItems.POISONOUS_DART, 8));
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
            });
            context.waitTicks(12);
            context.takeScreenshot("fangs_mao_" + i + "_dentro");
            context.getInput().holdKey(options -> options.keyUse);
            context.waitTicks(12);
            context.takeScreenshot("fangs_mao_" + i + "_dentro_uso");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
            context.waitTicks(3);
            context.takeScreenshot("fangs_mao_" + i + "_fora_uso");
            context.getInput().releaseKey(options -> options.keyUse);
            context.waitTicks(3);
            if (i == 0) context.takeScreenshot("fangs_mao_" + i + "_fora");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        }
        context.runOnClient(minecraft -> minecraft.gui.hud.toggle());
        server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
        this.fly(server, true);
        this.clear(context, server);
    }

    /** O que se arremessa: o forcado cravado, a pena, a mão do golem no ar. */
    private void projectiles(ClientGameTestContext context, TestServerContext server) {
        server.runCommand("tp @a 0 " + (Y + 1.2) + " -4 0 15");
        server.runOnServer(s -> {
            ServerLevel level = s.overworld();
            ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
            for (int i = 0; i < 2; i++) {
                ThrownPitchfork fork = new ThrownPitchfork(level, player, new ItemStack(i == 0 ? FangItems.FIRE_PITCHFORK : FangItems.HELLFIRE_PITCHFORK));
                fork.setPos(2.4 - i * 1.2, Y + 1.5, -0.5);
                fork.shoot(0.0, -0.8, 1.0, 1.0F, 0.0F);
                level.addFreshEntity(fork);
            }
            GiantFeather feather = new GiantFeather(level, player);
            feather.setPos(-0.4, Y + 1.5, -0.5);
            feather.shoot(-0.3, -0.8, 1.0, 1.0F, 0.0F);
            level.addFreshEntity(feather);
            FangCreature golem = create(level, "ice_golem", -4.0, 4.0);
            turn(golem, 90.0F);
            golem.removeFreeWill();
            level.addFreshEntity(golem);
            Mob target = pig(level, -11.0, 4.0);
            target.setNoAi(true);
            level.addFreshEntity(target);
            ((DirtGolem) golem).hurl(target);
        });
        context.waitTicks(22);
        context.takeScreenshot("fangs_projeteis");
        this.clear(context, server);
        // as penas e um dardo, cravados bem perto
        server.runCommand("tp @a 0 " + (Y + 0.3) + " -1.6 0 50");
        server.runOnServer(s -> {
            ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
            for (int i = 0; i < 3; i++) {
                var shot = i < 2 ? new GiantFeather(s.overworld(), player) : new PoisonousDart(player, new ItemStack(FangItems.POISONOUS_DART), null);
                shot.setPos(0.7 - i * 0.7, Y + 0.6, -0.2);
                shot.setNoGravity(true);
                shot.shoot(-1.0, i == 2 ? 0.0 : -0.6, 0.4, i == 2 ? 0.01F : 0.6F, 0.0F);
                s.overworld().addFreshEntity(shot);
            }
        });
        context.waitTicks(10);
        context.takeScreenshot("fangs_penas");
        this.clear(context, server);
    }

    /** Todos os itens novos num baú, com as poções e os ovos. */
    private void items(ClientGameTestContext context, TestServerContext server) {
        server.runOnServer(s -> {
            List<ItemStack> all = new ArrayList<>();
            for (Item item : List.of(FangItems.VILE_FAT, FangItems.BLACK_HORN, FangItems.HEAVY_CLAW, FangItems.GIANT_FEATHER, FangItems.SNOW_DUVET, FangItems.OWLBEAR_MEAT, FangItems.COOKED_OWLBEAR_MEAT, FangItems.EVIL_EYE,
                    FangItems.SPECTRAL_ESSENCE, FangItems.CARNIVOROUS_PLANT_SPROUT, FangItems.POISONOUS_DART, FangItems.BLOWGUN, FangItems.FIRE_PITCHFORK, FangItems.HELLFIRE_PITCHFORK, FangItems.TOTEM_OF_FROST, FangItems.SHRIKE_TEMPLATE)) all.add(new ItemStack(item));
            for (Item item : FangItems.OWL_ARMOR) all.add(new ItemStack(item));
            for (Item item : FangItems.SHRIKE_ARMOR) all.add(new ItemStack(item));
            for (Item bottle : List.of(Items.POTION, Items.SPLASH_POTION, Items.LINGERING_POTION, Items.TIPPED_ARROW)) all.add(PotionContents.createItemStack(bottle, FangEffects.ACID_POTION));
            for (Kind kind : Kind.all()) if (kind.fang != Kind.Fang.NONE) all.add(new ItemStack(BuiltInRegistries.ITEM.getValue(MysticalCreatures.id(kind.id + "_spawn_egg"))));
            SimpleContainer chest = new SimpleContainer(54);
            for (int i = 0; i < all.size(); i++) chest.setItem(i, all.get(i));
            s.getPlayerList().getPlayers().getFirst().openMenu(new SimpleMenuProvider((id, inventory, player) -> ChestMenu.sixRows(id, inventory, chest), net.minecraft.network.chat.Component.literal("Fangs n' Claws")));
        });
        context.waitTicks(10);
        context.takeScreenshot("fangs_itens");
        server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().closeContainer());
        context.waitTicks(3);
    }

    /** Os seis efeitos no jogador, com os ícones ao lado da mochila. */
    private void effects(ClientGameTestContext context, TestServerContext server) {
        server.runOnServer(s -> {
            ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
            for (var effect : List.of(FangEffects.ACID, FangEffects.STUNNED, FangEffects.VENOM, FangEffects.FLAMEBRAND, FangEffects.HELLFIRE_FLAMEBRAND)) player.addEffect(new MobEffectInstance(effect, 600));
        });
        server.runCommand("gamemode survival @a");
        context.waitTicks(5);
        context.runOnClient(minecraft -> minecraft.gui.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(minecraft.player)));
        context.waitTicks(5);
        context.takeScreenshot("fangs_efeitos");
        context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
        server.runCommand("gamemode creative @a");
        server.runCommand("effect clear @a");
        this.fly(server, true);
        context.waitTicks(3);
    }

    /** O verme inteiro: de fora com as caixas dos pedaços, soprando, com os braços, e as poças. */
    private void worm(ClientGameTestContext context, TestServerContext server) {
        this.fly(server, true);
        server.runCommand("tp @a 0 " + (Y + 6) + " -14 0 0");
        server.runOnServer(s -> {
            FangCreature worm = create(s.overworld(), "purple_worm", 0.0, 4.0);
            worm.removeFreeWill();
            s.overworld().addFreshEntity(worm);
        });
        context.waitTicks(45);
        context.takeScreenshot("fangs_verme");
        int parts = context.computeOnClient(minecraft -> {
            int count = 0;
            for (Entity entity : minecraft.level.entitiesForRendering()) if (entity instanceof WormPart) count++;
            return count;
        });
        if (parts != 7) throw new AssertionError("o cliente vê " + parts + " pedaços do verme");
        this.bones(context, "parado");
        this.strike(server, Action.BITE);
        context.waitTicks(14);
        this.bones(context, "mordendo");
        context.takeScreenshot("fangs_verme_mordida");
        context.waitTicks(20);
        this.strike(server, Action.CLAW_RIGHT);
        context.waitTicks(14);
        context.takeScreenshot("fangs_verme_garra");
        context.waitTicks(20);
        server.runOnServer(s -> {
            Mob prey = pig(s.overworld(), -5.0, -2.0);
            prey.setNoAi(true);
            s.overworld().addFreshEntity(prey);
        });
        this.strike(server, Action.SUMMON);
        context.waitTicks(48);
        context.takeScreenshot("fangs_verme_braco");
        context.waitTicks(80);
        this.strike(server, Action.VOLLEY);
        context.waitTicks(56);
        context.takeScreenshot("fangs_verme_salva");
        context.waitTicks(20);
        this.strike(server, Action.BREATH);
        context.waitTicks(85);
        context.takeScreenshot("fangs_verme_sopro");
        this.clear(context, server);
        context.waitTicks(100);
        server.runCommand("tp @a 0 " + (Y + 3) + " -8 0 20");
        server.runOnServer(s -> {
            AcidCloud.puddle(s.overworld(), new Vec3(4.0, Y, 1.0), 1.0F);
            s.overworld().addFreshEntity(AcidCloud.fog(s.overworld(), new Vec3(-4.0, Y, 2.0), 6.0F, 2.0F));
        });
        context.waitTicks(25);
        context.takeScreenshot("fangs_poca_e_nevoa");
        this.clear(context, server);
    }

    /** Os ossos que o servidor calcula, que são o que se acerta, caem onde o modelo é desenhado. */
    private void bones(ClientGameTestContext context, String when) {
        String wrong = context.computeOnClient(minecraft -> {
            StringBuilder report = new StringBuilder();
            for (Entity entity : minecraft.level.entitiesForRendering()) {
                if (!(entity instanceof PurpleWorm worm)) continue;
                CreatureRenderer renderer = (CreatureRenderer) (Object) minecraft.getEntityRenderDispatcher().getRenderer((Entity) worm);
                CreatureRenderState state = renderer.createRenderState(worm, 1.0F);
                FangModel model = (FangModel) (Object) renderer.getModel();
                model.setupAnim(state);
                for (String bone : List.of("base", "part1", "part3", "part5", "Head", "Lower Jaw", "Mini Head L", "Mini Head R")) {
                    PoseStack pose = new PoseStack();
                    pose.rotateDegrees(Axis.YP, 180.0F - state.bodyRot);
                    pose.scale(-1.0F, -1.0F, 1.0F);
                    pose.translate(0.0F, -1.501F, 0.0F);
                    model.root().translateAndRotate(pose);
                    model.path(bone).forEach(part -> part.translateAndRotate(pose));
                    Vector3f drawn = pose.last().pose().transformPosition(new Vector3f());
                    Vec3 hit = worm.bone(bone).subtract(worm.position());
                    if (hit.distanceTo(new Vec3(drawn.x, drawn.y, drawn.z)) > 0.15) report.append(bone).append(": desenho ").append(drawn).append(", servidor ").append(hit).append("; ");
                }
                return report.toString();
            }
            return "sem verme";
        });
        if (!wrong.isEmpty()) throw new AssertionError(when + ": " + wrong);
    }

    private void strike(TestServerContext server, Action attack) {
        server.runOnServer(s -> {
            LivingEntity target = s.getPlayerList().getPlayers().getFirst();
            for (Entity entity : s.overworld().getAllEntities()) if (entity instanceof net.minecraft.world.entity.animal.pig.Pig pig) target = pig;
            for (Entity entity : s.overworld().getAllEntities()) if (entity instanceof PurpleWorm worm) worm.use(attack, target);
        });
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
