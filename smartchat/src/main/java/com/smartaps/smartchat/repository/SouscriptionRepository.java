package com.smartaps.smartchat.repository;

import com.smartaps.smartchat.domain.Souscription;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SouscriptionRepository extends JpaRepository<Souscription, Long> {
    long countByStatutIgnoreCase(String statut);
    boolean existsByClient_IdClientAndStatutIgnoreCase(Long idClient, String statut);
    boolean existsByOffre_IdOffre(Long idOffre);
}
