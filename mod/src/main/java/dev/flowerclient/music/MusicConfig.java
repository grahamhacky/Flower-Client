package dev.flowerclient.music;

/** Connection settings, written by the launcher into config/flowerclient.json → "music". */
public final class MusicConfig {
    public static volatile boolean enabled = false;       // driven by the Music module toggle
    public static volatile boolean showLyrics = true;
    public static volatile String source = "";            // "spotify" | "lastfm"
    public static volatile String spotifyClientId = "";
    public static volatile String spotifyRefresh = "";
    public static volatile String lastfmUser = "";
    public static volatile String lastfmKey = "";

    private MusicConfig() {}

    public static boolean configured() {
        if ("spotify".equals(source)) return !spotifyClientId.isEmpty() && !spotifyRefresh.isEmpty();
        if ("lastfm".equals(source)) return !lastfmUser.isEmpty() && !lastfmKey.isEmpty();
        return false;
    }
}
