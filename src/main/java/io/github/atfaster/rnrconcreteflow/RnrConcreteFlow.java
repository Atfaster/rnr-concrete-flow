package io.github.atfaster.rnrconcreteflow;

import com.mojang.logging.LogUtils;
import io.github.atfaster.rnrconcreteflow.config.RnrConcreteFlowConfig;
import io.github.atfaster.rnrconcreteflow.flow.ConcreteFlowManager;
import io.github.atfaster.rnrconcreteflow.flow.WetConcreteInteractionHandler;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import org.slf4j.Logger;

@Mod(RnrConcreteFlow.MOD_ID)
public final class RnrConcreteFlow {
    public static final String MOD_ID = "rnr_concrete_flow";
    private static final Logger LOGGER = LogUtils.getLogger();

    public RnrConcreteFlow() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, RnrConcreteFlowConfig.SPEC);
        MinecraftForge.EVENT_BUS.addListener(this::onLevelTick);
        MinecraftForge.EVENT_BUS.addListener(this::onLevelUnload);
        MinecraftForge.EVENT_BUS.addListener(this::onServerStopped);
        MinecraftForge.EVENT_BUS.register(new WetConcreteInteractionHandler());
        LOGGER.info("[RNR Concrete Flow] Concrete flow, road stability, and barrel mixing improvements are enabled.");
    }

    private void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.level instanceof ServerLevel level) {
            ConcreteFlowManager.tick(level);
        }
    }

    private void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            ConcreteFlowManager.unload(level);
        }
    }

    private void onServerStopped(ServerStoppedEvent event) {
        ConcreteFlowManager.stop();
    }
}
