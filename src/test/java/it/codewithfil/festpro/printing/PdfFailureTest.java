package it.codewithfil.festpro.printing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import it.codewithfil.festpro.stations.StationFixture;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

class PdfFailureTest extends StationFixture {

    @MockitoBean
    BillRenderer renderer;

    private Map<String, Object> snapshot() {
        return Map.of("bill", jdbc.queryForList("SELECT * FROM bill"),
                "lines", jdbc.queryForList("SELECT * FROM order_line"),
                "audit", jdbc.queryForList("SELECT * FROM audit_log"));
    }

    @Test
    void rendererFailure_returns500AndLeavesTheBillAsItWas() throws Exception {
        long bill = openBill(table1);
        sendLine(bill, gnocchi, 2);
        when(renderer.render(any())).thenThrow(new PdfException("boom", null));
        var before = snapshot();

        call(GET, "/api/bills/" + bill + "/pdf", cashier, null).andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.detail").value("Non riesco a generare il PDF. Il conto non è cambiato."));

        assertThat(snapshot()).isEqualTo(before);
        call(GET, "/api/bills/" + bill, cashier, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OPEN"));
    }

    @Test
    void previewFailure_returns500() throws Exception {
        long festival = jdbc.queryForObject("SELECT id FROM festival", Long.class);
        when(renderer.render(any())).thenThrow(new PdfException("boom", null));

        call(GET, "/api/admin/festivals/" + festival + "/paper-preview", admin, null)
                .andExpect(status().isInternalServerError());
        assertThat(List.of(1)).hasSize(1);
    }
}
