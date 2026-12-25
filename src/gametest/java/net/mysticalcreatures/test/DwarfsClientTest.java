package net.mysticalcreatures.test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.block.ModBlocks;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.Dwarf;
import net.mysticalcreatures.entity.DwarfReputation;
import net.mysticalcreatures.entity.GolemMole;
import net.mysticalcreatures.entity.SkeletonDwarf;
import net.mysticalcreatures.item.DwarfItems;

/**
 * Os anões do Dwarfs Tyranny no cliente: as fileiras de vivos e esqueletos, as ações (descanso, conversa, soco no chão,
 * barril aceso, gema pedida), o golem com cada runa, os ovos e o tambor, as armaduras no jogador e as telas da loja, das
 * missões e do golem. Fotos em {@code build/run/clientGameTest/screenshots}.
 */
public class DwarfsClientTest implements FabricClientGameTest {
    private static final int Y = 200;

    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
            TestServerContext server = singleplayer.getServer();
            singleplayer.getConnection().waitForChunksRender();
            // no fim da tarde os esqueletos não queimam
            server.runCommand("time set 12600");
            server.runCommand("gamerule advance_time false");
            server.runCommand("gamerule spawn_mobs false");
            server.runOnServer(s -> {
                for (int x = -9; x <= 9; x++) for (int z = -6; z <= 9; z++) s.overworld().setBlock(new BlockPos(x, Y - 1, z), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
            });
            server.runCommand("gamemode creative @a");
            server.runOnServer(s -> {
                ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
            });
            context.runOnClient(minecraft -> { if (!minecraft.gui.hud.isHidden()) minecraft.gui.hud.toggle(); });
            server.runCommand("tp @a 0 " + (Y + 1.0) + " -3.4 0 8");
            context.waitTicks(20);

            List<String> living = List.of("dwarf_king", "dwarf_guard", "dwarf_blacksmith", "dwarf_villager", "dwarf_innkeeper", "dwarf_jeweler");
            List<String> bones = living.stream().map(id -> "skeleton_" + id).toList();
            this.row(context, server, living, dwarf -> { }, "vivos");
            this.row(context, server, bones, dwarf -> { }, "esqueletos_subindo");
            this.row(context, server, bones, dwarf -> { }, "esqueletos");
            this.row(context, server, bones, dwarf -> dwarf.setAction(dwarf.kind().dwarf == Kind.Dwarf.KING ? Creature.Action.SMASH : Creature.Action.ATTACK), "esqueletos_acoes");
            this.row(context, server, List.of("dwarf_king", "dwarf_king", "dwarf_king", "dwarf_king", "dwarf_king", "dwarf_king"), 1, dwarf -> { }, "reis");
            this.row(context, server, List.of("dwarf_villager", "dwarf_villager", "dwarf_villager", "dwarf_villager", "dwarf_villager", "dwarf_villager"), 1, dwarf -> { }, "aldeoes");
            this.row(context, server, living, dwarf -> dwarf.setAction(switch (dwarf.kind().dwarf) {
                case KING -> Creature.Action.SMASH;
                case GUARD -> Creature.Action.ATTACK;
                case BLACKSMITH -> Creature.Action.NO;
                case VILLAGER -> Creature.Action.TALK_A;
                case INNKEEPER -> Creature.Action.TALK_B;
                default -> Creature.Action.EAT;
            }), "acoes");
            this.row(context, server, List.of("dwarf_guard", "dwarf_villager", "dwarf_innkeeper"), dwarf -> ((Dwarf) dwarf).setInSittingPose(true), "sentados");
            this.row(context, server, List.of("dwarf_villager", "dwarf_jeweler"), dwarf -> ((Dwarf) dwarf).setRequest(new ItemStack(DwarfItems.EPIC_GEMS.getFirst())), "pedindo_gema");
            this.row(context, server, List.of("golem_mole", "golem_mole", "golem_mole", "golem_mole", "golem_mole"), new Consumer<>() {
                private int i;

                @Override
                public void accept(Creature creature) {
                    GolemMole golem = (GolemMole) creature;
                    var rune = List.of(ItemStack.EMPTY, new ItemStack(DwarfItems.MINE_RUNE), new ItemStack(DwarfItems.COLLECT_RUNE), new ItemStack(DwarfItems.COMBAT_RUNE), ItemStack.EMPTY).get(this.i);
                    golem.pack().setItem(GolemMole.RUNE_SLOT, rune);
                    golem.setOff(this.i++ == 4);
                }
            }, "golens");

            // os ovos e o tambor
            server.runOnServer(s -> {
                int x = 3;
                for (Block egg : ModBlocks.DWARF_EGGS.values()) s.overworld().setBlock(new BlockPos(x--, Y, 1), egg.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH), Block.UPDATE_CLIENTS);
                s.overworld().setBlock(new BlockPos(x, Y, 1), ModBlocks.COLONY_DRUM.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH), Block.UPDATE_CLIENTS);
            });
            context.waitTicks(8);
            context.takeScreenshot("anoes_ovos_e_tambor");
            server.runCommand("tp @a -4.5 " + (Y + 0.2) + " -1.2 -20 25");
            context.waitTicks(5);
            context.takeScreenshot("anoes_tambor_de_perto");
            server.runCommand("tp @a 0 " + (Y + 1.0) + " -3.4 0 8");
            context.waitTicks(5);
            server.runOnServer(s -> {
                for (int x = -4; x <= 4; x++) s.overworld().setBlock(new BlockPos(x, Y, 1), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            });

            this.armor(context, server);
            this.menus(context, server);
        }
    }

    /** As duas armaduras num suporte cada. */
    private void armor(ClientGameTestContext context, TestServerContext server) {
        for (String set : List.of("dwarf", "rusty_dwarf")) {
            server.runOnServer(s -> {
                var stand = net.minecraft.world.entity.EntityTypes.ARMOR_STAND.create(s.overworld(), EntitySpawnReason.COMMAND);
                stand.snapTo(set.equals("dwarf") ? 1.0 : -1.0, Y, 0.0, 180.0F, 0.0F);
                for (var piece : List.of(java.util.Map.entry(EquipmentSlot.HEAD, "helmet"), java.util.Map.entry(EquipmentSlot.CHEST, "chestplate"), java.util.Map.entry(EquipmentSlot.LEGS, "leggings"), java.util.Map.entry(EquipmentSlot.FEET, "boots"))) {
                    var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(net.mysticalcreatures.MysticalCreatures.id(set + "_" + piece.getValue()));
                    item.ifPresent(found -> stand.setItemSlot(piece.getKey(), new ItemStack(found)));
                }
                s.overworld().addFreshEntity(stand);
            });
        }
        context.waitTicks(8);
        context.takeScreenshot("anoes_armaduras");
        this.clear(context, server);
    }

    /** A loja e as missões como o servidor as abre para o jogador, e a tela do golem. */
    private void menus(ClientGameTestContext context, TestServerContext server) {
        this.shop(context, server);
        for (String id : List.of("dwarf_king", "golem_mole")) {
            server.runOnServer(s -> {
                ServerLevel level = s.overworld();
                ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
                Creature mob = (Creature) Kind.byId(id).type().create(level, EntitySpawnReason.COMMAND);
                mob.snapTo(0.0, Y, -1.0, 180.0F, 0.0F);
                mob.setNoAi(true);
                level.addFreshEntity(mob);
                if (mob instanceof GolemMole golem) {
                    golem.setOwner(player);
                    golem.pack().setItem(GolemMole.RUNE_SLOT, new ItemStack(DwarfItems.MINE_RUNE));
                }
                player.interactOn(mob, net.minecraft.world.InteractionHand.MAIN_HAND, mob.position());
            });
            context.waitTicks(10);
            boolean open = context.computeOnClient(minecraft -> minecraft.player.containerMenu != minecraft.player.inventoryMenu);
            if (!open) throw new AssertionError("a tela de " + id + " não abriu no cliente");
            context.takeScreenshot("anoes_tela_" + id);
            server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().closeContainer());
            context.waitTicks(3);
            this.clear(context, server);
        }
    }

    /** Compra na loja com o mouse, como o jogador: escolhe a última troca da lista, leva o item e a reputação baixa. */
    private void shop(ClientGameTestContext context, TestServerContext server) {
        for (String id : List.of("dwarf_blacksmith", "dwarf_innkeeper", "dwarf_jeweler")) {
            double reputation = id.equals("dwarf_innkeeper") ? 0.0 : 5.0;
            server.runOnServer(s -> {
                ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
                player.getInventory().clearContent();
                DwarfReputation.set(player, reputation);
                Creature mob = (Creature) Kind.byId(id).type().create(s.overworld(), EntitySpawnReason.COMMAND);
                mob.snapTo(0.0, Y, -1.0, 180.0F, 0.0F);
                mob.setNoAi(true);
                s.overworld().addFreshEntity(mob);
                player.interactOn(mob, net.minecraft.world.InteractionHand.MAIN_HAND, mob.position());
            });
            context.waitTicks(10);
            context.runOnClient(minecraft -> {
                if (!(minecraft.gui.screen() instanceof MerchantScreen)) throw new AssertionError(id + ": a loja não abriu na tela dos aldeões");
            });
            context.takeScreenshot("anoes_loja_" + id);
            // a quarta troca da lista, e depois a casa do que se leva
            this.click(context, 49, 88);
            context.waitTicks(5);
            MerchantOffer chosen = context.computeOnClient(minecraft -> ((MerchantMenu) minecraft.player.containerMenu).getOffers().get(3));
            ItemStack shown = context.computeOnClient(minecraft -> minecraft.player.containerMenu.getSlot(2).getItem().copy());
            boolean sells = reputation > 0.0;
            if (sells != ItemStack.matches(shown, chosen.getResult())) throw new AssertionError(id + ": com " + reputation + " de reputação a tela oferece " + shown);
            context.takeScreenshot("anoes_loja_" + id + "_escolha");
            this.click(context, 228, 45);
            context.waitTicks(5);
            double left = server.computeOnServer(s -> DwarfReputation.of(s.getPlayerList().getPlayers().getFirst()));
            if (left != (sells ? reputation - chosen.getCostA().getCount() : reputation)) throw new AssertionError(id + ": sobrou " + left + " de reputação");
            String seen = context.computeOnClient(minecraft -> minecraft.player.containerMenu.getCarried() + " / " + minecraft.player.containerMenu.getSlot(0).getItem());
            String real = server.computeOnServer(s -> {
                ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
                return player.containerMenu.getCarried() + " / " + player.containerMenu.getSlot(0).getItem();
            });
            if (!seen.equals(real)) throw new AssertionError(id + ": o cliente vê " + seen + ", o servidor tem " + real);
            context.takeScreenshot("anoes_loja_" + id + "_comprou");
            // clicar nas fichas não as tira da casa, nem na tela
            if (!sells) {
                this.click(context, 144, 45);
                context.waitTicks(5);
                boolean held = context.computeOnClient(minecraft -> minecraft.player.containerMenu.getCarried().isEmpty() && !minecraft.player.containerMenu.getSlot(0).getItem().isEmpty());
                if (!held) throw new AssertionError(id + ": o aviso saiu da casa do pagamento na tela");
            }
            server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().closeContainer());
            context.waitTicks(3);
            this.clear(context, server);
        }
        server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().getInventory().clearContent());
    }

    /** Clica num ponto da tela de troca, contado do canto dela. */
    private void click(ClientGameTestContext context, int x, int y) {
        double[] at = context.computeOnClient(minecraft -> {
            double scale = minecraft.getWindow().getGuiScale();
            return new double[] {((minecraft.getWindow().getGuiScaledWidth() - 276) / 2 + x) * scale, ((minecraft.getWindow().getGuiScaledHeight() - 166) / 2 + y) * scale};
        });
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTick();
        context.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
    }

    private void row(ClientGameTestContext context, TestServerContext server, List<String> ids, Consumer<Creature> setup, String name) {
        this.row(context, server, ids, 0, setup, name);
    }

    /** Uma fileira de frente para a câmera; com {@code firstVariant}, cada um leva a variante seguinte. */
    private void row(ClientGameTestContext context, TestServerContext server, List<String> ids, int firstVariant, Consumer<Creature> setup, String name) {
        server.runOnServer(s -> {
            for (int i = 0; i < ids.size(); i++) {
                Creature mob = (Creature) Kind.byId(ids.get(i)).type().create(s.overworld(), EntitySpawnReason.COMMAND);
                mob.snapTo((ids.size() - 1) * 0.6 - i * 1.2, Y, 1.0, 180.0F, 0.0F);
                mob.setYHeadRot(180.0F);
                mob.setYBodyRot(180.0F);
                mob.setNoAi(true);
                if (firstVariant > 0) mob.setVariant(firstVariant + i);
                if (mob.kind().id.endsWith("guard")) mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
                s.overworld().addFreshEntity(mob);
                setup.accept(mob);
            }
        });
        // os esqueletos levam um segundo para sair do chão
        context.waitTicks(ids.getFirst().startsWith("skeleton") && !name.endsWith("subindo") ? 26 : 9);
        long seen = context.computeOnClient(minecraft -> {
            long count = 0;
            for (Entity entity : minecraft.level.entitiesForRendering()) if (entity instanceof Dwarf || entity instanceof SkeletonDwarf || entity instanceof GolemMole) count++;
            return count;
        });
        if (seen != ids.size()) throw new AssertionError("o cliente viu " + seen + " anões em vez de " + ids.size() + " em " + name);
        context.takeScreenshot("anoes_" + name);
        this.clear(context, server);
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
