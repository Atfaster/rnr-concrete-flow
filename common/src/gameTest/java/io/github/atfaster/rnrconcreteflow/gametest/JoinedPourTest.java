package io.github.atfaster.rnrconcreteflow.gametest;

import io.github.atfaster.rnrconcreteflow.flow.ConcreteFlowManager;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.function.ToIntFunction;

final class JoinedPourTest {
    static void run(GameTestHelper test, BlockPos start, Block base, Block wet,
                    ToIntFunction<BlockPos> leftRefill, ToIntFunction<BlockPos> rightRefill) {
        BlockPos right = start.east(7);
        for (int i = 0; i <= 14; i++) {
            BlockPos pos = start.east(i);
            test.assertBlockPresent(Blocks.STONE, pos.below());
            test.assertBlockPresent(Blocks.AIR, pos);
            if ((i < 10 && i != 4) || i == 14) {
                test.setBlock(pos, base);
            }
        }
        test.setBlock(start, wet);
        test.setBlock(right, wet);
        checkBalance(test, leftRefill.applyAsInt(start), 9880, "left, three foundations");
        checkBalance(test, rightRefill.applyAsInt(right), 9840, "right, four foundations");

        test.runAfterDelay(15, () -> {
            // One wave has landed on each side. Each pour still owns dry foundations.
            for (int i : new int[]{1, 6, 8}) {
                test.assertBlockPresent(wet, start.east(i));
            }
            for (int i : new int[]{2, 3, 5, 9}) {
                BlockPos pos = start.east(i);
                test.assertBlockPresent(base, pos);
                test.assertTrue(ConcreteFlowManager.hasReservation(test.getLevel(), test.absolutePos(pos)),
                    "Expected an active reservation at offset " + i);
            }
            // Offset 4 joins the pours. Only the joined route can reach the extension from the left.
            for (int i : new int[]{4, 10, 11, 12}) {
                test.setBlock(start.east(i), base);
            }
            checkBalance(test, leftRefill.applyAsInt(start), 9720, "left, bridge and three new foundations");
            checkBalance(test, rightRefill.applyAsInt(right), 9840, "right repeat during flow");
            checkBalance(test, leftRefill.applyAsInt(start), 9720, "left repeat during flow");
        });
        test.runAfterDelay(140, () -> {
            for (int i = 0; i <= 12; i++) {
                BlockPos pos = start.east(i);
                test.assertBlockPresent(wet, pos);
                test.assertTrue(!ConcreteFlowManager.hasReservation(test.getLevel(), test.absolutePos(pos)),
                    "Reservation survived completion at offset " + i);
            }
            test.assertBlockPresent(Blocks.AIR, start.east(13));
            test.assertBlockPresent(base, start.east(14));
            checkBalance(test, leftRefill.applyAsInt(start), 9720, "left repeat after completion");
            checkBalance(test, rightRefill.applyAsInt(right), 9840, "right repeat after completion");
            test.succeed();
        });
    }

    private static void checkBalance(GameTestHelper test, int actual, int expected, String action) {
        test.assertTrue(actual == expected, action + ": expected " + expected + " mB, got " + actual);
    }
}
