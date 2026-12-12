package it.codewithfil.festpro.orders;

import it.codewithfil.festpro.stations.Department;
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

/** The part of an order that one department prepares. */
@Entity
@Table(name = "department_ticket")
public class DepartmentTicket {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_id", nullable = false, updatable = false)
    private long orderId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, updatable = false, length = 16)
    private Department department;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 16)
    private TicketStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    @Column(name = "delivered_by")
    private Long deliveredBy;

    @Version
    private long version;

    protected DepartmentTicket() {
    }

    DepartmentTicket(long orderId, Department department, Instant createdAt) {
        this.orderId = orderId;
        this.department = department;
        this.createdAt = createdAt;
        this.status = TicketStatus.PENDING;
    }

    public Long getId() {
        return id;
    }

    public long getOrderId() {
        return orderId;
    }

    public Department getDepartment() {
        return department;
    }

    public TicketStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getDeliveredAt() {
        return deliveredAt;
    }

    /** Marks the ticket as handed over. Returns false when it already was. */
    public boolean deliver(long userId, Instant now) {
        if (status == TicketStatus.DELIVERED) {
            return false;
        }
        status = TicketStatus.DELIVERED;
        deliveredAt = now;
        deliveredBy = userId;
        return true;
    }

    /** Puts the ticket back in the queue. Returns false when it was not delivered. */
    public boolean undoDelivery() {
        if (status == TicketStatus.PENDING) {
            return false;
        }
        status = TicketStatus.PENDING;
        deliveredAt = null;
        deliveredBy = null;
        return true;
    }
}
