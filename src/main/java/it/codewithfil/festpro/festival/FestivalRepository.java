package it.codewithfil.festpro.festival;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface FestivalRepository extends JpaRepository<Festival, Long> {

    /** Takes a write lock on the row, so work that must run one at a time per festival takes turns. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select f from Festival f where f.active = true")
    Optional<Festival> lockActive();

    boolean existsByActiveTrue();

    Optional<Festival> findByActiveTrue();

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Festival f set f.active = false where f.active = true")
    void deactivateAll();
}
