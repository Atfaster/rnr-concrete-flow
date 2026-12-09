package io.github.atfaster.rnrconcreteflow.gametest;

import io.github.atfaster.rnrconcreteflow.flow.ConcreteFlowManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.UncheckedIOException;

@GameTestHolder("rnr_concrete_flow")
@PrefixGameTestTemplate(false)
public class LevelUnloadTest {
    private static final int LENGTH = 5;

    @GameTest(template = "road", batch = "level_unload", timeoutTicks = 100)
    public static void unloadOnlyCancelsItsOwnPour(GameTestHelper test) {
        var control = test.getLevel();
        var server = control.getServer();
        test.assertTrue(server instanceof GameTestServer && control == server.overworld(),
            "Level removal is only allowed in the headless GameTest world");
        var disposable = server.getLevel(Level.END);
        test.assertTrue(disposable != null && disposable.players().isEmpty(), "Expected an empty End");
        BlockPos origin = test.absolutePos(new BlockPos(1, 2, 2)).atY(96);
        for (var level : new ServerLevel[]{control, disposable}) {
            var foundation = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("rnr:base_course"));
            for (int i = 0; i < LENGTH; i++) {
                BlockPos pos = origin.east(i);
                level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(pos.north(), Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(pos, foundation.defaultBlockState());
            }
            int accepted = ConcreteFlowManager.startFromFoundation(level, origin, LENGTH, count -> true);
            test.assertTrue(accepted == LENGTH && ConcreteFlowManager.isWetRoad(level.getBlockState(origin)),
                "Expected a wet origin and an active pour in " + level.dimension().location());
            checkReservations(test, level, origin, true);
        }

        // GameTests run after the server has finished iterating its levels for the tick.
        disposable.save(null, true, false);
        NeoForge.EVENT_BUS.post(new LevelEvent.Unload(disposable));
        try {
            disposable.close();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        test.assertTrue(server.forgeGetWorldMap().remove(Level.END, disposable), "QA dimension was not registered");
        server.markWorldsDirty();
        test.assertTrue(server.getLevel(Level.END) == null, "QA dimension is still registered");
        checkReservations(test, disposable, origin, false);
        checkReservations(test, control, origin, true);
        test.runAfterDelay(50, () -> {
            for (int i = 0; i < LENGTH; i++) {
                test.assertTrue(ConcreteFlowManager.isWetRoad(control.getBlockState(origin.east(i))),
                    "The surviving level stopped pouring at block " + i);
            }
            checkReservations(test, control, origin, false);
            test.succeed();
        });
    }

    private static void checkReservations(GameTestHelper test, ServerLevel level, BlockPos origin, boolean expected) {
        for (int i = 1; i < LENGTH; i++) {
            test.assertTrue(ConcreteFlowManager.hasReservation(level, origin.east(i)) == expected,
                "Unexpected reservation at offset " + i + " in " + level.dimension().location());
        }
    }
}
