package it.codewithfil.festpro.festival;

import it.codewithfil.festpro.auth.AppPrincipal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Access is limited to ADMIN by the rule for /api/admin/** in SecurityConfig. */
@RestController
class FestivalController {

    record FestivalView(long id, String name, LocalDate startsOn, LocalDate endsOn, int coverCents,
            String billHeader, PaperFormat paperFormat, Integer paperWidthMm, Integer paperHeightMm,
            boolean active) {
        static FestivalView of(Festival f) {
            return new FestivalView(f.getId(), f.getName(), f.getStartsOn(), f.getEndsOn(), f.getCoverCents(),
                    f.getBillHeader(), f.getPaperFormat(), f.getPaperWidthMm(), f.getPaperHeightMm(), f.isActive());
        }
    }

    private final FestivalService festivals;

    FestivalController(FestivalService festivals) {
        this.festivals = festivals;
    }

    @GetMapping("/api/admin/festivals")
    List<FestivalView> list() {
        return festivals.list().stream().map(FestivalView::of).toList();
    }

    @PostMapping("/api/admin/festivals")
    @ResponseStatus(HttpStatus.CREATED)
    FestivalView create(@RequestBody FestivalInput input) {
        return FestivalView.of(festivals.create(input));
    }

    @PutMapping("/api/admin/festivals/{id}")
    FestivalView update(@PathVariable long id, @RequestBody FestivalInput input) {
        return FestivalView.of(festivals.update(id, input));
    }

    @PostMapping("/api/admin/festivals/{id}/activate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void activate(@AuthenticationPrincipal AppPrincipal admin, @PathVariable long id) {
        festivals.activate(admin.id(), id);
    }

    @DeleteMapping("/api/admin/festivals/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable long id) {
        festivals.delete(id);
    }
}
