package it.codewithfil.festpro.menu;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductRepository extends JpaRepository<Product, Long> {

    List<Product> findByCategoryIdOrderBySortOrderAscIdAsc(long categoryId);

    Optional<Product> findByCategoryIdAndNameIgnoreCase(long categoryId, String name);

    boolean existsByCategoryId(long categoryId);
}
