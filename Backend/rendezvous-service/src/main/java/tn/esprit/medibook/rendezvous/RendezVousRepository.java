package tn.esprit.medibook.rendezvous;

import java.util.*;
import org.springframework.stereotype.Repository;

@Repository
class RendezVousRepository {
    private final Map<Long,RendezVous> donnees = new LinkedHashMap<>();
    private long sequence;

    List<RendezVous> findAll() { return List.copyOf(donnees.values()); }
    Optional<RendezVous> findById(Long id) { return Optional.ofNullable(donnees.get(id)); }
    void delete(RendezVous r) { donnees.remove(r.id); }
    RendezVous saveAndFlush(RendezVous r) {
        if (r.id == null) {
            r.id = ++sequence;
            r.version = 0L;
        } else r.version++;
        donnees.put(r.id,r);
        return r;
    }
}
