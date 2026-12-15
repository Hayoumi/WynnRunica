package com.WynnRunica;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

public class VersionChecker {
    private static final URI RELEASES_URI = URI.create("https://api.github.com/repos/Hayoumi/WynnRunica/releases/latest");
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    public static volatile String latestVersion;
    public static volatile String latestGitUrl;
    public static final String latestModrinthUrl = "https://modrinth.com/mod/wynnrunica/versions";
    public static volatile boolean hasUpdate = false;
    public static final String currentVer = detectCurrentVersion();

    private static String detectCurrentVersion() {
        try {
            return FabricLoader.getInstance()
                    .getModContainer("wynn_runica")
                    .map(c -> c.getMetadata().getVersion().getFriendlyString())
                    .orElse("0.0.0");
        } catch (Throwable ignored) {
            return "0.0.0";
        }
    }

    public static void versionCheck() {
        try {
            HttpRequest request = HttpRequest.newBuilder(RELEASES_URI)
                    .timeout(Duration.ofSeconds(5))
                    .header("User-Agent", "WynnRunica/" + currentVer)
                    .header("Accept", "application/vnd.github+json")
                    .GET()
                    .build();

            HttpResponse<String> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200) return;

            JsonObject fullPage = JsonParser.parseString(response.body()).getAsJsonObject();
            String ver = fullPage.get("tag_name").getAsString();
            latestGitUrl = fullPage.get("html_url").getAsString();
            latestVersion = ver;
            hasUpdate = isNewer(ver, currentVer);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            System.out.println("[WynnRunica] Ошибка проверки версии: " + e.getMessage());
        }
    }

    static boolean isNewer(String candidate, String current) {
        if (candidate == null || current == null) return false;
        int[] a = parseVersion(candidate);
        int[] b = parseVersion(current);
        int len = Math.max(a.length, b.length);
        for (int i = 0; i < len; i++) {
            int av = i < a.length ? a[i] : 0;
            int bv = i < b.length ? b[i] : 0;
            if (av != bv) return av > bv;
        }
        return false;
    }

    private static int[] parseVersion(String raw) {
        String clean = raw.trim();
        if (clean.startsWith("v") || clean.startsWith("V")) clean = clean.substring(1);
        int dash = clean.indexOf('-');
        if (dash >= 0) clean = clean.substring(0, dash);
        int plus = clean.indexOf('+');
        if (plus >= 0) clean = clean.substring(0, plus);
        String[] parts = clean.split("\\.");
        int[] nums = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            try {
                nums[i] = Integer.parseInt(parts[i].replaceAll("[^0-9]", ""));
            } catch (NumberFormatException ignored) {
                nums[i] = 0;
            }
        }
        return nums;
    }
}
