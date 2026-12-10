package com.example.graphqlservice.dto;

import com.example.graphqlservice.model.TypeAlerte;
import lombok.Data;

@Data
public class FicheInterventionInput {
    private Long patientId;
    private TypeAlerte typeAlerte;
    private String messageAlerte;
    private String couvertureCnam;
    private Boolean droitsOuverts;
    private Integer tauxRemboursement;
    private Long rdvUrgenceId;
    private String dateRdv;
    private String statut;
    private String resume;
}
