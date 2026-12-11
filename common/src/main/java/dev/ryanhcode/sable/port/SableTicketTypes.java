package dev.ryanhcode.sable.port;

import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.TicketType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Non-persistent tickets are rebuilt from the active sublevels after loading. */
public final class SableTicketTypes {
    public static final DeferredRegister<TicketType> TYPES = DeferredRegister.create(Registries.TICKET_TYPE, "sable");
    public static final DeferredHolder<TicketType, TicketType> SUBLEVEL = TYPES.register("sub_level_loaded", () ->
            new TicketType(TicketType.NO_TIMEOUT, TicketType.FLAG_LOADING | TicketType.FLAG_SIMULATION | TicketType.FLAG_KEEP_DIMENSION_ACTIVE));
    private SableTicketTypes() {}
}
