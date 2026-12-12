package it.codewithfil.festpro.orders;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** A quantity taken off an order line, with the reason. The line itself never changes. */
@Entity
@Table(name = "line_void")
public class LineVoid {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_line_id", nullable = false, updatable = false)
    private long orderLineId;

    @Column(nullable = false, updatable = false)
    private int qty;

    @Column(nullable = false, updatable = false, length = 200)
    private String reason;

    @Column(name = "voided_by", nullable = false, updatable = false)
    private long voidedBy;

    @Column(name = "voided_at", nullable = false, updatable = false)
    private Instant voidedAt;

    protected LineVoid() {
    }

    LineVoid(long orderLineId, int qty, String reason, long voidedBy, Instant voidedAt) {
        this.orderLineId = orderLineId;
        this.qty = qty;
        this.reason = reason;
        this.voidedBy = voidedBy;
        this.voidedAt = voidedAt;
    }

    public long getOrderLineId() {
        return orderLineId;
    }

    public int getQty() {
        return qty;
    }
}
