package it.codewithfil.festpro.orders;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A line keeps the name and price the product had when it was ordered. */
@Entity
@Table(name = "order_line")
public class OrderLine {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ticket_id", nullable = false, updatable = false)
    private long ticketId;

    @Column(name = "product_id", nullable = false, updatable = false)
    private long productId;

    @Column(name = "name_snapshot", nullable = false, updatable = false, length = 80)
    private String nameSnapshot;

    @Column(name = "price_cents_snapshot", nullable = false, updatable = false)
    private int priceCentsSnapshot;

    @Column(nullable = false, updatable = false)
    private int qty;

    @Column(length = 200, updatable = false)
    private String note;

    protected OrderLine() {
    }

    OrderLine(long ticketId, long productId, String nameSnapshot, int priceCentsSnapshot, int qty, String note) {
        this.ticketId = ticketId;
        this.productId = productId;
        this.nameSnapshot = nameSnapshot;
        this.priceCentsSnapshot = priceCentsSnapshot;
        this.qty = qty;
        this.note = note;
    }

    public Long getId() {
        return id;
    }

    public long getTicketId() {
        return ticketId;
    }

    public long getProductId() {
        return productId;
    }

    public String getNameSnapshot() {
        return nameSnapshot;
    }

    public int getPriceCentsSnapshot() {
        return priceCentsSnapshot;
    }

    public int getQty() {
        return qty;
    }

    public String getNote() {
        return note;
    }
}
