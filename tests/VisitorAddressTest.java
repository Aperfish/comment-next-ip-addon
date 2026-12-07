package io.github.commentipaddon.internal.widget.iplocation;

import java.net.InetAddress;

public final class VisitorAddressTest {
    private static void expect(String expected, String peer, String header, boolean trust) throws Exception {
        InetAddress address = peer == null ? null : InetAddress.getByName(peer);
        String actual = VisitorAddress.resolve(address, header, trust);
        if (!expected.equals(actual)) throw new AssertionError("Visitor address selection mismatch");
    }

    public static void main(String[] args) throws Exception {
        expect("8.8.8.8", "8.8.8.8", "1.1.1.1", false);
        expect("8.8.8.8", "8.8.8.8", "1.1.1.1", true);
        expect("", "172.18.0.2", "8.8.8.8", false);
        expect("8.8.8.8", "172.18.0.2", "8.8.8.8", true);
        expect("2001:4860:4860::8888", "fd00::1", "2001:4860:4860::8888", true);
        expect("1.1.1.1", "127.0.0.1", "1.1.1.1", true);
        expect("", "172.18.0.2", "8.8.8.8, 1.1.1.1", true);
        expect("", "172.18.0.2", "192.168.0.1", true);
        expect("", "172.18.0.2", "example.com", true);
        expect("", "172.18.0.2", null, true);
        expect("", "192.0.2.1", "8.8.8.8", true);
        expect("", null, "8.8.8.8", true);
        System.out.println("PASS visitor IPv4/IPv6, opt-in trusted proxy, spoofed headers and invalid addresses.");
    }
}
