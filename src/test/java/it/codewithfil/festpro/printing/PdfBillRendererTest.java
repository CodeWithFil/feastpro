package it.codewithfil.festpro.printing;

import static org.assertj.core.api.Assertions.assertThat;

import it.codewithfil.festpro.festival.PaperFormat;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class PdfBillRendererTest {

    private static final double MM = 72.0 / 25.4;

    private final BillRenderer renderer = new PdfBillRenderer("Europe/Rome");

    private static PaperSpec paper(PaperFormat format) {
        return PaperSpec.of(format, 100, null);
    }

    private static BillDocument bill(String where, PaperSpec paper, List<BillDocument.Row> rows, int covers,
            int coverCents, int discount, int total) {
        return new BillDocument("Sagra di Prova", "Via Roma 1", where, Instant.parse("2027-08-01T19:30:00Z"), rows,
                covers, coverCents, discount, total, paper);
    }

    private static List<BillDocument.Row> rows(int count) {
        var rows = new ArrayList<BillDocument.Row>();
        for (int i = 1; i <= count; i++) {
            rows.add(new BillDocument.Row("Piatto numero " + i, i % 5 == 0 ? "senza sale" : null, 1 + i % 3, 250 + i));
        }
        return rows;
    }

    private static PDDocument open(byte[] pdf) throws IOException {
        return Loader.loadPDF(pdf);
    }

    private static String text(PDDocument doc, int page) throws IOException {
        var stripper = new PDFTextStripper();
        stripper.setStartPage(page);
        stripper.setEndPage(page);
        return stripper.getText(doc);
    }

    private static String flat(String text) {
        return text.replaceAll("\\s+", "");
    }

    @Test
    void roll_isOnePageWithContentHeight() throws Exception {
        var spec = PaperSpec.of(PaperFormat.ROLL_80, null, null);
        try (var shortDoc = open(renderer.render(bill("Tavolo 4", spec, rows(2), 0, 0, 0, 1000)));
                var longDoc = open(renderer.render(bill("Tavolo 4", spec, rows(40), 0, 0, 0, 1000)))) {
            assertThat(shortDoc.getNumberOfPages()).isEqualTo(1);
            assertThat(longDoc.getNumberOfPages()).isEqualTo(1);
            assertThat(shortDoc.getPage(0).getMediaBox().getWidth()).isCloseTo((float) (80 * MM),
                    org.assertj.core.data.Offset.offset(1.5f));
            assertThat(longDoc.getPage(0).getMediaBox().getHeight())
                    .isGreaterThan(shortDoc.getPage(0).getMediaBox().getHeight() * 2);
        }
    }

    @Test
    void a6_fortyLines_splitsAcrossPages_withTableOnEveryPage() throws Exception {
        var spec = PaperSpec.of(PaperFormat.A6, null, null);
        try (var doc = open(renderer.render(bill("Tavolo 12", spec, rows(40), 2, 200, 0, 99999)))) {
            int pages = doc.getNumberOfPages();
            assertThat(pages).isGreaterThan(1);
            for (int i = 1; i <= pages; i++) {
                assertThat(flat(text(doc, i))).contains("Tavolo12").contains("pagina" + i + "di" + pages);
            }
            assertThat(flat(text(doc, pages))).contains("999,99");
            assertThat(flat(text(doc, 1))).doesNotContain("999,99");
        }
    }

    @Test
    void contains_linesCoverDiscountTotalAndNotFiscalNotice() throws Exception {
        var spec = PaperSpec.of(PaperFormat.A5, null, null);
        var rows = List.of(new BillDocument.Row("Gnocchi", "poco sugo", 2, 850));
        try (var doc = open(renderer.render(bill("Tavolo 3", spec, rows, 3, 200, 300, 2 * 850 + 600 - 300)))) {
            var all = flat(text(doc, 1));
            assertThat(all).contains("SagradiProva").contains("ViaRoma1").contains("Tavolo3").contains("Gnocchi")
                    .contains("pocosugo").contains("8,50").contains("17,00").contains("Coperti").contains("Sconto")
                    .contains("-3,00").contains("20,00").contains("Documentononfiscale");
        }
    }

    @Test
    void accentsAndEuroAreExtracted() throws Exception {
        var rows = List.of(new BillDocument.Row("Caffè", null, 1, 120), new BillDocument.Row("Crème brûlée", null, 1, 450));
        try (var doc = open(renderer.render(bill("Tavolo 1", PaperSpec.of(PaperFormat.A6, null, null), rows, 0, 0, 0, 570)))) {
            assertThat(flat(text(doc, 1))).contains("Caffè").contains("Crèmebrûlée").contains("€");
        }
    }

    @Test
    void longUnbrokenName_58mm_isWrapped_notCut() throws Exception {
        var name = "Supercalifragilistichespiralidoso".repeat(2);
        var rows = List.of(new BillDocument.Row(name, "nota " + "molto ".repeat(30) + "lunga", 1, 100));
        try (var doc = open(renderer.render(bill("Tavolo 9", PaperSpec.of(PaperFormat.ROLL_58, null, null), rows, 0, 0, 0, 100)))) {
            assertThat(doc.getNumberOfPages()).isEqualTo(1);
            assertThat(flat(text(doc, 1))).contains(name).contains("lunga");
        }
    }

    @Test
    void markupInNameIsText() throws Exception {
        var rows = List.of(new BillDocument.Row("<b>x</b> & \"y\"", "<i>n</i>", 1, 100));
        try (var doc = open(renderer.render(bill("Tavolo 1", PaperSpec.of(PaperFormat.A6, null, null), rows, 0, 0, 0, 100)))) {
            assertThat(text(doc, 1)).contains("<b>x</b> & \"y\"").contains("<i>n</i>");
        }
    }

    @Test
    void counterShowsBancoNumber() throws Exception {
        try (var doc = open(renderer.render(bill("Banco 12", PaperSpec.of(PaperFormat.ROLL_80, null, null), rows(1), 0, 0, 0, 300)))) {
            assertThat(text(doc, 1)).contains("Banco 12");
        }
    }

    @Test
    void customFixedHeight50mm_makesPages() throws Exception {
        try (var doc = open(renderer.render(bill("Tavolo 2", PaperSpec.of(PaperFormat.CUSTOM, 100, 50), rows(15), 0, 0, 0, 300)))) {
            assertThat(doc.getNumberOfPages()).isGreaterThan(1);
            assertThat(doc.getPage(0).getMediaBox().getHeight()).isCloseTo((float) (50 * MM),
                    org.assertj.core.data.Offset.offset(1.5f));
        }
    }

    @ParameterizedTest
    @EnumSource(PaperFormat.class)
    void allFormats_produceValidPdf(PaperFormat format) throws Exception {
        var spec = PaperSpec.of(format, 120, null);
        try (var doc = open(renderer.render(bill("Tavolo 8", spec, rows(40), 4, 150, 100, 5000)))) {
            assertThat(doc.getNumberOfPages()).isGreaterThanOrEqualTo(1);
            assertThat(doc.getPage(0).getMediaBox().getWidth()).isCloseTo((float) (spec.widthMm() * MM),
                    org.assertj.core.data.Offset.offset(1.5f));
            assertThat(flat(text(doc, doc.getNumberOfPages()))).contains("Documentononfiscale");
        }
    }

    @Test
    void fontIsEmbedded() throws Exception {
        try (var doc = open(renderer.render(bill("Tavolo 1", PaperSpec.of(PaperFormat.A6, null, null), rows(1), 0, 0, 0, 100)))) {
            var resources = doc.getPage(0).getResources();
            boolean embedded = false;
            for (var name : resources.getFontNames()) {
                var font = resources.getFont(name);
                embedded |= font.isEmbedded() && font.getName().contains("DejaVu");
            }
            assertThat(embedded).isTrue();
        }
    }
}
