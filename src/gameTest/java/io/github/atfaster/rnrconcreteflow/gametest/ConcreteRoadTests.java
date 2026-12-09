package io.github.atfaster.rnrconcreteflow.gametest;

import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import io.github.atfaster.rnrconcreteflow.flow.ConcreteFlowManager;
import io.github.atfaster.rnrconcreteflow.config.RnrConcreteFlowConfig;
import net.dries007.tfc.common.blockentities.BarrelBlockEntity;
import net.dries007.tfc.common.recipes.LandslideRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.UUID;
import java.util.function.ToIntFunction;

@GameTestHolder("rnr_concrete_flow")
@PrefixGameTestTemplate(false)
public class ConcreteRoadTests {
    // Relative y=0 is the structure block. The template's stone floor starts at y=1.
    private static final BlockPos START = new BlockPos(1, 2, 2);

    @GameTest(template = "road", timeoutTicks = 300)
    public static void bucketFillsFirst25Of30(GameTestHelper test) {
        layRoad(test, 30);
        FakePlayer player = playerWith(test, item("rnr:bucket/concrete"));
        test.assertTrue(fluidAmount(player.getMainHandItem()) == 1000, "Expected a full RNR bucket");
        click(test, player, START);
        test.assertTrue(fluidAmount(player.getMainHandItem()) == 0, "Bucket still contains fluid after pouring");
        test.runAfterDelay(260, () -> {
            assertRoad(test, 25, 30);
            test.succeed();
        });
    }

    @GameTest(template = "road", timeoutTicks = 220)
    public static void bucketStartsShortRoad(GameTestHelper test) {
        layRoad(test, 17);
        FakePlayer player = playerWith(test, item("rnr:bucket/concrete"));
        click(test, player, START);
        test.assertTrue(player.getMainHandItem().is(Items.BUCKET),
            "A short first pour should return an empty bucket");
        test.runAfterDelay(190, () -> {
            assertRoad(test, 17, 17);
            test.succeed();
        });
    }

    @GameTest(template = "road", timeoutTicks = 220)
    public static void bucketRefillsShortRoadOnce(GameTestHelper test) {
        layRoad(test, 18);
        test.setBlock(START, block("rnr:wet_concrete_road"));
        FakePlayer player = playerWith(test, item("rnr:bucket/concrete"));
        click(test, player, START);
        test.assertTrue(player.getMainHandItem().is(Items.BUCKET), "Expected an empty bucket for 17 reservations");
        FakePlayer second = playerWith(test, item("rnr:bucket/concrete"));
        click(test, second, START);
        test.assertTrue(fluidAmount(second.getMainHandItem()) == 1000, "Reserved foundations charged twice");
        click(test, second, START.east());
        test.assertTrue(fluidAmount(second.getMainHandItem()) == 1000, "Clicking a reserved foundation consumed the bucket");
        test.runAfterDelay(190, () -> {
            assertRoad(test, 18, 18);
            click(test, second, START);
            test.assertTrue(fluidAmount(second.getMainHandItem()) == 1000, "A finished strip consumed the bucket");
            test.assertBlockPresent(Blocks.AIR, START.above());
            test.succeed();
        });
    }

    @GameTest(template = "road", timeoutTicks = 220)
    public static void secondBucketOnActiveWetRoad(GameTestHelper test) {
        checkSecondBucket(test, START);
    }

    @GameTest(template = "road", timeoutTicks = 220)
    public static void secondBucketOnReservedFoundation(GameTestHelper test) {
        checkSecondBucket(test, START.east());
    }

    @GameTest(template = "road", timeoutTicks = 220)
    public static void sneakingSecondBucketOnReservedFoundation(GameTestHelper test) {
        startPaidRoad(test);
        BlockPos control = START.east(20);
        test.setBlock(control, block("rnr:base_course"));
        var ordinary = sneakOnFoundation(test, control, true);
        var reserved = sneakOnFoundation(test, START.east(), true);
        // Also exercise the bucket's independent placement path on a different paid foundation.
        var itemOnly = sneakOnFoundation(test, START.east(5), false);
        LogUtils.getLogger().info("Sneak on foundation: free={} reserved={} itemOnly={}", ordinary, reserved, itemOnly);
        test.assertTrue(ordinary.equals(reserved), "Different Shift outcomes on free and reserved foundations");
        test.assertTrue(itemOnly.emptyBucket() && itemOnly.source(), "Shift bucket placement was blocked: " + itemOnly);
        test.succeed();
    }

    private record SneakResult(String blockUse, String itemUse, boolean emptyBucket, boolean source,
                               String target, String adjacent) {}

    private static SneakResult sneakOnFoundation(GameTestHelper test, BlockPos target, boolean sendBlockUse) {
        FakePlayer player = playerWith(test, item("rnr:bucket/concrete"));
        player.setShiftKeyDown(true);
        var aim = aimBucket(test, target, player);
        var level = test.getLevel();
        var hand = InteractionHand.MAIN_HAND;
        var blockUse = sendBlockUse ? player.gameMode.useItemOn(player, level, player.getMainHandItem(), hand, aim)
            : InteractionResult.PASS;
        var itemUse = !blockUse.consumesAction() && blockUse != InteractionResult.FAIL
            ? player.gameMode.useItem(player, level, player.getMainHandItem(), hand) : null;
        var state = level.getBlockState(aim.getBlockPos());
        var adjacent = level.getBlockState(aim.getBlockPos().above());
        var fluid = adjacent.getFluidState();
        boolean source = fluid.isSource() && fluid.getType() == ForgeRegistries.FLUIDS.getValue(ResourceLocation.parse("rnr:concrete"));
        return new SneakResult(sendBlockUse ? blockUse.name() : "skipped", itemUse == null ? "skipped" : itemUse.name(),
            player.getMainHandItem().is(Items.BUCKET), source, state.getBlock().toString(), adjacent.getBlock().toString());
    }

    @GameTest(template = "road", timeoutTicks = 220)
    public static void secondBucketOnOrdinaryStone(GameTestHelper test) {
        BlockPos stone = START.east(19);
        test.setBlock(stone, Blocks.STONE);
        checkSecondBucket(test, stone);
    }

    private static FakePlayer startPaidRoad(GameTestHelper test) {
        layRoad(test, 18);
        Block wet = block("rnr:wet_concrete_road");
        test.setBlock(START, wet);
        FakePlayer first = playerWith(test, item("rnr:bucket/concrete"));
        click(test, first, START);
        test.assertTrue(first.getMainHandItem().is(Items.BUCKET), "Expected payment for 17 foundations");
        var level = test.getLevel();
        test.assertBlockPresent(block("rnr:base_course"), START.east());
        test.assertTrue(ConcreteFlowManager.hasReservation(level, test.absolutePos(START.east())),
            "Expected the first dry foundation to be reserved");
        return first;
    }

    private static BlockHitResult aimBucket(GameTestHelper test, BlockPos target, FakePlayer player) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            test.setBlock(target.above().relative(side), Blocks.STONE);
        }
        for (int y = 1; y <= 4; y++) {
            test.setBlock(target.above(y), Blocks.AIR);
        }
        BlockPos pos = test.absolutePos(target);
        player.setPos(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);
        player.setXRot(90);
        var aim = player.pick(4.5, 1.0F, false);
        test.assertTrue(!player.getAbilities().instabuild
            && aim instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
            && hit.getBlockPos().equals(pos) && hit.getDirection() == Direction.UP, "Expected use on the top face");
        return (BlockHitResult) aim;
    }

    private static void checkSecondBucket(GameTestHelper test, BlockPos target) {
        FakePlayer first = startPaidRoad(test);
        var level = test.getLevel();
        BlockPos pos = test.absolutePos(target);
        var before = level.getBlockState(pos);
        boolean expectSource = before.is(Blocks.STONE);
        FakePlayer second = playerWith(test, item("rnr:bucket/concrete"));
        var aim = aimBucket(test, target, second);
        var hand = InteractionHand.MAIN_HAND;
        var blockUse = second.gameMode.useItemOn(second, level, second.getMainHandItem(), hand, aim);
        test.assertTrue(fluidAmount(second.getMainHandItem()) == 1000 && level.getBlockState(pos.above()).isAir(),
            "Block use alone spent the second bucket or placed a block");
        // Replay the independent item-use action a client can send after its local block interaction.
        var itemUse = second.gameMode.useItem(second, level, second.getMainHandItem(), hand);
        var above = level.getBlockState(pos.above());
        var liquid = above.getFluidState();
        boolean source = liquid.isSource() && liquid.getType() == ForgeRegistries.FLUIDS.getValue(ResourceLocation.parse("rnr:concrete"));
        boolean correctBucket = expectSource ? second.getMainHandItem().is(Items.BUCKET)
            : fluidAmount(second.getMainHandItem()) == 1000;
        boolean correctPlacement = level.getBlockState(pos).equals(before) && (expectSource ? source : above.isAir());
        Block wet = block("rnr:wet_concrete_road");
        String observed = "target=" + before + " blockUse=" + blockUse + " itemUse=" + itemUse
            + " second=" + second.getMainHandItem() + " above=" + above + " source=" + source;
        test.runAfterDelay(190, () -> {
            int newWet = 0;
            for (int i = 1; i <= 17; i++) {
                if (level.getBlockState(test.absolutePos(START.east(i))).is(wet)) {
                    newWet++;
                }
            }
            LogUtils.getLogger().info("Second bucket: {} first={} newWet={}/17 finalAbove={}", observed,
                first.getMainHandItem(), newWet, level.getBlockState(pos.above()));
            assertRoad(test, 18, 18);
            test.assertTrue(correctBucket && correctPlacement, observed);
            test.succeed();
        });
    }

    @GameTest(template = "road")
    public static void barrelStartsShortRoadForExactCost(GameTestHelper test) {
        layRoad(test, 3);
        FakePlayer player = playerWith(test, barrel(test, 1000));
        click(test, player, START);
        test.assertTrue(fluidAmount(player.getMainHandItem()) == 880, "Three foundations should cost 120 mB");
        test.runAfterDelay(40, () -> {
            assertRoad(test, 3, 3);
            test.succeed();
        });
    }

    @GameTest(template = "road")
    public static void fillsNearestBranchesFirst(GameTestHelper test) {
        layRoad(test, 5);
        for (Direction side : new Direction[]{Direction.NORTH, Direction.SOUTH}) {
            test.setBlock(START.relative(side), block("rnr:base_course"));
        }
        click(test, playerWith(test, barrel(test, 160)), START);
        test.runAfterDelay(40, () -> {
            assertRoad(test, 2, 5);
            test.assertBlockPresent(block("rnr:wet_concrete_road"), START.north());
            test.assertBlockPresent(block("rnr:wet_concrete_road"), START.south());
            test.succeed();
        });
    }

    @GameTest(template = "road", timeoutTicks = 90)
    public static void descendsStepsAndStopsAtGap(GameTestHelper test) {
        BlockPos top = START.above(2);
        BlockPos middle = START.east().above();
        for (BlockPos pos : new BlockPos[]{top, middle}) {
            for (int y = START.getY(); y < pos.getY(); y++) {
                test.setBlock(new BlockPos(pos.getX(), y, pos.getZ()), Blocks.STONE);
            }
            test.setBlock(pos, block("rnr:base_course"));
            test.setBlock(pos.north(), Blocks.STONE);
        }
        test.setBlock(START.east(2), block("rnr:base_course"));
        test.setBlock(START.east(4), block("rnr:base_course"));
        click(test, playerWith(test, barrel(test, 1000)), top);
        test.runAfterDelay(55, () -> {
            for (BlockPos pos : new BlockPos[]{top, middle, START.east(2)}) {
                test.assertBlockPresent(block("rnr:wet_concrete_road"), pos);
            }
            test.assertBlockPresent(block("rnr:base_course"), START.east(4));
            test.succeed();
        });
    }

    @GameTest(template = "road", batch = "flow_toggle", timeoutTicks = 160)
    public static void disablingFlowCancelsWorkAndRestoresRnrTicks(GameTestHelper test) {
        layRoad(test, 30);
        click(test, playerWith(test, item("rnr:bucket/concrete")), START);
        test.runAfterDelay(15, () -> {
            test.assertBlockPresent(block("rnr:wet_concrete_road"), START.east());
            RnrConcreteFlowConfig.ENABLE_CONNECTED_CONCRETE_FLOW.set(false);
            test.setBlock(START.east(29), block("rnr:pouring_concrete_road"));
        });
        test.runAfterDelay(85, () -> {
            for (int i = 0; i < 30; i++) {
                Block expected = block(i < 2 || i >= 26 ? "rnr:wet_concrete_road" : "rnr:base_course");
                test.assertBlockPresent(expected, START.east(i));
            }
            RnrConcreteFlowConfig.ENABLE_CONNECTED_CONCRETE_FLOW.set(true);
        });
        test.runAfterDelay(125, () -> {
            test.assertBlockPresent(block("rnr:base_course"), START.east(2));
            test.succeed();
        });
    }

    @AfterBatch(batch = "flow_toggle")
    public static void restoreDefaultFlowSetting(ServerLevel level) {
        RnrConcreteFlowConfig.ENABLE_CONNECTED_CONCRETE_FLOW.set(true);
    }

    @GameTest(template = "road", timeoutTicks = 300)
    public static void scheduledPourFillsFirst25Of30(GameTestHelper test) {
        // Placement exercises RNR's scheduled block tick independently of the click handler.
        layRoad(test, 30);
        test.setBlock(START, block("rnr:pouring_concrete_road"));
        test.runAfterDelay(5, () -> test.assertBlockPresent(block("rnr:pouring_concrete_road"), START));
        test.runAfterDelay(260, () -> {
            assertRoad(test, 25, 30);
            test.succeed();
        });
    }

    @GameTest(template = "road", timeoutTicks = 80)
    public static void brokenFrontierStopsTheWave(GameTestHelper test) {
        layRoad(test, 30);
        click(test, playerWith(test, item("rnr:bucket/concrete")), START);
        test.runAfterDelay(15, () -> {
            test.assertBlockPresent(block("rnr:wet_concrete_road"), START.east());
            test.assertBlockPresent(block("rnr:base_course"), START.east(2));
            test.setBlock(START.east(), Blocks.AIR);
        });
        test.runAfterDelay(65, () -> {
            test.assertBlockPresent(Blocks.AIR, START.east());
            for (int i = 2; i < 6; i++) {
                test.assertBlockPresent(block("rnr:base_course"), START.east(i));
            }
            test.succeed();
        });
    }

    @GameTest(template = "road")
    public static void barrelMixes64PowderWithExcessWater(GameTestHelper test) {
        checkBarrelRecipe(test, "rnr:concrete_powder", 64, "rnr:concrete", 6400, 0);
    }

    @GameTest(template = "road")
    public static void excessWaterStillPreventsTfcLimewater(GameTestHelper test) {
        checkBarrelRecipe(test, "tfc:powder/flux", 1, "minecraft:water", 10000, 1);
    }

    private static void checkBarrelRecipe(GameTestHelper test, String inputItem, int count,
                                          String outputFluid, int outputAmount, int remainingItems) {
        test.setBlock(START, block("tfc:wood/barrel/oak"));
        var barrel = (BarrelBlockEntity) test.getBlockEntity(START);
        var tank = barrel.getCapability(ForgeCapabilities.FLUID_HANDLER).orElseThrow(IllegalStateException::new);
        var slots = barrel.getCapability(ForgeCapabilities.ITEM_HANDLER).orElseThrow(IllegalStateException::new);
        int added = tank.fill(new FluidStack(Fluids.WATER, 10000), IFluidHandler.FluidAction.EXECUTE);
        test.assertTrue(added == 10000, "Expected 10000 mB of water in empty barrel");
        ItemStack powder = item(inputItem);
        powder.setCount(count);
        test.assertTrue(slots.insertItem(BarrelBlockEntity.SLOT_ITEM, powder, false).isEmpty(), "Barrel rejected powder");
        test.runAfterDelay(10, () -> {
            FluidStack contents = tank.getFluidInTank(0);
            test.assertTrue(contents.getFluid() == ForgeRegistries.FLUIDS.getValue(ResourceLocation.parse(outputFluid))
                && contents.getAmount() == outputAmount, "Expected " + outputAmount + " mB of " + outputFluid);
            test.assertTrue(slots.getStackInSlot(BarrelBlockEntity.SLOT_ITEM).getCount() == remainingItems,
                "Unexpected item remainder for " + inputItem);
            test.succeed();
        });
    }

    @GameTest(template = "road")
    public static void oneSideSupportOnlyStabilizesRnrRoad(GameTestHelper test) {
        BlockPos ledge = START.above();
        test.setBlock(ledge.below(), Blocks.STONE);
        test.setBlock(ledge.west(), Blocks.STONE);
        test.setBlock(ledge, block("rnr:wet_concrete_road"));
        BlockPos pos = test.absolutePos(ledge);
        var level = test.getLevel();
        test.assertTrue(LandslideRecipe.getLandslidePos(level, pos, level.getBlockState(pos)) == null,
            "Road with bottom and one side support should stay");
        test.setBlock(ledge.west(), Blocks.AIR);
        test.assertTrue(LandslideRecipe.getLandslidePos(level, pos, level.getBlockState(pos)) != null,
            "Road without side support should have an open landslide route");
        test.setBlock(ledge.west(), Blocks.STONE);
        test.setBlock(ledge, block("tfc:sand/yellow"));
        test.assertTrue(LandslideRecipe.getLandslidePos(level, pos, level.getBlockState(pos)) != null,
            "TFC sand with only one side support should still have an open landslide route");
        test.succeed();
    }

    @GameTest(template = "road", timeoutTicks = 60)
    public static void partialRefillRetainsRemainder(GameTestHelper test) {
        layRoad(test, 5);
        test.setBlock(START, block("rnr:wet_concrete_road"));
        FakePlayer player = playerWith(test, barrel(test, 100));
        click(test, player, START);
        test.assertTrue(fluidAmount(player.getMainHandItem()) == 20, "Expected 20 mB after reserving two blocks");
        test.runAfterDelay(40, () -> {
            assertRoad(test, 3, 5);
            test.succeed();
        });
    }

    @GameTest(template = "road", timeoutTicks = 220)
    public static void twoPlayersPayOnceFor17Blocks(GameTestHelper test) {
        layRoad(test, 18);
        test.setBlock(START, block("rnr:wet_concrete_road"));
        FakePlayer first = playerWith(test, barrel(test, 10000));
        FakePlayer second = playerWith(test, barrel(test, 10000));
        click(test, first, START);
        click(test, second, START);
        test.assertTrue(fluidAmount(first.getMainHandItem()) == 9320, "First refill should cost 680 mB");
        test.assertTrue(fluidAmount(second.getMainHandItem()) == 10000, "Second refill charged reserved foundations");
        test.runAfterDelay(190, () -> {
            assertRoad(test, 18, 18);
            test.succeed();
        });
    }

    @GameTest(template = "road", timeoutTicks = 160)
    public static void joiningActivePoursChargesOnlyNewFoundations(GameTestHelper test) {
        JoinedPourTest.run(test, START, block("rnr:base_course"), block("rnr:wet_concrete_road"),
            barrelRefill(test), barrelRefill(test));
    }

    private static ToIntFunction<BlockPos> barrelRefill(GameTestHelper test) {
        FakePlayer player = playerWith(test, barrel(test, 10000));
        return pos -> {
            click(test, player, pos);
            return fluidAmount(player.getMainHandItem());
        };
    }

    private static void layRoad(GameTestHelper test, int length) {
        for (int i = 0; i < length; i++) {
            test.assertBlockPresent(Blocks.STONE, START.east(i).below());
            test.setBlock(START.east(i), block("rnr:base_course"));
        }
    }

    private static void assertRoad(GameTestHelper test, int filled, int length) {
        for (int i = 0; i < length; i++) {
            test.assertBlockPresent(block(i < filled ? "rnr:wet_concrete_road" : "rnr:base_course"), START.east(i));
        }
    }

    private static FakePlayer playerWith(GameTestHelper test, ItemStack held) {
        FakePlayer player = new FakePlayer(test.getLevel(), new GameProfile(UUID.randomUUID(), "RoadBuilder"));
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        return player;
    }

    private static void click(GameTestHelper test, FakePlayer player, BlockPos relative) {
        BlockPos pos = test.absolutePos(relative);
        Vec3 hit = Vec3.atCenterOf(pos).add(0, 0.5, 0);
        player.setPos(hit.x, hit.y + 1, hit.z);
        player.gameMode.useItemOn(player, test.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
            new BlockHitResult(hit, Direction.UP, pos, false));
    }

    private static ItemStack barrel(GameTestHelper test, int amount) {
        ItemStack barrel = item("tfc:wood/barrel/oak");
        var handler = barrel.getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).orElseThrow(IllegalStateException::new);
        Fluid concrete = ForgeRegistries.FLUIDS.getValue(ResourceLocation.parse("rnr:concrete"));
        int filled = handler.fill(new FluidStack(concrete, amount), IFluidHandler.FluidAction.EXECUTE);
        test.assertTrue(filled == amount, "Could not prepare TFC barrel with " + amount + " mB");
        return handler.getContainer();
    }

    private static int fluidAmount(ItemStack stack) {
        return stack.getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM)
            .map(handler -> handler.getFluidInTank(0).getAmount()).orElse(0);
    }

    private static ItemStack item(String id) {
        return new ItemStack(ForgeRegistries.ITEMS.getValue(ResourceLocation.parse(id)));
    }

    private static Block block(String id) {
        return ForgeRegistries.BLOCKS.getValue(ResourceLocation.parse(id));
    }
}
