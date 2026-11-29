package dev.flowerclient.music;

/** A snapshot of the track playing now, with interpolated playback position. */
public final class NowPlaying {
    public final String id, title, artist, album;
    public final long durationMs;
    private final long posAtFetchMs;   // -1 when the source has no position (e.g. Last.fm)
    public final boolean playing;
    private final long fetchedNanos;

    public NowPlaying(String id, String title, String artist, String album, long durationMs, long posMs, boolean playing) {
        this.id = id;
        this.title = title == null ? "" : title;
        this.artist = artist == null ? "" : artist;
        this.album = album == null ? "" : album;
        this.durationMs = durationMs;
        this.posAtFetchMs = posMs;
        this.playing = playing;
        this.fetchedNanos = System.nanoTime();
    }

    /** Estimated current position in ms (advances while playing), or -1 if unknown. */
    public long position() {
        if (posAtFetchMs < 0) return -1;
        long p = posAtFetchMs + (playing ? (System.nanoTime() - fetchedNanos) / 1_000_000L : 0);
        return durationMs > 0 ? Math.min(p, durationMs) : p;
    }

    public boolean hasPosition() { return posAtFetchMs >= 0; }

    /** Stable key for detecting a track change. */
    public String key() { return (title + "|" + artist).toLowerCase(); }
}
