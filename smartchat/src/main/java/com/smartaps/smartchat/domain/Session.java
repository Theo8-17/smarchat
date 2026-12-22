package com.smartaps.smartchat.domain;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Table(name = "session", indexes = {
        @Index(name = "idx_session_client_active", columnList = "id_client, active")
})
public class Session {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idSession;

    private String etatCourant;

    @Temporal(TemporalType.TIMESTAMP)
    private Date dateCreation;

    @Temporal(TemporalType.TIMESTAMP)
    private Date dateExpiration;

    @Builder.Default
    private Boolean active = true;

    @Builder.Default
    private Boolean simulation = false;

    // --- CHAMPS POUR LE TRANSFERT INTERACTIF [Conversation] ---
    // Ces champs permettent de stocker les infos étape par étape
    private Double montantTemporaire;

    private String destinataireTemporaire;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_client", nullable = false)
    @JsonIgnore
    private Client client;

    @OneToMany(mappedBy = "session")
    @Builder.Default
    private List<Message> messages = new ArrayList<>();
}
