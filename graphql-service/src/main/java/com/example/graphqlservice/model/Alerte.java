package com.example.graphqlservice.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
@Entity
public class Alerte {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne
    @JoinColumn(name = "patient_id")
    private Patient patient;
    @Enumerated(EnumType.STRING)
    private TypeAlerte type;
    @Enumerated(EnumType.STRING)
    private NiveauAlerte niveau;
    private String message;
    private LocalDateTime horodatage;
}

