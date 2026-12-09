package io.github.atfaster.rnrconcreteflow;

import com.google.common.collect.BiMap;
import io.github.atfaster.rnrconcreteflow.config.RnrConcreteFlowConfig;
import io.github.atfaster.rnrconcreteflow.flow.ConcreteFlowManager;
import io.github.atfaster.rnrconcreteflow.flow.WetConcreteInteractionHandler;
import net.dries007.tfc.common.recipes.InstantBarrelRecipe;
import net.dries007.tfc.common.recipes.LandslideRecipe;
import net.dries007.tfc.common.recipes.TFCRecipeTypes;
import net.dries007.tfc.util.collections.IndirectHashCollection;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

@Mod("rnr_concrete_flow")
public final class RnrConcreteFlow {
    // TFC rebuilds these maps alongside its own recipe caches on datapack reload.
    public static final BiMap<ResourceLocation, InstantBarrelRecipe> INSTANT_BARRELS =
        IndirectHashCollection.createForRecipeId(TFCRecipeTypes.BARREL_INSTANT);
    public static final BiMap<ResourceLocation, LandslideRecipe> LANDSLIDES =
        IndirectHashCollection.createForRecipeId(TFCRecipeTypes.LANDSLIDE);

    public RnrConcreteFlow(ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, RnrConcreteFlowConfig.SPEC);
        NeoForge.EVENT_BUS.addListener(this::onLevelTick);
        NeoForge.EVENT_BUS.addListener(this::onLevelUnload);
        NeoForge.EVENT_BUS.addListener(this::onServerStopped);
        NeoForge.EVENT_BUS.register(new WetConcreteInteractionHandler());
    }

    private void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level) {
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
