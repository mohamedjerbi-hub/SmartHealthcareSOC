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
public class WorkflowLogEntry {
    private Long id;
    private Long interventionId;
    private Long patientId;
    private String etape;
    private String statut; // OK | ERREUR
    private long dureeMs;
    private String details;
    private LocalDateTime horodatage;
}
