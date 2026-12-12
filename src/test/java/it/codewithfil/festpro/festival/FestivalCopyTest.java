package it.codewithfil.festpro.festival;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import it.codewithfil.festpro.AdminApiTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

class FestivalCopyTest extends AdminApiTest {

    @Autowired
    FestivalRepository festivals;

    private long source;
    private long sourceProduct;

    @BeforeEach
    void setUpSource() throws Exception {
        source = newFestival("Vecchia");
        long area = idOf(asAdmin(POST, "/api/admin/festivals/" + source + "/areas", "{\"name\":\"Sala\"}"));
        asAdmin(POST, "/api/admin/festivals/" + source + "/tables/bulk",
                "{\"from\":1,\"to\":5,\"areaId\":%d,\"seats\":6}".formatted(area)).andExpect(status().isCreated());
        long primi = idOf(asAdmin(POST, "/api/admin/festivals/" + source + "/categories", "{\"name\":\"Primi\"}"));
        long bevande = idOf(asAdmin(POST, "/api/admin/festivals/" + source + "/categories", "{\"name\":\"Bevande\"}"));
        sourceProduct = idOf(asAdmin(POST, "/api/admin/categories/" + primi + "/products",
                "{\"name\":\"Gnocchi\",\"priceCents\":850,\"department\":\"KITCHEN\",\"available\":false,"
                        + "\"allergens\":[\"GLUTEN\",\"EGGS\"]}"));
        asAdmin(POST, "/api/admin/categories/" + primi + "/products",
                "{\"name\":\"Lasagne\",\"priceCents\":900,\"department\":\"KITCHEN\",\"available\":true}");
        asAdmin(POST, "/api/admin/categories/" + bevande + "/products",
                "{\"name\":\"Acqua\",\"priceCents\":100,\"department\":\"BAR\",\"available\":true}");
    }

    private ResultActions copyInto(String name, Object from) throws Exception {
        return asAdmin(POST, "/api/admin/festivals", ("""
                {"name":"%s","startsOn":"2028-08-01","endsOn":"2028-08-03","coverCents":0,
                 "billHeader":"","paperFormat":"A5","copyFromFestivalId":%s}""").formatted(name, from));
    }

    @Test
    void copy_duplicatesTablesAndMenu() throws Exception {
        long copy = idOf(copyInto("Nuova", source));

        asAdmin(GET, "/api/admin/festivals/" + copy + "/tables", null)
                .andExpect(jsonPath("$.length()").value(5)).andExpect(jsonPath("$[4].number").value(5))
                .andExpect(jsonPath("$[0].seats").value(6));
        asAdmin(GET, "/api/admin/festivals/" + copy + "/areas", null)
                .andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].name").value("Sala"));
        asAdmin(GET, "/api/admin/festivals/" + copy + "/menu", null)
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void copy_keepsPricesOrderAndAllergens() throws Exception {
        long copy = idOf(copyInto("Nuova", source));

        asAdmin(GET, "/api/admin/festivals/" + copy + "/menu", null)
                .andExpect(jsonPath("$[0].name").value("Primi"))
                .andExpect(jsonPath("$[1].name").value("Bevande"))
                .andExpect(jsonPath("$[0].products[0].name").value("Gnocchi"))
                .andExpect(jsonPath("$[0].products[0].priceCents").value(850))
                .andExpect(jsonPath("$[0].products[0].department").value("KITCHEN"))
                .andExpect(jsonPath("$[0].products[0].allergens[0]").value("GLUTEN"))
                .andExpect(jsonPath("$[0].products[0].allergens[1]").value("EGGS"))
                .andExpect(jsonPath("$[0].products[1].name").value("Lasagne"))
                .andExpect(jsonPath("$[1].products[0].department").value("BAR"));
    }

    @Test
    void copy_resetsAvailabilityToTrue() throws Exception {
        long copy = idOf(copyInto("Nuova", source));

        asAdmin(GET, "/api/admin/festivals/" + copy + "/menu", null)
                .andExpect(jsonPath("$[0].products[0].available").value(true));
        asAdmin(GET, "/api/admin/festivals/" + source + "/menu", null)
                .andExpect(jsonPath("$[0].products[0].available").value(false));
    }

    @Test
    void copy_doesNotCopyNameDatesCoverOrFormat() throws Exception {
        asAdmin(PUT, "/api/admin/festivals/" + source, """
                {"name":"Vecchia","startsOn":"2027-08-01","endsOn":"2027-08-05","coverCents":300,
                 "billHeader":"Intestazione","paperFormat":"A4"}""").andExpect(status().isOk());

        copyInto("Nuova", source).andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Nuova"))
                .andExpect(jsonPath("$.startsOn").value("2028-08-01"))
                .andExpect(jsonPath("$.coverCents").value(0))
                .andExpect(jsonPath("$.billHeader").value(""))
                .andExpect(jsonPath("$.paperFormat").value("A5"));
    }

    @Test
    void copy_fromEmptyFestival_ok() throws Exception {
        long empty = newFestival("Vuoto");

        long copy = idOf(copyInto("Nuova", empty));

        asAdmin(GET, "/api/admin/festivals/" + copy + "/tables", null).andExpect(jsonPath("$.length()").value(0));
        asAdmin(GET, "/api/admin/festivals/" + copy + "/menu", null).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void copy_fromUnknown_returns404AndCreatesNothing() throws Exception {
        long before = festivals.count();

        copyInto("Nuova", 999999).andExpect(status().isNotFound());

        assertThat(festivals.count()).isEqualTo(before);
    }

    @Test
    void copy_isIndependent() throws Exception {
        long copy = idOf(copyInto("Nuova", source));
        long copiedProduct = ((Number) com.jayway.jsonpath.JsonPath.read(
                asAdmin(GET, "/api/admin/festivals/" + copy + "/menu", null).andReturn().getResponse()
                        .getContentAsString(), "$[0].products[0].id")).longValue();

        asAdmin(PUT, "/api/admin/products/" + copiedProduct,
                "{\"name\":\"Gnocchi\",\"priceCents\":1200,\"department\":\"KITCHEN\",\"available\":true}")
                .andExpect(status().isOk());

        asAdmin(GET, "/api/admin/festivals/" + source + "/menu", null)
                .andExpect(jsonPath("$[0].products[0].priceCents").value(850))
                .andExpect(jsonPath("$[0].products[0].allergens.length()").value(2));
        assertThat(copiedProduct).isNotEqualTo(sourceProduct);
    }
}
