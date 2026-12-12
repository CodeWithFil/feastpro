package it.codewithfil.festpro.festival;

import it.codewithfil.festpro.audit.AuditAction;
import it.codewithfil.festpro.audit.AuditLog;
import it.codewithfil.festpro.menu.MenuService;
import it.codewithfil.festpro.tables.TableService;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class FestivalService {

    private final FestivalRepository festivals;
    private final AuditLog audit;
    private final TableService tables;
    private final MenuService menu;

    FestivalService(FestivalRepository festivals, AuditLog audit, TableService tables, MenuService menu) {
        this.festivals = festivals;
        this.audit = audit;
        this.tables = tables;
        this.menu = menu;
    }

    public Festival create(FestivalInput input) {
        validate(input);
        var festival = new Festival(input);
        festival.setActive(!festivals.existsByActiveTrue());
        if (input.copyFromFestivalId() != null) {
            find(input.copyFromFestivalId());
        }
        var saved = festivals.saveAndFlush(festival);
        if (input.copyFromFestivalId() != null) {
            tables.copyAll(input.copyFromFestivalId(), saved.getId());
            menu.copyAll(input.copyFromFestivalId(), saved.getId());
        }
        return saved;
    }

    public Festival update(long id, FestivalInput input) {
        validate(input);
        var festival = find(id);
        festival.apply(input);
        return festivals.saveAndFlush(festival);
    }

    public void activate(long adminId, long id) {
        var festival = find(id);
        if (festival.isActive()) {
            return;
        }
        festivals.deactivateAll();
        festival = find(id);
        festival.setActive(true);
        festivals.saveAndFlush(festival);
        audit.record(AuditAction.FESTIVAL_ACTIVATED, adminId, festival.getName());
    }

    public void delete(long id) {
        var festival = find(id);
        if (festival.isActive()) {
            throw new ConfigConflictException("Non puoi eliminare il festival attivo.");
        }
        festivals.delete(festival);
        festivals.flush();
    }

    @Transactional(readOnly = true)
    public List<Festival> list() {
        return festivals.findAll(Sort.by(Sort.Direction.DESC, "startsOn", "id"));
    }

    @Transactional(readOnly = true)
    public Festival activeFestival() {
        return festivals.findByActiveTrue().orElseThrow(() -> new ConfigConflictException("Nessun festival attivo."));
    }

    @Transactional(readOnly = true)
    public Festival find(long id) {
        return festivals.findById(id).orElseThrow(() -> new ConfigNotFoundException("Festival non trovato."));
    }

    private static void validate(FestivalInput in) {
        if (in.name() == null || in.name().isBlank() || in.name().trim().length() > 80) {
            throw new InvalidConfigException("Il nome del festival va da 1 a 80 caratteri.");
        }
        if (in.startsOn() == null || in.endsOn() == null || in.endsOn().isBefore(in.startsOn())) {
            throw new InvalidConfigException("La data di fine non può precedere quella di inizio.");
        }
        if (in.coverCents() < 0 || in.coverCents() > 10_000) {
            throw new InvalidConfigException("Il coperto va da 0 a 100 euro.");
        }
        if (in.billHeader() != null && in.billHeader().trim().length() > 200) {
            throw new InvalidConfigException("L'intestazione del conto è lunga al massimo 200 caratteri.");
        }
        if (in.paperFormat() == null) {
            throw new InvalidConfigException("Scegli il formato del conto.");
        }
        if (in.paperFormat() == PaperFormat.CUSTOM) {
            var width = in.paperWidthMm();
            var height = in.paperHeightMm();
            if (width == null || width < 30 || width > 300) {
                throw new InvalidConfigException("La larghezza va da 30 a 300 mm.");
            }
            if (height != null && (height < 50 || height > 1000)) {
                throw new InvalidConfigException("L'altezza va da 50 a 1000 mm, oppure resta vuota.");
            }
        }
    }
}
