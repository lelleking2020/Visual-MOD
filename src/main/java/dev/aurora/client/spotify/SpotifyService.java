package dev.aurora.client.spotify;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;
import dev.aurora.client.AuroraClient;
import dev.aurora.client.gui.Notifications;
import dev.aurora.client.modules.hud.SpotifyHud;
import dev.aurora.client.modules.settings.SpotifyAccount;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;
import java.util.StringJoiner;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Official Spotify Web API integration using Authorization Code + PKCE.
 * The user registers their own (free) Spotify developer app and pastes its Client ID;
 * no client secret is ever needed or stored.
 */
public final class SpotifyService {
    public static final String REDIRECT_URI = "http://127.0.0.1:8888/callback";
    private static final String SCOPES = "user-read-currently-playing user-read-playback-state";
    public static final Identifier COVER_ID = Identifier.of(AuroraClient.MOD_ID, "spotify_cover");
    private static final SpotifyService INSTANCE = new SpotifyService();

    public static SpotifyService get() { return INSTANCE; }

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    private ScheduledExecutorService executor;
    private HttpServer callbackServer;

    private volatile String accessToken;
    private volatile long accessExpiresAt;
    private volatile String refreshToken;
    private volatile String clientId;
    private volatile String status = "Not connected";

    /** Snapshot of the current playback, swapped atomically. */
    public record Track(String title, String artist, String album, long durationMs, long progressMs,
                        long fetchedAt, boolean playing, String coverUrl) {
        public long progressNow() {
            if (!playing) return progressMs;
            return Math.min(durationMs, progressMs + (System.currentTimeMillis() - fetchedAt));
        }
    }

    private volatile Track track;
    private volatile String loadedCoverUrl;
    private volatile boolean coverReady;

    private SpotifyService() {}

    public Track track() { return track; }
    public boolean coverReady() { return coverReady; }
    public String status() { return status; }
    public boolean connected() { return refreshToken != null; }

    private Path tokenFile() { return AuroraClient.config().root().resolve("spotify.json"); }

    public void start() {
        executor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "Aurora-Spotify");
            t.setDaemon(true);
            return t;
        });
        loadTokens();
        executor.scheduleWithFixedDelay(this::pollSafe, 2, 1, TimeUnit.SECONDS);
    }

    public void shutdown() {
        if (executor != null) executor.shutdownNow();
        stopServer();
    }

    // ---------------------------------------------------------------- auth

    public void connect(String clientId) {
        if (clientId == null || clientId.isBlank()) {
            status = "Paste your Spotify Client ID first";
            Notifications.push("Spotify", status, false);
            return;
        }
        this.clientId = clientId.trim();
        String verifier = randomVerifier();
        String challenge = challenge(verifier);
        String state = randomVerifier().substring(0, 16);

        try {
            stopServer();
            callbackServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 8888), 0);
            callbackServer.createContext("/callback", exchange -> {
                Map<String, String> q = parseQuery(exchange.getRequestURI().getRawQuery());
                String body;
                if (q.containsKey("code") && state.equals(q.get("state"))) {
                    body = "<html><body style='background:#0e0f14;color:#eee;font-family:sans-serif;text-align:center;padding-top:80px'>"
                            + "<h2>Aurora is connected to Spotify</h2><p>You can close this tab and return to Minecraft.</p></body></html>";
                    String code = q.get("code");
                    executor.execute(() -> exchangeCode(code, verifier));
                } else {
                    body = "<html><body><h2>Spotify login failed</h2><p>" + q.getOrDefault("error", "unknown error") + "</p></body></html>";
                    status = "Login cancelled";
                }
                byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "text/html; charset=utf-8");
                exchange.sendResponseHeaders(200, bytes.length);
                try (OutputStream os = exchange.getResponseBody()) { os.write(bytes); }
                executor.schedule(this::stopServer, 1, TimeUnit.SECONDS);
            });
            callbackServer.start();
        } catch (Exception e) {
            status = "Port 8888 is busy";
            AuroraClient.LOGGER.error("Spotify callback server failed", e);
            Notifications.push("Spotify", status, false);
            return;
        }

        String url = "https://accounts.spotify.com/authorize"
                + "?client_id=" + enc(this.clientId)
                + "&response_type=code"
                + "&redirect_uri=" + enc(REDIRECT_URI)
                + "&scope=" + enc(SCOPES)
                + "&state=" + enc(state)
                + "&code_challenge_method=S256"
                + "&code_challenge=" + enc(challenge);
        status = "Waiting for browser login...";
        Util.getOperatingSystem().open(URI.create(url));
    }

    public void disconnect() {
        accessToken = null;
        refreshToken = null;
        track = null;
        status = "Not connected";
        try { Files.deleteIfExists(tokenFile()); } catch (Exception ignored) {}
    }

    private void exchangeCode(String code, String verifier) {
        try {
            JsonObject r = tokenRequest(Map.of(
                    "grant_type", "authorization_code",
                    "code", code,
                    "redirect_uri", REDIRECT_URI,
                    "client_id", clientId,
                    "code_verifier", verifier));
            applyTokens(r);
            status = "Connected";
            Notifications.push("Spotify", "Connected", true);
        } catch (Exception e) {
            status = "Token exchange failed";
            AuroraClient.LOGGER.error("Spotify token exchange failed", e);
        }
    }

    private void refresh() throws Exception {
        JsonObject r = tokenRequest(Map.of(
                "grant_type", "refresh_token",
                "refresh_token", refreshToken,
                "client_id", clientId));
        applyTokens(r);
    }

    private JsonObject tokenRequest(Map<String, String> form) throws Exception {
        StringJoiner body = new StringJoiner("&");
        form.forEach((k, v) -> body.add(enc(k) + "=" + enc(v)));
        HttpRequest req = HttpRequest.newBuilder(URI.create("https://accounts.spotify.com/api/token"))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                .build();
        HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() != 200) throw new IllegalStateException("Token endpoint " + res.statusCode() + ": " + res.body());
        return JsonParser.parseString(res.body()).getAsJsonObject();
    }

    private void applyTokens(JsonObject r) {
        accessToken = r.get("access_token").getAsString();
        accessExpiresAt = System.currentTimeMillis() + r.get("expires_in").getAsLong() * 1000L - 30_000L;
        if (r.has("refresh_token")) refreshToken = r.get("refresh_token").getAsString();
        saveTokens();
    }

    private void saveTokens() {
        try {
            JsonObject o = new JsonObject();
            o.addProperty("client_id", clientId);
            o.addProperty("refresh_token", refreshToken);
            Files.createDirectories(tokenFile().getParent());
            Files.writeString(tokenFile(), o.toString(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            AuroraClient.LOGGER.warn("Could not save Spotify token", e);
        }
    }

    private void loadTokens() {
        try {
            if (!Files.exists(tokenFile())) return;
            JsonObject o = JsonParser.parseString(Files.readString(tokenFile(), StandardCharsets.UTF_8)).getAsJsonObject();
            clientId = o.get("client_id").getAsString();
            refreshToken = o.get("refresh_token").getAsString();
            status = "Connected";
        } catch (Exception e) {
            AuroraClient.LOGGER.warn("Could not read Spotify token", e);
        }
    }

    private void stopServer() {
        if (callbackServer != null) {
            callbackServer.stop(0);
            callbackServer = null;
        }
    }

    // ---------------------------------------------------------------- polling

    private void pollSafe() {
        try {
            poll();
        } catch (Exception e) {
            AuroraClient.LOGGER.debug("Spotify poll failed", e);
        }
    }

    private void poll() throws Exception {
        if (!AuroraClient.ready() || refreshToken == null || clientId == null) return;
        SpotifyHud hud = AuroraClient.modules().get(SpotifyHud.class);
        if (hud == null || !hud.isEnabled()) return;
        SpotifyAccount acc = AuroraClient.modules().get(SpotifyAccount.class);
        long interval = acc != null ? (long) (acc.pollSeconds.get() * 1000) : 1000;
        Track t = track;
        if (t != null && System.currentTimeMillis() - t.fetchedAt() < interval) return;

        if (accessToken == null || System.currentTimeMillis() > accessExpiresAt) refresh();

        HttpRequest req = HttpRequest.newBuilder(URI.create("https://api.spotify.com/v1/me/player/currently-playing?additional_types=track,episode"))
                .timeout(Duration.ofSeconds(8))
                .header("Authorization", "Bearer " + accessToken)
                .GET().build();
        HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
        int code = res.statusCode();
        if (code == 204 || res.body() == null || res.body().isBlank()) {
            track = null;
            status = "Connected (nothing playing)";
            return;
        }
        if (code == 401) { accessToken = null; return; }
        if (code == 429) { Thread.sleep(5000); return; }
        if (code != 200) { status = "Spotify API error " + code; return; }

        JsonObject root = JsonParser.parseString(res.body()).getAsJsonObject();
        JsonElement itemEl = root.get("item");
        if (itemEl == null || itemEl.isJsonNull()) { track = null; status = "Connected (ad or private session)"; return; }
        JsonObject item = itemEl.getAsJsonObject();

        String title = str(item, "name");
        String artist;
        String album;
        JsonArray images;
        if (item.has("artists")) {
            StringJoiner sj = new StringJoiner(", ");
            for (JsonElement a : item.getAsJsonArray("artists")) sj.add(str(a.getAsJsonObject(), "name"));
            artist = sj.toString();
            JsonObject al = item.getAsJsonObject("album");
            album = str(al, "name");
            images = al.getAsJsonArray("images");
        } else { // podcast episode
            JsonObject show = item.getAsJsonObject("show");
            artist = show != null ? str(show, "publisher") : "";
            album = show != null ? str(show, "name") : "";
            images = item.has("images") ? item.getAsJsonArray("images") : new JsonArray();
        }
        String cover = pickImage(images);
        long duration = item.has("duration_ms") ? item.get("duration_ms").getAsLong() : 0;
        long progress = root.has("progress_ms") && !root.get("progress_ms").isJsonNull() ? root.get("progress_ms").getAsLong() : 0;
        boolean playing = root.has("is_playing") && root.get("is_playing").getAsBoolean();

        track = new Track(title, artist, album, duration, progress, System.currentTimeMillis(), playing, cover);
        status = "Connected";
        if (cover != null && !cover.equals(loadedCoverUrl)) loadCover(cover);
    }

    private static String pickImage(JsonArray images) {
        if (images == null || images.isEmpty()) return null;
        String best = null;
        int bestW = Integer.MAX_VALUE;
        for (JsonElement e : images) {
            JsonObject o = e.getAsJsonObject();
            int w = o.has("width") && !o.get("width").isJsonNull() ? o.get("width").getAsInt() : 300;
            if (w >= 64 && w < bestW) { bestW = w; best = str(o, "url"); }
        }
        return best != null ? best : str(images.get(0).getAsJsonObject(), "url");
    }

    private void loadCover(String url) {
        loadedCoverUrl = url;
        CompletableFuture.runAsync(() -> {
            try {
                HttpResponse<byte[]> res = http.send(HttpRequest.newBuilder(URI.create(url)).GET().build(), HttpResponse.BodyHandlers.ofByteArray());
                BufferedImage src = ImageIO.read(new ByteArrayInputStream(res.body()));
                if (src == null) return;
                int size = 64;
                BufferedImage scaled = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
                java.awt.Graphics2D g = scaled.createGraphics();
                g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g.drawImage(src, 0, 0, size, size, null);
                g.dispose();
                int[] argb = scaled.getRGB(0, 0, size, size, null, 0, size);
                MinecraftClient.getInstance().execute(() -> {
                    NativeImage img = new NativeImage(size, size, false);
                    for (int y = 0; y < size; y++)
                        for (int x = 0; x < size; x++)
                            img.setColorArgb(x, y, argb[y * size + x] | 0xFF000000);
                    NativeImageBackedTexture tex = new NativeImageBackedTexture(() -> "aurora_spotify_cover", img);
                    MinecraftClient.getInstance().getTextureManager().registerTexture(COVER_ID, tex);
                    coverReady = true;
                });
            } catch (Exception e) {
                AuroraClient.LOGGER.debug("Cover download failed", e);
            }
        }, executor);
    }

    // ---------------------------------------------------------------- utils

    private static String str(JsonObject o, String key) {
        return o != null && o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString() : "";
    }

    private static String enc(String s) { return URLEncoder.encode(s, StandardCharsets.UTF_8); }

    private static Map<String, String> parseQuery(String raw) {
        java.util.HashMap<String, String> m = new java.util.HashMap<>();
        if (raw == null) return m;
        for (String part : raw.split("&")) {
            int i = part.indexOf('=');
            if (i > 0) m.put(java.net.URLDecoder.decode(part.substring(0, i), StandardCharsets.UTF_8),
                    java.net.URLDecoder.decode(part.substring(i + 1), StandardCharsets.UTF_8));
        }
        return m;
    }

    private static String randomVerifier() {
        String chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~";
        SecureRandom r = new SecureRandom();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 64; i++) sb.append(chars.charAt(r.nextInt(chars.length())));
        return sb.toString();
    }

    private static String challenge(String verifier) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
