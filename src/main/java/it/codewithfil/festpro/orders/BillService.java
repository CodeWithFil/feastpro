package it.codewithfil.festpro.orders;

import it.codewithfil.festpro.festival.ConfigConflictException;
import it.codewithfil.festpro.festival.ConfigNotFoundException;
import it.codewithfil.festpro.festival.FestivalService;
import it.codewithfil.festpro.festival.InvalidConfigException;
import it.codewithfil.festpro.tables.DiningTableRepository;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class BillService {

    private final BillRepository bills;
    private final DiningTableRepository tables;
    private final FestivalService festivals;
    private final Clock clock;

    BillService(BillRepository bills, DiningTableRepository tables, FestivalService festivals, Clock clock) {
        this.bills = bills;
        this.tables = tables;
        this.festivals = festivals;
        this.clock = clock;
    }

    /** Opens a bill on a free table of the active festival. */
    public Bill open(long waiterId, long tableId, int covers) {
        var festival = festivals.activeFestival();
        // The table row is locked, so two waiters opening the same table take turns.
        var table = tables.lockById(tableId).filter(t -> t.getFestivalId() == festival.getId())
                .orElseThrow(() -> new ConfigNotFoundException("Tavolo non trovato."));
        if (covers < 1 || covers > table.getSeats()) {
            throw new InvalidConfigException("I coperti vanno da 1 a " + table.getSeats() + ".");
        }
        if (bills.existsByTableIdAndStatusIn(tableId, BillStatus.NOT_CLOSED)) {
            throw new ConfigConflictException("Il tavolo è già aperto.");
        }
        return bills.saveAndFlush(new Bill(festival.getId(), tableId, covers, festival.getCoverCents(), waiterId,
                Instant.now(clock)));
    }
}
