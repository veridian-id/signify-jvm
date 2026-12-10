package id.veridian.signify.exception;

import java.util.Optional;

/**
 * KERIA and this client do not agree on a version. Retrying fails again until what
 * {@link #getReason()} names is changed.
 */
public class KeriaVersionException extends SignifyException {

    public enum Reason {
        /** KERIA is older than the minimum of the client, so KERIA has to be updated. */
        KERIA_OUTDATED,
        /** KERIA moved to a newer major version, so the client has to be updated. */
        CLIENT_OUTDATED,
        /** KERIA is from before versioning, so it cannot be used with a minimum. */
        KERIA_UNVERSIONED,
        /** KERIA requires a minimum version, and the client was created without one. */
        MINIMUM_REQUIRED
    }

    private final Reason reason;
    private final String agentVersion;
    private final String minKeriaVersion;

    private KeriaVersionException(String message, Reason reason, String agentVersion, String minKeriaVersion) {
        super(message);
        this.reason = reason;
        this.agentVersion = agentVersion;
        this.minKeriaVersion = minKeriaVersion;
    }

    public static KeriaVersionException keriaOutdated(String agentVersion, String minKeriaVersion) {
        return incompatible(Reason.KERIA_OUTDATED, agentVersion, minKeriaVersion);
    }

    public static KeriaVersionException clientOutdated(String agentVersion, String minKeriaVersion) {
        return incompatible(Reason.CLIENT_OUTDATED, agentVersion, minKeriaVersion);
    }

    private static KeriaVersionException incompatible(Reason reason, String agentVersion, String minKeriaVersion) {
        return new KeriaVersionException(
                String.format("Incompatible KERIA version %s (requires %s)", agentVersion, minKeriaVersion),
                reason,
                agentVersion,
                minKeriaVersion);
    }

    /**
     * @param minKeriaVersion null if the client has no minimum and only asked for the version
     */
    public static KeriaVersionException unversioned(String minKeriaVersion) {
        return new KeriaVersionException(
                minKeriaVersion != null
                        ? String.format("KERIA does not report a version (requires %s)", minKeriaVersion)
                        : "KERIA does not report a version",
                Reason.KERIA_UNVERSIONED,
                null,
                minKeriaVersion);
    }

    public static KeriaVersionException minimumRequired(String agentVersion) {
        return new KeriaVersionException(
                String.format("KERIA %s requires a minimum KERIA version from the client", agentVersion),
                Reason.MINIMUM_REQUIRED,
                agentVersion,
                null);
    }

    public Reason getReason() {
        return reason;
    }

    /** Empty for a KERIA from before versioning. */
    public Optional<String> getAgentVersion() {
        return Optional.ofNullable(agentVersion);
    }

    /** Null if the client has no minimum. */
    public String getMinKeriaVersion() {
        return minKeriaVersion;
    }

    /** True if KERIA moved to a newer major version, so the client has to be updated. */
    public boolean isClientOutdated() {
        return reason == Reason.CLIENT_OUTDATED;
    }
}
