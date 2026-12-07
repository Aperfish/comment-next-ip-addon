package com.xhhao.comment.widget.iplocation;

import java.net.InetAddress;

final class VisitorAddress {
    private VisitorAddress() {}

    static String resolve(InetAddress peer, String forwardedIp, boolean trustProxyHeader) {
        if (peer == null) return "";
        // Internet peers cannot choose an arbitrary lookup target using request headers.
        String direct = SplitIpEngine.canonicalPublicIp(peer.getHostAddress());
        if (!direct.isEmpty()) return direct;
        if (!trustProxyHeader || !privateProxyPeer(peer)) return "";
        // The administrator must configure the trusted reverse proxy to overwrite X-Real-IP.
        // A comma-separated forwarding chain, non-public address or hostname is rejected.
        return SplitIpEngine.canonicalPublicIp(forwardedIp);
    }

    private static boolean privateProxyPeer(InetAddress peer) {
        byte[] bytes = peer.getAddress();
        boolean ipv6UniqueLocal = bytes.length == 16 && (bytes[0] & 0xfe) == 0xfc;
        return peer.isLoopbackAddress() || peer.isSiteLocalAddress() || ipv6UniqueLocal;
    }
}
