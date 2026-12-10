package com.example.orchestrator.service;

import com.example.telemetrie.grpc.*;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.stub.StreamObserver;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

@Slf4j
@Service
public class GrpcTelemetrieClientService {

    private final WorkflowOrchestratorService workflowService;

    @Value("${grpc.host:localhost}")
    private String grpcHost;

    @Value("${grpc.port:9090}")
    private int grpcPort;

    private ManagedChannel channel;
    private final ExecutorService workflowExecutor = Executors.newCachedThreadPool();
    private final ExecutorService subscriberThread = Executors.newSingleThreadExecutor();
    private final AtomicBoolean actif = new AtomicBoolean(true);

    public GrpcTelemetrieClientService(WorkflowOrchestratorService workflowService) {
        this.workflowService = workflowService;
    }

    @PostConstruct
    public void demarrerAbonnement() {
        channel = ManagedChannelBuilder.forAddress(grpcHost, grpcPort)
                .usePlaintext()
                .build();

        // Boucle de souscription avec reconnexion automatique toutes les 5s
        subscriberThread.submit(this::boucleAbonnementAlertes);
    }

    private void boucleAbonnementAlertes() {
        while (actif.get()) {
            CountDownLatch disconnectedLatch = new CountDownLatch(1);
            try {
                log.info("Abonnement à SuivreAlertes sur {}:{}...", grpcHost, grpcPort);
                TelemetrieServiceGrpc.TelemetrieServiceStub stub = TelemetrieServiceGrpc.newStub(channel);

                Abonnement abonnement = Abonnement.newBuilder()
                        .setClientId("orchestrator")
                        .setPatientId(0L) // tous les patients
                        .build();

                stub.suivreAlertes(abonnement, new StreamObserver<>() {
                    @Override
                    public void onNext(Alerte alerte) {
                        log.warn("Alerte reçue via gRPC : patient={}, type={}, msg={}",
                                alerte.getPatientId(), alerte.getType(), alerte.getMessage());
                        // Exécute le workflow de manière asynchrone pour ne pas bloquer le flux gRPC
                        workflowExecutor.submit(() -> workflowService.traiterAlerte(alerte));
                    }

                    @Override
                    public void onError(Throwable t) {
                        log.warn("Flux SuivreAlertes interrompu ({}). Reconnexion dans 5 s...", t.getMessage());
                        disconnectedLatch.countDown();
                    }

                    @Override
                    public void onCompleted() {
                        log.info("Flux SuivreAlertes terminé par le serveur. Reconnexion dans 5 s...");
                        disconnectedLatch.countDown();
                    }
                });

                disconnectedLatch.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception e) {
                log.warn("Erreur connexion gRPC ({}). Nouvelle tentative dans 5 s...", e.getMessage());
            }

            if (actif.get()) {
                try {
                    Thread.sleep(5000);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
    }

    // Envoie 3 constantes critiques en streaming vers grpc-service pour la démo
    public Resume simulerCrisePatient(long patientId) throws Exception {
        TelemetrieServiceGrpc.TelemetrieServiceStub stub = TelemetrieServiceGrpc.newStub(channel);
        CompletableFuture<Resume> futureResume = new CompletableFuture<>();

        StreamObserver<Constante> requestObserver = stub.envoyerConstantes(new StreamObserver<>() {
            @Override
            public void onNext(Resume resume) {
                futureResume.complete(resume);
            }

            @Override
            public void onError(Throwable t) {
                futureResume.completeExceptionally(t);
            }

            @Override
            public void onCompleted() {
                // Résumé déjà reçu dans onNext
            }
        });

        String now = Instant.now().toString();
        requestObserver.onNext(Constante.newBuilder()
                .setPatientId(patientId)
                .setFrequenceCardiaque(162) // > 140 => TACHYCARDIE
                .setSpo2(95)
                .setTemperature(37.4)
                .setChute(false)
                .setHorodatage(now)
                .build());

        requestObserver.onNext(Constante.newBuilder()
                .setPatientId(patientId)
                .setFrequenceCardiaque(155)
                .setSpo2(84) // < 90 => DETRESSE_RESPIRATOIRE
                .setTemperature(37.8)
                .setChute(false)
                .setHorodatage(now)
                .build());

        requestObserver.onNext(Constante.newBuilder()
                .setPatientId(patientId)
                .setFrequenceCardiaque(130)
                .setSpo2(88)
                .setTemperature(40.1) // > 39.5 => FIEVRE
                .setChute(false)
                .setHorodatage(now)
                .build());

        requestObserver.onCompleted();
        return futureResume.get(10, TimeUnit.SECONDS);
    }

    @PreDestroy
    public void arreter() {
        actif.set(false);
        subscriberThread.shutdownNow();
        workflowExecutor.shutdown();
        if (channel != null) {
            channel.shutdownNow();
        }
    }
}
