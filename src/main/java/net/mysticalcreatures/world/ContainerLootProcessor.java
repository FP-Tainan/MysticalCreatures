package net.mysticalcreatures.world;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.MysticalCreatures;
import org.jspecify.annotations.Nullable;

/**
 * O {@code container_loot} do Goblins Tyranny: fornalha e defumador não aceitam tabela de saque no jogo, então o molde
 * grava a tabela em {@code GoblinsLootTable} e o processador sorteia na hora de pôr a peça. O combustível vai no espaço
 * dele e o resto no de cima; cada item sorteado toma o lugar do anterior do mesmo espaço, como no original.
 */
public final class ContainerLootProcessor implements StructureProcessor {
    public static final ContainerLootProcessor INSTANCE = new ContainerLootProcessor();
    public static final MapCodec<ContainerLootProcessor> CODEC = MapCodec.unit(INSTANCE);
    static final String KEY = "GoblinsLootTable";

    private ContainerLootProcessor() {}

    public static void register() {
        Registry.register(BuiltInRegistries.STRUCTURE_PROCESSOR, MysticalCreatures.id("container_loot"), CODEC);
    }

    @Override
    public StructureTemplate.@Nullable StructureBlockInfo processBlock(LevelReader level, BlockPos targetPosition, BlockPos referencePos, BlockPos templateRelativePos,
            StructureTemplate.StructureBlockInfo info, StructurePlaceSettings settings) {
        CompoundTag nbt = info.nbt();
        if (nbt == null || nbt.getString(KEY).isEmpty()) return info;
        CompoundTag copy = nbt.copy();
        String table = copy.getStringOr(KEY, "");
        copy.remove(KEY);
        if (level instanceof ServerLevelAccessor accessor) {
            ServerLevel server = accessor.getLevel();
            LootTable loot = server.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, Identifier.parse(table)));
            LootParams params = new LootParams.Builder(server).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(info.pos())).create(LootContextParamSets.CHEST);
            NonNullList<ItemStack> slots = NonNullList.withSize(3, ItemStack.EMPTY);
            for (ItemStack stack : loot.getRandomItems(params, settings.getRandom(info.pos()).nextLong())) {
                slots.set(stack.has(DataComponents.COOKING_FUEL) ? 1 : 0, stack);
            }
            TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, server.registryAccess());
            ContainerHelper.saveAllItems(output, slots);
            copy.merge(output.buildResult());
        }
        return new StructureTemplate.StructureBlockInfo(info.pos(), info.state(), copy);
    }

    @Override
    public MapCodec<? extends StructureProcessor> codec() {
        return CODEC;
    }
}
