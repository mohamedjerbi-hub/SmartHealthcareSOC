package com.example.graphqlservice.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
@Entity
public class FicheIntervention {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "patient_id")
    private Patient patient;

    @Enumerated(EnumType.STRING)
    private TypeAlerte typeAlerte;

    private String messageAlerte;
    private String couvertureCnam;
    private Boolean droitsOuverts;
    private Integer tauxRemboursement;
    private Long rdvUrgenceId;
    private String dateRdv;
    private String statut;
    private String resume;
    private LocalDateTime horodatage;
}
