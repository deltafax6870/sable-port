package dev.ryanhcode.sable.physics.config.block_properties;

import com.mojang.serialization.Codec;
import dev.ryanhcode.sable.port.SableIds;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/**
 * All default physics block properties
 */
public class PhysicsBlockPropertyTypes {
    public static final ResourceKey<Registry<PhysicsBlockPropertyType<?>>> REGISTRY_KEY = ResourceKey.createRegistryKey(SableIds.path("physics_block_properties"));
    private static final DeferredRegister<PhysicsBlockPropertyType<?>> ENTRIES = DeferredRegister.create(REGISTRY_KEY, SableIds.MOD_ID);
    private static final Registry<PhysicsBlockPropertyType<?>> REGISTRY = ENTRIES.makeRegistry(builder -> builder.sync(true));
    private static int nextId;

    /**
     * The mass of a block in [kpg]
     */
    public static final DeferredHolder<PhysicsBlockPropertyType<?>, PhysicsBlockPropertyType<Double>> MASS = register(SableIds.path("mass"), Codec.DOUBLE, 1.0);
    /**
     * The optional 3d vector representing the principal inertia of the block
     */
    public static final DeferredHolder<PhysicsBlockPropertyType<?>, PhysicsBlockPropertyType<Vec3>> INERTIA = register(SableIds.path("inertia"), Vec3.CODEC, null);
    /**
     * The volume of a block, used for buoyancy
     */
    public static final DeferredHolder<PhysicsBlockPropertyType<?>, PhysicsBlockPropertyType<Double>> VOLUME = register(SableIds.path("volume"), Codec.DOUBLE, 1.0);
    /**
     * The restitution of a block
     */
    public static final DeferredHolder<PhysicsBlockPropertyType<?>, PhysicsBlockPropertyType<Double>> RESTITUTION = register(SableIds.path("restitution"), Codec.DOUBLE, 0.0);
    /**
     * The friction multiplier of a block
     */
    public static final DeferredHolder<PhysicsBlockPropertyType<?>, PhysicsBlockPropertyType<Double>> FRICTION = register(SableIds.path("friction"), Codec.DOUBLE, 1.0);
    /**
     * If this block is fragile
     */
    public static final DeferredHolder<PhysicsBlockPropertyType<?>, PhysicsBlockPropertyType<Boolean>> FRAGILE = register(SableIds.path("fragile"), Codec.BOOL, false);
    /**
     * The floating material {@link Identifier} this block should have
     */
    public static final DeferredHolder<PhysicsBlockPropertyType<?>, PhysicsBlockPropertyType<Identifier>> FLOATING_MATERIAL = register(SableIds.path("floating_material"), Identifier.CODEC, null);
    /**
     * The scale / multiplier of the effects caused by the floating material for this block
     */
    public static final DeferredHolder<PhysicsBlockPropertyType<?>, PhysicsBlockPropertyType<Double>> FLOATING_SCALE = register(SableIds.path("floating_scale"), Codec.DOUBLE, 1.0);

    public static void register(IEventBus bus) {
        ENTRIES.register(bus);
    }

    public static void register() {
        // no-op
    }
    /**
     * Registers a physics block property.
     *
     * @param id    The id of the property
     * @param codec The codec defining serialization/deserialization for the property
     * @return The registered property
     */
    private static <T> DeferredHolder<PhysicsBlockPropertyType<?>, PhysicsBlockPropertyType<T>> register(final Identifier id, final Codec<T> codec, final T defaultValue) {
        // Throw if the property is already registered
        if (REGISTRY.containsKey(id)) {
            throw new IllegalArgumentException("Duplicate physics block property: %s".formatted(id));
        }

        final int propertyId = nextId++;
        return ENTRIES.register(id.getPath(), () -> new PhysicsBlockPropertyType<>(propertyId, codec, defaultValue));
    }

    /**
     * The count of registered properties
     */
    public static int count() {
        return REGISTRY.size();
    }

    /**
     * Gets the codec for a property.
     *
     * @param id The id of the property
     * @return The codec for the property
     */
    public static Codec<Object> getPropertyCodec(final Identifier id) {
        final PhysicsBlockPropertyType<?> property = REGISTRY.getValue(id);

        if (property != null) {
            //noinspection unchecked
            return (Codec<Object>) property.codec;
        }

        throw new IllegalArgumentException("Unknown physics block property: %s".formatted(id));
    }

    /**
     * Gets a property type
     *
     * @param id The id of the property
     * @return The property type
     */
    public static PhysicsBlockPropertyType<?> getPropertyType(final Identifier id) {
        final PhysicsBlockPropertyType<?> property = REGISTRY.getValue(id);

        if (property != null) {
            return property;
        }

        throw new IllegalArgumentException("Unknown physics block property: %s".formatted(id));
    }

    public record PhysicsBlockPropertyType<T>(int id, Codec<T> codec, T defaultValue) {
    }

}
