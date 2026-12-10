package com.example.orchestrator.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Intervention {
    private Long id;
    private Long patientId;
    private String nomPatient;
    private String identifiantCnam;
    private String serviceHospitalier;
    private String typeAlerte;
    private String messageAlerte;
    private String couvertureCnam;
    private Boolean droitsOuverts;
    private Integer tauxRemboursement;
    private Long rdvUrgenceId;
    private String dateRdv;
    private String graphqlInterventionId;
    private String statut;
    private LocalDateTime horodatage;
}
