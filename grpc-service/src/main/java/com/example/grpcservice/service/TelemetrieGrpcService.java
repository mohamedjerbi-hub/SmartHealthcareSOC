package com.example.grpcservice.service;

import com.example.telemetrie.grpc.*;
import io.grpc.Status;
import io.grpc.stub.ServerCallStreamObserver;
import io.grpc.stub.StreamObserver;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
@Service
public class TelemetrieGrpcService extends TelemetrieServiceGrpc.TelemetrieServiceImplBase {

    // Dernière constante reçue par identifiant patient
    private final ConcurrentHashMap<Long, Constante> dernieresConstantes = new ConcurrentHashMap<>();

    // Liste thread-safe des abonnés connectés à SuivreAlertes
    private final CopyOnWriteArrayList<Abonne> abonnes = new CopyOnWriteArrayList<>();

    private static class Abonne {
        final String clientId;
        final long patientIdFiltre;
        final StreamObserver<Alerte> observer;

        Abonne(String clientId, long patientIdFiltre, StreamObserver<Alerte> observer) {
            this.clientId = clientId;
            this.patientIdFiltre = patientIdFiltre;
            this.observer = observer;
        }
    }

    @Override
    public StreamObserver<Constante> envoyerConstantes(StreamObserver<Resume> responseObserver) {
        AtomicInteger totalRecues = new AtomicInteger(0);
        AtomicInteger alertesDetectees = new AtomicInteger(0);

        return new StreamObserver<>() {
            @Override
            public void onNext(Constante constante) {
                int count = totalRecues.incrementAndGet();
                String horodatage = constante.getHorodatage().isBlank()
                        ? Instant.now().toString()
                        : constante.getHorodatage();

                Constante normalisee = constante.toBuilder()
                        .setHorodatage(horodatage)
                        .build();

                // Mémorise la dernière constante du patient
                dernieresConstantes.put(constante.getPatientId(), normalisee);

                log.info("Constante #{} patient={} FC={} SpO2={} Temp={} Chute={}",
                        count, constante.getPatientId(), constante.getFrequenceCardiaque(),
                        constante.getSpo2(), constante.getTemperature(), constante.getChute());

                // Vérifie les seuils critiques définis dans CONTEXTE.md
                List<Alerte> alertes = detecterAlertes(normalisee);
                for (Alerte alerte : alertes) {
                    alertesDetectees.incrementAndGet();
                    publierAlerte(alerte);
                }
            }

            @Override
            public void onError(Throwable t) {
                log.warn("Erreur dans le flux EnvoyerConstantes : {}", t.getMessage());
            }

            @Override
            public void onCompleted() {
                Resume resume = Resume.newBuilder()
                        .setTotalRecues(totalRecues.get())
                        .setAlertesDetectees(alertesDetectees.get())
                        .setMessage("Flux traité avec succès")
                        .build();
                responseObserver.onNext(resume);
                responseObserver.onCompleted();
            }
        };
    }

    @Override
    public void suivreAlertes(Abonnement request, StreamObserver<Alerte> responseObserver) {
        String clientId = request.getClientId().isBlank() ? UUID.randomUUID().toString() : request.getClientId();
        Abonne abonne = new Abonne(clientId, request.getPatientId(), responseObserver);
        abonnes.add(abonne);
        log.info("Nouvel abonné aux alertes : clientId={}, filtrePatient={}", clientId, request.getPatientId());

        // Nettoyage automatique lors de la déconnexion du client
        if (responseObserver instanceof ServerCallStreamObserver<Alerte> serverObserver) {
            serverObserver.setOnCancelHandler(() -> {
                abonnes.remove(abonne);
                log.info("Abonné déconnecté : {}", clientId);
            });
        }
    }

    @Override
    public void derniereConstante(PatientRequest request, StreamObserver<Constante> responseObserver) {
        Constante constante = dernieresConstantes.get(request.getPatientId());
        if (constante == null) {
            responseObserver.onError(Status.NOT_FOUND
                    .withDescription("Aucune constante enregistrée pour le patient " + request.getPatientId())
                    .asRuntimeException());
            return;
        }
        responseObserver.onNext(constante);
        responseObserver.onCompleted();
    }

    // Détection des seuils critiques : FC > 140 ou < 40, SpO2 < 90, temp > 39.5, chute = true
    private List<Alerte> detecterAlertes(Constante c) {
        List<Alerte> result = new ArrayList<>();
        String horodatage = c.getHorodatage();

        if (c.getFrequenceCardiaque() > 140) {
            result.add(creerAlerte(c.getPatientId(), "TACHYCARDIE",
                    "Tachycardie critique : FC=" + c.getFrequenceCardiaque() + " bpm (> 140)", horodatage));
        } else if (c.getFrequenceCardiaque() < 40) {
            result.add(creerAlerte(c.getPatientId(), "BRADYCARDIE",
                    "Bradycardie critique : FC=" + c.getFrequenceCardiaque() + " bpm (< 40)", horodatage));
        }

        if (c.getSpo2() < 90) {
            result.add(creerAlerte(c.getPatientId(), "DETRESSE_RESPIRATOIRE",
                    "Détresse respiratoire : SpO2=" + c.getSpo2() + "% (< 90)", horodatage));
        }

        if (c.getTemperature() > 39.5) {
            result.add(creerAlerte(c.getPatientId(), "FIEVRE",
                    "Fièvre critique : température=" + c.getTemperature() + " °C (> 39.5)", horodatage));
        }

        if (c.getChute()) {
            result.add(creerAlerte(c.getPatientId(), "CHUTE",
                    "Chute détectée pour le patient " + c.getPatientId(), horodatage));
        }

        return result;
    }

    private Alerte creerAlerte(long patientId, String type, String message, String horodatage) {
        return Alerte.newBuilder()
                .setId(UUID.randomUUID().toString())
                .setPatientId(patientId)
                .setType(type)
                .setNiveau("CRITIQUE")
                .setMessage(message)
                .setHorodatage(horodatage)
                .build();
    }

    // Diffuse une alerte vers tous les abonnés correspondants
    private void publierAlerte(Alerte alerte) {
        log.warn("ALERTE CRITIQUE [patient={}] {} - {}", alerte.getPatientId(), alerte.getType(), alerte.getMessage());
        for (Abonne abonne : abonnes) {
            if (abonne.patientIdFiltre != 0 && abonne.patientIdFiltre != alerte.getPatientId()) {
                continue;
            }
            try {
                // StreamObserver n'est pas thread-safe : synchronisation par abonné
                synchronized (abonne) {
                    abonne.observer.onNext(alerte);
                }
            } catch (Exception e) {
                abonnes.remove(abonne);
                log.info("Abonné retiré suite à une erreur d'envoi : {}", abonne.clientId);
            }
        }
    }
}
