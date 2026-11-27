package br.edu.ucsal.as.scea.shared.web.sanitization;

import java.text.Normalizer;
import java.util.regex.Pattern;

/**
 * Sanitizes text input (GES-06, RNF015).
 *
 * <p>Applied automatically to every {@code String} received by the API (JSON body, query and
 * path parameters):
 * <ol>
 *   <li>normalizes Unicode (NFC), so the same word typed in different ways is equal;</li>
 *   <li>removes invisible control characters (keeps line breaks and tabs);</li>
 *   <li>strips leading and trailing spaces;</li>
 *   <li>turns text that becomes empty into {@code null} ({@code @NotBlank} then reports it).</li>
 * </ol>
 *
 * <p>HTML is kept as typed: removing text between {@code <} and {@code >} would also erase
 * legitimate input (e.g. {@code "Lab 2 <Bloco B>"}) without really stopping XSS. XSS is prevented
 * on output: Angular escapes interpolated values by default.
 *
 * <p>It is an extra layer: it does not replace DTO validation nor parameterized queries.
 * Fields that must not be changed (e.g. passwords) are marked with {@link NoSanitization}.
 */
public final class TextSanitizer {

    private static final Pattern CONTROL_CHARACTER = Pattern.compile("[\\p{Cntrl}&&[^\\r\\n\\t]]");

    private TextSanitizer() {
    }

    public static String sanitize(String value) {
        if (value == null) {
            return null;
        }
        String result = Normalizer.normalize(value, Normalizer.Form.NFC);
        result = CONTROL_CHARACTER.matcher(result).replaceAll("");
        result = result.strip();
        return result.isEmpty() ? null : result;
    }
}
