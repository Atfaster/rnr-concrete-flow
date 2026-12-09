package io.github.atfaster.rnrconcreteflow.mixin;

import io.github.atfaster.rnrconcreteflow.RnrConcreteFlow;
import io.github.atfaster.rnrconcreteflow.config.RnrConcreteFlowConfig;
import net.dries007.tfc.common.recipes.InstantBarrelRecipe;
import net.dries007.tfc.common.recipes.input.BarrelInventory;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = InstantBarrelRecipe.class, remap = false)
public abstract class InstantBarrelRecipeMixin {
    private static final ResourceLocation CONCRETE_RECIPE = ResourceLocation.parse("rnr:barrel/concrete_from_powder");

    @Inject(method = "moreItemsThanFluid", at = @At("HEAD"), cancellable = true)
    private void rnrConcreteFlow$allowExcessWater(BarrelInventory inventory, CallbackInfoReturnable<Boolean> callback) {
        if (RnrConcreteFlowConfig.ENABLE_PARTIAL_CONCRETE_MIXING.get()
            && RnrConcreteFlow.INSTANT_BARRELS.get(CONCRETE_RECIPE) == (Object) this) {
            callback.setReturnValue(true);
        }
    }
}
