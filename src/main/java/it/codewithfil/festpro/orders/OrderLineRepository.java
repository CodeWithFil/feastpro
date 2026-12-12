package it.codewithfil.festpro.orders;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderLineRepository extends JpaRepository<OrderLine, Long> {

    List<OrderLine> findByTicketIdInOrderByIdAsc(Collection<Long> ticketIds);
}
