package it.codewithfil.festpro.tables;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.DELETE;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import it.codewithfil.festpro.AdminApiTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.ResultActions;

class TableTest extends AdminApiTest {

    @Autowired
    DiningTableRepository tables;

    private long festival;
    private long area;

    @BeforeEach
    void setUpFestival() throws Exception {
        festival = newFestival("Sagra");
        area = idOf(asAdmin(POST, "/api/admin/festivals/" + festival + "/areas", "{\"name\":\"Sala\"}"));
    }

    private String base() {
        return "/api/admin/festivals/" + festival + "/tables";
    }

    private ResultActions single(int number, int seats) throws Exception {
        return asAdmin(POST, base(), "{\"number\":%d,\"areaId\":%d,\"seats\":%d}".formatted(number, area, seats));
    }

    private ResultActions bulk(int from, int to) throws Exception {
        return asAdmin(POST, base() + "/bulk",
                "{\"from\":%d,\"to\":%d,\"areaId\":%d,\"seats\":4}".formatted(from, to, area));
    }

    @Test
    void create_thenList_showsTable() throws Exception {
        single(7, 6).andExpect(status().isCreated()).andExpect(jsonPath("$.number").value(7))
                .andExpect(jsonPath("$.seats").value(6)).andExpect(jsonPath("$.areaId").value(area));

        asAdmin(GET, base(), null).andExpect(jsonPath("$[0].number").value(7));
    }

    @Test
    void create_duplicateNumber_returns409() throws Exception {
        single(7, 4);

        single(7, 4).andExpect(status().isConflict());
    }

    @Test
    void create_numberAndSeatsOutOfRange_returns400() throws Exception {
        single(0, 4).andExpect(status().isBadRequest());
        single(10000, 4).andExpect(status().isBadRequest());
        single(1, 0).andExpect(status().isBadRequest());
        single(1, 100).andExpect(status().isBadRequest());
    }

    @Test
    void create_areaOfOtherFestival_returns400() throws Exception {
        long other = newFestival("Altra");
        long foreignArea = idOf(asAdmin(POST, "/api/admin/festivals/" + other + "/areas", "{\"name\":\"Sala\"}"));

        asAdmin(POST, base(), "{\"number\":1,\"areaId\":%d,\"seats\":4}".formatted(foreignArea))
                .andExpect(status().isBadRequest());
    }

    @Test
    void bulk_createsFullRange() throws Exception {
        bulk(1, 60).andExpect(status().isCreated()).andExpect(jsonPath("$.length()").value(60));

        assertThat(tables.count()).isEqualTo(60);
    }

    @Test
    void bulk_withExistingNumber_createsNothingAndListsConflicts() throws Exception {
        single(3, 4);
        single(5, 4);

        bulk(1, 10).andExpect(status().isConflict())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("3, 5")));
        assertThat(tables.count()).isEqualTo(2);
    }

    @Test
    void bulk_reversedRangeOrTooBig_returns400() throws Exception {
        bulk(10, 1).andExpect(status().isBadRequest());
        bulk(1, 201).andExpect(status().isBadRequest());
        bulk(0, 5).andExpect(status().isBadRequest());
        bulk(9990, 10001).andExpect(status().isBadRequest());
        assertThat(tables.count()).isZero();
    }

    @Test
    void bulk_exactly200_ok() throws Exception {
        bulk(1, 200).andExpect(status().isCreated());
    }

    @Test
    void bulk_areaOfOtherFestival_returns400() throws Exception {
        long other = newFestival("Altra");
        long foreignArea = idOf(asAdmin(POST, "/api/admin/festivals/" + other + "/areas", "{\"name\":\"Sala\"}"));

        asAdmin(POST, base() + "/bulk", "{\"from\":1,\"to\":5,\"areaId\":%d,\"seats\":4}".formatted(foreignArea))
                .andExpect(status().isBadRequest());
    }

    @Test
    void update_changesAreaNumberAndSeats_andRejectsExistingNumber() throws Exception {
        long first = idOf(single(1, 4));
        single(2, 4);
        long garden = idOf(asAdmin(POST, "/api/admin/festivals/" + festival + "/areas", "{\"name\":\"Giardino\"}"));

        asAdmin(PUT, "/api/admin/tables/" + first, "{\"number\":9,\"areaId\":%d,\"seats\":8}".formatted(garden))
                .andExpect(status().isOk()).andExpect(jsonPath("$.number").value(9))
                .andExpect(jsonPath("$.areaId").value(garden));
        asAdmin(PUT, "/api/admin/tables/" + first, "{\"number\":2,\"areaId\":%d,\"seats\":8}".formatted(garden))
                .andExpect(status().isConflict());
        asAdmin(PUT, "/api/admin/tables/" + first, "{\"number\":9,\"areaId\":%d,\"seats\":100}".formatted(garden))
                .andExpect(status().isBadRequest());
    }

    @Test
    void delete_ok_andUnknown404() throws Exception {
        long id = idOf(single(1, 4));

        asAdmin(DELETE, "/api/admin/tables/" + id, null).andExpect(status().isNoContent());
        asAdmin(DELETE, "/api/admin/tables/" + id, null).andExpect(status().isNotFound());
    }

    @Test
    void roles_forEveryEndpoint() throws Exception {
        long id = idOf(single(1, 4));
        String body = "{\"number\":2,\"areaId\":%d,\"seats\":4,\"from\":10,\"to\":12}".formatted(area);
        for (Object[] endpoint : new Object[][] {
                {GET, base()}, {POST, base()}, {POST, base() + "/bulk"},
                {PUT, "/api/admin/tables/" + id}, {DELETE, "/api/admin/tables/" + id}}) {
            var method = (HttpMethod) endpoint[0];
            var url = (String) endpoint[1];
            call(method, url, cashier, body).andExpect(status().isForbidden());
            call(method, url, null, body).andExpect(status().isUnauthorized());
        }
        assertThat(tables.count()).isEqualTo(1);
    }
}
