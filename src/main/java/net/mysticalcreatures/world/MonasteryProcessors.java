package net.mysticalcreatures.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.LevelWriter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.loot.LootTable;
import net.mysticalcreatures.MysticalCreatures;

/** O acabamento do mosteiro: pedra misturada, alicerce até a rocha, a saia de madeira dos muros, raízes e saque. */
final class MonasteryProcessors {
    private MonasteryProcessors() {}

    static void register() {
        register("block_swap", Swap.CODEC);
        register("footing", Footing.CODEC);
        register("eaves", Eaves.CODEC);
        register("roots", Roots.CODEC);
        register("chest_loot", Loot.CODEC);
    }

    private static void register(String id, MapCodec<? extends StructureProcessor> codec) {
        Registry.register(BuiltInRegistries.STRUCTURE_PROCESSOR, MysticalCreatures.id(id), codec);
    }

    private static StructureTemplate.StructureBlockInfo with(StructureTemplate.StructureBlockInfo info, BlockState state) {
        return new StructureTemplate.StructureBlockInfo(info.pos(), state, info.nbt());
    }

    /** Põe um bloco fora do molde, sem acordar os vizinhos. */
    private static void put(LevelReader level, BlockPos pos, BlockState state) {
        if (level instanceof LevelWriter writer) writer.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    /** Troca um bloco por um dos da lista, com o peso de cada um, e guarda a posição dele (degrau, meia laje, água). */
    private record Swap(Block block, List<Choice> choices) implements StructureProcessor {
        private record Choice(Block block, int weight) {
            static final Codec<Choice> CODEC = RecordCodecBuilder.create(i -> i.group(
                    BuiltInRegistries.BLOCK.byNameCodec().fieldOf("block").forGetter(Choice::block), Codec.INT.optionalFieldOf("weight", 1).forGetter(Choice::weight)).apply(i, Choice::new));
        }

        static final MapCodec<Swap> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                BuiltInRegistries.BLOCK.byNameCodec().fieldOf("replace").forGetter(Swap::block), Choice.CODEC.listOf(1, 16).fieldOf("with").forGetter(Swap::choices)).apply(i, Swap::new));

        @Override
        public StructureTemplate.StructureBlockInfo processBlock(LevelReader level, BlockPos target, BlockPos reference, BlockPos local, StructureTemplate.StructureBlockInfo info, StructurePlaceSettings settings) {
            if (!info.state().is(this.block)) return info;
            int pick = settings.getRandom(info.pos()).nextInt(this.choices.stream().mapToInt(Choice::weight).sum());
            for (Choice choice : this.choices) if ((pick -= choice.weight) < 0) return with(info, choice.block.withPropertiesOf(info.state()));
            return info;
        }

        @Override
        public MapCodec<Swap> codec() {
            return CODEC;
        }
    }

    /** O alicerce: a ardósia de baixo das peças desce até achar chão firme. */
    private enum Footing implements StructureProcessor {
        INSTANCE;

        static final MapCodec<Footing> CODEC = MapCodec.unit(INSTANCE);

        @Override
        public StructureTemplate.StructureBlockInfo processBlock(LevelReader level, BlockPos target, BlockPos reference, BlockPos local, StructureTemplate.StructureBlockInfo info, StructurePlaceSettings settings) {
            if (!info.state().is(Blocks.COBBLED_DEEPSLATE)) return info;
            RandomSource random = settings.getRandom(info.pos());
            BlockState own = stone(random);
            BlockPos.MutableBlockPos pos = info.pos().mutable().move(Direction.DOWN);
            while (pos.getY() > level.getMinY() && !level.getBlockState(pos).isSolid()) {
                put(level, pos, stone(random));
                pos.move(Direction.DOWN);
            }
            return with(info, own);
        }

        private static BlockState stone(RandomSource random) {
            return (random.nextFloat() > 0.7F ? Blocks.POLISHED_DEEPSLATE : Blocks.COBBLED_DEEPSLATE).defaultBlockState();
        }

        @Override
        public MapCodec<Footing> codec() {
            return CODEC;
        }
    }

    /** O beiral: cada degrau de púrpura do molde vira terracota com um telhadinho de carvalho escuro na frente. */
    private enum Eaves implements StructureProcessor {
        INSTANCE;

        static final MapCodec<Eaves> CODEC = MapCodec.unit(INSTANCE);

        /** De cima para baixo, da esquerda para a direita; o pedaço nulo fica como está. */
        private static BlockState[][] pieces() {
            BlockState low = Blocks.DARK_OAK_TRAPDOOR.defaultBlockState(), high = low.setValue(TrapDoorBlock.HALF, Half.TOP);
            BlockState slab = Blocks.DARK_OAK_SLAB.defaultBlockState(), top = slab.setValue(SlabBlock.TYPE, SlabType.TOP);
            BlockState wood = Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.HALF, Half.TOP), stone = Blocks.COBBLED_DEEPSLATE_STAIRS.defaultBlockState();
            BlockState wall = Blocks.DEEPSLATE_BRICK_WALL.defaultBlockState(), button = Blocks.DARK_OAK_BUTTON.defaultBlockState();
            return new BlockState[][] {
                    {low, slab, low, slab, low, slab, low},
                    {wood, high, top, high, top, high, wood},
                    {wall, button, null, null, null, button, wall},
                    {wall, stone, stone, stone, stone, stone, wall}};
        }

        @Override
        public StructureTemplate.StructureBlockInfo processBlock(LevelReader level, BlockPos target, BlockPos reference, BlockPos local, StructureTemplate.StructureBlockInfo info, StructurePlaceSettings settings) {
            if (!info.state().is(Blocks.PURPUR_STAIRS)) return info;
            Direction out = settings.getRotation().rotate(info.state().getValue(StairBlock.FACING).getOpposite());
            RandomSource random = settings.getRandom(info.pos());
            BlockState[][] pieces = pieces();
            for (int x = 0; x < 7; x++) for (int y = 0; y < 4; y++) {
                BlockState state = pieces[y][x];
                if (state == null) continue;
                BlockPos pos = info.pos().relative(out).relative(out.getClockWise(), x - 3).above(1 - y);
                if (state.is(Blocks.COBBLED_DEEPSLATE_STAIRS) && random.nextFloat() > 0.7F) state = Blocks.POLISHED_DEEPSLATE_STAIRS.defaultBlockState();
                BlockState below = level.getBlockState(pos.below());
                if (level.getBlockState(pos).isSolid() || below.is(Blocks.DARK_OAK_PLANKS) || below.is(Blocks.STRIPPED_BIRCH_LOG) || below.is(Blocks.BIRCH_PLANKS)) continue;
                if (state.hasProperty(StairBlock.FACING)) state = state.setValue(StairBlock.FACING, state.getBlock() instanceof StairBlock ? out.getOpposite() : out);
                put(level, pos, state);
            }
            return with(info, Blocks.DYED_TERRACOTTA.pick(net.minecraft.world.item.DyeColor.RED).defaultBlockState());
        }

        @Override
        public MapCodec<Eaves> codec() {
            return CODEC;
        }
    }

    /** Raízes penduradas por baixo da madeira, aqui e ali. */
    private enum Roots implements StructureProcessor {
        INSTANCE;

        static final MapCodec<Roots> CODEC = MapCodec.unit(INSTANCE);

        @Override
        public StructureTemplate.StructureBlockInfo processBlock(LevelReader level, BlockPos target, BlockPos reference, BlockPos local, StructureTemplate.StructureBlockInfo info, StructurePlaceSettings settings) {
            if (settings.getRandom(info.pos()).nextFloat() >= 0.15F) return info;
            BlockState state = info.state();
            if (state.is(Blocks.DARK_OAK_PLANKS) || state.is(Blocks.DARK_OAK_SLAB) && state.getValue(SlabBlock.TYPE) != SlabType.TOP) {
                BlockPos below = info.pos().below();
                if (level.getBlockState(below).isAir()) put(level, below, Blocks.HANGING_ROOTS.defaultBlockState());
            } else if (state.is(Blocks.DARK_OAK_TRAPDOOR) && state.getValue(TrapDoorBlock.HALF) == Half.TOP && !state.getValue(TrapDoorBlock.OPEN)) {
                BlockPos above = info.pos().above();
                BlockState over = level.getBlockState(above);
                if (!over.isAir() && over.isFaceSturdy(level, above, Direction.DOWN) && !(over.getBlock() instanceof WallBlock)) return with(info, Blocks.HANGING_ROOTS.defaultBlockState());
            }
            return info;
        }

        @Override
        public MapCodec<Roots> codec() {
            return CODEC;
        }
    }

    /** O saque dos barris e baús que saem de um encaixe: o molde pede, mas o jogo perde o pedido na troca. */
    private record Loot(ResourceKey<LootTable> table) implements StructureProcessor {
        static final MapCodec<Loot> CODEC = ResourceKey.codec(Registries.LOOT_TABLE).fieldOf("loot_table").xmap(Loot::new, Loot::table);

        @Override
        public StructureTemplate.StructureBlockInfo processBlock(LevelReader level, BlockPos target, BlockPos reference, BlockPos local, StructureTemplate.StructureBlockInfo info, StructurePlaceSettings settings) {
            if (info.nbt() != null || !info.state().is(Blocks.BARREL) && !info.state().is(Blocks.CHEST)) return info;
            CompoundTag nbt = new CompoundTag();
            nbt.putString("LootTable", this.table.identifier().toString());
            return new StructureTemplate.StructureBlockInfo(info.pos(), info.state(), nbt);
        }

        @Override
        public MapCodec<Loot> codec() {
            return CODEC;
        }
    }
}
