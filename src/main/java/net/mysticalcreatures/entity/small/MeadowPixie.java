package net.mysticalcreatures.entity.small;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.item.SmallItems;

/** A fada do prado, uma luzinha com asas que voa a esmo entre as flores deixando um rastro da cor dela. Com uma rede, cabe num viveiro. */
public final class MeadowPixie extends SmallCreature {
    public MeadowPixie(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    static boolean mayBeBorn(ServerLevelAccessor level, BlockPos pos) {
        return pos.getY() > level.getSeaLevel() && pos.getY() < 120 && level.getRawBrightness(pos, 0) > 8;
    }

    @Override
    protected boolean floats() {
        return true;
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        this.roam(0.16, 0.08, 12.0F, 1.0, 5.0);
    }

    @Override
    protected void tickBody() {
        super.tickBody();
        if (!this.level().isClientSide() || this.random.nextInt(4) != 0) return;
        this.level().addParticle(SmallEffects.PIXIE_TRAIL.get(Math.floorMod(this.getVariant(), 3)), this.getRandomX(0.5), this.getRandomY(), this.getRandomZ(0.5), 0.0, 0.0, 0.0);
    }

    // ---------------------------------------------------------------- leve demais para esbarrar em alguém

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void pushEntities() {}

    @Override
    protected void doPush(Entity other) {}

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean onClimbable() {
        return false;
    }

    // ---------------------------------------------------------------- a rede

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack net = player.getItemInHand(hand);
        if (!net.is(SmallItems.BUG_NET)) return super.mobInteract(player, hand);
        ItemStack home = this.emptyHabitat(player);
        if (home.isEmpty()) {
            if (!this.level().isClientSide()) this.tell(player, "small.no_habitat");
            return InteractionResult.CONSUME;
        }
        if (this.level().isClientSide()) return InteractionResult.SUCCESS;
        ItemStack full = new ItemStack(SmallItems.PIXIE_HABITATS.get(Math.floorMod(this.getVariant(), 3)));
        if (this.hasCustomName()) full.set(DataComponents.CUSTOM_NAME, this.getCustomName());
        if (!player.hasInfiniteMaterials()) home.shrink(1);
        net.hurtAndBreak(1, player, hand.asEquipmentSlot());
        player.getInventory().placeItemBackInInventory(full, Prediction.SERVER_ONLY);
        this.playSound(SoundEvents.ITEM_PICKUP, 0.6F, 1.6F);
        this.discard();
        return InteractionResult.SUCCESS;
    }

    private ItemStack emptyHabitat(Player player) {
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(SmallItems.BUG_HABITAT)) return stack;
        }
        return ItemStack.EMPTY;
    }

    /** Solta de um viveiro na cor certa. */
    public static boolean release(ServerLevel level, BlockPos pos, int color, ItemStack from, Player player) {
        Entity made = net.mysticalcreatures.Kind.byId("meadow_pixie").type().spawn(level, null, null, pos, net.minecraft.world.entity.EntitySpawnReason.BUCKET, true, false);
        if (!(made instanceof MeadowPixie pixie)) return false;
        pixie.setVariant(color);
        pixie.setPersistenceRequired();
        if (from.has(DataComponents.CUSTOM_NAME)) pixie.setCustomName(from.get(DataComponents.CUSTOM_NAME));
        pixie.setYRot(player.getYRot());
        return true;
    }
}
