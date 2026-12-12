package it.codewithfil.festpro.tables;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DiningTableRepository extends JpaRepository<DiningTable, Long> {

    /** Takes a write lock on the row, so two waiters opening one table take turns. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from DiningTable t where t.id = :id")
    Optional<DiningTable> lockById(@Param("id") long id);

    List<DiningTable> findByFestivalIdOrderByNumberAsc(long festivalId);

    boolean existsByFestivalIdAndNumber(long festivalId, int number);

    boolean existsByAreaId(long areaId);

    List<DiningTable> findByFestivalIdAndNumberBetweenOrderByNumberAsc(long festivalId, int from, int to);
}
