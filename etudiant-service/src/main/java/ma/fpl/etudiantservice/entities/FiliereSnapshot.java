package ma.fpl.etudiantservice.entities;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Projection locale (copie) d'une filiere, alimentee uniquement par les evenements Kafka.
 * L'id est celui de la filiere d'origine : il n'est donc pas auto-genere.
 */
@Entity
@Table(name = "filieres_snapshot")
@Getter
@Setter
@NoArgsConstructor
public class FiliereSnapshot {

    @Id
    private Long id;

    private String code;

    private String libelle;

    private boolean active;
}
