package inc.fun.joyride.skydive;

/** A local recognition hint, never authentication or an action grant. */
public final class WakePolicy {
    public static final java.util.List<String> NAMES=java.util.Collections.unmodifiableList(
        java.util.Arrays.asList("joy","sam","ben","max","lily","luna","alex","dan","maya","jack","rose"));
    public static String safe(String name){return NAMES.contains(name)?name:"joy";}
    public static String grammar(String name){return "[\"hey "+safe(name)+"\",\"[unk]\"]";}
    public static final long MAX_LISTEN_MS = 60L * 60 * 1000;
    private static final double MIN_CONF = 0.85;
    private WakePolicy() {}
    public static boolean matches(String name,String text, String[] words, double[] conf) {
        if (!NAMES.contains(name) || !("hey "+name).equals(text) || words == null || conf == null ||
                words.length != 2 || conf.length != 2 ||
                !"hey".equals(words[0]) || !name.equals(words[1])) return false;
        for (double c : conf) if (!Double.isFinite(c) || c < MIN_CONF || c > 1.0) return false;
        return true;
    }
    public static boolean usable(long started, long deadline, long now) {
        return started >= 0 && deadline > started && deadline - started <= MAX_LISTEN_MS &&
            now >= started && now < deadline;
    }
}
