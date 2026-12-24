package net.mysticalcreatures.test;

import java.util.List;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.entity.ice.DreadHorse;
import net.mysticalcreatures.entity.ice.DreadKnight;
import net.mysticalcreatures.entity.ice.DreadQueen;
import net.mysticalcreatures.entity.ice.DreadSkull;
import net.mysticalcreatures.entity.ice.IceEntities;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.entity.mowz.MowzieCreature;
import net.mysticalcreatures.item.DreadItems;

/** Os sete do pavor em fotos: os trajes, os golpes, a rainha no trono e em luta, o cavaleiro montado e as caveiras. */
public class DreadClientTest extends BeastClientTest {
    @Override
    protected void photos(ClientGameTestContext context, TestServerContext server) {
        // são mortos: ao meio-dia pegariam fogo
        server.runCommand("time set 12600");
        server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
        String thrall = "dread_thrall", ghoul = "dread_ghoul", beast = "dread_beast", scuttler = "dread_scuttler", knight = "dread_knight", lich = "dread_lich", queen = "dread_queen";
        MowzAnim none = MowzAnim.NONE;
        this.row(context, server, "pavor_servo", 1.6, 5.0, List.of(pose(thrall, none, 0, 215, dressed(0, false)), pose(thrall, none, 0, 180, dressed(1, true)), pose(thrall, none, 0, 145, dressed(4, true)),
                pose(thrall, none, 0, 180, dressed(7, true).andThen((mob, level) -> mob.setAggressive(true))), pose(thrall, MowzAnim.DREAD_SPAWN, 12, 180, dressed(2, true))));
        this.row(context, server, "pavor_carnical", 1.8, 5.0, List.of(pose(ghoul, none, 0, 215, sized(0)), pose(ghoul, none, 0, 180, sized(1)), pose(ghoul, MowzAnim.DREAD_SLASH, 5, 180, sized(2)), pose(ghoul, MowzAnim.DREAD_SLASH, 11, 180, sized(0)),
                pose(ghoul, MowzAnim.DREAD_SPAWN, 14, 180, sized(1))));
        this.row(context, server, "pavor_fera", 2.6, 6.0, List.of(pose(beast, none, 0, 215, sized(0)), pose(beast, none, 0, 145, sized(1)), pose(beast, MowzAnim.DREAD_BITE, 6, 215, sized(0)), pose(beast, MowzAnim.DREAD_SPAWN, 14, 180, sized(1))));
        this.row(context, server, "pavor_rastejador", 3.0, 7.0, List.of(pose(scuttler, none, 0, 215, sized(0)), pose(scuttler, MowzAnim.DREAD_BITE, 6, 215, sized(0)), pose(scuttler, MowzAnim.DREAD_SPAWN, 14, 180, sized(0))));
        this.row(context, server, "pavor_cavaleiro", 1.8, 5.0, List.of(pose(knight, none, 0, 215, shielded(0)), pose(knight, none, 0, 180, shielded(1)), pose(knight, none, 0, 145, shielded(3)), pose(knight, none, 0, 180, shielded(5))));
        this.row(context, server, "pavor_lich", 1.8, 5.0, List.of(pose(lich, none, 0, 215, sized(0)), pose(lich, none, 0, 180, sized(2)), pose(lich, MowzAnim.DREAD_SUMMON, 7, 180, sized(4)), pose(lich, none, 0, 145, sized(3))));
        this.row(context, server, "pavor_rainha_1", 2.4, 6.0, List.of(pose(queen, none, 0, 180, asleep(true)), pose(queen, none, 0, 215, asleep(false)), pose(queen, MowzAnim.DREAD_SWEEP, 6, 215, asleep(false)), pose(queen, MowzAnim.DREAD_SWEEP, 11, 215, asleep(false))));
        this.row(context, server, "pavor_rainha_2", 2.4, 6.0, List.of(pose(queen, MowzAnim.DREAD_VOLLEY, 14, 180, asleep(false)), pose(queen, MowzAnim.DREAD_SPIKES, 14, 180, asleep(false)), pose(queen, MowzAnim.DREAD_CALL, 12, 180, asleep(false)),
                pose(queen, MowzAnim.DREAD_STORM, 40, 180, asleep(false).andThen((mob, level) -> mob.setHealth(100.0F)))));
        this.effect(context, server, "pavor_montado", 6.0, 1.8, 24, level -> {
            for (int i = 0; i < 2; i++) {
                DreadHorse horse = spawn(level, IceEntities.DREAD_HORSE, 1.6 - i * 3.2, i == 0 ? 235.0F : 125.0F);
                DreadKnight rider = spawn(level, Kind.byId(knight).type(), 1.6 - i * 3.2, i == 0 ? 235.0F : 125.0F);
                rider.setVariant(i * 2);
                rider.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(DreadItems.KNIGHT_SWORD));
                rider.startRiding(horse, true, true);
            }
        });
        this.effect(context, server, "pavor_caveiras", 3.0, 1.2, 6, level -> {
            for (int i = 0; i < 3; i++) {
                DreadSkull skull = new DreadSkull(IceEntities.DREAD_SKULL, level);
                skull.setPos(1.2 - i * 1.2, Y + 0.9, 1.0);
                skull.setDeltaMovement(new Vec3((i - 1) * 0.004, 0.0, -0.003));
                level.addFreshEntity(skull);
            }
        });
        server.runCommand("effect clear @a");
        server.runCommand("time set 6000");
        this.chest(context, server, 108, "mowz_pavor_itens");
    }

    private static BiConsumer<MowzieCreature, ServerLevel> sized(int variant) {
        return color(variant).andThen((mob, level) -> mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.SCALE).setBaseValue(1.0));
    }

    private static BiConsumer<MowzieCreature, ServerLevel> dressed(int look, boolean mail) {
        return sized(look).andThen((mob, level) -> {
            mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(DreadItems.SWORD));
            mob.setItemSlot(EquipmentSlot.HEAD, mail ? new ItemStack(Items.CHAINMAIL_HELMET) : ItemStack.EMPTY);
            mob.setItemSlot(EquipmentSlot.CHEST, mail ? new ItemStack(Items.CHAINMAIL_CHESTPLATE) : ItemStack.EMPTY);
            mob.setItemSlot(EquipmentSlot.LEGS, mail ? new ItemStack(Items.CHAINMAIL_LEGGINGS) : ItemStack.EMPTY);
            mob.setItemSlot(EquipmentSlot.FEET, mail ? new ItemStack(Items.CHAINMAIL_BOOTS) : ItemStack.EMPTY);
        });
    }

    private static BiConsumer<MowzieCreature, ServerLevel> shielded(int look) {
        return sized(look).andThen((mob, level) -> {
            if (mob.getVehicle() != null) mob.getVehicle().discard();
            mob.stopRiding();
            mob.setItemSlot(EquipmentSlot.OFFHAND, look % 2 == 1 ? new ItemStack(Items.SHIELD) : ItemStack.EMPTY);
            if (look == 3) call(mob, "startUsingItem", net.minecraft.world.InteractionHand.OFF_HAND);
        });
    }

    private static BiConsumer<MowzieCreature, ServerLevel> asleep(boolean asleep) {
        return sized(0).andThen((mob, level) -> ((DreadQueen) mob).setAsleep(asleep));
    }
}
