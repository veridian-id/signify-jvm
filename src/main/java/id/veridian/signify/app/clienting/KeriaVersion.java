package id.veridian.signify.app.clienting;

import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class KeriaVersion {
    public static final String MIN_KERIA_VERSION = "1.0.0";

    private static final Pattern VERSION = Pattern.compile("(\\d{1,9})\\.(\\d{1,9})\\.(\\d{1,9})(?:[-+].*)?");

    private KeriaVersion() {
    }

    /**
     * Whether a KERIA version has the same major version as the minimum and is not older, ignoring rc and build.
     */
    public static boolean isCompatible(String version, String minimum) {
        int[] keria = parse(version);
        int[] required = parse(minimum);
        return keria != null && required != null
                && keria[0] == required[0]
                && Arrays.compare(keria, required) >= 0;
    }

    /**
     * Whether a KERIA version has a newer major version than the minimum.
     */
    public static boolean isNewerMajor(String version, String minimum) {
        int[] keria = parse(version);
        int[] required = parse(minimum);
        return keria != null && required != null && keria[0] > required[0];
    }

    private static int[] parse(String version) {
        Matcher matcher = VERSION.matcher(version != null ? version : "");
        if (!matcher.matches()) {
            return null;
        }
        return new int[]{
            Integer.parseInt(matcher.group(1)),
            Integer.parseInt(matcher.group(2)),
            Integer.parseInt(matcher.group(3))
        };
    }
}
