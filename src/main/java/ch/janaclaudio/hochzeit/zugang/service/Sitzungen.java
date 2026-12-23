package ch.janaclaudio.hochzeit.zugang.service;

import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Beendet Sessions eines Kontos (Principal-Name = E-Mail) ueber die {@link SessionRegistry}. */
@Component
class Sitzungen {

    private final SessionRegistry sessions;

    Sitzungen(SessionRegistry sessions) {
        this.sessions = sessions;
    }

    /** Beendet alle Sessions nach erfolgreichem Commit, ohne Transaktion sofort. */
    void beendenNachCommit(String email) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            beenden(email);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                beenden(email);
            }
        });
    }

    private void beenden(String email) {
        for (Object principal : sessions.getAllPrincipals()) {
            if (email.equals(name(principal))) {
                for (SessionInformation sitzung : sessions.getAllSessions(principal, false)) {
                    sitzung.expireNow();
                }
            }
        }
    }

    private static String name(Object principal) {
        return principal instanceof UserDetails benutzer ? benutzer.getUsername() : String.valueOf(principal);
    }
}
