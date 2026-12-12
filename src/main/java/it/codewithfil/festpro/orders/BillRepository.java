package it.codewithfil.festpro.orders;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BillRepository extends JpaRepository<Bill, Long> {

    boolean existsByTableIdAndStatusIn(long tableId, Collection<BillStatus> statuses);

    List<Bill> findByFestivalIdAndStatusIn(long festivalId, Collection<BillStatus> statuses);

    List<Bill> findByFestivalIdAndStatusInAndClosedAtGreaterThanEqualAndClosedAtLessThanOrderByClosedAtDescIdDesc(
            long festivalId, Collection<BillStatus> statuses, java.time.Instant from, java.time.Instant to);

    @Query("select coalesce(max(b.counterNumber), 0) from Bill b where b.festivalId = :festival"
            + " and b.businessDay = :day")
    int lastCounterNumber(@Param("festival") long festivalId, @Param("day") java.time.LocalDate day);

    /** Takes a write lock on the row, so changes to one bill run one after the other. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Bill b where b.id = :id")
    Optional<Bill> lockById(@Param("id") long id);
}
