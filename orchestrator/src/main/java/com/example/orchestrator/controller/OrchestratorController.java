package com.example.orchestrator.controller;

import com.example.orchestrator.model.Intervention;
import com.example.orchestrator.model.WorkflowLogEntry;
import com.example.orchestrator.service.GrpcTelemetrieClientService;
import com.example.orchestrator.service.WorkflowOrchestratorService;
import com.example.telemetrie.grpc.Resume;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@RestController
@CrossOrigin(origins = "*")
public class OrchestratorController {

    private final WorkflowOrchestratorService workflowService;
    private final GrpcTelemetrieClientService grpcClient;

    public OrchestratorController(WorkflowOrchestratorService workflowService,
                                  GrpcTelemetrieClientService grpcClient) {
        this.workflowService = workflowService;
        this.grpcClient = grpcClient;
    }

    @GetMapping("/interventions")
    public List<Intervention> getInterventions() {
        return workflowService.getInterventions();
    }

    @GetMapping("/interventions/{id}")
    public Intervention getIntervention(@PathVariable Long id) {
        return workflowService.getInterventionById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Intervention non trouvée"));
    }

    @GetMapping("/workflow/log")
    public List<WorkflowLogEntry> getWorkflowLog() {
        return workflowService.getWorkflowLogs();
    }

    @PostMapping("/simulate/{patientId}")
    public Map<String, Object> simulate(@PathVariable Long patientId) {
        try {
            Resume resume = grpcClient.simulerCrisePatient(patientId);
            return Map.of(
                    "patientId", patientId,
                    "totalRecues", resume.getTotalRecues(),
                    "alertesDetectees", resume.getAlertesDetectees(),
                    "message", resume.getMessage()
            );
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Impossible de contacter grpc-service : " + e.getMessage());
        }
    }
}
