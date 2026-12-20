package net.mysticalcreatures.block;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.entity.Creature;

/**
 * A estátua de gnomo do Gnyfty Gnomes: aparece na primeira plantação de cada peça de aldeia (GnomeFarmProcessor).
 * Clicar acorda o gnomo do tipo, domado por quem clicou (ou o mesmo que dormiu nela, com dono e tudo); o gnomo
 * agachado e clicado pelo dono vira estátua de novo. Parada, cada uma ajuda em volta (GnomeStatueBlockEntity).
 */
public class GnomeStatueBlock extends BaseEntityBlock {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    private static final VoxelShape SHAPE = Block.box(3.0, 0.0, 3.0, 13.0, 14.0, 13.0);

    /** O id da criatura que dorme nesta estátua (warrior_gnome, archer_gnome ou healing_gnome). */
    public final String gnome;

    public GnomeStatueBlock(String gnome, BlockBehaviour.Properties properties) {
        super(properties);
        this.gnome = gnome;
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    /** Olha para quem a pôs. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GnomeStatueBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlocks.GNOME_STATUE,
                (tickLevel, pos, tickState, statue) -> statue.serverTick((ServerLevel) tickLevel, pos, tickState));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server) wake(server, pos, state, player);
        return InteractionResult.SUCCESS;
    }

    /** Acorda o gnomo: o guardado na estátua (vida, dono, nome...) ou um novo, domado por quem clicou. */
    public @Nullable Creature wake(ServerLevel level, BlockPos pos, BlockState state, Player player) {
        if (!(Kind.byId(this.gnome).type().create(level, EntitySpawnReason.TRIGGERED) instanceof Creature gnome)) return null;
        CompoundTag stored = level.getBlockEntity(pos) instanceof GnomeStatueBlockEntity statue ? statue.storedData() : new CompoundTag();
        if (!stored.isEmpty()) {
            gnome.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), stored));
        } else {
            gnome.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.TRIGGERED, null);
        }
        if (!gnome.isTame()) gnome.tame(player);
        float yaw = state.getValue(FACING).toYRot();
        gnome.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0.0F);
        gnome.setYHeadRot(yaw);
        gnome.setYBodyRot(yaw);
        level.removeBlock(pos, false);
        level.addFreshEntity(gnome);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 1, 0.0, 0.0, 0.0, 0.0);
        return gnome;
    }

    /**
     * O gnomo vira estátua onde está, virado para onde olhava, guardando tudo dele; só se o bloco ali puder ser
     * trocado (ar, mato, neve fina...).
     */
    public static boolean sleep(Creature gnome) {
        if (!(gnome.level() instanceof ServerLevel level) || !(ModBlocks.GNOME_STATUES.get(gnome.kind().id) instanceof GnomeStatueBlock block)) return false;
        BlockPos pos = gnome.blockPosition();
        if (!level.getBlockState(pos).canBeReplaced()) return false;
        level.setBlockAndUpdate(pos, block.defaultBlockState().setValue(FACING, gnome.getDirection()));
        if (level.getBlockEntity(pos) instanceof GnomeStatueBlockEntity statue) {
            TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
            gnome.saveWithoutId(output);
            statue.setStoredData(output.buildResult());
        }
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, gnome.getX(), gnome.getY() + gnome.getBbHeight() * 0.5, gnome.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
        gnome.discard();
        return true;
    }
}
