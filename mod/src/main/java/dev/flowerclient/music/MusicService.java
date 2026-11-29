package dev.flowerclient.music;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * Polls the configured music source (Spotify directly, or Last.fm as a universal
 * bridge for Apple Music / YouTube Music / etc.) and fetches synced lyrics from
 * LRCLIB. Runs on its own daemon thread and never throws into the game.
 */
public final class MusicService {
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(6)).build();

    private static volatile NowPlaying current;
    private static volatile Lyrics lyrics = Lyrics.NONE;
    private static Thread thread;
    private static String lastKey = "";
    private static String spToken;
    private static long spExpiresNanos;

    private MusicService() {}

    public static NowPlaying now() { return current; }
    public static Lyrics lyrics() { return lyrics; }

    public static synchronized void start() {
        if (thread != null) return;
        thread = new Thread(MusicService::loop, "flower-music");
        thread.setDaemon(true);
        thread.start();
    }

    private static void loop() {
        while (true) {
            try {
                if (MusicConfig.enabled && MusicConfig.configured()) poll();
                else { current = null; lyrics = Lyrics.NONE; lastKey = ""; }
            } catch (Throwable ignored) { /* keep the game safe */ }
            try { Thread.sleep(3000); } catch (InterruptedException e) { return; }
        }
    }

    private static void poll() throws Exception {
        NowPlaying np = "spotify".equals(MusicConfig.source) ? pollSpotify() : pollLastfm();
        current = np;
        if (np == null) { lastKey = ""; lyrics = Lyrics.NONE; return; }
        if (!np.key().equals(lastKey)) {
            lastKey = np.key();
            lyrics = fetchLyrics(np);
        }
    }

    // ---------- Spotify ----------
    private static String spotifyToken() throws Exception {
        if (spToken != null && System.nanoTime() < spExpiresNanos) return spToken;
        String body = "grant_type=refresh_token&refresh_token=" + enc(MusicConfig.spotifyRefresh)
                + "&client_id=" + enc(MusicConfig.spotifyClientId);
        HttpRequest req = HttpRequest.newBuilder(URI.create("https://accounts.spotify.com/api/token"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .timeout(Duration.ofSeconds(6))
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        HttpResponse<String> res = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() / 100 != 2) throw new RuntimeException("spotify token " + res.statusCode());
        JsonObject o = JsonParser.parseString(res.body()).getAsJsonObject();
        spToken = o.get("access_token").getAsString();
        long ttl = o.has("expires_in") ? o.get("expires_in").getAsLong() : 3600;
        spExpiresNanos = System.nanoTime() + (ttl - 60) * 1_000_000_000L;
        if (o.has("refresh_token") && !o.get("refresh_token").isJsonNull()) MusicConfig.spotifyRefresh = o.get("refresh_token").getAsString();
        return spToken;
    }

    private static NowPlaying pollSpotify() throws Exception {
        String tok = spotifyToken();
        HttpRequest req = HttpRequest.newBuilder(URI.create("https://api.spotify.com/v1/me/player/currently-playing"))
                .header("Authorization", "Bearer " + tok).timeout(Duration.ofSeconds(6)).GET().build();
        HttpResponse<String> res = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() == 204 || res.body() == null || res.body().isBlank() || res.statusCode() / 100 != 2) return null;
        JsonObject o = JsonParser.parseString(res.body()).getAsJsonObject();
        if (!o.has("item") || o.get("item").isJsonNull()) return null;
        JsonObject item = o.getAsJsonObject("item");
        String title = str(item, "name");
        String id = item.has("id") && !item.get("id").isJsonNull() ? item.get("id").getAsString() : title;
        String artist = "";
        if (item.has("artists") && item.get("artists").isJsonArray() && !item.getAsJsonArray("artists").isEmpty())
            artist = str(item.getAsJsonArray("artists").get(0).getAsJsonObject(), "name");
        String album = item.has("album") ? str(item.getAsJsonObject("album"), "name") : "";
        long dur = item.has("duration_ms") ? item.get("duration_ms").getAsLong() : 0;
        long pos = o.has("progress_ms") && !o.get("progress_ms").isJsonNull() ? o.get("progress_ms").getAsLong() : -1;
        boolean playing = o.has("is_playing") && o.get("is_playing").getAsBoolean();
        return new NowPlaying(id, title, artist, album, dur, pos, playing);
    }

    // ---------- Last.fm (universal) ----------
    private static NowPlaying pollLastfm() throws Exception {
        String url = "https://ws.audioscrobbler.com/2.0/?method=user.getrecenttracks&user="
                + enc(MusicConfig.lastfmUser) + "&api_key=" + enc(MusicConfig.lastfmKey) + "&format=json&limit=1";
        HttpRequest req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(6)).GET().build();
        HttpResponse<String> res = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() / 100 != 2) return null;
        JsonObject o = JsonParser.parseString(res.body()).getAsJsonObject();
        if (!o.has("recenttracks")) return null;
        JsonObject rt = o.getAsJsonObject("recenttracks");
        if (!rt.has("track") || !rt.get("track").isJsonArray()) return null;
        JsonArray arr = rt.getAsJsonArray("track");
        if (arr.isEmpty()) return null;
        JsonObject tr = arr.get(0).getAsJsonObject();
        boolean nowp = tr.has("@attr") && tr.getAsJsonObject("@attr").has("nowplaying")
                && Boolean.parseBoolean(tr.getAsJsonObject("@attr").get("nowplaying").getAsString());
        if (!nowp) return null;
        String title = str(tr, "name");
        String artist = tr.has("artist") ? txt(tr.getAsJsonObject("artist")) : "";
        String album = tr.has("album") ? txt(tr.getAsJsonObject("album")) : "";
        return new NowPlaying(title + "|" + artist, title, artist, album, 0, -1, true);
    }

    // ---------- LRCLIB lyrics ----------
    private static Lyrics fetchLyrics(NowPlaying np) {
        try {
            StringBuilder u = new StringBuilder("https://lrclib.net/api/get?track_name=").append(enc(np.title))
                    .append("&artist_name=").append(enc(np.artist));
            if (!np.album.isEmpty()) u.append("&album_name=").append(enc(np.album));
            if (np.durationMs > 0) u.append("&duration=").append(np.durationMs / 1000);
            HttpRequest req = HttpRequest.newBuilder(URI.create(u.toString()))
                    .header("User-Agent", "FlowerClient (github.com/grahamhacky)")
                    .timeout(Duration.ofSeconds(6)).GET().build();
            HttpResponse<String> res = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() / 100 != 2) return Lyrics.NONE;
            JsonObject o = JsonParser.parseString(res.body()).getAsJsonObject();
            if (o.has("syncedLyrics") && !o.get("syncedLyrics").isJsonNull()) {
                Lyrics ly = Lyrics.parseLrc(o.get("syncedLyrics").getAsString());
                if (ly.synced) return ly;
            }
            return Lyrics.NONE;
        } catch (Throwable t) { return Lyrics.NONE; }
    }

    private static String str(JsonObject o, String k) { return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsString() : ""; }
    private static String txt(JsonObject o) { return o.has("#text") ? o.get("#text").getAsString() : str(o, "name"); }
    private static String enc(String s) { return URLEncoder.encode(s == null ? "" : s, StandardCharsets.UTF_8); }
}
