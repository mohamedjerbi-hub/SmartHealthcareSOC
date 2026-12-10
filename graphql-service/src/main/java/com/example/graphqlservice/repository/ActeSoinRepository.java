package com.example.graphqlservice.repository;

import com.example.graphqlservice.model.ActeSoin;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface ActeSoinRepository extends JpaRepository<ActeSoin, Long> {
    List<ActeSoin> findByPatientIdOrderByDateDesc(Long patientId);
}
