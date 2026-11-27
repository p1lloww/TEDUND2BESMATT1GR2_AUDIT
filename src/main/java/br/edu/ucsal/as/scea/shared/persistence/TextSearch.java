package br.edu.ucsal.as.scea.shared.persistence;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;

import java.util.Locale;

/**
 * Text filter of the listings (RF020): "contains", ignoring case. The text goes as a bound
 * parameter of the criteria query, never concatenated into the query (RNF015). The wildcards
 * {@code %} and {@code _} the person types are searched as plain characters.
 */
public final class TextSearch {

    private static final char ESCAPE = '\\';

    private TextSearch() {
    }

    public static Predicate containsIgnoreCase(CriteriaBuilder builder, Expression<String> column, String text) {
        String pattern = "%" + escape(text.toLowerCase(Locale.ROOT)) + "%";
        return builder.like(builder.lower(column), pattern, ESCAPE);
    }

    /** The escape character itself goes first, so the backslashes added next are not doubled. */
    static String escape(String text) {
        return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
