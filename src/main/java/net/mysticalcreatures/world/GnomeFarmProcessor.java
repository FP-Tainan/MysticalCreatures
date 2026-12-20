package net.mysticalcreatures.world;

import java.util.ArrayList;
import java.util.List;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.block.ModBlocks;

/**
 * Põe uma estátua de gnomo (tipo sorteado, 1/3 cada) no lugar da primeira plantação de cada peça das aldeias do
 * jogo, como o Gnyfty Gnomes. A peça é olhada inteira (e não só o chunk da vez), e o sorteio sai da semente do mundo
 * e da posição da peça: assim todo chunk da peça escolhe a mesma plantação e o mesmo gnomo. O original decidia no
 * primeiro chunk e perdia a estátua quando a plantação caía em outro.
 */
public final class GnomeFarmProcessor implements StructureProcessor {
    public static final GnomeFarmProcessor INSTANCE = new GnomeFarmProcessor();
    public static final MapCodec<GnomeFarmProcessor> CODEC = MapCodec.unit(INSTANCE);

    private GnomeFarmProcessor() {}

    public static void register() {
        Registry.register(BuiltInRegistries.STRUCTURE_PROCESSOR, MysticalCreatures.id("gnome_farm"), CODEC);
    }

    /** As peças que ganham estátua: as das aldeias do jogo (as de outros mods ficam como estão, como no original). */
    public static boolean appliesTo(Identifier template) {
        return template.getNamespace().equals("minecraft") && template.getPath().startsWith("village/");
    }

    @Override
    public MapCodec<GnomeFarmProcessor> codec() {
        return CODEC;
    }

    @Override
    public boolean evaluatesEntirePieceState() {
        return true;
    }

    @Override
    public List<StructureTemplate.StructureBlockInfo> finalizeProcessing(ServerLevelAccessor level, BlockPos position, BlockPos referencePos,
                                                                         List<StructureTemplate.StructureBlockInfo> original,
                                                                         List<StructureTemplate.StructureBlockInfo> processed, StructurePlaceSettings settings) {
        for (int i = 0; i < processed.size(); i++) {
            StructureTemplate.StructureBlockInfo crop = processed.get(i);
            if (!(crop.state().getBlock() instanceof CropBlock)) continue;
            RandomSource random = RandomSource.create(level.getLevel().getSeed() ^ position.asLong());
            List<Block> statues = new ArrayList<>(ModBlocks.GNOME_STATUES.values());
            Block statue = statues.get(random.nextInt(statues.size()));
            List<StructureTemplate.StructureBlockInfo> result = new ArrayList<>(processed);
            result.set(i, new StructureTemplate.StructureBlockInfo(crop.pos(), statue.defaultBlockState(), null));
            return result;
        }
        return processed;
    }
}
