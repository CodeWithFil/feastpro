package it.codewithfil.festpro.tables;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DiningTableRepository extends JpaRepository<DiningTable, Long> {

    List<DiningTable> findByFestivalIdOrderByNumberAsc(long festivalId);

    boolean existsByFestivalIdAndNumber(long festivalId, int number);

    boolean existsByAreaId(long areaId);

    List<DiningTable> findByFestivalIdAndNumberBetweenOrderByNumberAsc(long festivalId, int from, int to);
}
