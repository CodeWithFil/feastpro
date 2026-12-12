package it.codewithfil.festpro.realtime;

import it.codewithfil.festpro.auth.AppPrincipal;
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
    SseEmitter stream(@AuthenticationPrincipal AppPrincipal principal) {
        return hub.subscribe(principal);
    }
}
