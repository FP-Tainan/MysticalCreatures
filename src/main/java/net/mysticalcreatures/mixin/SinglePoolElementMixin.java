package net.mysticalcreatures.mixin;

import com.mojang.datafixers.util.Either;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.mysticalcreatures.world.GnomeFarmProcessor;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Toda peça das aldeias do jogo passa pelo GnomeFarmProcessor, que põe a estátua de gnomo na plantação. */
@Mixin(SinglePoolElement.class)
abstract class SinglePoolElementMixin {
    @Shadow
    @Final
    protected Either<Identifier, StructureTemplate> template;

    @Inject(method = "getSettings", at = @At("RETURN"))
    private void mysticalcreatures$gnomeStatues(Rotation rotation, BoundingBox chunkBB, LiquidSettings liquidSettings, boolean keepJigsaws,
                                               CallbackInfoReturnable<StructurePlaceSettings> cir) {
        this.template.left().filter(GnomeFarmProcessor::appliesTo).ifPresent(id -> cir.getReturnValue().addProcessor(GnomeFarmProcessor.INSTANCE));
    }
}
