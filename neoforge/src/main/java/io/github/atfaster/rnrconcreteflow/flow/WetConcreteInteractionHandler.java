package io.github.atfaster.rnrconcreteflow.flow;

import io.github.atfaster.rnrconcreteflow.config.RnrConcreteFlowConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import net.minecraft.core.registries.BuiltInRegistries;

import java.util.function.IntPredicate;

public final class WetConcreteInteractionHandler {
    private static final ResourceLocation CONCRETE_FLUID_ID =
        ResourceLocation.parse("rnr:concrete");

    public static InteractionResult tryHandle(
        Level level,
        BlockPos pos,
        Player player,
        InteractionHand hand
    ) {
        if (!RnrConcreteFlowConfig.ENABLE_CONNECTED_CONCRETE_FLOW.get()
            || player.isShiftKeyDown()) {
            return null;
        }

        BlockState state = level.getBlockState(pos);
        boolean wet = ConcreteFlowManager.isWetRoad(state);
        if (!wet && !isReservedFoundation(level, pos, state)) {
            return null;
        }

        Fluid concrete = BuiltInRegistries.FLUID.getOptional(CONCRETE_FLUID_ID).orElse(null);
        if (concrete == null) {
            return null;
        }

        ItemStack heldStack = player.getItemInHand(hand);
        IFluidHandlerItem handler = heldStack.getCapability(Capabilities.FluidHandler.ITEM);
        if (handler == null) {
            return null;
        }

        int availableConcrete = availableConcrete(handler, concrete);
        if (availableConcrete == 0) {
            return null;
        }

        int requestedBlocks = ConcretePouringRules.availableBlocks(availableConcrete);
        if (!wet || requestedBlocks == 0 || !(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        boolean wholeBucket = heldStack.is(concrete.getBucket());
        IntPredicate payment = acceptedBlocks -> drainConcrete(player, hand, handler, concrete,
            wholeBucket ? FluidType.BUCKET_VOLUME : ConcretePouringRules.concreteForBlocks(acceptedBlocks));
        ConcreteFlowManager.addCapacity(serverLevel, pos, requestedBlocks, payment);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static boolean isReservedFoundation(Level level, BlockPos pos, BlockState state) {
        return level instanceof ServerLevel server && ConcreteFlowManager.isSpreadableRoad(state)
            && ConcreteFlowManager.hasReservation(server, pos);
    }

    private static int availableConcrete(IFluidHandlerItem handler, Fluid concrete) {
        long total = 0;
        for (int tank = 0; tank < handler.getTanks(); tank++) {
            FluidStack contents = handler.getFluidInTank(tank);
            if (!contents.isEmpty() && contents.getFluid().isSame(concrete)) {
                total += contents.getAmount();
                if (total >= Integer.MAX_VALUE) {
                    return Integer.MAX_VALUE;
                }
            }
        }
        return (int) total;
    }

    private static boolean drainConcrete(
        Player player,
        InteractionHand hand,
        IFluidHandlerItem handler,
        Fluid concrete,
        int requiredAmount
    ) {
        if (player.getAbilities().instabuild) {
            return true;
        }

        FluidStack request = new FluidStack(concrete, requiredAmount);
        FluidStack simulated = handler.drain(request, IFluidHandler.FluidAction.SIMULATE);
        if (simulated.getAmount() != requiredAmount || !simulated.getFluid().isSame(concrete)) {
            return false;
        }

        FluidStack drained = handler.drain(request, IFluidHandler.FluidAction.EXECUTE);
        if (drained.getAmount() != requiredAmount || !drained.getFluid().isSame(concrete)) {
            return false;
        }

        player.setItemInHand(hand, handler.getContainer());
        return true;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        InteractionResult result = tryHandle(
            event.getLevel(),
            event.getPos(),
            event.getEntity(),
            event.getHand()
        );
        if (result != null) {
            event.setCanceled(true);
            event.setCancellationResult(result);
        }
    }

    public WetConcreteInteractionHandler() {
    }
}
