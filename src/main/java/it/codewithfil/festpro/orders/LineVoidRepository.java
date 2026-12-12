package it.codewithfil.festpro.orders;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LineVoidRepository extends JpaRepository<LineVoid, Long> {

    List<LineVoid> findByOrderLineIdIn(Collection<Long> orderLineIds);

    /** Voided quantity per line; lines without voids are absent. */
    default Map<Long, Integer> voidedByLine(Collection<Long> orderLineIds) {
        if (orderLineIds.isEmpty()) {
            return Map.of();
        }
        return findByOrderLineIdIn(orderLineIds).stream()
                .collect(Collectors.groupingBy(LineVoid::getOrderLineId, Collectors.summingInt(LineVoid::getQty)));
    }
}
