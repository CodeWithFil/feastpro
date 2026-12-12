package it.codewithfil.festpro;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

import com.jayway.jsonpath.JsonPath;
import it.codewithfil.festpro.auth.Role;
import it.codewithfil.festpro.auth.UserService;
import it.codewithfil.festpro.stations.Department;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** Base for tests of the admin API: an admin and a cashier are logged in before each test. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
public abstract class AdminApiTest {

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected UserService users;

    protected MockHttpSession admin;
    protected MockHttpSession cashier;
    protected MockHttpSession waiter;
    protected MockHttpSession station;
    protected MockHttpSession barStation;

    @BeforeEach
    void signIn() throws Exception {
        users.create("capo.prova", "password-capo", Role.ADMIN, null);
        users.create("cassa.prova", "password-cassa", Role.CASHIER, null);
        admin = login("capo.prova", "password-capo");
        cashier = login("cassa.prova", "password-cassa");
        users.create("cameriere.prova", "482913", Role.WAITER, null);
        users.create("cucina.prova", "password-cucina", Role.STATION, Department.KITCHEN);
        waiter = login("cameriere.prova", "482913");
        station = login("cucina.prova", "password-cucina");
        users.create("bar.prova", "password-bar", Role.STATION, Department.BAR);
        barStation = login("bar.prova", "password-bar");
    }

    private MockHttpSession login(String username, String secret) throws Exception {
        return (MockHttpSession) mvc.perform(formLogin().user(username).password(secret))
                .andExpect(redirectedUrl("/"))
                .andReturn().getRequest().getSession(false);
    }

    /** Sends a request with CSRF; a null session means anonymous, a null body means no body. */
    protected ResultActions call(HttpMethod method, String url, MockHttpSession session, String json)
            throws Exception {
        var builder = request(method, url).with(csrf()).contentType(MediaType.APPLICATION_JSON);
        if (json != null) {
            builder.content(json);
        }
        if (session != null) {
            builder.session(session);
        }
        return mvc.perform(builder);
    }

    protected ResultActions asAdmin(HttpMethod method, String url, String json) throws Exception {
        return call(method, url, admin, json);
    }

    /** Creates a festival through the API and returns its id. */
    protected long newFestival(String name) throws Exception {
        return idOf(asAdmin(HttpMethod.POST, "/api/admin/festivals", """
                {"name":"%s","startsOn":"2027-08-01","endsOn":"2027-08-05","coverCents":200,
                 "billHeader":"","paperFormat":"ROLL_80"}""".formatted(name)));
    }

    /** Creates an area through the API and returns its id. */
    protected long newArea(long festivalId, String name) throws Exception {
        return idOf(asAdmin(HttpMethod.POST, "/api/admin/festivals/" + festivalId + "/areas",
                "{\"name\":\"" + name + "\"}"));
    }

    /** Creates a table through the API and returns its id. */
    protected long newTable(long festivalId, long areaId, int number, int seats) throws Exception {
        return idOf(asAdmin(HttpMethod.POST, "/api/admin/festivals/" + festivalId + "/tables",
                "{\"number\":%d,\"areaId\":%d,\"seats\":%d}".formatted(number, areaId, seats)));
    }

    protected static long idOf(ResultActions result) throws Exception {
        return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
    }
}
