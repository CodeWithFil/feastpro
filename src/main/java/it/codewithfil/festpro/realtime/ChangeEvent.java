package it.codewithfil.festpro.realtime;

import it.codewithfil.festpro.stations.Department;

/** Something changed that clients may want to read again. `department` is only set for tickets. */
public record ChangeEvent(Kind kind, Department department) {

    public enum Kind {
        TABLES,
        TICKETS
    }

    String json() {
        return department == null ? "{\"kind\":\"" + kind + "\"}"
                : "{\"kind\":\"" + kind + "\",\"department\":\"" + department + "\"}";
    }
}
