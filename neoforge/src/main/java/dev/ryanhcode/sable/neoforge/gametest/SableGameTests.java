package dev.ryanhcode.sable.neoforge.gametest;

import dev.ryanhcode.sable.port.SableIds;
import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Registers every original assembly/physics test through the native test registries. */
public final class SableGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> FUNCTIONS = DeferredRegister.create(Registries.TEST_FUNCTION, SableIds.MOD_ID);
    static {
        FUNCTIONS.register("assemblytest.brittlebreak", () -> AssemblyTest::testBrittleBreaking);
        FUNCTIONS.register("assemblytest.allblocks", () -> AssemblyTest::testAllBlocks);
        FUNCTIONS.register("physicstest.continuouscollision", () -> PhysicsTest::testContinuousCollision);
        FUNCTIONS.register("physicstest.gravity", () -> PhysicsTest::testGravity);
        FUNCTIONS.register("physicstest.snag", () -> PhysicsTest::testSnag);
    }
    private SableGameTests() {}
    public static void register(IEventBus bus) {
        FUNCTIONS.register(bus);
        bus.addListener(SableGameTests::registerTests);
    }
    private static void registerTests(RegisterGameTestsEvent event) {
        var environment = event.registerEnvironment(SableIds.path("physics_tests"));
        register(event, environment, "assemblytest.brittlebreak", 100, true, false, 1, 1);
        register(event, environment, "assemblytest.allblocks", 30_000_000, false, true, 1, 1);
        register(event, environment, "physicstest.continuouscollision", 100, true, false, 1, 1);
        register(event, environment, "physicstest.gravity", 100, false, false, 1, 1);
        register(event, environment, "physicstest.snag", 100, false, false, 10, 10);
    }
    private static void register(RegisterGameTestsEvent event,
            net.minecraft.core.Holder<net.minecraft.gametest.framework.TestEnvironmentDefinition<?>> environment,
            String name, int maxTicks, boolean required, boolean manual, int attempts, int successes) {
        var id = SableIds.path(name);
        var data = new TestData<>(environment, id, maxTicks, 0, required, Rotation.NONE, manual, attempts, successes, false, 0);
        event.registerTest(id, new FunctionGameTestInstance(ResourceKey.create(Registries.TEST_FUNCTION, id), data));
    }
}
