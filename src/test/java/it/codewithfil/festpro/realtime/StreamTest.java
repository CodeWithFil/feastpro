package it.codewithfil.festpro.realtime;

import static org.springframework.http.HttpMethod.GET;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import it.codewithfil.festpro.AdminApiTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class StreamTest extends AdminApiTest {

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
}
