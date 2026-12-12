package it.codewithfil.festpro.orders;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DepartmentTicketRepository extends JpaRepository<DepartmentTicket, Long> {

    List<DepartmentTicket> findByOrderIdInOrderByIdAsc(Collection<Long> orderIds);
}
