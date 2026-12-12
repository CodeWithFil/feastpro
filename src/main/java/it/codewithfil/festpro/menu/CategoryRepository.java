package it.codewithfil.festpro.menu;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    List<Category> findByFestivalIdOrderBySortOrderAscIdAsc(long festivalId);

    Optional<Category> findByFestivalIdAndNameIgnoreCase(long festivalId, String name);
}
