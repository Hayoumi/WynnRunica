package com.WynnRunica;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;

public final class HadesRelayTest {
    public static void main(String[] args) throws Exception {
        try {
            testDisabledReturnsOriginal();
            testNonHadesHostUntouched();
            testDeadRelayFallsBackAndCoolsDown();
            testLiveWebSocketTunnel();
            System.out.println("HadesRelayTest: all 4 tests passed");
        } finally {
            HadesRelay.resetForTest();
        }
    }

    private static void testDisabledReturnsOriginal() {
        HadesRelay.resetForTest();
        HadesRelay.configureForTest(
                URI.create("ws://127.0.0.1:1/hades"),
                URI.create("http://127.0.0.1:1/hades/health"),
                () -> false
        );
        String host = HadesRelay.host("io.wynntils.com");
        int port = HadesRelay.port(9000);
        check("io.wynntils.com".equals(host), "expected direct host when disabled, got " + host);
        check(port == 9000, "expected port 9000 when disabled, got " + port);
    }

    private static void testNonHadesHostUntouched() {
        HadesRelay.resetForTest();
        HadesRelay.configureForTest(
                URI.create("ws://127.0.0.1:1/hades"),
                URI.create("http://127.0.0.1:1/hades/health"),
                () -> true
        );
        String host = HadesRelay.host("example.com");
        int port = HadesRelay.port(443);
        check("example.com".equals(host), "expected example.com, got " + host);
        check(port == 443, "expected port 443, got " + port);
    }

    private static void testDeadRelayFallsBackAndCoolsDown() throws Exception {
        HadesRelay.resetForTest();
        int deadPort;
        try (ServerSocket tmp = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            deadPort = tmp.getLocalPort();
        }
        HadesRelay.configureForTest(
                URI.create("ws://127.0.0.1:" + deadPort + "/hades"),
                URI.create("http://127.0.0.1:" + deadPort + "/hades/health"),
                () -> true
        );
        String firstHost = HadesRelay.host("io.wynntils.com");
        int firstPort = HadesRelay.port(9000);
        check("io.wynntils.com".equals(firstHost), "expected fallback host, got " + firstHost);
        check(firstPort == 9000, "expected fallback port 9000, got " + firstPort);

        long startNs = System.nanoTime();
        String secondHost = HadesRelay.host("io.wynntils.com");
        int secondPort = HadesRelay.port(9000);
        long elapsedMs = (System.nanoTime() - startNs) / 1_000_000L;
        check("io.wynntils.com".equals(secondHost), "expected cooldown fallback host, got " + secondHost);
        check(secondPort == 9000, "expected cooldown fallback port 9000, got " + secondPort);
        check(elapsedMs < 200, "expected instant cooldown fallback, took " + elapsedMs + "ms");
    }

    private static void testLiveWebSocketTunnel() throws Exception {
        HadesRelay.resetForTest();
        try (ServerSocket mockServer = new ServerSocket(0, 8, InetAddress.getLoopbackAddress())) {
            int serverPort = mockServer.getLocalPort();
            Thread serverThread = new Thread(() -> runMockServer(mockServer), "MockHadesWsServer");
            serverThread.setDaemon(true);
            serverThread.start();

            HadesRelay.configureForTest(
                    URI.create("ws://127.0.0.1:" + serverPort + "/hades"),
                    URI.create("http://127.0.0.1:" + serverPort + "/hades/health"),
                    () -> true
            );

            String host = HadesRelay.host("io.wynntils.com");
            int port = HadesRelay.port(9000);
            check("127.0.0.1".equals(host), "expected 127.0.0.1 bridge host, got " + host);
            check(port > 0 && port != 9000, "expected ephemeral bridge port, got " + port);

            try (Socket client = new Socket(host, port)) {
                client.setSoTimeout(4000);
                byte[] payload = "HELLO_HADES_BINARY".getBytes(StandardCharsets.UTF_8);
                client.getOutputStream().write(payload);
                client.getOutputStream().flush();

                byte[] echoed = client.getInputStream().readNBytes(payload.length);
                String echoedText = new String(echoed, StandardCharsets.UTF_8);
                check("HELLO_HADES_BINARY".equals(echoedText), "expected echoed payload, got " + echoedText);
            }
        }
    }

    private static void runMockServer(ServerSocket server) {
        while (!server.isClosed()) {
            try {
                Socket sock = server.accept();
                Thread t = new Thread(() -> handleMockConn(sock), "MockHadesWsConn");
                t.setDaemon(true);
                t.start();
            } catch (IOException e) {
                return;
            }
        }
    }

    private static void handleMockConn(Socket sock) {
        try (Socket s = sock) {
            InputStream in = s.getInputStream();
            OutputStream out = s.getOutputStream();
            StringBuilder headers = new StringBuilder();
            int b;
            while ((b = in.read()) != -1) {
                headers.append((char) b);
                int len = headers.length();
                if (len >= 4 && headers.substring(len - 4).equals("\r\n\r\n")) break;
            }
            String req = headers.toString();
            if (req.startsWith("GET /hades/health ")) {
                byte[] body = "{\"ok\":true}\n".getBytes(StandardCharsets.UTF_8);
                String resp = "HTTP/1.1 200 OK\r\nContent-Length: " + body.length + "\r\nConnection: close\r\n\r\n";
                out.write(resp.getBytes(StandardCharsets.US_ASCII));
                out.write(body);
                out.flush();
                return;
            }
            String key = null;
            for (String line : req.split("\r\n")) {
                if (line.toLowerCase().startsWith("sec-websocket-key:")) {
                    key = line.substring(line.indexOf(':') + 1).trim();
                }
            }
            if (key == null) return;
            MessageDigest sha1 = MessageDigest.getInstance("SHA-1");
            String accept = Base64.getEncoder().encodeToString(
                    sha1.digest((key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").getBytes(StandardCharsets.US_ASCII))
            );
            String upgrade = "HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: "
                    + accept + "\r\n\r\n";
            out.write(upgrade.getBytes(StandardCharsets.US_ASCII));
            out.flush();

            int b1 = in.read();
            int b2 = in.read();
            if (b1 == -1 || b2 == -1) return;
            boolean masked = (b2 & 0x80) != 0;
            int payloadLen = b2 & 0x7F;
            byte[] mask = masked ? in.readNBytes(4) : null;
            byte[] data = in.readNBytes(payloadLen);
            if (mask != null) {
                for (int i = 0; i < data.length; i++) {
                    data[i] = (byte) (data[i] ^ mask[i & 3]);
                }
            }
            out.write(0x82);
            out.write(data.length);
            out.write(data);
            out.flush();
        } catch (Exception ignored) {
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
