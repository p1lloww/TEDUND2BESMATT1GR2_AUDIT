package br.edu.ucsal.as.scea.shared.pdf;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

class PdfTextWriterTest {

    @Test
    void opensANewPageWhenTheCurrentOneIsFull() throws Exception {
        byte[] bytes = write(writer -> {
            for (int line = 1; line <= 200; line++) {
                writer.line("Linha " + line, 9, false);
            }
        });

        try (PDDocument document = Loader.loadPDF(bytes)) {
            assertThat(document.getNumberOfPages()).isGreaterThan(1);
            assertThat(new PDFTextStripper().getText(document)).contains("Linha 1", "Linha 200");
        }
    }

    @Test
    void wrapsALongLineInsteadOfCuttingIt() throws Exception {
        String text = text(write(writer -> writer.line("palavra ".repeat(40) + "fim", 9, false)));

        assertThat(text.lines().count()).isGreaterThan(1);
        assertThat(text).contains("fim");
    }

    @Test
    void controlCharactersBecomeSpacesAndUnknownCharactersBecomeAQuestionMark() throws Exception {
        String text = text(write(writer -> writer.line("Sala\t101\r\ncom 你 e ação", 9, false)));

        assertThat(text).contains("Sala 101").contains("com ? e ação");
    }

    @Test
    void aNullTextIsAnEmptyLine() throws Exception {
        assertThat(text(write(writer -> writer.line(null, 9, false)))).isBlank();
    }

    private static byte[] write(Content content) throws IOException {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            try (PdfTextWriter writer = new PdfTextWriter(document)) {
                content.write(writer);
            }
            document.save(output);
            return output.toByteArray();
        }
    }

    private static String text(byte[] bytes) throws IOException {
        try (PDDocument document = Loader.loadPDF(bytes)) {
            return new PDFTextStripper().getText(document);
        }
    }

    @FunctionalInterface
    private interface Content {
        void write(PdfTextWriter writer) throws IOException;
    }
}
