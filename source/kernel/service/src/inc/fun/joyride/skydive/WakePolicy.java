package inc.fun.joyride.skydive;

/** A local recognition hint, never authentication or an action grant. */
public final class WakePolicy {
    public static final java.util.List<String> NAMES=java.util.Collections.unmodifiableList(
        java.util.Arrays.asList("joy","sam","ben","max","lily","luna","alex","dan","maya","jack","rose"));
    public static String safe(String name){return NAMES.contains(name)?name:"joy";}
    public static String grammar(String name){return "[\"hey "+safe(name)+"\",\"hi "+safe(name)+"\",\"[unk]\"]";}
    public static final long MAX_LISTEN_MS = 60L * 60 * 1000;
    private static final double MIN_CONF = 0.85;
    private WakePolicy() {}
    public static String candidate(String partial) {
        return partial.trim().replaceAll("^(?:\\[unk\\] +)+|(?: +\\[unk\\])+$","").trim();
    }
    public static boolean matches(String name,String text, String[] words, double[] conf) {
        if (!NAMES.contains(name) || (!("hey "+name).equals(text) && !("hi "+name).equals(text)) || words == null || conf == null ||
                words.length != 2 || conf.length != 2 ||
                !text.equals(words[0]+" "+name) || !name.equals(words[1])) return false;
        for (double c : conf) if (!Double.isFinite(c) || c < 0.65 || c > 1.0) return false;
        return conf[1] >= MIN_CONF && conf[0]+conf[1] >= 1.55;
    }
    public static long remaining(long start,long now) {
        long deadline=start+MAX_LISTEN_MS;
        return usable(start,deadline,now)?deadline-now:0L;
    }
    public static boolean usable(long started, long deadline, long now) {
        return started >= 0 && deadline > started && deadline - started <= MAX_LISTEN_MS &&
            now >= started && now < deadline;
    }
}
