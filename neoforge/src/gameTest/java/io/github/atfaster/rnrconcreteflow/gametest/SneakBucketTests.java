package io.github.atfaster.rnrconcreteflow.gametest;

import com.mojang.authlib.GameProfile;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.fml.ModList;

import java.util.UUID;

@GameTestHolder("rnr_concrete_flow")
@PrefixGameTestTemplate(false)
public class SneakBucketTests {
    @GameTest(template = "road")
    public static void sneakConcreteBucketOnWetRoad(GameTestHelper test) {
        SneakBucketCheck.run(test, player(test), "rnr:bucket/concrete", "rnr:concrete", ModList.get().isLoaded("rnr_concrete_flow"));
    }

    @GameTest(template = "road")
    public static void sneakWaterBucketOnWetRoad(GameTestHelper test) {
        SneakBucketCheck.run(test, player(test), "minecraft:water_bucket", "minecraft:water", false);
    }

    @GameTest(template = "road")
    public static void sneakLavaBucketOnWetRoad(GameTestHelper test) {
        SneakBucketCheck.run(test, player(test), "minecraft:lava_bucket", "minecraft:lava", false);
    }

    private static FakePlayer player(GameTestHelper test) {
        return new FakePlayer(test.getLevel(), new GameProfile(UUID.randomUUID(), "SneakBuilder"));
    }
}
