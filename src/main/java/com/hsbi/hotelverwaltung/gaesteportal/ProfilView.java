// Leonard
package com.hsbi.hotelverwaltung.gaesteportal;

import com.hsbi.hotelverwaltung.domain.Gast;
import com.hsbi.hotelverwaltung.gast.ui.GastFormular;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;
import org.springframework.mail.MailException;

import java.util.Optional;

// Seite "Mein Profil" (UC21 BearbeiteEigenesProfil).
// Der Gast ändert Anschrift, Telefon, E-Mail-Adresse und Präferenzen.
// Name und Geburtsdatum sind schreibgeschützt, die ändert nur ein Mitarbeiter (UC12).
//
// Das Formular ist dasselbe wie bei den Mitarbeitern (GastFormular aus UC11/UC12).
// So sehen beide Masken gleich aus und die Felder stehen nur an einer Stelle.
@Route(value = GaesteportalLayout.ROUTE_PROFIL, layout = GaesteportalLayout.class)
@PageTitle("Mein Profil | Hotel Sparrenhof")
@RolesAllowed("GAST")
public class ProfilView extends VerticalLayout {

    private final ProfilService profilService;
    private final GastFormular formular = new GastFormular();
    private final Paragraph hinweis = new Paragraph();

    // Konstruktor: Spring übergibt AktuellerGast und ProfilService automatisch.
    public ProfilView(AktuellerGast aktuellerGast, ProfilService profilService) {
        this.profilService = profilService;

        add(new H2("Mein Profil"));

        Optional<Gast> gast = aktuellerGast.get();
        if (gast.isEmpty()) {
            add(new Paragraph("Zu diesem Konto gibt es kein Gästeprofil."));
            return;
        }

        // Schritt 2: Profil anzeigen, Name und Geburtsdatum schreibgeschützt.
        formular.fuelleMit(gast.get());
        formular.stammdatenSchreibschutz();

        // Schritt 3: Der Gast ändert etwas und bestätigt.
        Button speichern = new Button("Speichern", klick -> speichern(gast.get()));
        speichern.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

        // Hinweis in grauer, kleiner Schrift (Klasse "nebentext" aus styles.css).
        Paragraph nurHotel = new Paragraph("Name und Geburtsdatum kann nur das Hotel ändern.");
        nurHotel.addClassName("nebentext");
        add(nurHotel, formular, speichern, hinweis);
    }

    // Schritt 4 und 5: Speichern und Erfolg melden.
    private void speichern(Gast gast) {
        try {
            boolean emailGeaendert = profilService.profilSpeichern(gast, formular.leseEingaben());

            if (emailGeaendert) {
                // E1: Die neue Adresse gilt erst nach dem Klick auf den Link.
                hinweis.setText("Ihre Daten sind gespeichert. Wir haben einen Bestätigungslink an "
                        + formular.getEmail().trim() + " geschickt. Bis Sie ihn öffnen, melden Sie sich "
                        + "weiter mit Ihrer bisherigen Adresse " + gast.getEmail() + " an.");
            } else {
                hinweis.setText("");
            }
            // Grüne Erfolgsmeldung (SUCCESS), rote Meldung bei Fehlern (ERROR).
            Notification.show("Ihr Profil wurde gespeichert.").addThemeVariants(NotificationVariant.SUCCESS);
        } catch (IllegalArgumentException fehler) {
            // E2: Die Änderung ist so nicht erlaubt. Meldung zeigen, der Gast korrigiert seine Eingabe.
            Notification.show(fehler.getMessage()).addThemeVariants(NotificationVariant.ERROR);
        } catch (MailException fehler) {
            // Die übrigen Daten sind gespeichert, nur der Link ging nicht raus.
            hinweis.setText("Ihre Daten sind gespeichert, aber der Bestätigungslink für die neue "
                    + "E-Mail-Adresse konnte nicht verschickt werden. Bitte versuchen Sie es später noch einmal.");
        }
    }
}
