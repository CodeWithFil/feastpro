package it.codewithfil.festpro.orders;

import java.util.List;

public enum BillStatus {
    OPEN,
    BILL_REQUESTED,
    PAID,
    CANCELLED;

    /** States of a bill that is still being worked on: at most one per table. */
    public static final List<BillStatus> NOT_CLOSED = List.of(OPEN, BILL_REQUESTED);

    public boolean isNotClosed() {
        return NOT_CLOSED.contains(this);
    }
}
