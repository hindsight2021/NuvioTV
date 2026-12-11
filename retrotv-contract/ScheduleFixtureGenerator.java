import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public final class ScheduleFixtureGenerator {

    private ScheduleFixtureGenerator() {
    }

    public static void main(String[] args) throws IOException {
        if (args.length != 1) {
            System.err.println("usage: ScheduleFixtureGenerator <output-path>");
            System.exit(2);
        }
        Path out = Paths.get(args[0]);
        Path parent = out.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        String json = buildJson();
        try (OutputStream os = Files.newOutputStream(out)) {
            os.write(json.getBytes(StandardCharsets.UTF_8));
        }
    }

    private static String buildJson() {
        StringBuilder sb = new StringBuilder(4096);
        sb.append('{');
        sb.append("\"schema_version\":1,");
        sb.append("\"timezone\":\"America/Moncton\",");
        sb.append("\"schedule_cases\":[");

        boolean first = true;

        // Case 1: channel "a", clips c0,c1,c2 duration 10 each, now 0
        first = appendCase(sb, first, "a_basic", "a",
                new String[]{"c0", "c1", "c2"},
                new int[]{10, 10, 10},
                0L,
                new String[]{});

        // Case 2: same with dead ids c0,c1 (all three)
        first = appendCase(sb, first, "a_dead_all", "a",
                new String[]{"c0", "c1", "c2"},
                new int[]{10, 10, 10},
                0L,
                new String[]{"c0", "c1", "c2"});

        // Case 3: a at now=-13289L exact cycle boundary
        first = appendCase(sb, first, "a_cycle_boundary", "a",
                new String[]{"c0", "c1", "c2"},
                new int[]{10, 10, 10},
                -13289L,
                new String[]{});

        // Case 4: a at now=-3289L exact next clip boundary
        first = appendCase(sb, first, "a_next_clip_boundary", "a",
                new String[]{"c0", "c1", "c2"},
                new int[]{10, 10, 10},
                -3289L,
                new String[]{});

        // Case 5: channel "tv-\uD83D\uDCFA" clips one10,two20,three30 now 1796500800123L
        first = appendCase(sb, first, "tv_emoji", "tv-\uD83D\uDCFA",
                new String[]{"one", "two", "three"},
                new int[]{10, 20, 30},
                1796500800123L,
                new String[]{});

        // Case 6: channel "min" clips zero0,five5 now 0
        first = appendCase(sb, first, "min_durations", "min",
                new String[]{"zero", "five"},
                new int[]{0, 5},
                0L,
                new String[]{});

        // Case 7: channel "long" single movie 10800 seconds, now computed so seek = 40 min
        long movieIdHash = ((long) "long".hashCode()) & 0x7fffffffL;
        long nowLong = 2400000L - (movieIdHash * 137L);
        first = appendCase(sb, first, "long_movie", "long",
                new String[]{"movie"},
                new int[]{10800},
                nowLong,
                new String[]{});

        // Case 8: empty channel clips[] now 0 expected null
        first = appendCase(sb, first, "empty_channel", "empty",
                new String[]{},
                new int[]{},
                0L,
                new String[]{});

        sb.append(']');
        sb.append('}');
        return sb.toString();
    }

    private static boolean appendCase(StringBuilder sb, boolean first, String name, String channelId,
                                      String[] ids, int[] durationsSec, long nowMs, String[] deadIds) {
        if (!first) {
            sb.append(',');
        }
        sb.append('{');
        sb.append("\"name\":");
        appendJsonString(sb, name);
        sb.append(',');
        sb.append("\"channel\":{");
        sb.append("\"id\":");
        appendJsonString(sb, channelId);
        sb.append(',');
        sb.append("\"clips\":[");
        for (int i = 0; i < ids.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append('{');
            sb.append("\"youtube_id\":");
            appendJsonString(sb, ids[i]);
            sb.append(',');
            sb.append("\"duration_sec\":");
            sb.append(durationsSec[i]);
            sb.append('}');
        }
        sb.append("]},");
        sb.append("\"now_ms\":");
        sb.append(nowMs);
        sb.append(',');
        sb.append("\"dead_ids\":[");
        for (int i = 0; i < deadIds.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            appendJsonString(sb, deadIds[i]);
        }
        sb.append("],");
        sb.append("\"expected\":");
        appendExpected(sb, channelId, ids, durationsSec, nowMs);
        sb.append('}');
        return false;
    }

    private static void appendExpected(StringBuilder sb, String channelId, String[] ids, int[] durationsSec, long nowMs) {
        if (ids.length == 0) {
            sb.append("null");
            return;
        }
        long[] durationsMs = new long[ids.length];
        long total = 0L;
        for (int i = 0; i < ids.length; i++) {
            long d = Math.max(1000L, ((long) durationsSec[i]) * 1000L);
            durationsMs[i] = d;
            total += d;
        }
        long seedOffset = (((long) channelId.hashCode()) & 0x7fffffffL) * 137L;
        long offset = Math.floorMod(nowMs + seedOffset, total);
        int clipIndex = 0;
        long acc = 0L;
        for (int i = 0; i < durationsMs.length; i++) {
            if (offset < acc + durationsMs[i]) {
                clipIndex = i;
                break;
            }
            acc += durationsMs[i];
        }
        long seekMs = offset - acc;
        long remainingMs = durationsMs[clipIndex] - seekMs;
        String youtubeId = ids[clipIndex];
        String nextYoutubeId = ids[(clipIndex + 1) % ids.length];

        sb.append('{');
        sb.append("\"clip_index\":");
        sb.append(clipIndex);
        sb.append(',');
        sb.append("\"youtube_id\":");
        appendJsonString(sb, youtubeId);
        sb.append(',');
        sb.append("\"seek_ms\":");
        sb.append(seekMs);
        sb.append(',');
        sb.append("\"remaining_ms\":");
        sb.append(remainingMs);
        sb.append(',');
        sb.append("\"next_youtube_id\":");
        appendJsonString(sb, nextYoutubeId);
        sb.append('}');
    }

    private static void appendJsonString(StringBuilder sb, String s) {
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"':
                    sb.append("\\\"");
                    break;
                case '\\':
                    sb.append("\\\\");
                    break;
                case '\b':
                    sb.append("\\b");
                    break;
                case '\f':
                    sb.append("\\f");
                    break;
                case '\n':
                    sb.append("\\n");
                    break;
                case '\r':
                    sb.append("\\r");
                    break;
                case '\t':
                    sb.append("\\t");
                    break;
                default:
                    if (c < 0x20) {
                        appendUnicodeEscape(sb, c);
                    } else if (Character.isHighSurrogate(c)) {
                        if (i + 1 < s.length() && Character.isLowSurrogate(s.charAt(i + 1))) {
                            char low = s.charAt(i + 1);
                            appendUnicodeEscape(sb, c);
                            appendUnicodeEscape(sb, low);
                            i++;
                        } else {
                            appendUnicodeEscape(sb, c);
                        }
                    } else if (Character.isLowSurrogate(c)) {
                        appendUnicodeEscape(sb, c);
                    } else {
                        sb.append(c);
                    }
                    break;
            }
        }
        sb.append('"');
    }

    private static void appendUnicodeEscape(StringBuilder sb, char c) {
        sb.append("\\u");
        String hex = Integer.toHexString(c);
        for (int k = hex.length(); k < 4; k++) {
            sb.append('0');
        }
        sb.append(hex);
    }
}
