package br.edu.ucsal.as.scea.shared.exception;

/**
 * The requested resource does not exist (HTTP 404).
 *
 * <p>Example: {@code throw new ResourceNotFoundException("IES não encontrada.");}
 */
public class ResourceNotFoundException extends BusinessException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
