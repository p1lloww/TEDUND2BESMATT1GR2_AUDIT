package br.edu.ucsal.as.scea.shared.exception;

/**
 * Base class of the exceptions that services throw to refuse an operation (GES-06).
 *
 * <p>The message is shown to the user, so write it in Portuguese (RNF003).
 */
public abstract class BusinessException extends RuntimeException {

    private final String field;

    protected BusinessException(String message) {
        this(null, message);
    }

    protected BusinessException(String field, String message) {
        super(message);
        this.field = field;
    }

    /** Request field the error refers to, or {@code null} for a general error. */
    public String getField() {
        return field;
    }
}
