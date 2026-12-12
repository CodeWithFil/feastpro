package it.codewithfil.festpro.festival;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.DELETE;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import it.codewithfil.festpro.AdminApiTest;
import it.codewithfil.festpro.audit.AuditAction;
import it.codewithfil.festpro.audit.AuditRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.ResultActions;

class FestivalTest extends AdminApiTest {

    @Autowired
    FestivalRepository festivals;

    @Autowired
    AuditRepository audit;

    @BeforeEach
    void emptyFestivals() {
        festivals.deleteAll();
        festivals.flush();
    }

    private static String festival(String name, String extra) {
        return """
                {"name":"%s","startsOn":"2027-08-01","endsOn":"2027-08-05","coverCents":200,
                 "billHeader":"Pro Loco","paperFormat":"ROLL_80"%s}""".formatted(name, extra);
    }

    private ResultActions create(String body) throws Exception {
        return asAdmin(POST, "/api/admin/festivals", body);
    }

    @Test
    void create_valid_storesFestival() throws Exception {
        create(festival("Sagra 2027", "")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Sagra 2027"))
                .andExpect(jsonPath("$.coverCents").value(200))
                .andExpect(jsonPath("$.paperFormat").value("ROLL_80"));
        asAdmin(GET, "/api/admin/festivals", null).andExpect(jsonPath("$[0].billHeader").value("Pro Loco"));
    }

    @Test
    void create_first_becomesActive() throws Exception {
        create(festival("Prima", "")).andExpect(jsonPath("$.active").value(true));
    }

    @Test
    void create_second_staysInactive() throws Exception {
        create(festival("Prima", ""));
        create(festival("Seconda", "")).andExpect(jsonPath("$.active").value(false));
    }

    @Test
    void create_endBeforeStart_rejected() throws Exception {
        create(festival("Sagra", "").replace("2027-08-05", "2027-07-31")).andExpect(status().isBadRequest());
    }

    @Test
    void create_coverOver10000_rejected() throws Exception {
        create(festival("Sagra", "").replace("\"coverCents\":200", "\"coverCents\":10001"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void create_negativeCover_rejected() throws Exception {
        create(festival("Sagra", "").replace("\"coverCents\":200", "\"coverCents\":-1"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void create_blankOrTooLongName_rejected() throws Exception {
        create(festival("  ", "")).andExpect(status().isBadRequest());
        create(festival("x".repeat(81), "")).andExpect(status().isBadRequest());
    }

    @Test
    void create_headerTooLong_rejected() throws Exception {
        create(festival("Sagra", "").replace("Pro Loco", "x".repeat(201))).andExpect(status().isBadRequest());
    }

    @Test
    void paper_customWithoutWidth_rejected() throws Exception {
        create(festival("Sagra", "").replace("ROLL_80", "CUSTOM")).andExpect(status().isBadRequest());
    }

    @Test
    void paper_customWidthOutOfRange_rejected() throws Exception {
        create(festival("Sagra", ",\"paperWidthMm\":29").replace("ROLL_80", "CUSTOM"))
                .andExpect(status().isBadRequest());
        create(festival("Sagra", ",\"paperWidthMm\":301").replace("ROLL_80", "CUSTOM"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void paper_customHeightOptional() throws Exception {
        create(festival("Sagra", ",\"paperWidthMm\":100").replace("ROLL_80", "CUSTOM"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.paperHeightMm").doesNotExist());
        create(festival("Altra", ",\"paperWidthMm\":100,\"paperHeightMm\":200").replace("ROLL_80", "CUSTOM"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.paperHeightMm").value(200));
        create(festival("Troppo", ",\"paperWidthMm\":100,\"paperHeightMm\":49").replace("ROLL_80", "CUSTOM"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void paper_standardFormatIgnoresMeasures() throws Exception {
        create(festival("Sagra", ",\"paperWidthMm\":100,\"paperHeightMm\":200").replace("ROLL_80", "A5"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.paperWidthMm").doesNotExist());
    }

    @Test
    void update_changesFields() throws Exception {
        long id = idOf(create(festival("Sagra", "")));

        asAdmin(PUT, "/api/admin/festivals/" + id, festival("Sagra nuova", "").replace("200", "250"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Sagra nuova"))
                .andExpect(jsonPath("$.coverCents").value(250));
    }

    @Test
    void activate_switchesActiveAndAudits() throws Exception {
        long first = idOf(create(festival("Prima", "")));
        long second = idOf(create(festival("Seconda", "")));
        audit.deleteAll();

        asAdmin(POST, "/api/admin/festivals/" + second + "/activate", null).andExpect(status().isNoContent());

        assertThat(festivals.findById(first).orElseThrow().isActive()).isFalse();
        assertThat(festivals.findById(second).orElseThrow().isActive()).isTrue();
        assertThat(audit.findAll()).extracting(e -> e.getAction()).containsExactly(AuditAction.FESTIVAL_ACTIVATED);
    }

    @Test
    void activate_unknown_returns404() throws Exception {
        asAdmin(POST, "/api/admin/festivals/999999/activate", null).andExpect(status().isNotFound());
    }

    @Test
    void delete_activeFestival_returns409() throws Exception {
        long id = idOf(create(festival("Prima", "")));

        asAdmin(DELETE, "/api/admin/festivals/" + id, null).andExpect(status().isConflict());
    }

    @Test
    void delete_emptyInactive_ok() throws Exception {
        create(festival("Prima", ""));
        long id = idOf(create(festival("Seconda", "")));

        asAdmin(DELETE, "/api/admin/festivals/" + id, null).andExpect(status().isNoContent());
        assertThat(festivals.findById(id)).isEmpty();
    }

    @Test
    void malformedJson_returns400ProblemDetail() throws Exception {
        create("{\"name\":").andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
        create(festival("Sagra", "").replace("ROLL_80", "CARTA_STRANA")).andExpect(status().isBadRequest());
    }

    @Test
    void api_asCashier_returns403_andAnonymous401() throws Exception {
        long id = idOf(create(festival("Prima", "")));
        for (Object[] endpoint : new Object[][] {
                {GET, "/api/admin/festivals"}, {POST, "/api/admin/festivals"},
                {PUT, "/api/admin/festivals/" + id}, {DELETE, "/api/admin/festivals/" + id},
                {POST, "/api/admin/festivals/" + id + "/activate"}}) {
            var method = (HttpMethod) endpoint[0];
            var url = (String) endpoint[1];
            call(method, url, cashier, festival("Altra", "")).andExpect(status().isForbidden());
            call(method, url, null, festival("Altra", "")).andExpect(status().isUnauthorized());
        }
        assertThat(festivals.count()).isEqualTo(1);
    }
}
