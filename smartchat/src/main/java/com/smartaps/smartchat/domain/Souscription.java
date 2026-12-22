package com.smartaps.smartchat.domain;

import jakarta.persistence.*;
import lombok.*;
import java.util.Date;

@Entity
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Souscription {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idSouscription;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_client", nullable = false)
    private Client client;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_offre", nullable = false)
    private Offre offre;

    @Temporal(TemporalType.DATE)
    @Builder.Default
    private Date dateDebut = new Date();

    @Temporal(TemporalType.DATE)
    private Date dateFin;

    @Column(nullable = false, length = 24)
    @Builder.Default
    private String statut = "ACTIVE";
}
