package com.WynnRunica;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Arrays;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

public final class HadesRelay {
    public static final String FEATURE_NAME = "Зеркало Hades";
    private static final String HADES_HOST = "io.wynntils.com";
    private static final String LOOPBACK_HOST = "127.0.0.1";
    private static final URI DEFAULT_WS_URI = URI.create("wss://transcript.shyutarque.site/hades");
    private static final URI DEFAULT_HEALTH_URI = URI.create("https://transcript.shyutarque.site/hades/health");
    private static final int PROBE_TIMEOUT_MS = 2_000;
    private static final long FAILURE_COOLDOWN_MS = 120_000L;
    private static final long HEALTH_CACHE_MS = 30_000L;

    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofMillis(PROBE_TIMEOUT_MS))
            .build();
    private static final ThreadLocal<Integer> PENDING_PORT = new ThreadLocal<>();
    private static final Object BRIDGE_LOCK = new Object();

    private static volatile URI wsUri = DEFAULT_WS_URI;
    private static volatile URI healthUri = DEFAULT_HEALTH_URI;
    private static volatile BooleanSupplier enabledCheck = () -> Config.isEnabled(FEATURE_NAME);
    private static volatile long retryAfterMs;
    private static volatile long healthyUntilMs;
    private static volatile ServerSocket bridgeSocket;
    private static volatile int bridgePort = -1;
    private static Boolean lastUsedMirror;

    private HadesRelay() {}

    public static void removeOldFiles() {
        Path folder = FabricLoader.getInstance().getConfigDir().resolve("WynnRunica");
        try {
            Files.deleteIfExists(folder.resolve("athena-relay.txt"));
            Files.deleteIfExists(folder.resolve("hades-relay.txt"));
        } catch (IOException e) {
            System.out.println("[WynnRunica] не удалось удалить старые файлы зеркал: " + e.getMessage());
        }
    }

    public static String host(String original) {
        PENDING_PORT.remove();
        if (!HADES_HOST.equals(original)) return original;
        if (!enabledCheck.getAsBoolean()) {
            logState(false, "[WynnRunica] зеркало Hades выключено в настройках, соединение идёт напрямую");
            return original;
        }
        if (!mirrorAvailable()) {
            logState(false, "[WynnRunica] зеркало Hades недоступно, соединение идёт напрямую");
            return original;
        }
        int localPort = ensureBridgeStarted();
        if (localPort <= 0) {
            markUnavailable();
            logState(false, "[WynnRunica] не удалось запустить локальный мост Hades, соединение идёт напрямую");
            return original;
        }
        PENDING_PORT.set(localPort);
        logState(true, "[WynnRunica] Hades идёт через защищённое зеркало " + wsUri.getHost());
        return LOOPBACK_HOST;
    }

    public static int port(int original) {
        Integer port = PENDING_PORT.get();
        PENDING_PORT.remove();
        if (port != null && port > 0) return port;
        return original;
    }

    private static void logState(boolean mirror, String message) {
        if (lastUsedMirror == null || mirror != lastUsedMirror) {
            lastUsedMirror = mirror;
            System.out.println(message);
        }
    }

    private static boolean mirrorAvailable() {
        long now = System.currentTimeMillis();
        if (now < retryAfterMs) return false;
        if (now < healthyUntilMs) return true;
        try {
            HttpRequest request = HttpRequest.newBuilder(healthUri)
                    .timeout(Duration.ofMillis(PROBE_TIMEOUT_MS))
                    .GET()
                    .build();
            HttpResponse<Void> response = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.discarding());
            if (response.statusCode() == 200) {
                healthyUntilMs = System.currentTimeMillis() + HEALTH_CACHE_MS;
                return true;
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return false;
        } catch (Exception ignored) {
        }
        markUnavailable();
        return false;
    }

    private static void markUnavailable() {
        healthyUntilMs = 0L;
        retryAfterMs = System.currentTimeMillis() + FAILURE_COOLDOWN_MS;
    }

    private static int ensureBridgeStarted() {
        if (bridgePort > 0 && bridgeSocket != null && !bridgeSocket.isClosed()) {
            return bridgePort;
        }
        synchronized (BRIDGE_LOCK) {
            if (bridgePort > 0 && bridgeSocket != null && !bridgeSocket.isClosed()) {
                return bridgePort;
            }
            try {
                ServerSocket server = new ServerSocket(0, 8, InetAddress.getLoopbackAddress());
                bridgeSocket = server;
                bridgePort = server.getLocalPort();
                Thread acceptThread = new Thread(() -> acceptLoop(server), "WynnRunica-HadesBridge");
                acceptThread.setDaemon(true);
                acceptThread.start();
                return bridgePort;
            } catch (IOException e) {
                return -1;
            }
        }
    }

    private static void acceptLoop(ServerSocket server) {
        while (!server.isClosed()) {
            try {
                Socket client = server.accept();
                client.setTcpNoDelay(true);
                Thread tunnelThread = new Thread(() -> pumpTunnel(client), "WynnRunica-HadesTunnel");
                tunnelThread.setDaemon(true);
                tunnelThread.start();
            } catch (IOException e) {
                if (server.isClosed()) return;
            }
        }
    }

    private static void pumpTunnel(Socket client) {
        WebSocket webSocket = null;
        try {
            OutputStream tcpOut = client.getOutputStream();
            Object writeLock = new Object();
            WebSocket.Listener listener = new WebSocket.Listener() {
                @Override
                public CompletionStage<?> onBinary(WebSocket ws, ByteBuffer data, boolean last) {
                    byte[] bytes = new byte[data.remaining()];
                    data.get(bytes);
                    synchronized (writeLock) {
                        try {
                            tcpOut.write(bytes);
                            tcpOut.flush();
                        } catch (IOException e) {
                            closeQuietly(client);
                            ws.abort();
                            return null;
                        }
                    }
                    ws.request(1);
                    return null;
                }

                @Override
                public CompletionStage<?> onClose(WebSocket ws, int statusCode, String reason) {
                    closeQuietly(client);
                    return null;
                }

                @Override
                public void onError(WebSocket ws, Throwable error) {
                    closeQuietly(client);
                }
            };

            webSocket = HTTP_CLIENT.newWebSocketBuilder()
                    .connectTimeout(Duration.ofSeconds(4))
                    .buildAsync(wsUri, listener)
                    .get(5, TimeUnit.SECONDS);

            InputStream tcpIn = client.getInputStream();
            byte[] buffer = new byte[16384];
            int read;
            while ((read = tcpIn.read(buffer)) != -1) {
                if (read == 0) continue;
                byte[] copy = Arrays.copyOf(buffer, read);
                webSocket.sendBinary(ByteBuffer.wrap(copy), true).get(10, TimeUnit.SECONDS);
            }
        } catch (Exception e) {
            if (webSocket == null) markUnavailable();
        } finally {
            if (webSocket != null) {
                try {
                    webSocket.sendClose(WebSocket.NORMAL_CLOSURE, "").get(1, TimeUnit.SECONDS);
                } catch (Exception ignored) {
                    webSocket.abort();
                }
            }
            closeQuietly(client);
        }
    }

    private static void closeQuietly(Socket socket) {
        if (socket == null) return;
        try {
            socket.close();
        } catch (IOException ignored) {
        }
    }

    static void configureForTest(URI customWsUri, URI customHealthUri, BooleanSupplier customEnabledCheck) {
        wsUri = customWsUri;
        healthUri = customHealthUri;
        enabledCheck = customEnabledCheck;
        retryAfterMs = 0L;
        healthyUntilMs = 0L;
        lastUsedMirror = null;
        PENDING_PORT.remove();
    }

    static void resetForTest() {
        synchronized (BRIDGE_LOCK) {
            if (bridgeSocket != null) {
                try {
                    bridgeSocket.close();
                } catch (IOException ignored) {
                }
                bridgeSocket = null;
                bridgePort = -1;
            }
        }
        wsUri = DEFAULT_WS_URI;
        healthUri = DEFAULT_HEALTH_URI;
        enabledCheck = () -> Config.isEnabled(FEATURE_NAME);
        retryAfterMs = 0L;
        healthyUntilMs = 0L;
        lastUsedMirror = null;
        PENDING_PORT.remove();
    }
}
