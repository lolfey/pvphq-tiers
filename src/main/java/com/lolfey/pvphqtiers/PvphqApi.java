package com.lolfey.pvphqtiers;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Talks to the public pvphq.com REST API. No auth, no key — the site's own
 * frontend hits these same endpoints.
 */
public final class PvphqApi {

    private static final String ENDPOINT = "https://pvphq.com/api/v1/players/by-name/";
    private static final Duration TIMEOUT = Duration.ofSeconds(10);
    private static final long CACHE_TTL_MS = 120_000L;
    private static final int CACHE_MAX = 64;

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(TIMEOUT)
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    /** Insertion-ordered so the oldest entry is the one we evict. */
    private static final Map<String, Cached> CACHE = new LinkedHashMap<>();

    private record Cached(PvphqProfile profile, long fetchedAt) {}

    private PvphqApi() {}

    /** Thrown for "we reached pvphq, it just doesn't know this player". */
    public static class UnknownPlayerException extends RuntimeException {
        public UnknownPlayerException(String name) {
            super("No PVPHQ profile for \"" + name + "\"");
        }
    }

    public static CompletableFuture<PvphqProfile> lookup(String rawName) {
        String name = rawName.trim();
        String key = name.toLowerCase(Locale.ROOT);

        synchronized (CACHE) {
            Cached hit = CACHE.get(key);
            if (hit != null && System.currentTimeMillis() - hit.fetchedAt() < CACHE_TTL_MS) {
                return CompletableFuture.completedFuture(hit.profile());
            }
        }

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(ENDPOINT + URLEncoder.encode(name, StandardCharsets.UTF_8)))
                .timeout(TIMEOUT)
                .header("Accept", "application/json")
                .header("User-Agent", "PVPHQTiers/1.0 (fabric mod)")
                .GET()
                .build();

        return HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .thenApply(response -> {
                    if (response.statusCode() == 404) {
                        throw new UnknownPlayerException(name);
                    }
                    if (response.statusCode() != 200) {
                        throw new IllegalStateException("pvphq.com returned HTTP " + response.statusCode());
                    }
                    PvphqProfile profile = parse(response.body());
                    store(key, profile);
                    return profile;
                });
    }

    private static void store(String key, PvphqProfile profile) {
        synchronized (CACHE) {
            CACHE.put(key, new Cached(profile, System.currentTimeMillis()));
            while (CACHE.size() > CACHE_MAX) {
                CACHE.remove(CACHE.keySet().iterator().next());
            }
        }
    }

    /** Drops every cached profile so the next lookup re-fetches. */
    public static void clearCache() {
        synchronized (CACHE) {
            CACHE.clear();
        }
    }

    private static PvphqProfile parse(String body) {
        JsonElement root = JsonParser.parseString(body);
        if (!root.isJsonObject()) {
            throw new IllegalStateException("Unexpected response from pvphq.com");
        }
        JsonObject json = root.getAsJsonObject();

        String name = string(json, "name", "?");
        UUID uuid = null;
        try {
            String rawUuid = string(json, "uuid", null);
            if (rawUuid != null) {
                uuid = UUID.fromString(rawUuid);
            }
        } catch (IllegalArgumentException ignored) {
            // A malformed uuid only costs us the head icon; keep the rest.
        }

        List<String> regions = new ArrayList<>();
        if (json.has("regions") && json.get("regions").isJsonArray()) {
            JsonArray array = json.getAsJsonArray("regions");
            for (JsonElement element : array) {
                if (element.isJsonPrimitive()) {
                    regions.add(prettifyRegion(element.getAsString()));
                }
            }
        }

        List<PvphqProfile.Kit> kits = new ArrayList<>();
        if (json.has("ranked") && json.get("ranked").isJsonArray()) {
            for (JsonElement element : json.getAsJsonArray("ranked")) {
                if (!element.isJsonObject()) continue;
                JsonObject entry = element.getAsJsonObject();

                // Kits the player has queued but not placed in come back as
                // "Unranked"; they have no tier to show, so leave them out.
                if (entry.has("unranked") && entry.get("unranked").getAsBoolean()) continue;

                String tier = string(entry, "tier", null);
                if (tier == null || tier.isEmpty() || tier.equalsIgnoreCase("unranked")) continue;

                String gametype = string(entry, "gametype", "");
                kits.add(new PvphqProfile.Kit(
                        gametype,
                        string(entry, "gametypeName", gametype),
                        tier,
                        color(entry, "tierColor", 0xFFFFFFFF),
                        string(entry, "peakTier", null),
                        color(entry, "peakTierColor", 0xFFAAAAAA),
                        entry.has("inactive") && entry.get("inactive").getAsBoolean()
                ));
            }
        }

        return new PvphqProfile(name, uuid, List.copyOf(regions), List.copyOf(kits));
    }

    private static String string(JsonObject object, String key, String fallback) {
        JsonElement element = object.get(key);
        return element != null && element.isJsonPrimitive() ? element.getAsString() : fallback;
    }

    /** Parses the API's {@code #RRGGBB} strings into opaque ARGB. */
    private static int color(JsonObject object, String key, int fallback) {
        String hex = string(object, key, null);
        if (hex == null) return fallback;
        try {
            return 0xFF000000 | Integer.parseInt(hex.replace("#", ""), 16);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    /** {@code "NEW_YORK"} -> {@code "New York"}. */
    private static String prettifyRegion(String raw) {
        String[] words = raw.toLowerCase(Locale.ROOT).split("_");
        StringBuilder out = new StringBuilder();
        for (String word : words) {
            if (word.isEmpty()) continue;
            if (!out.isEmpty()) out.append(' ');
            out.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return out.isEmpty() ? raw : out.toString();
    }
}
