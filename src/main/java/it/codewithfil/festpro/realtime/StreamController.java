package it.codewithfil.festpro.realtime;

import it.codewithfil.festpro.auth.AppPrincipal;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
class StreamController {

    private final ChangeHub hub;

    StreamController(ChangeHub hub) {
        this.hub = hub;
    }

    /** Open for every logged-in user: the hub decides what each one hears. */
    @GetMapping(path = "/api/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    SseEmitter stream(@AuthenticationPrincipal AppPrincipal principal, HttpServletResponse response) {
        // A reverse proxy must pass events through as they come, not hold them back in a buffer.
        response.setHeader("X-Accel-Buffering", "no");
        return hub.subscribe(principal);
    }
}
