package com.example.restservice.controller;

import com.example.restservice.model.*;
import com.example.restservice.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.time.*;
import java.util.*;
import java.util.stream.*;

@RestController
@RequestMapping("/api")
@CrossOrigin // autorise CORS depuis n'importe quel domaine
public class RestServiceController {

    private final PatientRepository patientRepo;
    private final RendezVousRepository rdvRepo;
    private final OrdonnanceRepository ordonnanceRepo;

    public RestServiceController(PatientRepository patientRepo,
                                 RendezVousRepository rdvRepo,
                                 OrdonnanceRepository ordonnanceRepo) {
        this.patientRepo = patientRepo;
        this.rdvRepo = rdvRepo;
        this.ordonnanceRepo = ordonnanceRepo;
    }

    // ---------- Patients ----------
    @GetMapping(value = "/patients", produces = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE})
    public List<Patient> getAllPatients() {
        return patientRepo.findAll();
    }

    @GetMapping(value = "/patients/{id}", produces = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE})
    public Patient getPatient(@PathVariable("id") Long id) {
        return patientRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Patient non trouvé"));
    }

    @PutMapping(value = "/patients/{id}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE})
    public Patient updatePatient(@PathVariable("id") Long id, @RequestBody Patient updated) {
        Patient patient = patientRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Patient non trouvé"));
        // mise à jour simple des champs (sauf id)
        patient.setIdentifiantCnam(updated.getIdentifiantCnam());
        patient.setNom(updated.getNom());
        patient.setPrenom(updated.getPrenom());
        patient.setDateNaissance(updated.getDateNaissance());
        patient.setTelephone(updated.getTelephone());
        patient.setEmail(updated.getEmail());
        patient.setAdresse(updated.getAdresse());
        patient.setServiceHospitalier(updated.getServiceHospitalier());
        patient.setPathologie(updated.getPathologie());
        patient.setNiveauRisque(updated.getNiveauRisque());
        return patientRepo.save(patient);
    }

    // ---------- Créneaux ----------
    @GetMapping(value = "/creneaux", produces = MediaType.APPLICATION_JSON_VALUE)
    public List<LocalDateTime> getFreeSlots(@RequestParam(value = "medecin", required = false) String medecin,
                                            @RequestParam("date") String date) {
        LocalDate localDate = LocalDate.parse(date);
        LocalDateTime startOfDay = localDate.atTime(9, 0);
        LocalDateTime endOfDay = localDate.atTime(17, 0);
        // Générer tous les intervalles de 30 min
        List<LocalDateTime> allSlots = new ArrayList<>();
        for (LocalDateTime t = startOfDay; t.isBefore(endOfDay); t = t.plusMinutes(30)) {
            allSlots.add(t);
        }
        // Rdv déjà réservés (optionnel filtrer par médecin)
        List<RendezVous> occupied = (medecin == null || medecin.isEmpty())
                ? rdvRepo.findByDateHeureBetween(startOfDay, endOfDay)
                : rdvRepo.findByDateHeureBetween(startOfDay, endOfDay).stream()
                    .filter(r -> medecin.equals(r.getMedecin()))
                    .collect(Collectors.toList());
        Set<LocalDateTime> taken = occupied.stream()
                .map(RendezVous::getDateHeure)
                .collect(Collectors.toSet());
        return allSlots.stream()
                .filter(slot -> !taken.contains(slot))
                .collect(Collectors.toList());
    }

    // ---------- RendezVous ----------
    @GetMapping(value = "/rendezvous", produces = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE})
    public List<RendezVous> getAllRdv() {
        return rdvRepo.findAll();
    }

    @GetMapping(value = "/rendezvous/{id}", produces = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE})
    public RendezVous getRdv(@PathVariable("id") Long id) {
        return rdvRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Rendez‑vous non trouvé"));
    }

    @PostMapping(value = "/rendezvous", consumes = MediaType.APPLICATION_JSON_VALUE, produces = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE})
    public RendezVous createRdv(@RequestBody RendezVous rdv) {
        // le client doit fournir patient (id) et dateHeure
        if (rdv.getPatient() == null || rdv.getPatient().getId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Patient requis");
        }
        Patient patient = patientRepo.findById(rdv.getPatient().getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Patient non trouvé"));
        rdv.setPatient(patient);
        return rdvRepo.save(rdv);
    }

    @PutMapping(value = "/rendezvous/{id}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE})
    public RendezVous updateRdv(@PathVariable("id") Long id, @RequestBody RendezVous updated) {
        RendezVous rdv = rdvRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Rendez‑vous non trouvé"));
        rdv.setMedecin(updated.getMedecin());
        rdv.setDateHeure(updated.getDateHeure());
        rdv.setMotif(updated.getMotif());
        rdv.setStatut(updated.getStatut());
        // patient update éventuel
        if (updated.getPatient() != null && updated.getPatient().getId() != null) {
            Patient patient = patientRepo.findById(updated.getPatient().getId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Patient non trouvé"));
            rdv.setPatient(patient);
        }
        return rdvRepo.save(rdv);
    }

    @DeleteMapping(value = "/rendezvous/{id}")
    public ResponseEntity<Void> deleteRdv(@PathVariable("id") Long id) {
        if (!rdvRepo.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Rendez‑vous non trouvé");
        }
        rdvRepo.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping(value = "/patients/{id}/rendezvous", produces = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE})
    public List<RendezVous> getRdvByPatient(@PathVariable("id") Long id) {
        Patient patient = patientRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Patient non trouvé"));
        return rdvRepo.findAll().stream()
                .filter(r -> r.getPatient().getId().equals(patient.getId()))
                .collect(Collectors.toList());
    }

    // ---------- Urgence ----------
    @PostMapping(value = "/rendezvous/urgence", consumes = MediaType.APPLICATION_JSON_VALUE, produces = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE})
    public RendezVous createUrgence(@RequestBody Map<String, String> payload) {
        Long patientId = Long.valueOf(payload.get("patientId"));
        String motif = payload.get("motif");
        Patient patient = patientRepo.findById(patientId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Patient non trouvé"));
        // prochain créneau libre (aujourd'hui ou demain) à partir de maintenant
        LocalDateTime cursor = LocalDateTime.now();
        LocalDate date = cursor.toLocalDate();
        while (true) {
            final LocalDateTime reference = cursor;
            List<LocalDateTime> free = getFreeSlots(null, date.toString());
            Optional<LocalDateTime> next = free.stream()
                    .filter(t -> t.isAfter(reference))
                    .findFirst();
            if (next.isPresent()) {
                RendezVous rdv = RendezVous.builder()
                        .patient(patient)
                        .medecin("Urgence")
                        .dateHeure(next.get())
                        .motif(motif)
                        .statut(Statut.URGENCE)
                        .build();
                return rdvRepo.save(rdv);
            }
            // aucun créneau aujourd'hui, passer au jour suivant
            date = date.plusDays(1);
            cursor = date.atStartOfDay();
        }
    }

    // ---------- Ordonnances ----------
    @GetMapping(value = "/patients/{id}/ordonnances", produces = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE})
    public List<Ordonnance> getOrdonnancesByPatient(@PathVariable("id") Long id) {
        Patient patient = patientRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Patient non trouvé"));
        return ordonnanceRepo.findByPatientId(patient.getId());
    }
}

