package dev.ryanhcode.sable.port;

import io.netty.bootstrap.Bootstrap;
import io.netty.channel.ChannelFactory;
import io.netty.channel.socket.InternetProtocolFamily;
import java.net.InetAddress;
import java.net.Inet6Address;
import java.net.InetSocketAddress;
import io.netty.channel.epoll.EpollDatagramChannel;
import io.netty.channel.epoll.EpollSocketChannel;
import io.netty.channel.kqueue.KQueueDatagramChannel;
import io.netty.channel.kqueue.KQueueSocketChannel;
import io.netty.channel.socket.DatagramChannel;
import io.netty.channel.socket.nio.NioDatagramChannel;
import net.minecraft.server.network.EventLoopGroupHolder;

/** Uses Minecraft's native transport selection and matching datagram channel implementation. */
public final class SableDatagramTransport {
    private SableDatagramTransport() {}

    private static ChannelFactory<DatagramChannel> channelFactory(EventLoopGroupHolder holder, InetAddress address) {
        InetAddress effectiveAddress = address != null ? address : new InetSocketAddress(0).getAddress();
        var family = effectiveAddress instanceof Inet6Address ? InternetProtocolFamily.IPv6 : InternetProtocolFamily.IPv4;
        if (holder.channelCls() == EpollSocketChannel.class) return () -> new EpollDatagramChannel(family);
        if (holder.channelCls() == KQueueSocketChannel.class) return () -> new KQueueDatagramChannel(family);
        return () -> new NioDatagramChannel(family);
    }

    public static Bootstrap server(boolean allowNativeTransport, InetAddress bindAddress) {
        var holder = EventLoopGroupHolder.remote(allowNativeTransport);
        return new Bootstrap().group(holder.serverEventLoopGroup()).channelFactory(channelFactory(holder, bindAddress));
    }

    public static Bootstrap client(EventLoopGroupHolder holder, InetAddress remoteAddress) {
        return new Bootstrap().group(holder.eventLoopGroup()).channelFactory(channelFactory(holder, remoteAddress));
    }
}
