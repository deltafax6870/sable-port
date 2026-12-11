package portchecks.full;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import java.nio.file.*;

/** Boots the entire production mod before requesting a disposable local world. */
@Mod(value = "sable_port_checks", dist = Dist.CLIENT)
public final class SableFullRuntimeChecks {
    private final SableStructureChecks structures = Boolean.getBoolean("sable.port.structureCheck") ? new SableStructureChecks() : null;
    private boolean requested, done;
    private int ticks;
    private long errors;
    public SableFullRuntimeChecks() { NeoForge.EVENT_BUS.addListener(this::tick); }
    private void tick(ClientTickEvent.Post event) {
        var client = Minecraft.getInstance();
        if (done || client.getOverlay() != null) return;
        if (!requested) {
            if (client.screen instanceof net.neoforged.neoforge.client.gui.LoadingErrorScreen) {
                String proceed = net.neoforged.fml.i18n.FMLTranslations.parseMessage("fml.button.continue.launch");
                for (var child : client.screen.children()) {
                    if (child instanceof net.minecraft.client.gui.components.Button button && button.active
                            && button.getMessage().getString().equals(proceed)) {
                        System.out.println("Isolated fixture acknowledged the warnings-only mod loading screen");
                        button.onPress(new net.minecraft.client.input.KeyEvent(257, 0, 0));
                        return;
                    }
                }
                throw new AssertionError("Mod loading screen has errors; fixture will not continue past them");
            }
            if (!(client.screen instanceof net.minecraft.client.gui.screens.TitleScreen)) return;
            if (Boolean.getBoolean("sable.port.packagedCheck") && !dev.ryanhcode.sable.Sable.class.getProtectionDomain().getCodeSource().getLocation().toString().contains(".jar"))
                throw new AssertionError("Binary verification loaded unpackaged production classes");
            if (Boolean.getBoolean("sable.port.performanceCheck")) SablePoolLifecycleChecks.verify();
            SableWaterMaskChecks.verify();
            requested = true;
            System.out.println("Full Sable reached title screen with production mixins and shaders");
            errors = foundry.veil.VeilDebugHooks.errorCount();
            client.options.renderDistance().set(2);
            client.options.simulationDistance().set(5);
            var settings = new net.minecraft.world.level.LevelSettings("Sable isolated validation", net.minecraft.world.level.GameType.CREATIVE,
                    new net.minecraft.world.level.LevelSettings.DifficultySettings(net.minecraft.world.Difficulty.PEACEFUL, false, false),
                    true, net.minecraft.world.level.WorldDataConfiguration.DEFAULT);
            if (Boolean.getBoolean("sable.port.reloadCheck")) {
                client.createWorldOpenFlows().openWorld(SableStructureChecks.savedWorld(), () -> { throw new AssertionError("Saved fixture world failed to open"); });
                return;
            }
            client.createWorldOpenFlows().createFreshLevel("sable-validation-" + System.currentTimeMillis(), settings,
                    new net.minecraft.world.level.levelgen.WorldOptions(12345L, false, false),
                    net.minecraft.world.level.levelgen.presets.WorldPresets::createFlatWorldDimensions, client.screen);
            return;
        }
        if (client.level == null || client.player == null) return;
        ++ticks;
        if (ticks == 10 && Boolean.getBoolean("sable.port.performanceCheck")) SableAllocationChecks.verify(client);
        if (structures != null) structures.update(client, ticks);
        if (ticks < (structures == null ? 160 : 300)) return;
        if (structures != null) structures.verify(client);
        if (foundry.veil.VeilDebugHooks.errorCount() != errors) throw new AssertionError("Sable world generated OpenGL driver errors");
        if (dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(client.level) == null)
            throw new AssertionError("Sable client world has no plot container");
        try { Files.writeString(Path.of("full-checks.passed"), "Full production startup and disposable integrated world passed"); }
        catch (java.io.IOException failure) { throw new RuntimeException(failure); }
        done = true;
        System.out.println("Full Sable integrated world startup checks passed");
        client.stop();
    }
}
