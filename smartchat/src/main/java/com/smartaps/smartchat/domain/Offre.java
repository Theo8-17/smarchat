package com.smartaps.smartchat.domain;

import jakarta.persistence.*;
import lombok.*;
import java.util.Date;

@Entity
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Offre {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idOffre;

    @Column(nullable = false, unique = true, length = 100)
    private String nom;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false)
    private Double prix;

    @Column(nullable = false)
    private Integer dureeJours;

    @Builder.Default
    private String statut = "ACTIVE";

    @Temporal(TemporalType.TIMESTAMP)
    @Builder.Default
    private Date dateCreation = new Date();
}
