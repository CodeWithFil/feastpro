package it.codewithfil.festpro.tables;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "dining_table")
public class DiningTable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "festival_id", nullable = false, updatable = false)
    private long festivalId;

    @Column(name = "area_id", nullable = false)
    private long areaId;

    @Column(nullable = false)
    private int number;

    @Column(nullable = false)
    private int seats;

    protected DiningTable() {
    }

    DiningTable(long festivalId, long areaId, int number, int seats) {
        this.festivalId = festivalId;
        this.areaId = areaId;
        this.number = number;
        this.seats = seats;
    }

    void change(long areaId, int number, int seats) {
        this.areaId = areaId;
        this.number = number;
        this.seats = seats;
    }

    public Long getId() {
        return id;
    }

    public long getFestivalId() {
        return festivalId;
    }

    public long getAreaId() {
        return areaId;
    }

    public int getNumber() {
        return number;
    }

    public int getSeats() {
        return seats;
    }
}
