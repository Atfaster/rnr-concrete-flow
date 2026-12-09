package io.github.atfaster.rnrconcreteflow.flow;

import io.github.atfaster.rnrconcreteflow.config.RnrConcreteFlowConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.event.entity.player.FillBucketEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.IFluidHandlerItem;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.function.IntPredicate;

public final class WetConcreteInteractionHandler {
    private static final ResourceLocation CONCRETE_FLUID_ID =
        new ResourceLocation("rnr", "concrete");
    private static final ResourceLocation CONCRETE_BUCKET_ID =
        new ResourceLocation("rnr", "bucket/concrete");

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

        boolean wetRoad = ConcreteFlowManager.isWetRoad(level.getBlockState(pos));
        boolean foundation = ConcreteFlowManager.isSpreadableRoad(level.getBlockState(pos));
        if (!wetRoad && !foundation) {
            return null;
        }

        Fluid concrete = ForgeRegistries.FLUIDS.getValue(CONCRETE_FLUID_ID);
        if (concrete == null) {
            return null;
        }

        ItemStack heldStack = player.getItemInHand(hand);
        IFluidHandlerItem handler = heldStack
            .getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM)
            .resolve()
            .orElse(null);
        if (handler == null) {
            return null;
        }

        int availableConcrete = availableConcrete(handler, concrete);
        if (availableConcrete == 0) {
            return null;
        }

        int requestedBlocks = ConcretePouringRules.availableBlocks(availableConcrete);
        if (requestedBlocks == 0 || !(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        boolean wholeBucket = heldStack.is(concrete.getBucket());
        IntPredicate payment = acceptedBlocks -> drainConcrete(player, hand, handler, concrete,
            wholeBucket ? FluidType.BUCKET_VOLUME : ConcretePouringRules.concreteForBlocks(acceptedBlocks));
        if (wetRoad) {
            ConcreteFlowManager.addCapacity(serverLevel, pos, requestedBlocks, payment);
        } else {
            ConcreteFlowManager.startFromFoundation(serverLevel, pos, requestedBlocks, payment);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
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

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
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

    // Forge fires this event with the bucket's own ray before placing a source.
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onBucketUse(FillBucketEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)
            || !(event.getEntity() instanceof ServerPlayer player)
            || player.isShiftKeyDown() || !RnrConcreteFlowConfig.ENABLE_CONNECTED_CONCRETE_FLOW.get()
            || !CONCRETE_BUCKET_ID.equals(ForgeRegistries.ITEMS.getKey(event.getEmptyBucket().getItem()))
            || !(event.getTarget() instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            return;
        }
        BlockPos clicked = hit.getBlockPos();
        if (!level.hasChunkAt(clicked)) {
            return;
        }
        var state = level.getBlockState(clicked);
        if (ConcreteFlowManager.isWetRoad(state)
            || (ConcreteFlowManager.isSpreadableRoad(state) && ConcreteFlowManager.hasReservation(level, clicked))) {
            event.setCanceled(true);
            // Clients without the addon may already have predicted a source and an empty hand.
            BlockPos placement = clicked.relative(hit.getDirection());
            if (level.hasChunkAt(placement)) {
                player.connection.send(new ClientboundBlockUpdatePacket(level, placement));
            }
            player.inventoryMenu.sendAllDataToRemote();
        }
    }

    public WetConcreteInteractionHandler() {
    }
}
