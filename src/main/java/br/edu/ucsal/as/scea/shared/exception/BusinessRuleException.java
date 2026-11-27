package br.edu.ucsal.as.scea.shared.exception;

/**
 * The request is well formed but breaks a business rule (HTTP 422).
 *
 * <p>Example: {@code throw new BusinessRuleException("institutionId", "A IES informada está inativa.");} (RN008)
 */
public class BusinessRuleException extends BusinessException {

    public BusinessRuleException(String message) {
        super(message);
    }

    public BusinessRuleException(String field, String message) {
        super(field, message);
    }
}
