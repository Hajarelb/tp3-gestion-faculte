package ma.fpl.etudiantservice.service;

import ma.fpl.etudiantservice.dto.RequestEtudiantDto;
import ma.fpl.etudiantservice.dto.ResponseEtudiantDto;
import ma.fpl.etudiantservice.entities.Etudiant;
import ma.fpl.etudiantservice.entities.FiliereSnapshot;
import ma.fpl.etudiantservice.mapper.EtudiantMapper;
import ma.fpl.etudiantservice.repository.EtudiantRepository;
import ma.fpl.etudiantservice.repository.FiliereSnapshotRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class EtudiantService {

    private final EtudiantRepository etudiantRepository;
    private final FiliereSnapshotRepository filiereRepository;
    private final EtudiantMapper etudiantMapper;

    public EtudiantService(EtudiantRepository etudiantRepository,
                           FiliereSnapshotRepository filiereRepository,
                           EtudiantMapper etudiantMapper) {
        this.etudiantRepository = etudiantRepository;
        this.filiereRepository = filiereRepository;
        this.etudiantMapper = etudiantMapper;
    }

    private Etudiant trouverEtudiant(Long id) {
        return etudiantRepository.findById(id)
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.NOT_FOUND, "Etudiant introuvable : " + id));
    }

    // La filiere doit deja etre dans la projection locale (sinon Kafka n'a pas encore livre l'evenement)
    private FiliereSnapshot trouverFiliere(Long id) {
        return filiereRepository.findById(id)
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.CONFLICT,
                                "Filiere non synchronisee : verifier Kafka"));
    }

    private void verifierFiliereActive(Long id) {
        if (!trouverFiliere(id).isActive()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Filiere inactive : inscription interdite");
        }
    }

    private ResponseEtudiantDto versDto(Etudiant etudiant) {
        return etudiantMapper.toDto(etudiant, trouverFiliere(etudiant.getFiliereId()));
    }

    @Transactional
    public ResponseEtudiantDto ajouter(RequestEtudiantDto dto) {
        if (etudiantRepository.existsByCne(dto.cne())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "CNE deja utilise");
        }
        verifierFiliereActive(dto.filiereId());
        return versDto(etudiantRepository.save(etudiantMapper.toEntity(dto)));
    }

    @Transactional
    public ResponseEtudiantDto modifier(Long id, RequestEtudiantDto dto) {
        Etudiant etudiant = trouverEtudiant(id);
        if (etudiantRepository.existsByCneAndIdNot(dto.cne(), id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "CNE deja utilise");
        }
        verifierFiliereActive(dto.filiereId());
        etudiantMapper.updateEntity(etudiant, dto);
        return versDto(etudiantRepository.save(etudiant));
    }

    @Transactional
    public void supprimer(Long id) {
        etudiantRepository.delete(trouverEtudiant(id));
    }

    @Transactional(readOnly = true)
    public ResponseEtudiantDto afficherParId(Long id) {
        return versDto(trouverEtudiant(id));
    }

    @Transactional(readOnly = true)
    public List<ResponseEtudiantDto> afficherTous() {
        return etudiantRepository.findAll()
                .stream()
                .map(this::versDto)
                .toList();
    }
}
