package portchecks.storage;

import dev.ryanhcode.sable.port.SableDatagramTransport;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.channel.socket.DatagramPacket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;
import net.minecraft.server.network.EventLoopGroupHolder;

final class DatagramRuntimeChecks {
    static void run(BiConsumer<Boolean, String> check) throws Exception {
        InetAddress loopback = InetAddress.getByAddress(new byte[]{127, 0, 0, 1});
        for (boolean nativeTransport : new boolean[]{false, true}) {
            CountDownLatch received = new CountDownLatch(1);
            AtomicInteger result = new AtomicInteger();
            Channel server = SableDatagramTransport.server(nativeTransport, loopback)
                    .handler(new SimpleChannelInboundHandler<DatagramPacket>() {
                        @Override
                        protected void channelRead0(ChannelHandlerContext context, DatagramPacket packet) {
                            context.writeAndFlush(new DatagramPacket(packet.content().copy(), packet.sender()));
                        }
                    }).bind(loopback, 0).syncUninterruptibly().channel();
            try {
                Channel client = SableDatagramTransport.client(EventLoopGroupHolder.remote(nativeTransport), loopback)
                        .handler(new SimpleChannelInboundHandler<DatagramPacket>() {
                            @Override
                            protected void channelRead0(ChannelHandlerContext context, DatagramPacket packet) {
                                result.set(packet.content().readInt()); received.countDown();
                            }
                        }).bind(loopback, 0).syncUninterruptibly().channel();
                try {
                    client.writeAndFlush(new DatagramPacket(Unpooled.buffer(4).writeInt(0x5341424c),
                            (InetSocketAddress) server.localAddress())).syncUninterruptibly();
                    check.accept(received.await(3, TimeUnit.SECONDS) && result.get() == 0x5341424c,
                            "Native and NIO datagram transports must exchange packets over loopback");
                    check.accept(((InetSocketAddress) server.localAddress()).getAddress().isLoopbackAddress()
                            && ((InetSocketAddress) client.localAddress()).getAddress().isLoopbackAddress(),
                            "Datagram fixture must stay on loopback");
                } finally { client.close().syncUninterruptibly(); }
            } finally { server.close().syncUninterruptibly(); }
        }
    }
}
