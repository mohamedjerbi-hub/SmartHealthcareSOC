package com.example.restservice.repository;

import com.example.restservice.model.RendezVous;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface RendezVousRepository extends JpaRepository<RendezVous, Long> {
    java.util.List<RendezVous> findByDateHeureBetween(java.time.LocalDateTime start, java.time.LocalDateTime end);
}

