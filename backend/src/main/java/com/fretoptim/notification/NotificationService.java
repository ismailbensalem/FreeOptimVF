package com.fretoptim.notification;

import com.fretoptim.common.PageDto;
import com.fretoptim.config.AppConfig;
import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.inject.Inject;
import jakarta.mail.Message;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Envoi des notifications (Jakarta Mail). Mode choisi par FRETOPTIM_MAIL_MODE :
 * - « log » (par défaut) : aucun e-mail n'est envoyé ; la notification est journalisée (logs + table) ;
 * - « smtp » : envoi réel avec FRETOPTIM_SMTP_*.
 * Chaque envoi est dans sa propre transaction et n'a jamais d'effet sur l'opération métier qui l'a déclenché.
 */
@Stateless
public class NotificationService {

    private static final Logger LOG = Logger.getLogger(NotificationService.class.getName());

    @PersistenceContext
    EntityManager em;

    @Inject
    AppConfig config;

    public record NotificationDto(Long id, String destinataire, String sujet, String corps, String statut,
                                  String erreur, Instant dateCreation) {
    }

    @TransactionAttribute(TransactionAttributeType.REQUIRES_NEW)
    public void envoyer(Notification n) {
        for (String destinataire : destinataires(n)) {
            String statut;
            String erreur = null;
            if (!config.mailSmtp()) {
                statut = "JOURNALISEE";
                LOG.info("[e-mail non envoyé, mode log] À : " + destinataire + " — " + n.sujet());
            } else {
                try {
                    envoyerSmtp(destinataire, n.sujet(), n.corps());
                    statut = "ENVOYEE";
                } catch (Exception e) {
                    statut = "ECHEC";
                    erreur = e.getClass().getSimpleName() + " : " + e.getMessage();
                    LOG.log(Level.WARNING, "Échec d'envoi de l'e-mail à " + destinataire, e);
                }
            }
            em.persist(new NotificationEnvoyee(destinataire, n.sujet(), n.corps(), statut, erreur));
        }
    }

    public PageDto<NotificationDto> lister(int page, int size) {
        int p = PageDto.page(page);
        int s = PageDto.size(size);
        List<NotificationDto> items = em.createQuery("SELECT n FROM NotificationEnvoyee n ORDER BY n.dateCreation DESC, n.id DESC",
                        NotificationEnvoyee.class).setFirstResult(p * s).setMaxResults(s).getResultStream()
                .map(n -> new NotificationDto(n.getId(), n.getDestinataire(), n.getSujet(), n.getCorps(), n.getStatut(),
                        n.getErreur(), n.getDateCreation())).toList();
        long total = em.createQuery("SELECT COUNT(n) FROM NotificationEnvoyee n", Long.class).getSingleResult();
        return new PageDto<>(items, total, p, s);
    }

    private List<String> destinataires(Notification n) {
        List<String> liste = new ArrayList<>();
        if (n.emailDirect() != null) {
            liste.add(n.emailDirect());
        }
        if (n.entrepriseId() != null) {
            liste.addAll(em.createQuery("SELECT u.email FROM Utilisateur u WHERE u.entreprise.id = :e AND u.actif = true", String.class)
                    .setParameter("e", n.entrepriseId()).getResultList());
        }
        return liste;
    }

    private void envoyerSmtp(String destinataire, String sujet, String corps) throws Exception {
        Properties p = new Properties();
        p.put("mail.smtp.host", config.smtpHost());
        p.put("mail.smtp.port", String.valueOf(config.smtpPort()));
        p.put("mail.smtp.starttls.enable", "true");
        p.put("mail.smtp.connectiontimeout", "5000");
        p.put("mail.smtp.timeout", "5000");
        Session session;
        if (config.smtpUser() != null && !config.smtpUser().isBlank()) {
            p.put("mail.smtp.auth", "true");
            session = Session.getInstance(p, new jakarta.mail.Authenticator() {
                @Override
                protected PasswordAuthentication getPasswordAuthentication() {
                    return new PasswordAuthentication(config.smtpUser(), config.smtpPassword());
                }
            });
        } else {
            session = Session.getInstance(p);
        }
        MimeMessage m = new MimeMessage(session);
        m.setFrom(new InternetAddress(config.mailFrom()));
        m.setRecipients(Message.RecipientType.TO, InternetAddress.parse(destinataire));
        m.setSubject("[FretOptim] " + sujet, "UTF-8");
        m.setText(corps + "\n\n— FretOptim (message automatique)", "UTF-8");
        Transport.send(m);
    }

}
