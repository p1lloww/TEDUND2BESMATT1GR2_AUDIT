package br.edu.ucsal.as.scea.shared.web.sanitization;

import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.InitBinder;

import java.beans.PropertyEditorSupport;

/**
 * Applies {@link TextSanitizer} to query and path parameters ({@code @RequestParam},
 * {@code @PathVariable}, {@code @ModelAttribute}) (GES-06).
 */
@ControllerAdvice
public class RequestParameterSanitizer {

    @InitBinder
    public void registerSanitizer(WebDataBinder binder) {
        binder.registerCustomEditor(String.class, new PropertyEditorSupport() {
            @Override
            public void setAsText(String text) {
                setValue(TextSanitizer.sanitize(text));
            }
        });
    }
}
