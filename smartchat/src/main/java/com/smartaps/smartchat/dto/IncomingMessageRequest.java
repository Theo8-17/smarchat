package com.smartaps.smartchat.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IncomingMessageRequest {

    // Le numéro de téléphone de l'expéditeur (ex: +2250700000000) [2]
    private String telephone;

    // Le texte du message (ex: "SOLDE" ou "2") [2]
    private String contenu;

    // Le canal utilisé (SMS ou WHATSAPP) [2]
    private String canal;
}