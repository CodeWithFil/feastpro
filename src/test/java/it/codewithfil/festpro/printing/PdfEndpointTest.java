package it.codewithfil.festpro.printing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import it.codewithfil.festpro.stations.StationFixture;
import java.util.UUID;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;

class PdfEndpointTest extends StationFixture {

    private String pdfText(ResultActions result) throws Exception {
        try (var doc = Loader.loadPDF(result.andReturn().getResponse().getContentAsByteArray())) {
            return new PDFTextStripper().getText(doc).replaceAll("\\s+", " ");
        }
    }

    private long festivalId() {
        return jdbc.queryForObject("SELECT id FROM festival", Long.class);
    }

    private ResultActions pdf(long bill, MockHttpSession session) throws Exception {
        return call(GET, "/api/bills/" + bill + "/pdf", session, null);
    }

    @Test
    void pdf_cashierAndAdmin_ok_inlinePdf() throws Exception {
        long bill = openBill(table1);
        sendLine(bill, gnocchi, 2);

        var result = pdf(bill, cashier).andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.startsWith("inline")))
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")));
        var bytes = result.andReturn().getResponse().getContentAsByteArray();
        assertThat(new String(bytes, 0, 4)).isEqualTo("%PDF");
        var text = pdfText(result);
        assertThat(text).contains("Tavolo 1").contains("Gnocchi").contains("17,00").contains("Documento non fiscale");
        // 2 x 8,50 + 2 covers x 2,00 (the fixture opens the bill with 2 covers)
        assertThat(text).contains("21,00");
        pdf(bill, admin).andExpect(status().isOk());
    }

    @Test
    void pdf_ofPaidAndCancelledBills_ok() throws Exception {
        long paid = openBill(table1);
        call(POST, "/api/bills/" + paid + "/close", cashier, null);
        long cancelled = openBill(table2);
        call(POST, "/api/bills/" + cancelled + "/cancel", waiter, null);

        pdf(paid, cashier).andExpect(status().isOk());
        pdf(cancelled, cashier).andExpect(status().isOk());
    }

    @Test
    void pdf_counterSale_showsBanco() throws Exception {
        var sale = call(POST, "/api/counter-sales", cashier, "{\"clientUuid\":\"" + UUID.randomUUID()
                + "\",\"lines\":[{\"productId\":" + acqua + ",\"qty\":1}]}");

        assertThat(pdfText(pdf(idOf(sale), cashier))).contains("Banco 1");
    }

    @Test
    void pdf_voidedLinesAreLeftOut_partialShowsRemaining() throws Exception {
        long bill = openBill(table1);
        sendLine(bill, gnocchi, 3);
        sendLine(bill, acqua, 1);
        call(POST, "/api/order-lines/" + lineOf(acqua) + "/void", cashier, "{\"qty\":1,\"reason\":\"errore\"}");
        call(POST, "/api/order-lines/" + lineOf(gnocchi) + "/void", cashier, "{\"qty\":1,\"reason\":\"errore\"}");

        var text = pdfText(pdf(bill, cashier));

        assertThat(text).doesNotContain("Acqua").contains("2 x").contains("17,00");
    }

    @Test
    void pdf_showsCoversAndDiscount() throws Exception {
        long bill = openBill(table1);
        sendLine(bill, gnocchi, 1);
        call(PUT, "/api/bills/" + bill + "/discount", admin, "{\"discountCents\":300}");

        var text = pdfText(pdf(bill, cashier));

        assertThat(text).contains("Coperti 2 x 2,00").contains("Sconto").contains("-3,00").contains("9,50");
    }

    @Test
    void pdf_unknownBill_returns404() throws Exception {
        pdf(999999, cashier).andExpect(status().isNotFound());
    }

    @Test
    void pdf_waiterStationAnonymous_areRefused() throws Exception {
        long bill = openBill(table1);
        pdf(bill, waiter).andExpect(status().isForbidden());
        pdf(bill, station).andExpect(status().isForbidden());
        pdf(bill, null).andExpect(status().isUnauthorized());
    }

    @Test
    void pdf_usesTheFestivalPaperFormat() throws Exception {
        long id = festivalId();
        call(PUT, "/api/admin/festivals/" + id, admin, """
                {"name":"Sagra","startsOn":"2027-08-01","endsOn":"2027-08-05","coverCents":200,
                 "billHeader":"","paperFormat":"A6"}""").andExpect(status().isOk());
        long bill = openBill(table1);

        var result = pdf(bill, cashier);

        try (var doc = Loader.loadPDF(result.andReturn().getResponse().getContentAsByteArray())) {
            assertThat(doc.getPage(0).getMediaBox().getWidth()).isCloseTo(298f, org.assertj.core.data.Offset.offset(2f));
            assertThat(doc.getPage(0).getMediaBox().getHeight()).isCloseTo(420f, org.assertj.core.data.Offset.offset(2f));
        }
    }

    @Test
    void preview_admin_ok_fortyLinesInConfiguredFormat() throws Exception {
        var result = call(GET, "/api/admin/festivals/" + festivalId() + "/paper-preview", admin, null)
                .andExpect(status().isOk()).andExpect(header().string("Content-Type", "application/pdf"));

        var text = pdfText(result);
        assertThat(text).contains("Documento non fiscale").contains("Tavolo 12").contains("Piatto 40");
    }

    @Test
    void preview_cashierWaiterStationAnonymous_areRefused() throws Exception {
        var url = "/api/admin/festivals/" + festivalId() + "/paper-preview";
        call(GET, url, cashier, null).andExpect(status().isForbidden());
        call(GET, url, waiter, null).andExpect(status().isForbidden());
        call(GET, url, station, null).andExpect(status().isForbidden());
        call(GET, url, null, null).andExpect(status().isUnauthorized());
    }

    @Test
    void preview_unknownFestival_returns404() throws Exception {
        call(GET, "/api/admin/festivals/999999/paper-preview", admin, null).andExpect(status().isNotFound());
    }
}
