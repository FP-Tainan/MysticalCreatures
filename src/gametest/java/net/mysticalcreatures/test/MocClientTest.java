package net.mysticalcreatures.test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.block.WyvernLairBlocks;
import net.mysticalcreatures.entity.moc.BigGolem;
import net.mysticalcreatures.entity.moc.MocCreature;
import net.mysticalcreatures.entity.moc.MocEgg;
import net.mysticalcreatures.entity.moc.MocMount;
import net.mysticalcreatures.entity.moc.Ogre;
import net.mysticalcreatures.entity.moc.Scorpion;
import net.mysticalcreatures.entity.moc.Werewolf;
import net.mysticalcreatures.entity.moc.Wyvern;
import net.mysticalcreatures.item.MocItems;
import net.mysticalcreatures.world.WyvernLair;

/**
 * As criaturas do Mo'Creatures no cliente: fotos de todas em cada textura e estado, os itens e as armaduras, o voo montado
 * na serpe com as teclas do jogador e a viagem ao Covil, ida e volta. Fotos em {@code build/run/clientGameTest/screenshots}.
 */
public class MocClientTest implements FabricClientGameTest {
    private static final int Y = 200;

    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
            TestServerContext server = singleplayer.getServer();
            singleplayer.getConnection().waitForChunksRender();
            server.runCommand("time set 12600");
            server.runCommand("gamerule advance_time false");
            server.runCommand("gamerule spawn_mobs false");
            server.runOnServer(s -> {
                for (int x = -13; x <= 13; x++) for (int z = -10; z <= 13; z++) s.overworld().setBlock(new BlockPos(x, Y - 1, z), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
            });
            server.runCommand("gamemode creative @a");
            this.fly(server, true);
            context.runOnClient(minecraft -> { if (!minecraft.gui.hud.isHidden()) minecraft.gui.hud.toggle(); });
            context.waitTicks(20);

            this.row(context, server, "ogros", 3.0, 7.5, List.of("green_ogre", "green_ogre", "cave_ogre", "cave_ogre", "fire_ogre", "fire_ogre"), (mob, i) -> mob.setVariant(i % 2));
            this.row(context, server, "ogros_pancada", 3.0, 6.0, List.of("green_ogre", "cave_ogre", "fire_ogre"), (mob, i) -> ((Ogre) mob).startSmash());
            this.row(context, server, "pequenos", 1.8, 4.5, List.of("wraith", "flame_wraith", "hell_rat", "mini_golem", "silver_skeleton"), (mob, i) -> { });
            this.row(context, server, "lobisomens", 1.6, 5.0, List.of("werewolf", "werewolf", "werewolf", "werewolf"), (mob, i) -> {
                mob.setVariant(i);
                ((Werewolf) mob).setHuman(false);
            });
            this.row(context, server, "lobisomens_gente", 1.6, 5.0, List.of("werewolf", "werewolf", "werewolf", "werewolf"), (mob, i) -> {
                mob.setVariant(i);
                ((Werewolf) mob).setHuman(true);
            });
            this.row(context, server, "gigantes", 3.6, 9.0, List.of("big_golem", "big_golem", "ent", "ent"), (mob, i) -> {
                mob.setVariant(i % 2);
                if (!(mob instanceof BigGolem golem) || i == 0) return;
                for (int slot = 0; slot < BigGolem.SLOTS; slot++) if (slot != BigGolem.HEART) golem.setCube(slot, slot * 5 % 28);
                golem.setState(BigGolem.WHOLE);
            });
            for (int first = 0; first < 12; first += 4) {
                int from = first;
                this.row(context, server, "serpes_" + (first / 4 + 1), 4.2, 7.5, List.of("wyvern", "wyvern", "wyvern", "wyvern"), (mob, i) -> {
                    mob.setVariant(from + i);
                    ((MocMount) mob).setGrowth(((MocMount) mob).adultAge(), true);
                });
            }
            this.row(context, server, "serpes_equipadas", 4.2, 7.5, List.of("wyvern", "wyvern", "wyvern", "wyvern"), (mob, i) -> {
                Wyvern wyvern = (Wyvern) mob;
                wyvern.setGrowth(120, true);
                wyvern.setSaddled(true);
                wyvern.setChested(i != 1);
                wyvern.setArmorKind(i);
                if (i == 3) wyvern.toggleSit();
            });
            this.row(context, server, "manticoras", 3.0, 6.5, List.of("manticore", "manticore", "manticore", "manticore"), (mob, i) -> mob.setVariant(i));
            this.row(context, server, "manticoras_mansas", 3.0, 6.5, List.of("manticore", "manticore", "manticore", "manticore"), (mob, i) -> {
                MocMount manticore = (MocMount) mob;
                manticore.setVariant(i);
                manticore.tame(manticore.level().players().getFirst());
                manticore.setGrowth(i == 3 ? 40 : 130, i != 3);
                manticore.setSaddled(i < 2);
                manticore.setChested(i == 1);
                if (i == 2) manticore.toggleSit();
            });
            this.row(context, server, "escorpioes", 2.4, 5.5, List.of("scorpion", "scorpion", "scorpion", "scorpion", "scorpion"), (mob, i) -> mob.setVariant(i));
            this.row(context, server, "escorpioes_estados", 2.4, 5.5, List.of("scorpion", "scorpion", "scorpion", "scorpion"), (mob, i) -> {
                Scorpion scorpion = (Scorpion) mob;
                scorpion.setVariant(i);
                if (i == 0) scorpion.setBabies(true);
                if (i == 1) scorpion.setSaddled(true);
                if (i == 2) scorpion.toggleSit();
                if (i == 3) scorpion.setGrowth(40, false);
            });

            this.row(context, server, "perto_rato", 1.5, 2.3, List.of("hell_rat", "hell_rat"), (mob, i) -> {
                mob.setYBodyRot(i == 0 ? 180.0F : 240.0F);
                mob.setYHeadRot(i == 0 ? 180.0F : 240.0F);
            });
            this.row(context, server, "perto_serpe", 3.0, 5.0, List.of("wyvern"), (mob, i) -> {
                ((MocMount) mob).setGrowth(120, true);
                mob.setYBodyRot(215.0F);
                mob.setYHeadRot(215.0F);
            });
            this.row(context, server, "perto_golem", 3.0, 5.0, List.of("big_golem"), (mob, i) -> {
                BigGolem golem = (BigGolem) mob;
                for (int slot = 0; slot < BigGolem.SLOTS; slot++) if (slot != BigGolem.HEART) golem.setCube(slot, slot % 4);
                golem.setState(BigGolem.WHOLE);
            });
            this.eggs(context, server);
            this.armor(context, server);
            this.items(context, server);
            this.carriedBaby(context, server);
            this.flight(context, server);
            this.lair(context, singleplayer);
        }
    }

    private void fly(TestServerContext server, boolean flying) {
        server.runOnServer(s -> {
            ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
            player.getAbilities().flying = flying;
            player.onUpdateAbilities();
        });
    }

    /** Uma fileira de frente para a câmera, que fica a {@code distance} blocos. */
    private void row(ClientGameTestContext context, TestServerContext server, String name, double spacing, double distance, List<String> ids, BiConsumer<MocCreature, Integer> setup) {
        server.runCommand("tp @a 0 " + (Y + 1.2) + " " + (1.0 - distance) + " 0 " + (distance > 8 ? 0 : 8));
        server.runOnServer(s -> {
            for (int i = 0; i < ids.size(); i++) {
                MocCreature mob = (MocCreature) Kind.byId(ids.get(i)).type().create(s.overworld(), EntitySpawnReason.COMMAND);
                mob.snapTo((ids.size() - 1) * spacing / 2.0 - i * spacing, Y, 1.0, 180.0F, 0.0F);
                mob.setYHeadRot(180.0F);
                mob.setYBodyRot(180.0F);
                mob.setNoAi(true);
                s.overworld().addFreshEntity(mob);
                setup.accept(mob, i);
            }
        });
        context.waitTicks(name.endsWith("pancada") ? 5 : 9);
        long seen = context.computeOnClient(minecraft -> {
            long count = 0;
            for (Entity entity : minecraft.level.entitiesForRendering()) if (entity instanceof MocCreature) count++;
            return count;
        });
        if (seen != ids.size()) throw new AssertionError("o cliente viu " + seen + " criaturas em vez de " + ids.size() + " em " + name);
        context.takeScreenshot("moc_" + name);
        this.clear(context, server);
    }

    /** Os três ovos no chão, os blocos do Covil e um minigolem com o bloco erguido. */
    private void eggs(ClientGameTestContext context, TestServerContext server) {
        server.runCommand("tp @a 0 " + (Y + 0.6) + " -2.5 0 15");
        server.runOnServer(s -> {
            ServerLevel level = s.overworld();
            for (int species = 0; species < 3; species++) MocEgg.lay(level, new Vec3(0.8 - species * 0.8, Y, -0.3), species, 0).setDeltaMovement(Vec3.ZERO);
            int x = 3;
            for (Block block : List.of(WyvernLairBlocks.STONE, WyvernLairBlocks.DIRT, WyvernLairBlocks.GRASS, WyvernLairBlocks.LOG, WyvernLairBlocks.LEAVES, WyvernLairBlocks.PLANKS)) level.setBlock(new BlockPos(x--, Y, 2), block.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(new BlockPos(1, Y + 1, 2), WyvernLairBlocks.TALL_GRASS.defaultBlockState(), Block.UPDATE_CLIENTS);
        });
        context.waitTicks(8);
        context.takeScreenshot("moc_ovos_e_blocos");
        server.runOnServer(s -> {
            for (int x = -3; x <= 3; x++) for (int y = 0; y < 2; y++) s.overworld().setBlock(new BlockPos(x, Y + y, 2), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        });
        this.clear(context, server);
    }

    /** As quatro armaduras de quitina, cada uma num suporte com a espada da mesma. */
    private void armor(ClientGameTestContext context, TestServerContext server) {
        server.runCommand("tp @a 0 " + (Y + 0.6) + " -3 0 5");
        server.runOnServer(s -> {
            for (int set = 0; set < 4; set++) {
                var stand = EntityTypes.ARMOR_STAND.create(s.overworld(), EntitySpawnReason.COMMAND);
                stand.snapTo(1.8 - set * 1.2, Y, 0.5, 180.0F, 0.0F);
                EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
                for (int i = 0; i < 4; i++) stand.setItemSlot(slots[i], new ItemStack(MocItems.ARMORS.get(set).get(i)));
                stand.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(MocItems.SWORDS.get(set)));
                stand.setShowArms(true);
                s.overworld().addFreshEntity(stand);
            }
        });
        context.waitTicks(8);
        context.takeScreenshot("moc_armaduras");
        this.clear(context, server);
    }

    /** Todos os itens novos num baú, para conferir os ícones. */
    private void items(ClientGameTestContext context, TestServerContext server) {
        server.runOnServer(s -> {
            List<Item> all = new ArrayList<>();
            MocItems.CHITINS.forEach(all::add);
            MocItems.STINGS.forEach(all::add);
            MocItems.SWORDS.forEach(all::add);
            MocItems.ARMORS.forEach(all::addAll);
            all.addAll(MocItems.EGGS);
            all.addAll(List.of(MocItems.WHIP, MocItems.BIG_CAT_CLAW, MocItems.SILVER_SWORD, MocItems.PORTAL_STAFF, MocItems.HEART_OF_DARKNESS, MocItems.HEART_OF_FIRE, MocItems.HEART_OF_UNDEAD,
                    MocItems.ESSENCE_DARKNESS, MocItems.ESSENCE_FIRE, MocItems.ESSENCE_UNDEAD, MocItems.ESSENCE_LIGHT));
            SimpleContainer chest = new SimpleContainer(54);
            for (int i = 0; i < all.size(); i++) chest.setItem(i, new ItemStack(all.get(i)));
            // a última fileira e meia, com os ovos de criatura
            int slot = all.size();
            for (Kind kind : Kind.all()) {
                Item egg = BuiltInRegistries.ITEM.getValue(net.mysticalcreatures.MysticalCreatures.id(kind.id + "_spawn_egg"));
                if (kind.moc != Kind.Moc.NONE && slot < 54) chest.setItem(slot++, new ItemStack(egg));
            }
            s.getPlayerList().getPlayers().getFirst().openMenu(new SimpleMenuProvider((id, inventory, player) -> ChestMenu.sixRows(id, inventory, chest), net.minecraft.network.chat.Component.literal("Mo'Creatures")));
        });
        context.waitTicks(10);
        context.takeScreenshot("moc_itens");
        server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().closeContainer());
        context.waitTicks(3);
    }

    /** O filhote de escorpião pendurado na mão do jogador, visto de fora. */
    private void carriedBaby(ClientGameTestContext context, TestServerContext server) {
        this.fly(server, false);
        server.runCommand("tp @a 0 " + Y + " 0 0 10");
        server.runOnServer(s -> {
            ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
            Scorpion baby = (Scorpion) Kind.byId("scorpion").type().create(s.overworld(), EntitySpawnReason.COMMAND);
            baby.snapTo(1.0, Y, 1.0, 0.0F, 0.0F);
            baby.setGrowth(30, false);
            s.overworld().addFreshEntity(baby);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.interactOn(baby, InteractionHand.MAIN_HAND, baby.position());
            if (baby.carrier() != player) throw new AssertionError("o filhote não foi pego");
        });
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        context.waitTicks(10);
        context.takeScreenshot("moc_filhote_na_mao");
        context.getInput().holdKeyFor(options -> options.keyShift, 5);
        context.waitTicks(3);
        server.runOnServer(s -> {
            for (Scorpion baby : s.overworld().getEntitiesOfClass(Scorpion.class, new net.minecraft.world.phys.AABB(-20, Y - 20, -20, 20, Y + 20, 20))) if (baby.carrier() != null) throw new AssertionError("agachar não soltou o filhote");
        });
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        this.clear(context, server);
    }

    /** Montado na serpe com as teclas: pula para subir, avança e desmonta. */
    private void flight(ClientGameTestContext context, TestServerContext server) {
        server.runCommand("tp @a 0 " + Y + " -8 0 0");
        server.runOnServer(s -> {
            ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
            Wyvern wyvern = (Wyvern) Kind.byId("wyvern").type().create(s.overworld(), EntitySpawnReason.COMMAND);
            wyvern.setVariant(4);
            wyvern.snapTo(0.0, Y, -6.0, 0.0F, 0.0F);
            wyvern.setGrowth(180, true);
            wyvern.tame(player);
            wyvern.setSaddled(true);
            s.overworld().addFreshEntity(wyvern);
            player.interactOn(wyvern, InteractionHand.MAIN_HAND, wyvern.position());
            if (player.getVehicle() != wyvern) throw new AssertionError("o jogador não montou na serpe");
        });
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        context.waitTicks(10);
        context.takeScreenshot("moc_montado_no_chao");
        double start = context.computeOnClient(minecraft -> minecraft.player.getY());
        context.getInput().holdKey(options -> options.keyJump);
        context.waitTicks(20);
        context.getInput().releaseKey(options -> options.keyJump);
        double up = context.computeOnClient(minecraft -> minecraft.player.getY()) - start;
        if (up < 3.0) throw new AssertionError("a serpe só subiu " + up);
        double z = context.computeOnClient(minecraft -> minecraft.player.getZ());
        context.getInput().holdKey(options -> options.keyUp);
        context.waitTicks(15);
        context.takeScreenshot("moc_montado_voando");
        context.waitTicks(10);
        context.getInput().releaseKey(options -> options.keyUp);
        double ahead = context.computeOnClient(minecraft -> minecraft.player.getZ()) - z;
        if (ahead < 4.0 || ahead > 27.0) throw new AssertionError("a serpe avançou " + ahead + " em 25 ticks");
        double gap = server.computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getZ()) - context.computeOnClient(minecraft -> minecraft.player.getZ());
        if (Math.abs(gap) > 4.0) throw new AssertionError("servidor e cliente discordam da posição por " + gap);
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().stopRiding());
        this.fly(server, true);
        this.clear(context, server);
    }

    /** O cajado leva ao Covil e traz de volta; lá, as ilhas têm o chão, as árvores e as serpes delas. */
    private void lair(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
        TestServerContext server = singleplayer.getServer();
        server.runCommand("tp @a 0.5 " + Y + " 0.5 0 0");
        server.runCommand("gamerule spawn_mobs true");
        context.waitTicks(3);
        server.runOnServer(s -> {
            ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
            ItemStack staff = new ItemStack(MocItems.PORTAL_STAFF);
            player.setItemInHand(InteractionHand.MAIN_HAND, staff);
            staff.use(player.level(), player, InteractionHand.MAIN_HAND);
            if (player.level().dimension() != WyvernLair.LEVEL) throw new AssertionError("o cajado não levou ao Covil");
        });
        context.waitTicks(40);
        singleplayer.getConnection().waitForChunksRender();
        context.takeScreenshot("moc_covil_chegada");
        String found = server.computeOnServer(s -> {
            ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
            ServerLevel lair = player.level();
            BlockPos feet = player.blockPosition();
            if (!lair.getBlockState(feet.below()).is(Blocks.QUARTZ_BLOCK)) throw new AssertionError("chegou sobre " + lair.getBlockState(feet.below()));
            Set<Block> blocks = new HashSet<>();
            for (int x = -48; x < 48; x += 2) for (int z = -48; z < 48; z += 2) for (int y = 20; y < 110; y++) blocks.add(lair.getBlockState(new BlockPos(x, y, z)).getBlock());
            for (Block block : List.of(WyvernLairBlocks.GRASS, WyvernLairBlocks.DIRT, WyvernLairBlocks.STONE, WyvernLairBlocks.LOG, WyvernLairBlocks.LEAVES, WyvernLairBlocks.TALL_GRASS)) {
                if (!blocks.contains(block)) throw new AssertionError("o Covil não tem " + block + ": " + blocks);
            }
            int wyverns = 0;
            for (Entity entity : lair.getAllEntities()) if (entity instanceof Wyvern) wyverns++;
            if (wyverns == 0) throw new AssertionError("nenhuma serpe nasceu com o Covil");
            return wyverns + " serpes; blocos " + blocks;
        });
        System.out.println("COVIL: " + found);
        String[][] views = {{"0.5", "95", "-30", "0", "35"}, {"40", "85", "40", "135", "15"}, {"0.5", "73", "-9", "0", "5"}, {"-30", "120", "-30", "-45", "40"}};
        for (int i = 0; i < views.length; i++) {
            this.fly(server, true);
            server.runCommand("execute in mysticalcreatures:wyvern_lair run tp @a " + String.join(" ", views[i]));
            context.waitTicks(20);
            singleplayer.getConnection().waitForChunksRender();
            context.takeScreenshot("moc_covil_" + (i + 1));
        }
        server.runOnServer(s -> {
            ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
            ItemStack staff = player.getMainHandItem();
            // longe do portal ele não volta
            if (WyvernLair.travel(player, staff)) throw new AssertionError("voltou longe do portal");
            player.teleportTo(0.5, player.getY(), 0.5);
            if (!WyvernLair.travel(player, staff)) throw new AssertionError("não voltou no portal");
            if (player.level() != s.overworld() || player.distanceToSqr(0.5, Y, 0.5) > 4.0) throw new AssertionError("voltou para " + player.position());
        });
        context.waitTicks(10);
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
