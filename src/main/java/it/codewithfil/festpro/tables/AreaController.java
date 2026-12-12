package it.codewithfil.festpro.tables;

import java.util.List;
import org.springframework.http.HttpStatus;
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
class AreaController {

    record AreaView(long id, long festivalId, String name) {
        static AreaView of(Area area) {
            return new AreaView(area.getId(), area.getFestivalId(), area.getName());
        }
    }

    record AreaInput(String name) {
    }

    private final TableService service;

    AreaController(TableService service) {
        this.service = service;
    }

    @GetMapping("/api/admin/festivals/{festivalId}/areas")
    List<AreaView> list(@PathVariable long festivalId) {
        return service.areas(festivalId).stream().map(AreaView::of).toList();
    }

    @PostMapping("/api/admin/festivals/{festivalId}/areas")
    @ResponseStatus(HttpStatus.CREATED)
    AreaView create(@PathVariable long festivalId, @RequestBody AreaInput input) {
        return AreaView.of(service.createArea(festivalId, input.name()));
    }

    @PutMapping("/api/admin/areas/{id}")
    AreaView rename(@PathVariable long id, @RequestBody AreaInput input) {
        return AreaView.of(service.renameArea(id, input.name()));
    }

    @DeleteMapping("/api/admin/areas/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable long id) {
        service.deleteArea(id);
    }
}
