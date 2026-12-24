package net.mysticalcreatures.block;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.ice.Pixie;
import net.mysticalcreatures.entity.ice.TintParticle;
import net.mysticalcreatures.item.BeastItems;
import org.jspecify.annotations.Nullable;

/** Quem está dentro da casa ou do jarro: a cor, o que ela carregava e de quem ela é. */
public final class PixieKeeper extends BlockEntity {
    /** Um dia de jarro rende um punhado de pó. */
    public static final int DUST_TIME = 24000;
    private static final int NOBODY = -1;
    private int pixie, age;
    private boolean dust;
    private ItemStack held = ItemStack.EMPTY;
    private @Nullable UUID owner;
    /** Para onde ela olha dentro do jarro, só no desenho. */
    public float yaw, yawO;

    public PixieKeeper(BlockPos pos, BlockState state) {
        super(PixieBlocks.KEEPER, pos, state);
        this.pixie = state.getBlock() instanceof PixieBlocks.Jar jar ? jar.color : NOBODY;
    }

    public boolean isHouse() {
        return this.getBlockState().getBlock() instanceof PixieBlocks.House;
    }

    public boolean isFreeHouse() {
        return this.pixie == NOBODY && this.isHouse();
    }

    /** A cor de quem está dentro; -1 = ninguém. */
    public int pixie() {
        return this.pixie;
    }

    public boolean hasDust() {
        return this.dust;
    }

    public int age() {
        return this.age;
    }

    /** Põe uma pixie de tal cor, sem dono e de mãos vazias. */
    public void put(int color) {
        this.pixie = color;
        this.refresh();
    }

    /** A pixie entra com tudo o que tem; quem chama a tira do mundo. */
    public void take(Pixie pixie) {
        this.held = pixie.getMainHandItem().copy();
        EntityReference<?> owner = pixie.getOwnerReference();
        this.owner = owner == null ? null : owner.getUUID();
        this.put(pixie.color());
    }

    private void refresh() {
        this.setChanged();
        if (this.level instanceof ServerLevel server) server.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_ALL);
    }

    static void tick(Level level, BlockPos pos, BlockState state, PixieKeeper keeper) {
        if (keeper.pixie == NOBODY) return;
        RandomSource random = level.getRandom();
        keeper.age++;
        if (level.isClientSide()) {
            level.addParticle(new TintParticle(TintParticle.PIXIE_DUST, Pixie.DUST[keeper.pixie]), pos.getX() + 0.2 + random.nextFloat() * 0.6, pos.getY() + random.nextFloat() * 0.6, pos.getZ() + 0.2 + random.nextFloat() * 0.6, 0.0, 0.0, 0.0);
            keeper.yawO = keeper.yaw;
            if (random.nextInt(30) == 0) keeper.yaw = random.nextFloat() * 360.0F - 180.0F;
        } else if (keeper.isHouse()) {
            if (random.nextInt(100) == 0) keeper.release((ServerLevel) level);
        } else {
            if (keeper.age % 40 == 0 && random.nextInt(6) == 0) keeper.sing("pixie_idle");
            if (keeper.age % DUST_TIME != 0 || keeper.dust) return;
            keeper.dust = true;
            keeper.sing("pixie_hurt");
            keeper.refresh();
        }
    }

    private void sing(String event) {
        if (this.level != null) this.level.playSound(null, this.worldPosition, MysticalCreatures.sound("ice." + event), SoundSource.BLOCKS, 1.0F, 1.0F);
    }

    /** O pó do dia sai pela boca do jarro. */
    void collect(ServerLevel level) {
        this.dust = false;
        Block.popResource(level, this.worldPosition, new ItemStack(BeastItems.PIXIE_DUST));
        this.sing("pixie_hurt");
        this.refresh();
    }

    public @Nullable Pixie release(ServerLevel level) {
        if (this.pixie == NOBODY || !(Kind.byId("pixie").type().create(level, EntitySpawnReason.TRIGGERED) instanceof Pixie freed)) return null;
        freed.snapTo(this.worldPosition.getX() + 0.5, this.worldPosition.getY() + 1.0, this.worldPosition.getZ() + 0.5, level.getRandom().nextInt(360), 0.0F);
        freed.setVariant(this.pixie);
        freed.setItemInHand(InteractionHand.MAIN_HAND, this.held);
        freed.setPersistenceRequired();
        if (this.owner != null) freed.setOwnerReference(EntityReference.of(this.owner));
        freed.letOut();
        level.addFreshEntity(freed);
        this.pixie = NOBODY;
        this.held = ItemStack.EMPTY;
        this.owner = null;
        if (level.getBlockEntity(this.worldPosition) == this) this.refresh();
        return freed;
    }

    /** Quebrada a casa ou o jarro, ela sai voando. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (this.level instanceof ServerLevel server) this.release(server);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("Pixie", this.pixie);
        output.putInt("Age", this.age);
        output.putBoolean("Dust", this.dust);
        if (!this.held.isEmpty()) output.store("Held", ItemStack.CODEC, this.held);
        output.storeNullable("Owner", UUIDUtil.CODEC, this.owner);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.pixie = Math.clamp(input.getIntOr("Pixie", this.pixie), NOBODY, Pixie.DUST.length - 1);
        this.age = input.getIntOr("Age", 0);
        this.dust = input.getBooleanOr("Dust", false);
        this.held = input.read("Held", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        this.owner = input.read("Owner", UUIDUtil.CODEC).orElse(null);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        return this.saveCustomOnly(registries);
    }
}
