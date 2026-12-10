package com.example.graphqlservice.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
@Entity
public class ConstanteVitale {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne
    @JoinColumn(name = "patient_id")
    private Patient patient;
    private int frequenceCardiaque;
    private int spo2;
    private double temperature;
    private boolean chute;
    private LocalDateTime horodatage;
}

