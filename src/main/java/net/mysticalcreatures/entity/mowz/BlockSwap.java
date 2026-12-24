package net.mysticalcreatures.entity.mowz;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Blocos trocados por um tempo (a água que o sopro congela): guarda o que havia e devolve quando o tempo acaba, mesmo se o mundo fechar no meio. */
public class BlockSwap extends Entity {
    private record Swap(BlockPos pos, BlockState before, BlockState now) {
        static final Codec<Swap> CODEC = RecordCodecBuilder.create(in -> in.group(BlockPos.CODEC.fieldOf("pos").forGetter(Swap::pos),
                BlockState.CODEC.fieldOf("before").forGetter(Swap::before), BlockState.CODEC.fieldOf("now").forGetter(Swap::now)).apply(in, Swap::new));
    }

    private final List<Swap> swaps = new ArrayList<>();
    private int left;

    public BlockSwap(EntityType<? extends BlockSwap> type, Level level) {
        super(type, level);
    }

    /** Troca estes blocos por tantos ticks. */
    public static void swap(ServerLevel level, List<BlockPos> blocks, BlockState now, int ticks) {
        if (blocks.isEmpty()) return;
        BlockSwap swap = new BlockSwap(MowzEntities.BLOCK_SWAP, level);
        swap.left = ticks;
        for (BlockPos pos : blocks) {
            swap.swaps.add(new Swap(pos.immutable(), level.getBlockState(pos), now));
            level.setBlock(pos, now, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        swap.setPos(net.minecraft.world.phys.Vec3.atCenterOf(blocks.getFirst()));
        level.addFreshEntity(swap);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level) || --this.left > 0) return;
        // quem quebrou ou trocou o bloco no meio do caminho fica com o que fez
        // e o bloco espera sair de cima dele o jogador que estiver no vão
        this.swaps.removeIf(swap -> {
            if (!level.getEntitiesOfClass(net.minecraft.world.entity.player.Player.class, new net.minecraft.world.phys.AABB(swap.pos)).isEmpty()) return false;
            if (level.getBlockState(swap.pos).is(swap.now.getBlock())) level.setBlock(swap.pos, swap.before, Block.UPDATE_ALL);
            return true;
        });
        if (this.swaps.isEmpty()) this.discard();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.left = input.getIntOr("left", 0);
        this.swaps.clear();
        input.read("swaps", Swap.CODEC.listOf()).ifPresent(this.swaps::addAll);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putInt("left", this.left);
        output.store("swaps", Swap.CODEC.listOf(), this.swaps);
    }
}
