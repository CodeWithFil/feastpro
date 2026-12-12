package it.codewithfil.festpro.orders;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerOrderRepository extends JpaRepository<CustomerOrder, Long> {

    Optional<CustomerOrder> findByClientUuid(String clientUuid);

    List<CustomerOrder> findByBillIdOrderByIdAsc(long billId);

    boolean existsByBillId(long billId);
}
