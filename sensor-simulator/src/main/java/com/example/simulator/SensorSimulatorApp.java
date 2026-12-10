package com.example.simulator;

import com.example.telemetrie.grpc.Constante;
import com.example.telemetrie.grpc.Resume;
import com.example.telemetrie.grpc.TelemetrieServiceGrpc;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.stub.StreamObserver;

import java.time.Instant;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

public class SensorSimulatorApp {

    public static void main(String[] args) throws InterruptedException {
        long patientId = 1L;
        boolean modeCritique = false;
        int dureeSecondes = 15; // 0 = infini jusqu'à Ctrl+C

        for (String arg : args) {
            if (arg.startsWith("--patient=")) {
                patientId = Long.parseLong(arg.substring("--patient=".length()));
            } else if ("--critique".equals(arg)) {
                modeCritique = true;
            } else if (arg.startsWith("--duree=")) {
                dureeSecondes = Integer.parseInt(arg.substring("--duree=".length()));
            }
        }

        String host = System.getenv().getOrDefault("GRPC_HOST", "localhost");
        int port = Integer.parseInt(System.getenv().getOrDefault("GRPC_PORT", "9090"));

        System.out.printf("Démarrage simulateur : patient=%d, critique=%s, duree=%ds, cible=%s:%d%n",
                patientId, modeCritique, dureeSecondes, host, port);

        ManagedChannel channel = ManagedChannelBuilder.forAddress(host, port)
                .usePlaintext()
                .build();

        TelemetrieServiceGrpc.TelemetrieServiceStub asyncStub = TelemetrieServiceGrpc.newStub(channel);
        CountDownLatch finishLatch = new CountDownLatch(1);

        StreamObserver<Resume> responseObserver = new StreamObserver<>() {
            @Override
            public void onNext(Resume resume) {
                System.out.printf("Résumé reçu du serveur : totalRecues=%d, alertesDetectees=%d, message=%s%n",
                        resume.getTotalRecues(), resume.getAlertesDetectees(), resume.getMessage());
            }

            @Override
            public void onError(Throwable t) {
                System.err.println("Erreur gRPC : " + t.getMessage());
                finishLatch.countDown();
            }

            @Override
            public void onCompleted() {
                System.out.println("Flux terminé proprement.");
                finishLatch.countDown();
            }
        };

        StreamObserver<Constante> requestObserver = asyncStub.envoyerConstantes(responseObserver);
        Random random = new Random();
        AtomicBoolean fluxTermine = new AtomicBoolean(false);

        // Fermeture propre si arrêt manuel (Ctrl+C)
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try {
                if (fluxTermine.compareAndSet(false, true)) {
                    requestObserver.onCompleted();
                }
                channel.shutdown().awaitTermination(3, TimeUnit.SECONDS);
            } catch (Exception ignored) {
            }
        }));

        try {
            int seconde = 0;
            while (dureeSecondes == 0 || seconde < dureeSecondes) {
                seconde++;

                // Valeurs normales aléatoires
                int fc = 65 + random.nextInt(30); // 65..94 bpm
                int spo2 = 95 + random.nextInt(5); // 95..99 %
                double temp = Math.round((36.5 + random.nextDouble() * 0.9) * 10.0) / 10.0;
                boolean chute = false;

                // En mode --critique, déclenche une anomalie après 5 secondes
                if (modeCritique && seconde > 5) {
                    if (random.nextBoolean()) {
                        fc = 160;
                    } else {
                        spo2 = 85;
                    }
                }

                Constante constante = Constante.newBuilder()
                        .setPatientId(patientId)
                        .setFrequenceCardiaque(fc)
                        .setSpo2(spo2)
                        .setTemperature(temp)
                        .setChute(chute)
                        .setHorodatage(Instant.now().toString())
                        .build();

                System.out.printf("[%ds] Envoi -> patient=%d FC=%d SpO2=%d%% Temp=%.1f°C%n",
                        seconde, patientId, fc, spo2, temp);

                requestObserver.onNext(constante);
                Thread.sleep(1000);
            }

            if (fluxTermine.compareAndSet(false, true)) {
                requestObserver.onCompleted();
            }
            finishLatch.await(10, TimeUnit.SECONDS);
        } finally {
            channel.shutdown().awaitTermination(5, TimeUnit.SECONDS);
        }
    }
}
