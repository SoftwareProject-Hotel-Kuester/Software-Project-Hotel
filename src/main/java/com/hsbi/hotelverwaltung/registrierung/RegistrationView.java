// Philipp Fast

package com.hsbi.hotelverwaltung.registrierung;

import com.hsbi.hotelverwaltung.security.AnmeldeSeite;
import com.hsbi.hotelverwaltung.gast.ui.GastFormular;
import com.hsbi.hotelverwaltung.security.LoginView;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Image;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouterLink;
import com.vaadin.flow.server.auth.AnonymousAllowed;
import org.springframework.mail.MailException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Registrierung für neue Gäste. Die Seite zeigt dieselben Felder wie "Gast bearbeiten"
 * (GastFormular). Das Passwort legt der Gast später über den Link in der E-Mail fest.
 * Die View prüft selbst keine Regeln, das macht der RegistrationService.
 *
 * AnonymousAllowed: Die Seite darf auch ohne Anmeldung geöffnet werden.
 */
@Route(value = "registrierung", autoLayout = false)
@PageTitle("Registrieren | Hotel Sparrenhof")
@AnonymousAllowed
public class RegistrationView extends AnmeldeSeite {

    private final RegistrationService registrationService;
    private static final Logger LOG = LoggerFactory.getLogger(RegistrationView.class);
    // Dieselben Eingabefelder wie bei "Gast bearbeiten" (Pflichtfelder sind dort schon markiert).
    private final GastFormular gastFormular = new GastFormular();
    private final Image logo = new Image("/images/logo.png", "Hotel Sparrenhof");

    public RegistrationView(RegistrationService registrationService) {
        this.registrationService = registrationService;

        logo.setHeight("140px");

        // Das Formular in vier Abschnitten (Person, Kontakt, Anschrift, Wünsche).
        // inAbschnitten() darf nur einmal aufgerufen werden, deshalb hier im Konstruktor.
        VerticalLayout formular = gastFormular.inAbschnitten();
        formular.setWidth("800px");
        formular.setMaxWidth("100%");

        Button registrieren = new Button("Registrieren", klick -> absenden());
        registrieren.addThemeVariants(ButtonVariant.PRIMARY);

        zeigeImKasten(logo, new H2("Konto erstellen"), formular, registrieren,
                new RouterLink("Schon ein Konto? Zur Anmeldung", LoginView.class));
    }

    // Schickt die Eingaben an den Service und zeigt danach die Antwort an.
    private void absenden() {
        try {
            registrationService.registrieren(gastFormular.leseEingaben());
        } catch (IllegalArgumentException fehler) {
            // Ungültige Eingabe, die Meldung kommt vom Service.
            zeigeFehler(fehler.getMessage());
            return;
        } catch (MailException fehler) {
            LOG.warn("Bestätigungsmail konnte nicht verschickt werden", fehler);
            zeigeFehler("Die E-Mail konnte gerade nicht verschickt werden. Bitte versuchen Sie es später noch einmal.");
            return;
        }
        zeigeBestaetigung(gastFormular.getEmail().trim());
    }

    // Die Antwort ist immer dieselbe, egal ob es die Adresse schon gab.
    private void zeigeBestaetigung(String adresse) {
        zeigeImKasten(logo,
                new H2("Bitte prüfen Sie Ihr Postfach"),
                new Paragraph("Wir haben eine E-Mail an " + adresse + " geschickt. "
                        + "Öffnen Sie den Link darin, um Ihr Passwort festzulegen. "
                        + "Der Link ist 24 Stunden gültig. Keine E-Mail erhalten? "
                        + "Schauen Sie im Spam-Ordner nach oder registrieren Sie sich noch einmal."),
                new RouterLink("Zur Anmeldung", LoginView.class));
    }

    private void zeigeFehler(String text) {
        Notification meldung = Notification.show(text, 5000, Notification.Position.MIDDLE);
        meldung.addThemeVariants(NotificationVariant.ERROR);
    }
}