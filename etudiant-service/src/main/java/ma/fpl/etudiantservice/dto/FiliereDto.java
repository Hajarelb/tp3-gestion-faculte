package ma.fpl.etudiantservice.dto;

// Filiere telle qu'elle apparait dans la reponse Etudiant (venue de la projection locale)
public record FiliereDto(
        Long id,
        String code,
        String libelle,
        boolean active
) {
}
