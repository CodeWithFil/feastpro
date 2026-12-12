package it.codewithfil.festpro.tables;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AreaRepository extends JpaRepository<Area, Long> {

    List<Area> findByFestivalIdOrderByNameAsc(long festivalId);

    Optional<Area> findByFestivalIdAndNameIgnoreCase(long festivalId, String name);
}
