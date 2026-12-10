package com.example.graphqlservice.model;

import jakarta.persistence.*;
import lombok.*;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
@Entity
public class Patient {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String identifiantCnam;
    private String nom;
    private String prenom;
    private String dateNaissance;
    private String telephone;
    private String email;
    private String adresse;
    private String serviceHospitalier;
    private String pathologie;

    @Enumerated(EnumType.STRING)
    private NiveauRisque niveauRisque;
}
