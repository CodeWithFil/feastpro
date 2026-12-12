package it.codewithfil.festpro.printing;

import java.time.Instant;
import java.util.List;

/** What goes on the paper. {@code where} is already the text to print: "Tavolo 12" or "Banco 3". */
public record BillDocument(String festivalName, String header, String where, Instant printedAt, List<Row> rows,
        int covers, int coverCents, int discountCents, int totalCents, PaperSpec paper) {

    public record Row(String name, String note, int qty, int priceCents) {
    }
}
