package dev.flowerclient.music;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Parsed timed lyrics (LRC). */
public final class Lyrics {
    public record Line(long timeMs, String text) {}

    public static final Lyrics NONE = new Lyrics(List.of(), false);

    public final List<Line> lines;
    public final boolean synced;

    public Lyrics(List<Line> lines, boolean synced) { this.lines = lines; this.synced = synced; }

    private static final Pattern TAG = Pattern.compile("\\[(\\d+):(\\d+)(?:[.:](\\d+))?\\]");

    public static Lyrics parseLrc(String lrc) {
        if (lrc == null || lrc.isBlank()) return NONE;
        List<Line> out = new ArrayList<>();
        for (String raw : lrc.split("\\r?\\n")) {
            Matcher m = TAG.matcher(raw);
            List<Long> times = new ArrayList<>();
            int end = 0;
            while (m.find()) {
                long mm = Long.parseLong(m.group(1));
                long ss = Long.parseLong(m.group(2));
                long frac = m.group(3) == null ? 0 : Long.parseLong((m.group(3) + "000").substring(0, 3));
                times.add(mm * 60000 + ss * 1000 + frac);
                end = m.end();
            }
            if (times.isEmpty()) continue;
            String text = raw.substring(end).trim();
            for (long t : times) out.add(new Line(t, text));
        }
        out.sort((a, b) -> Long.compare(a.timeMs(), b.timeMs()));
        return out.isEmpty() ? NONE : new Lyrics(out, true);
    }

    /** Index of the line that should be showing at position ms, or -1. */
    public int indexAt(long ms) {
        if (!synced || lines.isEmpty() || ms < 0) return -1;
        int idx = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).timeMs() <= ms) idx = i; else break;
        }
        return idx;
    }

    public String line(int i) { return (i >= 0 && i < lines.size()) ? lines.get(i).text() : ""; }
}
