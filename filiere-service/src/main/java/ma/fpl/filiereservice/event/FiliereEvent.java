package ma.fpl.filiereservice.event;

import java.time.Instant;

/**
 * Contrat de l'evenement publie dans Kafka.
 * type : CREATED, UPDATED ou DELETED.
 * Le meme contrat JSON est redeclare dans etudiant-service (aucune dependance Java partagee).
 */
public record FiliereEvent(String type, Long id, String code,
                           String libelle, Instant occurredAt) {
}
