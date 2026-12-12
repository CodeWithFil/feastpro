package it.codewithfil.festpro.tables;

import it.codewithfil.festpro.festival.ConfigConflictException;
import it.codewithfil.festpro.festival.ConfigNotFoundException;
import it.codewithfil.festpro.festival.FestivalRepository;
import it.codewithfil.festpro.festival.InvalidConfigException;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class TableService {

    static final int MAX_BULK = 200;

    private final FestivalRepository festivals;
    private final AreaRepository areas;
    private final DiningTableRepository tables;

    TableService(FestivalRepository festivals, AreaRepository areas, DiningTableRepository tables) {
        this.festivals = festivals;
        this.areas = areas;
        this.tables = tables;
    }

    // ---- zones

    @Transactional(readOnly = true)
    public List<Area> areas(long festivalId) {
        requireFestival(festivalId);
        return areas.findByFestivalIdOrderByNameAsc(festivalId);
    }

    public Area createArea(long festivalId, String name) {
        requireFestival(festivalId);
        var clean = cleanName(name);
        requireFreeAreaName(festivalId, clean, null);
        return areas.saveAndFlush(new Area(festivalId, clean));
    }

    public Area renameArea(long id, String name) {
        var area = findArea(id);
        var clean = cleanName(name);
        requireFreeAreaName(area.getFestivalId(), clean, id);
        area.rename(clean);
        return areas.saveAndFlush(area);
    }

    public void deleteArea(long id) {
        var area = findArea(id);
        if (tables.existsByAreaId(id)) {
            throw new ConfigConflictException("La zona ha dei tavoli: spostali o eliminali prima.");
        }
        areas.delete(area);
        areas.flush();
    }

    // ---- tables

    @Transactional(readOnly = true)
    public List<DiningTable> tables(long festivalId) {
        requireFestival(festivalId);
        return tables.findByFestivalIdOrderByNumberAsc(festivalId);
    }

    public DiningTable create(long festivalId, int number, long areaId, int seats) {
        requireFestival(festivalId);
        checkNumber(number);
        checkSeats(seats);
        requireAreaOfFestival(areaId, festivalId);
        if (tables.existsByFestivalIdAndNumber(festivalId, number)) {
            throw new ConfigConflictException("Esiste già il tavolo " + number + ".");
        }
        return tables.saveAndFlush(new DiningTable(festivalId, areaId, number, seats));
    }

    public List<DiningTable> createRange(long festivalId, int from, int to, long areaId, int seats) {
        requireFestival(festivalId);
        checkNumber(from);
        checkNumber(to);
        if (from > to) {
            throw new InvalidConfigException("Il primo numero non può superare l'ultimo.");
        }
        if (to - from + 1 > MAX_BULK) {
            throw new InvalidConfigException("Si possono creare al massimo " + MAX_BULK + " tavoli alla volta.");
        }
        checkSeats(seats);
        requireAreaOfFestival(areaId, festivalId);
        var existing = tables.findByFestivalIdAndNumberBetweenOrderByNumberAsc(festivalId, from, to);
        if (!existing.isEmpty()) {
            throw new ConfigConflictException("Numeri già presenti: " + existing.stream()
                    .map(t -> String.valueOf(t.getNumber())).collect(Collectors.joining(", ")) + ".");
        }
        var created = new ArrayList<DiningTable>();
        for (int number = from; number <= to; number++) {
            created.add(new DiningTable(festivalId, areaId, number, seats));
        }
        var saved = tables.saveAll(created);
        tables.flush();
        return saved;
    }

    public DiningTable update(long id, int number, long areaId, int seats) {
        var table = findTable(id);
        checkNumber(number);
        checkSeats(seats);
        requireAreaOfFestival(areaId, table.getFestivalId());
        if (number != table.getNumber() && tables.existsByFestivalIdAndNumber(table.getFestivalId(), number)) {
            throw new ConfigConflictException("Esiste già il tavolo " + number + ".");
        }
        table.change(areaId, number, seats);
        return tables.saveAndFlush(table);
    }

    public void delete(long id) {
        tables.delete(findTable(id));
        tables.flush();
    }

    /** Copies zones and tables of one festival into another one that has none. */
    public void copyAll(long fromFestivalId, long toFestivalId) {
        var newAreaIds = new java.util.HashMap<Long, Long>();
        for (var area : areas.findByFestivalIdOrderByNameAsc(fromFestivalId)) {
            newAreaIds.put(area.getId(), areas.save(new Area(toFestivalId, area.getName())).getId());
        }
        for (var table : tables.findByFestivalIdOrderByNumberAsc(fromFestivalId)) {
            tables.save(new DiningTable(toFestivalId, newAreaIds.get(table.getAreaId()), table.getNumber(),
                    table.getSeats()));
        }
        tables.flush();
    }

    // ---- checks

    private void requireFestival(long festivalId) {
        if (!festivals.existsById(festivalId)) {
            throw new ConfigNotFoundException("Festival non trovato.");
        }
    }

    private Area findArea(long id) {
        return areas.findById(id).orElseThrow(() -> new ConfigNotFoundException("Zona non trovata."));
    }

    private DiningTable findTable(long id) {
        return tables.findById(id).orElseThrow(() -> new ConfigNotFoundException("Tavolo non trovato."));
    }

    private void requireAreaOfFestival(long areaId, long festivalId) {
        if (areas.findById(areaId).filter(a -> a.getFestivalId() == festivalId).isEmpty()) {
            throw new InvalidConfigException("La zona non esiste in questo festival.");
        }
    }

    private void requireFreeAreaName(long festivalId, String name, Long ownId) {
        if (areas.findByFestivalIdAndNameIgnoreCase(festivalId, name)
                .filter(a -> !a.getId().equals(ownId)).isPresent()) {
            throw new ConfigConflictException("Esiste già una zona con questo nome.");
        }
    }

    private static String cleanName(String name) {
        if (name == null || name.isBlank() || name.trim().length() > 80) {
            throw new InvalidConfigException("Il nome della zona va da 1 a 80 caratteri.");
        }
        return name.trim();
    }

    private static void checkNumber(int number) {
        if (number < 1 || number > 9999) {
            throw new InvalidConfigException("Il numero del tavolo va da 1 a 9999.");
        }
    }

    private static void checkSeats(int seats) {
        if (seats < 1 || seats > 99) {
            throw new InvalidConfigException("I posti vanno da 1 a 99.");
        }
    }
}
