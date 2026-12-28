package tn.esprit.medibook.medecins.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.medibook.medecins.domain.Specialite;
import tn.esprit.medibook.medecins.dto.SpecialiteRequest;
import tn.esprit.medibook.medecins.dto.SpecialiteResponse;
import tn.esprit.medibook.medecins.exception.ConflitException;
import tn.esprit.medibook.medecins.exception.RessourceIntrouvableException;
import tn.esprit.medibook.medecins.mapper.MedecinMapper;
import tn.esprit.medibook.medecins.repository.MedecinRepository;
import tn.esprit.medibook.medecins.repository.SpecialiteRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class SpecialiteService {

    private final SpecialiteRepository specialiteRepository;
    private final MedecinRepository medecinRepository;

    @Transactional(readOnly = true)
    public List<SpecialiteResponse> lister() {
        return specialiteRepository.findAll(Sort.by("libelle")).stream().map(MedecinMapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public SpecialiteResponse obtenir(Long id) {
        return MedecinMapper.toResponse(charger(id));
    }

    public SpecialiteResponse creer(SpecialiteRequest req) {
        if (specialiteRepository.existsByLibelleIgnoreCase(req.libelle().trim())) {
            throw new ConflitException("La spécialité « " + req.libelle().trim() + " » existe déjà");
        }
        Specialite s = Specialite.builder().libelle(req.libelle().trim()).description(req.description()).build();
        return MedecinMapper.toResponse(specialiteRepository.save(s));
    }

    public SpecialiteResponse modifier(Long id, SpecialiteRequest req) {
        Specialite s = charger(id);
        if (specialiteRepository.existsByLibelleIgnoreCaseAndIdNot(req.libelle().trim(), id)) {
            throw new ConflitException("La spécialité « " + req.libelle().trim() + " » existe déjà");
        }
        s.setLibelle(req.libelle().trim());
        s.setDescription(req.description());
        return MedecinMapper.toResponse(s);
    }

    public void supprimer(Long id) {
        Specialite s = charger(id);
        if (medecinRepository.existsBySpecialiteId(id)) {
            throw new ConflitException("Impossible de supprimer la spécialité « " + s.getLibelle()
                    + " » : des médecins y sont rattachés");
        }
        specialiteRepository.delete(s);
    }

    Specialite charger(Long id) {
        return specialiteRepository.findById(id)
                .orElseThrow(() -> new RessourceIntrouvableException("Spécialité", id));
    }
}
