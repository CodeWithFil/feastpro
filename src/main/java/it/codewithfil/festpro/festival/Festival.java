package it.codewithfil.festpro.festival;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "festival")
public class Festival {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 80)
    private String name;

    @Column(name = "starts_on", nullable = false)
    private LocalDate startsOn;

    @Column(name = "ends_on", nullable = false)
    private LocalDate endsOn;

    @Column(name = "cover_cents", nullable = false)
    private int coverCents;

    @Column(name = "bill_header", nullable = false, length = 200)
    private String billHeader;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "paper_format", nullable = false, length = 16)
    private PaperFormat paperFormat;

    @Column(name = "paper_width_mm")
    private Integer paperWidthMm;

    @Column(name = "paper_height_mm")
    private Integer paperHeightMm;

    @Column(nullable = false)
    private boolean active;

    protected Festival() {
    }

    Festival(FestivalInput input) {
        apply(input);
    }

    void apply(FestivalInput input) {
        name = input.name().trim();
        startsOn = input.startsOn();
        endsOn = input.endsOn();
        coverCents = input.coverCents();
        billHeader = input.billHeader() == null ? "" : input.billHeader().trim();
        paperFormat = input.paperFormat();
        boolean custom = paperFormat == PaperFormat.CUSTOM;
        paperWidthMm = custom ? input.paperWidthMm() : null;
        paperHeightMm = custom ? input.paperHeightMm() : null;
    }

    void setActive(boolean active) {
        this.active = active;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public LocalDate getStartsOn() {
        return startsOn;
    }

    public LocalDate getEndsOn() {
        return endsOn;
    }

    public int getCoverCents() {
        return coverCents;
    }

    public String getBillHeader() {
        return billHeader;
    }

    public PaperFormat getPaperFormat() {
        return paperFormat;
    }

    public Integer getPaperWidthMm() {
        return paperWidthMm;
    }

    public Integer getPaperHeightMm() {
        return paperHeightMm;
    }

    public boolean isActive() {
        return active;
    }
}
