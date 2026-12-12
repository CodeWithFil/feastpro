package it.codewithfil.festpro.menu;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.DELETE;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import it.codewithfil.festpro.AdminApiTest;
import it.codewithfil.festpro.audit.AuditAction;
import it.codewithfil.festpro.audit.AuditEntry;
import it.codewithfil.festpro.audit.AuditRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.ResultActions;

class MenuTest extends AdminApiTest {

    @Autowired
    AuditRepository audit;

    private long festival;
    private long food;

    @BeforeEach
    void setUpMenu() throws Exception {
        festival = newFestival("Sagra");
        food = idOf(category("Primi"));
    }

    private ResultActions category(String name) throws Exception {
        return asAdmin(POST, "/api/admin/festivals/" + festival + "/categories", "{\"name\":\"" + name + "\"}");
    }

    private static String product(String name, String price, String department, String extra) {
        return "{\"name\":\"%s\",\"priceCents\":%s,\"department\":\"%s\",\"available\":true%s}"
                .formatted(name, price, department, extra);
    }

    private ResultActions product(long categoryId, String body) throws Exception {
        return asAdmin(POST, "/api/admin/categories/" + categoryId + "/products", body);
    }

    @Test
    void create_product_storesPriceInCentsDepartmentAndAllergens() throws Exception {
        product(food, product("Gnocchi", "850", "KITCHEN", ",\"allergens\":[\"GLUTEN\",\"EGGS\"]"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.priceCents").value(850))
                .andExpect(jsonPath("$.department").value("KITCHEN"))
                .andExpect(jsonPath("$.allergens.length()").value(2));

        asAdmin(GET, "/api/admin/festivals/" + festival + "/menu", null)
                .andExpect(jsonPath("$[0].name").value("Primi"))
                .andExpect(jsonPath("$[0].products[0].allergens[0]").value("GLUTEN"));
    }

    @Test
    void create_unknownAllergen_returns400() throws Exception {
        product(food, product("Gnocchi", "850", "KITCHEN", ",\"allergens\":[\"ARACHIDI\"]"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void create_invalidPrice_returns400() throws Exception {
        product(food, product("A", "-1", "KITCHEN", "")).andExpect(status().isBadRequest());
        product(food, product("B", "100001", "KITCHEN", "")).andExpect(status().isBadRequest());
        product(food, product("C", "250.5", "KITCHEN", "")).andExpect(status().isBadRequest());
        product(food, "{\"name\":\"D\",\"department\":\"BAR\",\"available\":true}").andExpect(status().isBadRequest());
        product(food, product("Gratis", "0", "BAR", "")).andExpect(status().isCreated());
        product(food, product("Caro", "100000", "BAR", "")).andExpect(status().isCreated());
    }

    @Test
    void create_withoutDepartmentOrName_returns400() throws Exception {
        product(food, "{\"name\":\"X\",\"priceCents\":100,\"available\":true}").andExpect(status().isBadRequest());
        product(food, product(" ", "100", "BAR", "")).andExpect(status().isBadRequest());
    }

    @Test
    void create_duplicateNameInCategory_returns409_butOtherCategoryOk() throws Exception {
        long drinks = idOf(category("Bevande"));
        product(food, product("Acqua", "100", "BAR", ""));

        product(food, product("ACQUA", "100", "BAR", "")).andExpect(status().isConflict());
        product(drinks, product("Acqua", "100", "BAR", "")).andExpect(status().isCreated());
    }

    @Test
    void category_duplicateNameInFestival_returns409() throws Exception {
        category("PRIMI").andExpect(status().isConflict());
    }

    @Test
    void newItems_goLast_andMenuIsOrdered() throws Exception {
        long second = idOf(category("Secondi"));
        product(food, product("Gnocchi", "850", "KITCHEN", ""));
        product(food, product("Lasagne", "900", "KITCHEN", ""));

        asAdmin(GET, "/api/admin/festivals/" + festival + "/menu", null)
                .andExpect(jsonPath("$[0].name").value("Primi"))
                .andExpect(jsonPath("$[1].id").value(second))
                .andExpect(jsonPath("$[0].products[0].name").value("Gnocchi"))
                .andExpect(jsonPath("$[0].products[1].name").value("Lasagne"));
    }

    @Test
    void move_swapsWithNeighbour_andEdgesAreNoOps() throws Exception {
        long gnocchi = idOf(product(food, product("Gnocchi", "850", "KITCHEN", "")));
        product(food, product("Lasagne", "900", "KITCHEN", ""));

        asAdmin(POST, "/api/admin/products/" + gnocchi + "/move", "{\"direction\":\"DOWN\"}")
                .andExpect(status().isNoContent());
        asAdmin(GET, "/api/admin/festivals/" + festival + "/menu", null)
                .andExpect(jsonPath("$[0].products[0].name").value("Lasagne"));
        asAdmin(POST, "/api/admin/products/" + gnocchi + "/move", "{\"direction\":\"DOWN\"}")
                .andExpect(status().isNoContent());
        asAdmin(POST, "/api/admin/products/" + gnocchi + "/move", "{\"direction\":\"UP\"}")
                .andExpect(status().isNoContent());
        asAdmin(GET, "/api/admin/festivals/" + festival + "/menu", null)
                .andExpect(jsonPath("$[0].products[0].name").value("Gnocchi"));
        asAdmin(POST, "/api/admin/products/" + gnocchi + "/move", "{\"direction\":\"UP\"}")
                .andExpect(status().isNoContent());
        asAdmin(POST, "/api/admin/products/" + gnocchi + "/move", "{\"direction\":\"SIDEWAYS\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void moveCategory_swapsOrder() throws Exception {
        long second = idOf(category("Secondi"));

        asAdmin(POST, "/api/admin/categories/" + second + "/move", "{\"direction\":\"UP\"}")
                .andExpect(status().isNoContent());
        asAdmin(GET, "/api/admin/festivals/" + festival + "/menu", null)
                .andExpect(jsonPath("$[0].name").value("Secondi"));
    }

    @Test
    void update_priceChange_isAudited_sameprice_isNot() throws Exception {
        long id = idOf(product(food, product("Gnocchi", "850", "KITCHEN", "")));
        audit.deleteAll();

        asAdmin(PUT, "/api/admin/products/" + id, product("Gnocchi", "850", "KITCHEN", "").replace("true", "false"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.available").value(false));
        assertThat(audit.findAll()).isEmpty();

        asAdmin(PUT, "/api/admin/products/" + id, product("Gnocchi", "900", "KITCHEN", "")).andExpect(status().isOk());
        assertThat(audit.findAll()).extracting(AuditEntry::getAction).containsExactly(AuditAction.PRICE_CHANGED);
        assertThat(audit.findAll().getFirst().getDetails()).contains("850").contains("900");
    }

    @Test
    void update_toExistingNameOrBadData_rejected() throws Exception {
        product(food, product("Gnocchi", "850", "KITCHEN", ""));
        long id = idOf(product(food, product("Lasagne", "900", "KITCHEN", "")));

        asAdmin(PUT, "/api/admin/products/" + id, product("gnocchi", "900", "KITCHEN", ""))
                .andExpect(status().isConflict());
        asAdmin(PUT, "/api/admin/products/" + id, product("Lasagne", "-5", "KITCHEN", ""))
                .andExpect(status().isBadRequest());
        asAdmin(PUT, "/api/admin/products/999999", product("X", "5", "KITCHEN", "")).andExpect(status().isNotFound());
    }

    @Test
    void delete_categoryWithProducts_returns409_emptyOk() throws Exception {
        long empty = idOf(category("Dolci"));
        product(food, product("Gnocchi", "850", "KITCHEN", ""));

        asAdmin(DELETE, "/api/admin/categories/" + food, null).andExpect(status().isConflict());
        asAdmin(DELETE, "/api/admin/categories/" + empty, null).andExpect(status().isNoContent());
    }

    @Test
    void delete_unusedProduct_ok_withItsAllergens() throws Exception {
        long id = idOf(product(food, product("Gnocchi", "850", "KITCHEN", ",\"allergens\":[\"GLUTEN\"]")));

        asAdmin(DELETE, "/api/admin/products/" + id, null).andExpect(status().isNoContent());
        asAdmin(DELETE, "/api/admin/products/" + id, null).andExpect(status().isNotFound());
    }

    @Test
    void roles_forEveryEndpoint() throws Exception {
        long id = idOf(product(food, product("Gnocchi", "850", "KITCHEN", "")));
        String body = product("Altro", "100", "BAR", "").replace("}", ",\"direction\":\"UP\",\"name2\":1}");
        for (Object[] endpoint : new Object[][] {
                {GET, "/api/admin/festivals/" + festival + "/menu"},
                {POST, "/api/admin/festivals/" + festival + "/categories"},
                {PUT, "/api/admin/categories/" + food}, {DELETE, "/api/admin/categories/" + food},
                {POST, "/api/admin/categories/" + food + "/move"},
                {POST, "/api/admin/categories/" + food + "/products"},
                {PUT, "/api/admin/products/" + id}, {DELETE, "/api/admin/products/" + id},
                {POST, "/api/admin/products/" + id + "/move"}}) {
            var method = (HttpMethod) endpoint[0];
            var url = (String) endpoint[1];
            call(method, url, cashier, body).andExpect(status().isForbidden());
            call(method, url, null, body).andExpect(status().isUnauthorized());
        }
        asAdmin(GET, "/api/admin/festivals/" + festival + "/menu", null)
                .andExpect(jsonPath("$[0].products.length()").value(1));
    }
}
