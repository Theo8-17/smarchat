package com.smartaps.smartchat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartaps.smartchat.domain.Admin;
import com.smartaps.smartchat.repository.AdminRepository;
import com.smartaps.smartchat.domain.Client;
import com.smartaps.smartchat.repository.ClientRepository;
import com.smartaps.smartchat.repository.SessionRepository;
import com.smartaps.smartchat.repository.OtpRepository;
import com.smartaps.smartchat.repository.MessageRepository;
import com.smartaps.smartchat.service.SessionService;
import com.smartaps.smartchat.service.OtpService;
import com.smartaps.smartchat.service.AuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AdminFlowsTests {
    @Autowired MockMvc mvc;
    @Autowired AdminRepository admins;
    @Autowired PasswordEncoder passwords;
    @Autowired ObjectMapper json;
    @Autowired ClientRepository clients;
    @Autowired SessionRepository sessions;
    @Autowired OtpRepository otps;
    @Autowired MessageRepository messages;
    @Autowired SessionService sessionService;
    @Autowired OtpService otpService;
    @Autowired AuthService authService;
    String authorization;

    @Test
    void simulatedConversationIsSavedAndKeepsRealSessionSeparate() throws Exception {
        Client client = clients.save(Client.builder().coreBankingId("SIM-TEST").nom("Test")
                .prenom("Client").telephone("+2250700000002").pin(passwords.encode("4829")).build());
        var realSession = sessionService.obtenirSession(client);
        String path = "/api/admin/simulation/clients/" + client.getIdClient() + "/messages";
        for (String text : new String[]{"MENU", "1", "4829"}) {
            var result = mvc.perform(post(path).header("Authorization", authorization).contentType("application/json")
                    .content(json.writeValueAsString(java.util.Map.of("contenu", text))))
                    .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
            if (text.equals("4829")) {
                String code = json.readTree(result).get("codeSimulation").asText();
                mvc.perform(get(path).header("Authorization", authorization)).andExpect(status().isOk())
                        .andExpect(jsonPath("$.messages[6].contenu").value("Code de simulation : " + code));
                org.junit.jupiter.api.Assertions.assertTrue(messages.findByClientAndCanalOrderByDateEnvoiAscIdMessageAsc(client, "SIMULATION")
                        .stream().noneMatch(m -> m.getContenu().contains(code)));
                mvc.perform(post(path).header("Authorization", authorization).contentType("application/json")
                        .content(json.writeValueAsString(java.util.Map.of("contenu", code))))
                        .andExpect(status().isOk()).andExpect(jsonPath("$.sortant.contenu").value(org.hamcrest.Matchers.containsString("Consultation réussie")));
            }
        }
        mvc.perform(get(path).header("Authorization", authorization)).andExpect(status().isOk())
                .andExpect(jsonPath("$.messages[4].contenu").value("[Code masqué]"));
        org.junit.jupiter.api.Assertions.assertEquals("ACCUEIL", realSession.getEtatCourant());
    }

    @Test
    void administratorCanResetPasswordAndRevokeOldSessions() throws Exception {
        Admin target = admins.save(Admin.builder().login("other-admin").motDePasse(passwords.encode("old-password")).build());
        String oldToken = mvc.perform(post("/login").contentType("application/json")
                .content("{\"username\":\"other-admin\",\"password\":\"old-password\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getHeader("Authorization");
        mvc.perform(patch("/api/admin/utilisateurs/" + target.getIdAdmin() + "/mot-de-passe")
                .header("Authorization", authorization).contentType("application/json")
                .content("{\"motDePasse\":\"new-password\"}")) .andExpect(status().isNoContent());
        mvc.perform(get("/api/admin/me").header("Authorization", oldToken)).andExpect(status().isUnauthorized());
        mvc.perform(post("/login").contentType("application/json")
                .content("{\"username\":\"other-admin\",\"password\":\"new-password\"}"))
                .andExpect(status().isOk());
        org.junit.jupiter.api.Assertions.assertTrue(passwords.matches("new-password", target.getMotDePasse()));
    }

    @Test
    void resetAuthenticationInvalidatesSessionsAndCodes() throws Exception {
        Client client = clients.save(Client.builder().coreBankingId("RESET-TEST").nom("Koné")
                .prenom("Awa").telephone("+2250700000001").build());
        sessionService.obtenirSession(client);
        String oldCode = otpService.genererOTP(client);
        mvc.perform(post("/api/admin/clients/" + client.getIdClient() + "/reinitialiser-authentification")
                .header("Authorization", authorization).contentType("application/json")
                .content("{\"pin\":\"4829\"}")) .andExpect(status().isNoContent());
        org.junit.jupiter.api.Assertions.assertTrue(sessions.findAllByClientAndActiveTrue(client).isEmpty());
        org.junit.jupiter.api.Assertions.assertFalse(otpService.validerOTP(client, oldCode));
        org.junit.jupiter.api.Assertions.assertTrue(authService.verifierPin(client, "4829"));
        org.junit.jupiter.api.Assertions.assertNotEquals("4829", client.getPin());
    }

    @BeforeEach
    void login() throws Exception {
        admins.save(Admin.builder().login("test-admin").motDePasse(passwords.encode("test-password")).build());
        authorization = mvc.perform(post("/login").contentType("application/json")
                .content("{\"username\":\"test-admin\",\"password\":\"test-password\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getHeader("Authorization");
    }

    @Test
    void administrationLifecycle() throws Exception {
        mvc.perform(get("/api/admin/dashboard")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/me").header("Authorization", authorization))
                .andExpect(status().isOk()).andExpect(jsonPath("$.login").value("test-admin"));
        long client = id(mvc.perform(post("/api/admin/clients").header("Authorization", authorization)
                .contentType("application/json").content("{\"coreBankingId\":\"TEST-1\",\"nom\":\"Koné\",\"prenom\":\"Sata\",\"telephone\":\"+2250100000001\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.pin").doesNotExist()).andReturn().getResponse().getContentAsString(), "idClient");
        long offer = id(mvc.perform(post("/api/admin/offres").header("Authorization", authorization)
                .contentType("application/json").content("{\"nom\":\"Essai\",\"description\":\"Test\",\"prix\":1000,\"dureeJours\":30}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "idOffre");
        mvc.perform(put("/api/admin/clients/" + client).header("Authorization", authorization)
                .contentType("application/json").content("{\"coreBankingId\":\"TEST-1\",\"nom\":\"Koné\",\"prenom\":\"Awa\",\"telephone\":\"+2250100000001\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.prenom").value("Awa"));
        mvc.perform(put("/api/admin/offres/" + offer).header("Authorization", authorization)
                .contentType("application/json").content("{\"nom\":\"Essai\",\"description\":\"Modifiée\",\"prix\":1200,\"dureeJours\":45}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.dureeJours").value(45));
        for (String status : new String[]{"INACTIVE", "ACTIVE"}) {
            mvc.perform(patch("/api/admin/offres/" + offer + "/statut").header("Authorization", authorization)
                    .contentType("application/json").content("{\"statut\":\"" + status + "\"}"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.statut").value(status));
        }
        String body = "{\"clientId\":" + client + ",\"offreId\":" + offer + "}";
        long subscription = id(mvc.perform(post("/api/admin/souscriptions").header("Authorization", authorization)
                .contentType("application/json").content(body)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.statut").value("ACTIVE")).andReturn().getResponse().getContentAsString(), "idSouscription");
        mvc.perform(get("/api/admin/me").header("Authorization", authorization))
                .andExpect(status().isOk()).andExpect(jsonPath("$.login").value("test-admin"));
        mvc.perform(post("/api/admin/souscriptions").header("Authorization", authorization)
                .contentType("application/json").content(body)).andExpect(status().isConflict());
        mvc.perform(patch("/api/admin/souscriptions/" + subscription + "/statut").header("Authorization", authorization)
                .contentType("application/json").content("{\"statut\":\"SUSPENDUE\"}"))
                .andExpect(status().isOk());
        long second = id(mvc.perform(post("/api/admin/souscriptions").header("Authorization", authorization)
                .contentType("application/json").content(body)).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "idSouscription");
        mvc.perform(patch("/api/admin/souscriptions/" + subscription + "/statut").header("Authorization", authorization)
                .contentType("application/json").content("{\"statut\":\"ACTIVE\"}"))
                .andExpect(status().isConflict());
        mvc.perform(patch("/api/admin/souscriptions/" + second + "/statut").header("Authorization", authorization)
                .contentType("application/json").content("{\"statut\":\"TERMINEE\"}"))
                .andExpect(status().isOk());
        for (String status : new String[]{"SUSPENDUE", "ACTIVE", "TERMINEE"}) {
            mvc.perform(patch("/api/admin/souscriptions/" + subscription + "/statut").header("Authorization", authorization)
                    .contentType("application/json").content("{\"statut\":\"" + status + "\"}"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.statut").value(status));
        }
        mvc.perform(patch("/api/admin/clients/" + client + "/service").header("Authorization", authorization)
                .contentType("application/json").content("{\"active\":false}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.serviceActif").value(false));
        mvc.perform(delete("/api/admin/offres/" + offer).header("Authorization", authorization)).andExpect(status().isConflict());
        for (String path : new String[]{"dashboard", "clients", "offres", "souscriptions", "messages"}) {
            mvc.perform(get("/api/admin/" + path).header("Authorization", authorization)).andExpect(status().isOk());
        }
    }

    private long id(String body, String field) throws Exception {
        return json.readTree(body).get(field).asLong();
    }
}
