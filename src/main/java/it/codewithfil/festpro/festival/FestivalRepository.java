package it.codewithfil.festpro.festival;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface FestivalRepository extends JpaRepository<Festival, Long> {

    boolean existsByActiveTrue();

    Optional<Festival> findByActiveTrue();

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Festival f set f.active = false where f.active = true")
    void deactivateAll();
}
