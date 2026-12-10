package id.veridian.signify.app.clienting;

import java.util.Arrays;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Whether the client requires a minimum KERIA version, and which one. KERIA satisfies a minimum
 * with the same major version when it is not older, ignoring rc and build.
 */
public final class KeriaVersionCheck {
    /** The oldest KERIA this library works with. */
    public static final String MIN_KERIA_VERSION = "1.0.0";

    private static final Pattern VERSION = Pattern.compile("(\\d{1,9})\\.(\\d{1,9})\\.(\\d{1,9})(?:[-+].*)?");

    private final String minimum;

    private KeriaVersionCheck(String minimum) {
        this.minimum = minimum;
    }

    /**
     * No check, for a KERIA without versioning.
     */
    public static KeriaVersionCheck disabled() {
        return new KeriaVersionCheck(null);
    }

    /**
     * Requires {@link #MIN_KERIA_VERSION}.
     */
    public static KeriaVersionCheck enabled() {
        return new KeriaVersionCheck(MIN_KERIA_VERSION);
    }

    /**
     * Requires a newer KERIA than this library does, for a client that relies on newer KERIA behaviour.
     *
     * @throws IllegalArgumentException if the minimum is below {@link #MIN_KERIA_VERSION} or in another major version
     */
    public static KeriaVersionCheck atLeast(String minimum) {
        if (!satisfies(minimum, MIN_KERIA_VERSION)) {
            throw new IllegalArgumentException(String.format(
                "minimum KERIA version %s must be %s or higher, with the same major version",
                minimum, MIN_KERIA_VERSION));
        }
        return new KeriaVersionCheck(minimum);
    }

    public boolean isEnabled() {
        return minimum != null;
    }

    /** Empty when disabled. */
    public Optional<String> minimum() {
        return Optional.ofNullable(minimum);
    }

    /**
     * Whether a KERIA version passes the check.
     */
    public boolean accepts(String version) {
        return minimum == null || satisfies(version, minimum);
    }

    /**
     * Whether a KERIA version has a newer major version than the minimum, so that the client has to be updated.
     */
    public boolean isNewerMajor(String version) {
        int[] keria = parse(version);
        int[] required = parse(minimum);
        return keria != null && required != null && keria[0] > required[0];
    }

    private static boolean satisfies(String version, String minimum) {
        int[] keria = parse(version);
        int[] required = parse(minimum);
        return keria != null && required != null
                && keria[0] == required[0]
                && Arrays.compare(keria, required) >= 0;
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
