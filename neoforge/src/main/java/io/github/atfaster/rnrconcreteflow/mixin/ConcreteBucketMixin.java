package io.github.atfaster.rnrconcreteflow.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.therighthon.rnr.RNRHelpers;
import io.github.atfaster.rnrconcreteflow.config.RnrConcreteFlowConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = RNRHelpers.class, remap = false)
public abstract class ConcreteBucketMixin {
    private static final ResourceLocation CONCRETE = ResourceLocation.parse("rnr:concrete");

    // RNR applies the recipe and drains the capability, but discards its replacement container.
    @WrapOperation(method = "blockModRecipeCompatible", at = @At(value = "INVOKE",
        target = "Lnet/neoforged/neoforge/fluids/capability/IFluidHandlerItem;drain(ILnet/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction;)Lnet/neoforged/neoforge/fluids/FluidStack;",
        ordinal = 1))
    private static FluidStack rnrConcreteFlow$returnBucket(IFluidHandlerItem handler, int amount,
        IFluidHandler.FluidAction action, Operation<FluidStack> original, BlockState state, Level level,
        BlockPos pos, Player player, InteractionHand hand) {
        FluidStack drained = original.call(handler, amount, action);
        if (!level.isClientSide && action.execute() && !drained.isEmpty()
            && RnrConcreteFlowConfig.ENABLE_CONNECTED_CONCRETE_FLOW.get()
            && CONCRETE.equals(BuiltInRegistries.FLUID.getKey(drained.getFluid()))
            && player.getItemInHand(hand).is(drained.getFluid().getBucket())) {
            player.setItemInHand(hand, handler.getContainer());
        }
        return drained;
    }
}
