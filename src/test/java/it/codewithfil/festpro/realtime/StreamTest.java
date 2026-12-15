package it.codewithfil.festpro.realtime;

import static org.springframework.http.HttpMethod.GET;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import it.codewithfil.festpro.AdminApiTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.MediaType;

class StreamTest extends AdminApiTest {

    @Autowired
    ChangeHub hub;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    jakarta.persistence.EntityManager entities;

    @Test
    void stream_anonymous_returns401() throws Exception {
        call(GET, "/api/stream", null, null).andExpect(status().isUnauthorized());
    }

    @Test
    void stream_everyRole_opensAnEventStream() throws Exception {
        for (var session : new org.springframework.mock.web.MockHttpSession[] { waiter, cashier, admin, station }) {
            call(GET, "/api/stream", session, null)
                    .andExpect(request().asyncStarted())
                    .andExpect(status().isOk())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_EVENT_STREAM));
        }
    }

    @Test
    void stream_closedByHubAfterDeactivation_endsWithoutAccessDenied() throws Exception {
        var started = call(GET, "/api/stream", waiter, null)
                .andExpect(request().asyncStarted())
                .andReturn();
        jdbc.update("update `user` set active = false where username = ?", "cameriere.prova");
        entities.clear();

        // Any request from the disabled user ends the session, as it does in the browser.
        call(GET, "/api/me", waiter, null).andExpect(status().isUnauthorized());
        hub.heartbeat();

        // The container dispatches the finished request again; that dispatch must not trip the access check.
        mvc.perform(asyncDispatch(started)).andExpect(status().isOk());
    }

    @Test
    void stream_tellsProxiesNotToBuffer() throws Exception {
        call(GET, "/api/stream", waiter, null)
                .andExpect(request().asyncStarted())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("X-Accel-Buffering", "no"));
    }
}
