package br.edu.ucsal.as.scea.shared.exception;

/**
 * The operation conflicts with the current state of the data (HTTP 409).
 *
 * <p>Examples: e-mail already used by another account (RN027), duplicated acronym.
 */
public class ConflictException extends BusinessException {

    public ConflictException(String message) {
        super(message);
    }

    public ConflictException(String field, String message) {
        super(field, message);
    }
}
