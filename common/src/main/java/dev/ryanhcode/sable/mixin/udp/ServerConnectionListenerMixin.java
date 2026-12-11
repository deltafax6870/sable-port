package dev.ryanhcode.sable.mixin.udp;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.SableConfig;
import dev.ryanhcode.sable.mixinterface.udp.ServerConnectionListenerExtension;
import dev.ryanhcode.sable.network.udp.SableUDPPacket;
import dev.ryanhcode.sable.network.udp.SableUDPServer;
import dev.ryanhcode.sable.network.udp.handler.SableUDPChannelHandlerServer;
import io.netty.channel.*;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerConnectionListener;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.util.List;

@Mixin(ServerConnectionListener.class)
public class ServerConnectionListenerMixin implements ServerConnectionListenerExtension {

    @Shadow
    @Final
    private List<ChannelFuture> channels;

    @Shadow
    @Final
    private MinecraftServer server;

    @Unique
    private SableUDPServer sable$server = null;

    @Inject(method = "startTcpServerListener", at = @At("TAIL"))
    private void sable$startTcpServerListener(final InetAddress inetAddress, final int port, final CallbackInfo ci) {
        if (SableConfig.DISABLE_UDP_PIPELINE.get()) {
            return;
        }

        synchronized (this.channels) {
            // Bind after TCP chooses its actual port; port zero must not allocate a different UDP port.
            InetSocketAddress boundAddress = this.channels.stream()
                    .map(ChannelFuture::channel)
                    .filter(channel -> channel instanceof io.netty.channel.socket.ServerSocketChannel && channel.isActive())
                    .map(channel -> (InetSocketAddress) channel.localAddress())
                    .reduce((previous, latest) -> latest)
                    .orElseThrow(() -> new IllegalStateException("No active TCP listener for Sable UDP transport"));
            Sable.LOGGER.info("Adding UDP server channel future");

            this.channels.add(dev.ryanhcode.sable.port.SableDatagramTransport.server(this.server.useNativeTransport(), boundAddress.getAddress())
                    .option(ChannelOption.SO_BROADCAST, true)
                    .handler(new ChannelInitializer<>() {
                        @Override
                        protected void initChannel(final Channel channel) {
                            SableUDPPacket.configureSerialization(channel.pipeline(), PacketFlow.SERVERBOUND, false, null);
                            ServerConnectionListenerMixin.this.sable$setupChannel(channel);
                        }
                    })
                    .localAddress(boundAddress)
                    .bind()
                    .syncUninterruptibly());
        }
    }

    @Inject(method = "startMemoryChannel", at = @At("TAIL"))
    private void sable$startMemoryChannel(final CallbackInfoReturnable<SocketAddress> cir) {
        if (SableConfig.DISABLE_UDP_PIPELINE.get()) {
            return;
        }

        // Local snapshots already serialize and dispatch directly in SableUDPServer.
        // Reuse the native memory listener rather than opening a second game-protocol connection.
        synchronized (this.channels) {
            for (ChannelFuture future : this.channels) {
                if (cir.getReturnValue().equals(future.channel().localAddress())) {
                    this.sable$setupUDPServer(future.channel());
                    return;
                }
            }
            throw new IllegalStateException("Native memory listener was not found for Sable local transport");
        }
    }

    @Unique
    private void sable$setupChannel(final Channel channel) {
        final ChannelPipeline pipeline = channel.pipeline();

        pipeline.addLast(new SableUDPChannelHandlerServer(this.server, (ServerConnectionListener) (Object) this));
    }

    @Inject(method = "stop", at = @At("TAIL"))
    private void sable$stop(final CallbackInfo ci) {
        this.sable$server = null;
    }

    @Override
    public void sable$setupUDPServer(final Channel channel) {
        this.sable$server = new SableUDPServer(this.server, channel);
    }

    @Override
    @Nullable
    public SableUDPServer sable$getServer() {
        return this.sable$server;
    }
}
