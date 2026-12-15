package it.codewithfil.festpro.auth;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Tells every page which role is looking, so the navigation bar can show the links that role may use. */
@ControllerAdvice
class ViewAdvice {

    @ModelAttribute("viewerRole")
    String viewerRole(@AuthenticationPrincipal AppPrincipal user) {
        return user == null ? "NONE" : user.role().name();
    }
}
