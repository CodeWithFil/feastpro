package it.codewithfil.festpro.printing;

import com.openhtmltopdf.outputdevice.helper.BaseRendererBuilder.FontStyle;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.context.Context;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

/**
 * Bill as a PDF: a Thymeleaf XHTML template converted with openhtmltopdf. A roll is as tall as its content:
 * a first pass lays the page out on a very tall sheet and measures it, the second pass uses that height.
 */
@Component
public class PdfBillRenderer implements BillRenderer {

    /** Tall enough for any bill, short of the PDF limit of 14400 points (5080 mm). */
    private static final int MEASURE_HEIGHT_MM = 5000;
    private static final double MM_PER_POINT = 25.4 / 72.0;
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final ZoneId zone;
    private final SpringTemplateEngine templates = new SpringTemplateEngine();

    public PdfBillRenderer(@Value("${festpro.zone:Europe/Rome}") String zone) {
        this.zone = ZoneId.of(zone);
        var resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/printing/");
        resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.XML);
        resolver.setCharacterEncoding("UTF-8");
        resolver.setCacheable(true);
        templates.setTemplateResolver(resolver);
    }

    @Override
    public byte[] render(BillDocument doc) {
        try {
            var layout = PaperLayout.of(doc.paper());
            Integer height = doc.paper().heightMm();
            if (height == null) {
                height = measure(doc, layout);
            }
            return toPdf(html(doc, layout, height), null);
        } catch (IOException | RuntimeException e) {
            throw new PdfException("Cannot render the bill PDF", e);
        }
    }

    /** Page height for a variable-height paper: content, margins and a little slack so it never spills. */
    private int measure(BillDocument doc, PaperLayout layout) throws IOException {
        double[] contentMm = new double[1];
        toPdf(html(doc, layout, MEASURE_HEIGHT_MM), renderer -> {
            var root = renderer.getRootBox();
            contentMm[0] = root.getHeight() / renderer.getDotsPerPoint() * MM_PER_POINT;
        });
        return (int) Math.ceil(contentMm[0] + topMarginMm(layout) + bottomMarginMm(layout) + 2);
    }

    private static double topMarginMm(PaperLayout layout) {
        return layout.marginMm() + layout.wherePt() * 1.5 * MM_PER_POINT;
    }

    private static double bottomMarginMm(PaperLayout layout) {
        return layout.marginMm() + layout.fontPt() * 2.5 * MM_PER_POINT;
    }

    private byte[] toPdf(String html, java.util.function.Consumer<com.openhtmltopdf.pdfboxout.PdfBoxRenderer> probe)
            throws IOException {
        var out = new ByteArrayOutputStream();
        var builder = new PdfRendererBuilder();
        builder.useFastMode();
        builder.withHtmlContent(html, null);
        builder.toStream(out);
        font(builder, "/fonts/DejaVuSans.ttf", 400);
        font(builder, "/fonts/DejaVuSans-Bold.ttf", 700);
        try (var renderer = builder.buildPdfRenderer()) {
            renderer.layout();
            if (probe != null) {
                probe.accept(renderer);
            }
            renderer.createPDF();
        }
        return out.toByteArray();
    }

    private static void font(PdfRendererBuilder builder, String path, int weight) {
        builder.useFont(() -> {
            InputStream in = PdfBillRenderer.class.getResourceAsStream(path);
            if (in == null) {
                throw new IllegalStateException("Missing font " + path);
            }
            return in;
        }, "DejaVu Sans", weight, FontStyle.NORMAL, true);
    }

    private String html(BillDocument doc, PaperLayout layout, int heightMm) {
        var paper = doc.paper();
        var context = new Context(Locale.ITALY);
        context.setVariable("doc", doc);
        context.setVariable("css", css(paper, layout, heightMm));
        context.setVariable("header", doc.header() == null || doc.header().isBlank() ? null : doc.header().trim());
        context.setVariable("when", WHEN.format(doc.printedAt().atZone(zone)));
        List<RowView> rows = doc.rows().stream().map(r -> new RowView(r.qty(), r.name(),
                r.note() == null || r.note().isBlank() ? null : r.note().trim(),
                euros(r.priceCents()) + " cad.", euros(r.priceCents() * r.qty()))).toList();
        context.setVariable("rows", rows);
        context.setVariable("covers", doc.covers() > 0
                ? "Coperti " + doc.covers() + " x " + euros(doc.coverCents()) : null);
        context.setVariable("coversAmount", euros(doc.covers() * doc.coverCents()));
        context.setVariable("discount", doc.discountCents() > 0 ? "-" + euros(doc.discountCents()) : null);
        context.setVariable("total", euros(doc.totalCents()));
        return templates.process("bill", context);
    }

    public record RowView(int qty, String name, String note, String unit, String amount) {
    }

    private static String css(PaperSpec paper, PaperLayout l, int heightMm) {
        double top = topMarginMm(l);
        double bottom = bottomMarginMm(l);
        var size = paper.widthMm() + "mm " + heightMm + "mm";
        return "@page { size: " + size + "; margin: " + num(top) + "mm " + num(l.marginMm()) + "mm " + num(bottom)
                + "mm " + num(l.marginMm()) + "mm;"
                + " @top-center { content: element(where); }"
                + " @bottom-center { content: \"pagina \" counter(page) \" di \" counter(pages);"
                + " font-family: 'DejaVu Sans'; font-size: " + num(l.fontPt()) + "pt; } }"
                + " body { font-family: 'DejaVu Sans'; font-size: " + num(l.fontPt()) + "pt; margin: 0; }"
                + " #where { position: running(where); font-size: " + num(l.wherePt())
                + "pt; font-weight: bold; text-align: center; }"
                + " .title { font-size: " + num(l.titlePt()) + "pt; font-weight: bold; text-align: center; }"
                + " .header, .when, .notice { text-align: center; }"
                + " .notice { margin-top: 3mm; font-weight: bold; }"
                + " .when { margin-bottom: 2mm; }"
                + " table { width: 100%; border-collapse: collapse; table-layout: fixed; }"
                + " tr { page-break-inside: avoid; }"
                + " td { vertical-align: top; padding: 0.4mm 0; word-wrap: break-word; overflow-wrap: break-word; }"
                + " .qty { width: 9mm; } .amount { width: 17mm; text-align: right; }"
                + " .small { display: block; font-size: " + num(l.fontPt() * 0.85) + "pt; }"
                + " .sums { margin-top: 2mm; border-top: 0.3mm solid #000; }"
                + " .total td { font-weight: bold; font-size: " + num(l.titlePt()) + "pt; }";
    }

    private static String num(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private static String euros(int cents) {
        return cents / 100 + "," + String.format("%02d", cents % 100) + " \u20AC";
    }
}
