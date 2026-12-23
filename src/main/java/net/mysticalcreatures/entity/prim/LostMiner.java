package net.mysticalcreatures.entity.prim;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/** O mineiro perdido: apavorado no fundo da caverna, segue quem aparece; levado ao céu aberto, agradece com esmeraldas e abre loja. */
public class LostMiner extends PrimTrader {
    /** Minério, pedra e gemas: os três ofícios. */
    private static final List<List<List<Trade>>> TRADES = List.of(
            List.of(List.of(sells(Items.EMERALD, Items.COAL, 14, 22)),
                    List.of(sells(Items.EMERALD, Items.IRON_ORE, 6, 8), sells(Items.EMERALD, Items.GOLD_ORE, 7, 9)),
                    List.of(sells(Items.EMERALD, Items.OBSIDIAN, 1, 3))),
            List.of(List.of(sells(Items.EMERALD, Items.COBBLESTONE, 45, 60)),
                    List.of(sells(Items.EMERALD, Items.GRANITE, 10, 15), sells(Items.EMERALD, Items.DIORITE, 10, 15), sells(Items.EMERALD, Items.ANDESITE, 10, 15)),
                    List.of(sells(Items.EMERALD, Items.STONE, 15, 20)),
                    List.of(sells(Items.EMERALD, Items.OBSIDIAN, 1, 3))),
            List.of(List.of(sells(Items.EMERALD, Items.LAPIS_LAZULI, 3, 4)),
                    List.of(sells(Items.EMERALD, Items.REDSTONE, 3, 6), sells(Items.EMERALD, Items.QUARTZ, 3, 6)),
                    List.of(costs(Items.EMERALD, 2, 3, Items.DIAMOND))));
    private static final EntityDataAccessor<Boolean> SAVED = SynchedEntityData.defineId(LostMiner.class, EntityDataSerializers.BOOLEAN);
    private int career;

    public LostMiner(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SAVED, false);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_PICKAXE));
        this.career = this.random.nextInt(TRADES.size());
        return super.finalizeSpawn(level, difficulty, reason, spawnData);
    }

    public boolean isSaved() {
        return this.entityData.get(SAVED);
    }

    /** O medo passa acima de y 50, com o céu à vista. */
    public boolean isSafe() {
        return this.getY() > 50.0 && this.level().canSeeSky(BlockPos.containing(this.getX(), this.getEyeY(), this.getZ()));
    }

    public void setCareer(int career) {
        this.career = Math.floorMod(career, TRADES.size());
    }

    @Override
    protected List<Trade> tradesFor(int level) {
        List<List<Trade>> career = TRADES.get(this.career);
        return level > career.size() ? List.of() : career.get(level - 1);
    }

    @Override
    protected boolean opensShop() {
        return this.isSaved();
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (this.isSaved() || hand != InteractionHand.MAIN_HAND || !player.getMainHandItem().isEmpty() || !this.isSafe()) return super.mobInteract(player, hand);
        if (this.level() instanceof ServerLevel level) {
            this.entityData.set(SAVED, true);
            this.setPersistenceRequired();
            this.puff(ParticleTypes.HAPPY_VILLAGER, 8);
            this.spawnAtLocation(level, new ItemStack(Items.EMERALD, 2 + this.random.nextInt(2)));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.isSaved() || this.isNoAi() || this.tickCount % 5 != 0) return;
        if (this.level().isClientSide()) {
            this.level().addParticle(this.isSafe() ? ParticleTypes.HAPPY_VILLAGER : ParticleTypes.SPLASH, this.getX(), this.getY() + 1.8 + this.random.nextDouble() / 3.0, this.getZ(), 0.0, 0.0, 0.0);
            return;
        }
        Player guide = this.level().getNearestPlayer(this, 8.0);
        if (guide == null) return;
        if (this.distanceToSqr(guide) > 4.0) this.getNavigation().moveTo(guide, 0.65);
        else this.getNavigation().stop();
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return !this.isSaved();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Saved", this.isSaved());
        output.putInt("Career", this.career);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.entityData.set(SAVED, input.getBooleanOr("Saved", false));
        this.setCareer(input.getIntOr("Career", 0));
    }

    @Override
    public void look(PrimLook look, float partialTick) {
        super.look(look, partialTick);
        look.saved = this.isSaved();
        look.item(this.isSaved() ? "back" : "rightHand", this.getMainHandItem());
    }
}
