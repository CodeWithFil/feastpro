package it.codewithfil.festpro.menu;

import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.PATCH;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import it.codewithfil.festpro.stations.StationFixture;
import org.junit.jupiter.api.Test;

class AvailabilityTest extends StationFixture {

    @Test
    void cashier_marksSoldOutAndBack_waiterMenuFollows() throws Exception {
        call(PATCH, "/api/products/" + gnocchi + "/availability", cashier, "{\"available\":false}")
                .andExpect(status().isNoContent());
        call(GET, "/api/menu", waiter, null).andExpect(jsonPath("$[0].products[0].available").value(false));

        call(PATCH, "/api/products/" + gnocchi + "/availability", admin, "{\"available\":true}")
                .andExpect(status().isNoContent());
        call(GET, "/api/menu", waiter, null).andExpect(jsonPath("$[0].products[0].available").value(true));
    }

    @Test
    void unknownProduct_returns404() throws Exception {
        call(PATCH, "/api/products/999999/availability", cashier, "{\"available\":false}")
                .andExpect(status().isNotFound());
    }

    @Test
    void waiterStationAnonymous_areRefused() throws Exception {
        call(PATCH, "/api/products/" + gnocchi + "/availability", waiter, "{\"available\":false}")
                .andExpect(status().isForbidden());
        call(PATCH, "/api/products/" + gnocchi + "/availability", station, "{\"available\":false}")
                .andExpect(status().isForbidden());
        call(PATCH, "/api/products/" + gnocchi + "/availability", null, "{\"available\":false}")
                .andExpect(status().isUnauthorized());
    }
}
