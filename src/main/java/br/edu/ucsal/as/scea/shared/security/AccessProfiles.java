package br.edu.ucsal.as.scea.shared.security;

/**
 * Authorization rules by profile, for {@code @PreAuthorize} on the controllers (IDA-03, RNF010, D04).
 *
 * <p>Every controller declares who may call it, at class level or on each method:
 * <pre>
 * &#64;PreAuthorize(AccessProfiles.ADMIN)
 * public class InstitutionController { ... }
 * </pre>
 * The profiles come from the {@code roles} claim of the token (IDA-02) and accumulate: an account
 * with USER and COLLABORATOR passes both rules. {@code ControllerAuthorizationTest} fails the build
 * when a controller has no rule, so a new route is never open by accident.
 */
public final class AccessProfiles {

    /** Administrator: academic structure, professors, profiles, audit and general reports. */
    public static final String ADMIN = "hasRole('ADMIN')";

    /** Collaborator (coordinator of a CA): spaces of the CA and review of its requests (RN015). */
    public static final String COLLABORATOR = "hasRole('COLLABORATOR')";

    /** User (every active professor): own space and software requests and own reports. */
    public static final String USER = "hasRole('USER')";

    /**
     * Administrator or collaborator: data kept by the administrator that the collaborator reads to
     * fill the forms of the CA, such as the list of computer types (ESP-02).
     */
    public static final String ADMIN_OR_COLLABORATOR = "hasAnyRole('ADMIN', 'COLLABORATOR')";

    /** Any logged-in account, whatever the profile: routes about the session itself, such as the logout. */
    public static final String AUTHENTICATED = "isAuthenticated()";

    private AccessProfiles() {
    }
}
