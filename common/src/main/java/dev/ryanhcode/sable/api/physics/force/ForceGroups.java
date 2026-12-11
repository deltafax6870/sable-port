package dev.ryanhcode.sable.api.physics.force;

import dev.ryanhcode.sable.port.SableIds;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;

/**
 * All default force groups
 */
public class ForceGroups {
    public static final ResourceKey<Registry<ForceGroup>> REGISTRY_KEY = ResourceKey.createRegistryKey(SableIds.path("force_groups"));
    private static final DeferredRegister<ForceGroup> ENTRIES = DeferredRegister.create(REGISTRY_KEY, SableIds.MOD_ID);
    public static final Registry<ForceGroup> REGISTRY = ENTRIES.makeRegistry(builder -> builder.sync(true));

    public static final DeferredHolder<ForceGroup, ForceGroup> GRAVITY = ENTRIES.register("gravity", () -> new ForceGroup(Component.translatable("force_group.sable.gravity"), null, 0x216e55, false));
    public static final DeferredHolder<ForceGroup, ForceGroup> DRAG = ENTRIES.register("drag", () -> new ForceGroup(Component.translatable("force_group.sable.drag"), null, 0x834f31, false));
    public static final DeferredHolder<ForceGroup, ForceGroup> LEVITATION = ENTRIES.register("levitation", () -> new ForceGroup(Component.translatable("force_group.sable.levitation"), null, 0x734480, true));
    public static final DeferredHolder<ForceGroup, ForceGroup> BALLOON_LIFT = ENTRIES.register("balloon_lift", () -> new ForceGroup(Component.translatable("force_group.sable.balloon_lift"), null, 0xd2643e, true));
    public static final DeferredHolder<ForceGroup, ForceGroup> PROPULSION = ENTRIES.register("propulsion", () -> new ForceGroup(Component.translatable("force_group.sable.propulsion"), null, 0x5a7c9f, true));
    public static final DeferredHolder<ForceGroup, ForceGroup> LIFT = ENTRIES.register("lift", () -> new ForceGroup(Component.translatable("force_group.sable.lift"), null, 0x8cb6c6, true));
    public static final DeferredHolder<ForceGroup, ForceGroup> MAGNETIC_FORCE = ENTRIES.register("magnetic_force", () -> new ForceGroup(Component.translatable("force_group.sable.magnetic_force"), null, 0xe05343, false));

    public static void register(IEventBus bus) {
        ENTRIES.register(bus);
    }

    public static void register() {
        // no-op
    }

    /**
     *
     * The count of registered force groups
     */
    public static int count() {
        return REGISTRY.size();
    }
}
