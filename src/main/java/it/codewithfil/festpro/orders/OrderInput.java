package it.codewithfil.festpro.orders;

import java.util.List;

/** What the phone sends: the attempt's uuid makes a repeated send harmless. */
public record OrderInput(String clientUuid, List<LineInput> lines) {

    public record LineInput(long productId, int qty, String note) {
    }
}
