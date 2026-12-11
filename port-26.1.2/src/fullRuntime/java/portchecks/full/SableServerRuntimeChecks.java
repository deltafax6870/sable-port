package portchecks.full;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import java.nio.file.*;

@Mod(value = "sable_port_checks", dist = Dist.DEDICATED_SERVER)
public final class SableServerRuntimeChecks {
    public SableServerRuntimeChecks() { NeoForge.EVENT_BUS.addListener(this::started); }
    private void started(ServerStartedEvent event) {
        var server = event.getServer();
        try {
            if (!server.getLocalIp().equals("127.0.0.1")) throw new AssertionError("Dedicated fixture must bind loopback only");
            for (var level : server.getAllLevels()) {
                var container = dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(level);
                if (container == null || !container.physicsSystem().getPipeline().getClass().getSimpleName().contains("Rapier"))
                    throw new AssertionError("Dedicated world has no native Rapier sublevel container");
            }
            Files.writeString(Path.of("full-server-checks.passed"), "Dedicated server initialized native physics for every dimension without client classes");
            System.out.println("Full Sable dedicated-server checks passed with native Rapier physics");
        } catch (java.io.IOException failure) { throw new RuntimeException(failure); }
        finally { server.execute(() -> server.halt(false)); }
    }
}
