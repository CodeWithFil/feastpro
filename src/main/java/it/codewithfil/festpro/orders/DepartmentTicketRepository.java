package it.codewithfil.festpro.orders;

import it.codewithfil.festpro.stations.Department;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DepartmentTicketRepository extends JpaRepository<DepartmentTicket, Long> {

    List<DepartmentTicket> findByOrderIdInOrderByIdAsc(Collection<Long> orderIds);

    /** The queue of one department: oldest first, the id breaks ties. */
    List<DepartmentTicket> findByStatusAndDepartmentOrderByCreatedAtAscIdAsc(TicketStatus status,
            Department department);

    List<DepartmentTicket> findByStatusOrderByCreatedAtAscIdAsc(TicketStatus status);

    /** Takes a write lock on the row, so a delivery and an undo of one ticket take turns. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from DepartmentTicket t where t.id = :id")
    Optional<DepartmentTicket> lockById(@Param("id") long id);
}
