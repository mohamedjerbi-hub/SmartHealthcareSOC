package com.example.graphqlservice.model;

import jakarta.persistence.*;
import lombok.*;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Entity
public class Traitement {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "patient_id")
    private Patient patient;

    private String description;
    private String medecin;
    private String dateDebut;

    @ElementCollection(fetch = FetchType.EAGER)
    private List<String> medicaments;
}
