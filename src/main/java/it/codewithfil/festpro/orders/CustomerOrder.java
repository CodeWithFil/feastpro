package it.codewithfil.festpro.orders;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "customer_order")
public class CustomerOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "bill_id", nullable = false, updatable = false)
    private long billId;

    @Column(name = "client_uuid", nullable = false, updatable = false, length = 36)
    private String clientUuid;

    @Column(name = "waiter_id", nullable = false, updatable = false)
    private long waiterId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected CustomerOrder() {
    }

    CustomerOrder(long billId, String clientUuid, long waiterId, Instant createdAt) {
        this.billId = billId;
        this.clientUuid = clientUuid;
        this.waiterId = waiterId;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public long getBillId() {
        return billId;
    }

    public String getClientUuid() {
        return clientUuid;
    }

    public long getWaiterId() {
        return waiterId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
