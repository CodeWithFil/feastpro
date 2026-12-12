package it.codewithfil.festpro.tables;

import static org.springframework.http.HttpMethod.DELETE;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import it.codewithfil.festpro.AdminApiTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.ResultActions;

class AreaTest extends AdminApiTest {

    private long festival;

    @BeforeEach
    void festival() throws Exception {
        festival = newFestival("Sagra");
    }

    private ResultActions createArea(String name) throws Exception {
        return asAdmin(POST, "/api/admin/festivals/" + festival + "/areas", "{\"name\":\"" + name + "\"}");
    }

    @Test
    void create_thenList_showsArea() throws Exception {
        createArea("Sala").andExpect(status().isCreated()).andExpect(jsonPath("$.name").value("Sala"));

        asAdmin(GET, "/api/admin/festivals/" + festival + "/areas", null)
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].name").value("Sala"));
    }

    @Test
    void create_duplicateNameIgnoringCase_returns409() throws Exception {
        createArea("Sala");

        createArea("SALA").andExpect(status().isConflict());
    }

    @Test
    void create_sameNameInOtherFestival_ok() throws Exception {
        createArea("Sala");
        long other = newFestival("Altra");

        asAdmin(POST, "/api/admin/festivals/" + other + "/areas", "{\"name\":\"Sala\"}")
                .andExpect(status().isCreated());
    }

    @Test
    void create_unknownFestival_returns404() throws Exception {
        asAdmin(POST, "/api/admin/festivals/999999/areas", "{\"name\":\"Sala\"}").andExpect(status().isNotFound());
    }

    @Test
    void blankOrTooLongName_returns400() throws Exception {
        createArea("  ").andExpect(status().isBadRequest());
        createArea("x".repeat(81)).andExpect(status().isBadRequest());
    }

    @Test
    void rename_ok_andDuplicateRejected() throws Exception {
        long sala = idOf(createArea("Sala"));
        createArea("Giardino");

        asAdmin(PUT, "/api/admin/areas/" + sala, "{\"name\":\"Veranda\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Veranda"));
        asAdmin(PUT, "/api/admin/areas/" + sala, "{\"name\":\"giardino\"}").andExpect(status().isConflict());
    }

    @Test
    void delete_withTables_returns409_andEmptyOk() throws Exception {
        long used = idOf(createArea("Sala"));
        long empty = idOf(createArea("Giardino"));
        asAdmin(POST, "/api/admin/festivals/" + festival + "/tables",
                "{\"number\":1,\"areaId\":" + used + ",\"seats\":4}").andExpect(status().isCreated());

        asAdmin(DELETE, "/api/admin/areas/" + used, null).andExpect(status().isConflict());
        asAdmin(DELETE, "/api/admin/areas/" + empty, null).andExpect(status().isNoContent());
    }

    @Test
    void deleteFestival_withAreasOrTables_returns409() throws Exception {
        createArea("Sala");
        long second = newFestival("Seconda");

        asAdmin(DELETE, "/api/admin/festivals/" + festival, null).andExpect(status().isConflict()); // active
        asAdmin(POST, "/api/admin/festivals/" + second + "/activate", null).andExpect(status().isNoContent());
        asAdmin(DELETE, "/api/admin/festivals/" + festival, null).andExpect(status().isConflict()); // has an area
    }

    @Test
    void roles_forEveryEndpoint() throws Exception {
        long area = idOf(createArea("Sala"));
        for (Object[] endpoint : new Object[][] {
                {GET, "/api/admin/festivals/" + festival + "/areas"},
                {POST, "/api/admin/festivals/" + festival + "/areas"},
                {PUT, "/api/admin/areas/" + area}, {DELETE, "/api/admin/areas/" + area}}) {
            var method = (HttpMethod) endpoint[0];
            var url = (String) endpoint[1];
            call(method, url, cashier, "{\"name\":\"Altra\"}").andExpect(status().isForbidden());
            call(method, url, null, "{\"name\":\"Altra\"}").andExpect(status().isUnauthorized());
        }
    }
}
