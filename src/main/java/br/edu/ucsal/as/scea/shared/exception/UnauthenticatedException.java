package br.edu.ucsal.as.scea.shared.exception;

/**
 * The caller could not be authenticated (HTTP 401).
 *
 * <p>Example: login with wrong e-mail or password. The message must not reveal why the
 * authentication failed (e.g. whether the e-mail has an account).
 */
public class UnauthenticatedException extends BusinessException {

    public UnauthenticatedException(String message) {
        super(message);
    }
}
