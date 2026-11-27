package br.edu.ucsal.as.scea.shared.web.sanitization;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Turns off the automatic sanitization of a DTO field (GES-06).
 *
 * <p>Use it only when the value must arrive exactly as typed, such as passwords (RNF009):
 * {@code record ChangePasswordRequest(@NoSanitization @NotBlank String newPassword) {}}.
 * The value is still checked by Bean Validation.
 */
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface NoSanitization {
}
