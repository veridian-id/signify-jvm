package id.veridian.signify.exception;

import id.veridian.signify.app.clienting.KeriaVersion;

import java.util.Optional;

/**
 * KERIA does not satisfy the minimum version of this client. Retrying fails again until
 * the client or KERIA is updated, see {@link #isClientOutdated()}.
 */
public class KeriaVersionException extends SignifyException {

    private final String agentVersion;
    private final String minKeriaVersion;

    public KeriaVersionException(String agentVersion, String minKeriaVersion) {
        super(minKeriaVersion != null
                ? String.format("Incompatible KERIA version %s (requires %s)",
                        agentVersion != null ? agentVersion : "unknown", minKeriaVersion)
                : String.format("KERIA %s requires a minimum KERIA version from the client",
                        agentVersion != null ? agentVersion : "unknown"));
        this.agentVersion = agentVersion;
        this.minKeriaVersion = minKeriaVersion;
    }

    /** Empty for a KERIA from before versioning. */
    public Optional<String> getAgentVersion() {
        return Optional.ofNullable(agentVersion);
    }

    /** Null if the client has no minimum, while KERIA requires one. */
    public String getMinKeriaVersion() {
        return minKeriaVersion;
    }

    /** True if KERIA moved to a newer major version, so the client has to be updated. */
    public boolean isClientOutdated() {
        return KeriaVersion.isNewerMajor(agentVersion, minKeriaVersion);
    }
}
