package io.github.atfaster.rnrconcreteflow.gametest;

import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

final class SneakBucketCheck {
    static void run(GameTestHelper test, ServerPlayer player, String bucketId, String fluidId,
                    boolean protectRoad) {
        var level = test.getLevel();
        BlockPos road = new BlockPos(2, 2, 2);
        var wet = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("rnr:wet_concrete_road"));
        var base = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("rnr:base_course"));
        var bucket = BuiltInRegistries.ITEM.get(ResourceLocation.parse(bucketId));
        var fluid = BuiltInRegistries.FLUID.get(ResourceLocation.parse(fluidId));
        test.setBlock(road, wet);
        test.setBlock(road.east(), base);
        // Contain any source above the road and leave a clear ray through the template roof.
        for (Direction side : Direction.Plane.HORIZONTAL) {
            test.setBlock(road.above().relative(side), Blocks.STONE);
        }
        for (int y = 1; y <= 4; y++) {
            test.setBlock(road.above(y), Blocks.AIR);
        }
        BlockPos pos = test.absolutePos(road);
        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(bucket));
        player.setPos(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);
        player.setXRot(90);
        HitResult aim = player.pick(4.5, 1.0F, false);
        test.assertTrue(aim instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
            && hit.getBlockPos().equals(pos) && hit.getDirection() == Direction.UP, "Expected the top of the wet road");
        test.assertTrue(player.isShiftKeyDown() && !player.getAbilities().instabuild, "Expected a sneaking survival player");
        var hand = InteractionHand.MAIN_HAND;
        var blockUse = player.gameMode.useItemOn(player, level, player.getMainHandItem(), hand, (BlockHitResult) aim);
        if (!blockUse.consumesAction() && blockUse != InteractionResult.FAIL) {
            player.gameMode.useItem(player, level, player.getMainHandItem(), hand);
        }
        var above = level.getBlockState(pos.above());
        var source = above.getFluidState();
        String observed = bucketId + " blockUse=" + blockUse + " hand=" + player.getMainHandItem()
            + " road=" + level.getBlockState(pos) + " above=" + above + " source=" + source.isSource();
        LogUtils.getLogger().info("Sneak bucket result: {}", observed);
        test.assertBlockPresent(wet, road);
        test.assertTrue(player.getMainHandItem().is(protectRoad ? bucket : Items.BUCKET), observed);
        test.assertTrue(protectRoad ? above.isAir() : source.isSource() && source.getType() == fluid, observed);
        test.runAfterDelay(40, () -> {
            test.assertBlockPresent(wet, road);
            test.assertBlockPresent(base, road.east());
            test.succeed();
        });
    }
}
