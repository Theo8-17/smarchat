package com.smartaps.smartchat.service;

import com.smartaps.smartchat.config.TwilioConfig;
import com.smartaps.smartchat.domain.Client;
import com.smartaps.smartchat.domain.Message;
import com.smartaps.smartchat.repository.ClientRepository;
import com.smartaps.smartchat.repository.MessageRepository;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

@Service
public class TwilioMessageSyncService {
    private final TwilioConfig config;
    private final ClientRepository clients;
    private final MessageRepository messages;

    public TwilioMessageSyncService(TwilioConfig config, ClientRepository clients, MessageRepository messages) {
        this.config = config;
        this.clients = clients;
        this.messages = messages;
    }

    public synchronized int synchroniser() {
        if (!config.isConfigured()) throw new IllegalStateException("Twilio non configuré.");
        Map<String, Client> byPhone = new HashMap<>();
        clients.findAll().forEach(c -> byPhone.put(TwilioContactService.normaliser(c.getTelephone()), c));
        int count = 0;
        var smsSenders = new java.util.LinkedHashSet<String>();
        if (config.isSmsConfigured()) smsSenders.add(config.getSmsNumber());
        for (var number : com.twilio.rest.api.v2010.account.IncomingPhoneNumber.reader(config.getAccountSid()).limit(1000).read()) {
            if (number.getPhoneNumber() != null) smsSenders.add(number.getPhoneNumber().toString());
        }
        for (String sender : smsSenders) count += synchroniserCanal(sender, "SMS", byPhone, sender.equals(config.getSmsNumber()));
        if (config.isWhatsAppConfigured()) {
            String number = config.getWhatsappNumber().replace("whatsapp:", "");
            count += synchroniserCanal("whatsapp:" + number, "WHATSAPP", byPhone, true);
        }
        return count;
    }

    private int synchroniserCanal(String sender, String canal, Map<String, Client> clientsByPhone, boolean includeUnknown) {
        int count = 0;
        for (boolean inbound : new boolean[]{false, true}) {
            var reader = com.twilio.rest.api.v2010.account.Message.reader(config.getAccountSid());
            if (inbound) reader.setTo(sender); else reader.setFrom(sender);
            for (var remote : reader.limit(1000).read()) {
                String direction = remote.getDirection() == null ? "" : remote.getDirection().toString();
                if (inbound != "inbound".equalsIgnoreCase(direction)) continue;
                String address = inbound ? (remote.getFrom() == null ? "" : remote.getFrom().toString()) : remote.getTo();
                String phone = TwilioContactService.normaliser(address == null ? "" : address.replace("whatsapp:", ""));
                Client client = clientsByPhone.get(phone);
                if (phone.isBlank() || (client == null && !includeUnknown) || remote.getSid() == null) continue;
                Message local = messages.findByTwilioSid(remote.getSid()).orElseGet(Message::new);
                local.setTwilioSid(remote.getSid());
                local.setClient(client);
                local.setTelephoneExterne(phone);
                local.setCanal(canal);
                local.setTypeMessage(inbound ? "ENTRANT" : "SORTANT");
                local.setContenu(masquerCodes(remote.getBody()));
                local.setStatut(remote.getStatus() == null ? "INCONNU" : remote.getStatus().toString().toUpperCase(Locale.ROOT));
                var date = remote.getDateSent() != null ? remote.getDateSent() : remote.getDateCreated();
                if (date != null) local.setDateEnvoi(Date.from(date.toInstant()));
                messages.save(local);
                if (client != null && remote.getSid().equals(client.getWelcomeSmsSid())) {
                    client.setWelcomeSmsStatut(local.getStatut());
                    clients.save(client);
                }
                count++;
            }
        }
        return count;
    }

    private String masquerCodes(String body) {
        if (body == null) return "";
        if (body.trim().matches("\\d{4,8}")) return "[Code masqué]";
        return body.replaceAll("(?iu)(\\b(?:otp|pin|code)(?:\\s+[\\p{L}]+){0,4}\\s*[:=]?\\s*)\\d{4,8}\\b", "$1[masqué]");
    }
}
