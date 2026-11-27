package br.edu.ucsal.as.scea.shared.pdf;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

import java.io.IOException;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;

/**
 * Writes lines of text into an A4 PDF, top to bottom, wrapping long lines and opening a new page
 * when the current one is full. Each report decides what to write; this class only draws it.
 */
public final class PdfTextWriter implements AutoCloseable {

    private static final float MARGIN = 48;
    private static final float BOTTOM = 48;
    private static final int MAX_CHARS = 96;
    private static final Charset WIN_1252 = Charset.forName("windows-1252");
    private static final PDType1Font REGULAR = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
    private static final PDType1Font BOLD = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);

    private final PDDocument document;
    private PDPageContentStream content;
    private float y;

    public PdfTextWriter(PDDocument document) throws IOException {
        this.document = document;
        newPage();
    }

    public void line(String text, float size, boolean bold) throws IOException {
        for (String part : wrap(safe(text), MAX_CHARS)) {
            ensureRoom(size + 5);
            content.beginText();
            content.setFont(bold ? BOLD : REGULAR, size);
            content.newLineAtOffset(MARGIN, y);
            content.showText(part);
            content.endText();
            y -= size + 5;
        }
    }

    public void gap() throws IOException {
        ensureRoom(10);
        y -= 8;
    }

    private void ensureRoom(float needed) throws IOException {
        if (y - needed < BOTTOM) {
            content.close();
            newPage();
        }
    }

    private void newPage() throws IOException {
        PDPage page = new PDPage(PDRectangle.A4);
        document.addPage(page);
        content = new PDPageContentStream(document, page);
        y = page.getMediaBox().getHeight() - MARGIN;
    }

    @Override
    public void close() throws IOException {
        content.close();
    }

    /**
     * Text the font can draw. Control characters become a space: the API keeps tabs and line
     * breaks in free text (TextSanitizer), and Helvetica has no glyph for them, so one tab in a
     * justification would fail the whole report. Other characters outside the encoding become "?".
     */
    private static String safe(String text) {
        if (text == null) {
            return "";
        }
        StringBuilder result = new StringBuilder();
        text.codePoints().forEach(codePoint -> {
            if (Character.isISOControl(codePoint)) {
                result.append(' ');
                return;
            }
            String character = new String(Character.toChars(codePoint));
            result.append(WIN_1252.newEncoder().canEncode(character) ? character : "?");
        });
        return result.toString();
    }

    private static List<String> wrap(String text, int limit) {
        List<String> lines = new ArrayList<>();
        String remaining = text.strip();
        while (remaining.length() > limit) {
            int split = remaining.lastIndexOf(' ', limit);
            if (split <= 0) {
                split = limit;
            }
            lines.add(remaining.substring(0, split));
            remaining = remaining.substring(split).strip();
        }
        lines.add(remaining);
        return lines;
    }
}
