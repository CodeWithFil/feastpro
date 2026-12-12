package it.codewithfil.festpro.printing;

import it.codewithfil.festpro.festival.ConfigNotFoundException;
import it.codewithfil.festpro.festival.Festival;
import it.codewithfil.festpro.festival.FestivalService;
import it.codewithfil.festpro.orders.BillRepository;
import it.codewithfil.festpro.orders.BillService;
import it.codewithfil.festpro.orders.BillView;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Builds the document of a bill (or a sample one) and hands it to the renderer. It only reads. */
@Service
@Transactional(readOnly = true)
public class BillPdfService {

    private final BillService bills;
    private final BillRepository billRows;
    private final FestivalService festivals;
    private final BillRenderer renderer;
    private final Clock clock;

    BillPdfService(BillService bills, BillRepository billRows, FestivalService festivals, BillRenderer renderer,
            Clock clock) {
        this.bills = bills;
        this.billRows = billRows;
        this.festivals = festivals;
        this.renderer = renderer;
        this.clock = clock;
    }

    /** The bill as it is now, paid or not. Voided quantities are left out: the bill is what the customer pays. */
    public byte[] billPdf(long billId) {
        var view = bills.view(billId, true);
        var festival = festivals.find(billRows.findById(billId)
                .orElseThrow(() -> new ConfigNotFoundException("Conto non trovato.")).getFestivalId());
        var rows = new ArrayList<BillDocument.Row>();
        for (var order : view.orders()) {
            for (var ticket : order.tickets()) {
                for (var line : ticket.lines()) {
                    if (line.remaining() > 0) {
                        rows.add(new BillDocument.Row(line.name(), line.note(), line.remaining(), line.priceCents()));
                    }
                }
            }
        }
        var where = view.tableNumber() != null ? "Tavolo " + view.tableNumber()
                : "Banco " + view.counterNumber();
        return renderer.render(new BillDocument(festival.getName(), festival.getBillHeader(), where,
                Instant.now(clock), rows, view.covers(), view.coverCents(), view.discountCents(), view.totalCents(),
                PaperSpec.of(festival)));
    }

    /** A long sample bill in the festival's paper format, to see how it will look. */
    public byte[] previewPdf(long festivalId) {
        Festival festival = festivals.find(festivalId);
        var rows = new ArrayList<BillDocument.Row>();
        for (int i = 1; i <= 40; i++) {
            var name = i % 7 == 0 ? "Tagliatelle ai funghi porcini con tartufo e crème fraîche n. " + i
                    : "Piatto " + i;
            rows.add(new BillDocument.Row(name, i % 5 == 0 ? "senza glutine, per favore: è un'allergia" : null,
                    1 + i % 3, 250 + 15 * i));
        }
        int lines = rows.stream().mapToInt(r -> r.qty() * r.priceCents()).sum();
        int covers = 6;
        int cover = festival.getCoverCents() > 0 ? festival.getCoverCents() : 200;
        int discount = 500;
        return renderer.render(new BillDocument(festival.getName(), festival.getBillHeader(), "Tavolo 12",
                Instant.now(clock), List.copyOf(rows), covers, cover, discount, lines + covers * cover - discount,
                PaperSpec.of(festival)));
    }
}
