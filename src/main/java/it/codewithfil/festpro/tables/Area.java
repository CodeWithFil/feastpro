package it.codewithfil.festpro.tables;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "area")
public class Area {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "festival_id", nullable = false, updatable = false)
    private long festivalId;

    @Column(nullable = false, length = 80)
    private String name;

    protected Area() {
    }

    Area(long festivalId, String name) {
        this.festivalId = festivalId;
        this.name = name;
    }

    void rename(String name) {
        this.name = name;
    }

    public Long getId() {
        return id;
    }

    public long getFestivalId() {
        return festivalId;
    }

    public String getName() {
        return name;
    }
}
