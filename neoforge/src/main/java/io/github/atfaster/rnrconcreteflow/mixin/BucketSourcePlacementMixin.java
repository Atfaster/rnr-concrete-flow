package io.github.atfaster.rnrconcreteflow.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.atfaster.rnrconcreteflow.config.RnrConcreteFlowConfig;
import io.github.atfaster.rnrconcreteflow.flow.ConcreteFlowManager;
import io.github.atfaster.rnrconcreteflow.flow.WetConcreteInteractionHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = BucketItem.class, remap = false)
public abstract class BucketSourcePlacementMixin {
    private static final ResourceLocation CONCRETE_BUCKET = ResourceLocation.parse("rnr:bucket/concrete");

    // An unmodified client can follow its block click with a separate use of the bucket.
    // Reuse the bucket's own hit result: the clicked road and the placement position can differ.
    @WrapOperation(method = "use", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/BucketItem;emptyContents(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/BlockHitResult;Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean rnrConcreteFlow$protectPaidRoad(BucketItem bucket, Player player, Level level,
        BlockPos placement, BlockHitResult hit, ItemStack stack, Operation<Boolean> original) {
        if (level instanceof ServerLevel server && player instanceof ServerPlayer builder
            && CONCRETE_BUCKET.equals(BuiltInRegistries.ITEM.getKey(bucket))
            && RnrConcreteFlowConfig.ENABLE_CONNECTED_CONCRETE_FLOW.get()) {
            BlockPos clicked = hit.getBlockPos();
            BlockState state = server.getBlockState(clicked);
            if (ConcreteFlowManager.isWetRoad(state)
                || WetConcreteInteractionHandler.isReservedFoundation(server, clicked, state)) {
                // Correct local fluid and hand predictions for clients without this addon.
                if (server.hasChunkAt(placement)) {
                    builder.connection.send(new ClientboundBlockUpdatePacket(server, placement));
                }
                builder.inventoryMenu.sendAllDataToRemote();
                return false;
            }
        }
        return original.call(bucket, player, level, placement, hit, stack);
    }
}
