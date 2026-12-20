package dev.leialoha.mods.sli.gametest;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import java.util.function.Consumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(SkyLinealIndustry.MOD_ID)
public final class SliGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> TEST_FUNCTIONS =
            DeferredRegister.create(BuiltInRegistries.TEST_FUNCTION, SkyLinealIndustry.MOD_ID);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MOD_LOADS =
            TEST_FUNCTIONS.register("mod_loads", () -> SliGameTests::modLoads);

    public SliGameTests(IEventBus modBus) {
        TEST_FUNCTIONS.register(modBus);
    }

    private static void modLoads(GameTestHelper helper) {
        helper.assertTrue(ModList.get().isLoaded(SkyLinealIndustry.MOD_ID), "sli is not loaded");
        helper.succeed();
    }
}
