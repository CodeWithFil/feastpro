package it.codewithfil.festpro.menu;

import it.codewithfil.festpro.stations.Department;
import java.math.BigDecimal;
import java.util.Set;

/** The price arrives as a number that must be a whole count of cents; decimals are refused. */
public record ProductInput(String name, BigDecimal priceCents, Department department, boolean available,
        Set<Allergen> allergens) {
}
