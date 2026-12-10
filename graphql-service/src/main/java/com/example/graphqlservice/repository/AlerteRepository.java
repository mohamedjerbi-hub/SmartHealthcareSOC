package com.example.graphqlservice.repository;

import com.example.graphqlservice.model.Alerte;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface AlerteRepository extends JpaRepository<Alerte, Long> {
    List<Alerte> findByPatientIdOrderByHorodatageDesc(Long patientId);
    List<Alerte> findAllByOrderByHorodatageDesc();
}
