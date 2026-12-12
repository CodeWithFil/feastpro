package it.codewithfil.festpro.orders;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "bill")
public class Bill {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "festival_id", nullable = false, updatable = false)
    private long festivalId;

    @Column(name = "table_id")
    private Long tableId;

    @Column(name = "counter_number")
    private Integer counterNumber;

    @Column(name = "business_day", updatable = false)
    private java.time.LocalDate businessDay;

    @Column(nullable = false)
    private int covers;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 16)
    private BillStatus status;

    @Column(name = "discount_cents", nullable = false)
    private int discountCents;

    @Column(name = "cover_cents_snapshot", nullable = false, updatable = false)
    private int coverCentsSnapshot;

    @Column(name = "opened_by", nullable = false, updatable = false)
    private long openedBy;

    @Column(name = "opened_at", nullable = false, updatable = false)
    private Instant openedAt;

    @Column(name = "closed_by")
    private Long closedBy;

    @Column(name = "closed_at")
    private Instant closedAt;

    @Version
    private long version;

    protected Bill() {
    }

    Bill(long festivalId, long tableId, int covers, int coverCentsSnapshot, long openedBy, Instant openedAt) {
        this.festivalId = festivalId;
        this.tableId = tableId;
        this.covers = covers;
        this.coverCentsSnapshot = coverCentsSnapshot;
        this.openedBy = openedBy;
        this.openedAt = openedAt;
        this.status = BillStatus.OPEN;
    }

    /** A sale at the counter: no table, no covers, numbered within its business day. */
    static Bill counterSale(long festivalId, int counterNumber, java.time.LocalDate businessDay, long openedBy,
            Instant openedAt) {
        var bill = new Bill();
        bill.festivalId = festivalId;
        bill.counterNumber = counterNumber;
        bill.businessDay = businessDay;
        bill.covers = 0;
        bill.coverCentsSnapshot = 0;
        bill.openedBy = openedBy;
        bill.openedAt = openedAt;
        bill.status = BillStatus.OPEN;
        return bill;
    }

    void setCovers(int covers) {
        this.covers = covers;
    }

    void setStatus(BillStatus status) {
        this.status = status;
    }

    void close(BillStatus status, long userId, Instant at) {
        this.status = status;
        this.closedBy = userId;
        this.closedAt = at;
    }

    void setDiscountCents(int discountCents) {
        this.discountCents = discountCents;
    }

    /** Takes a paid bill back to work. */
    void reopen() {
        this.status = BillStatus.OPEN;
        this.closedBy = null;
        this.closedAt = null;
    }

    void moveTo(long tableId) {
        this.tableId = tableId;
    }

    public Long getId() {
        return id;
    }

    public long getFestivalId() {
        return festivalId;
    }

    public Instant getClosedAt() {
        return closedAt;
    }

    public Long getTableId() {
        return tableId;
    }

    public Integer getCounterNumber() {
        return counterNumber;
    }

    public int getCovers() {
        return covers;
    }

    public BillStatus getStatus() {
        return status;
    }

    public int getDiscountCents() {
        return discountCents;
    }

    public int getCoverCentsSnapshot() {
        return coverCentsSnapshot;
    }

    public long getOpenedBy() {
        return openedBy;
    }

    public Instant getOpenedAt() {
        return openedAt;
    }
}
