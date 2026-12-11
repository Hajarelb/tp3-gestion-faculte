package ma.fpl.filiereservice.service;

import ma.fpl.filiereservice.dto.RequestFiliereDto;
import ma.fpl.filiereservice.dto.ResponseFiliereDto;
import ma.fpl.filiereservice.entities.Filiere;
import ma.fpl.filiereservice.event.FiliereEvent;
import ma.fpl.filiereservice.mappers.FiliereMapper;
import ma.fpl.filiereservice.repository.FiliereRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;

@Service
public class FiliereService {

    private final FiliereRepository filiereRepository;
    private final FiliereMapper filiereMapper;
    private final ApplicationEventPublisher events;

    public FiliereService(FiliereRepository filiereRepository,
                          FiliereMapper filiereMapper,
                          ApplicationEventPublisher events) {
        this.filiereRepository = filiereRepository;
        this.filiereMapper = filiereMapper;
        this.events = events;
    }

    private Filiere trouverFiliere(Long id) {
        return filiereRepository.findById(id)
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.NOT_FOUND, "Filiere introuvable : " + id));
    }

    private FiliereEvent evenement(String type, Filiere filiere) {
        return new FiliereEvent(type, filiere.getId(), filiere.getCode(),
                filiere.getLibelle(), Instant.now());
    }

    // @Transactional est INDISPENSABLE : sans transaction, le listener AFTER_COMMIT ne se declenche jamais
    @Transactional
    public ResponseFiliereDto ajouter(RequestFiliereDto dto) {
        if (filiereRepository.existsByCode(dto.code())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Code deja utilise");
        }
        Filiere filiere = filiereRepository.save(filiereMapper.toEntity(dto));
        events.publishEvent(evenement("CREATED", filiere));
        return filiereMapper.toDto(filiere);
    }

    @Transactional
    public ResponseFiliereDto modifier(Long id, RequestFiliereDto dto) {
        Filiere filiere = trouverFiliere(id);
        if (filiereRepository.existsByCodeAndIdNot(dto.code(), id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Code deja utilise");
        }
        filiereMapper.updateEntity(filiere, dto);
        filiereRepository.save(filiere);
        events.publishEvent(evenement("UPDATED", filiere));
        return filiereMapper.toDto(filiere);
    }

    @Transactional
    public void supprimer(Long id) {
        Filiere filiere = trouverFiliere(id);
        filiereRepository.delete(filiere);
        events.publishEvent(evenement("DELETED", filiere));
    }

    @Transactional(readOnly = true)
    public ResponseFiliereDto afficherParId(Long id) {
        return filiereMapper.toDto(trouverFiliere(id));
    }

    @Transactional(readOnly = true)
    public List<ResponseFiliereDto> afficherToutes() {
        return filiereRepository.findAll()
                .stream()
                .map(filiereMapper::toDto)
                .toList();
    }
}
