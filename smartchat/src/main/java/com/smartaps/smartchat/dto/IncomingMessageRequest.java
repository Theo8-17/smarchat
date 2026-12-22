package com.smartaps.smartchat.dto;

import com.smartaps.smartchat.domain.Canal;

public class IncomingMessageRequest {

    private String telephone;
    private String contenu;
    private Canal canal;

    public String getTelephone() {
        return telephone;
    }

    public void setTelephone(String telephone) {
        this.telephone = telephone;
    }

    public String getContenu() {
        return contenu;
    }

    public void setContenu(String contenu) {
        this.contenu = contenu;
    }

    public Canal getCanal() {
        return canal;
    }

    public void setCanal(Canal canal) {
        this.canal = canal;
    }
}