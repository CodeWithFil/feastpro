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
class TableController {

    record TableView(long id, long festivalId, long areaId, int number, int seats) {
        static TableView of(DiningTable t) {
            return new TableView(t.getId(), t.getFestivalId(), t.getAreaId(), t.getNumber(), t.getSeats());
        }
    }

    record TableInput(int number, long areaId, int seats) {
    }

    record RangeInput(int from, int to, long areaId, int seats) {
    }

    private final TableService service;

    TableController(TableService service) {
        this.service = service;
    }

    @GetMapping("/api/admin/festivals/{festivalId}/tables")
    List<TableView> list(@PathVariable long festivalId) {
        return service.tables(festivalId).stream().map(TableView::of).toList();
    }

    @PostMapping("/api/admin/festivals/{festivalId}/tables")
    @ResponseStatus(HttpStatus.CREATED)
    TableView create(@PathVariable long festivalId, @RequestBody TableInput input) {
        return TableView.of(service.create(festivalId, input.number(), input.areaId(), input.seats()));
    }

    @PostMapping("/api/admin/festivals/{festivalId}/tables/bulk")
    @ResponseStatus(HttpStatus.CREATED)
    List<TableView> createRange(@PathVariable long festivalId, @RequestBody RangeInput input) {
        return service.createRange(festivalId, input.from(), input.to(), input.areaId(), input.seats())
                .stream().map(TableView::of).toList();
    }

    @PutMapping("/api/admin/tables/{id}")
    TableView update(@PathVariable long id, @RequestBody TableInput input) {
        return TableView.of(service.update(id, input.number(), input.areaId(), input.seats()));
    }

    @DeleteMapping("/api/admin/tables/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable long id) {
        service.delete(id);
    }
}
