// Leonard
package com.hsbi.hotelverwaltung.gaesteportal;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.auth.AnonymousAllowed;
import com.vaadin.flow.spring.security.AuthenticationContext;

import java.util.Optional;

// Seite hinter dem Link aus der Mail "Bitte bestätigen Sie Ihre neue E-Mail-Adresse" (UC21 E1).
// Adresse z. B. /email-bestaetigen?token=abc...
//
// @AnonymousAllowed: Der Gast kann den Link auch öffnen, wenn er gerade nicht angemeldet ist,
//   z. B. auf dem Handy.
// autoLayout = false: ohne Menü des Gästeportals, wie die Seite zum Passwort-Festlegen.
@Route(value = EmailBestaetigenView.ROUTE, autoLayout = false)
@PageTitle("E-Mail-Adresse bestätigen | Hotel Sparrenhof")
@AnonymousAllowed
public class EmailBestaetigenView extends VerticalLayout implements BeforeEnterObserver {

    static final String ROUTE = "email-bestaetigen";

    private final ProfilService profilService;

    // transient, weil AuthenticationContext nicht serialisierbar ist (wie in Kopfzeile).
    private final transient AuthenticationContext authContext;

    // Konstruktor: Spring übergibt ProfilService und AuthenticationContext automatisch.
    public EmailBestaetigenView(ProfilService profilService, AuthenticationContext authContext) {
        this.profilService = profilService;
        this.authContext = authContext;
        setAlignItems(Alignment.CENTER);
    }

    // Liest das Geheimnis aus der Adresse und löst den Link ein.
    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        removeAll();
        add(new H2("E-Mail-Adresse bestätigen"));

        String geheimnis = event.getLocation().getQueryParameters().getSingleParameter("token").orElse(null);
        Optional<String> neueEmail = profilService.emailAenderungBestaetigen(geheimnis);

        if (neueEmail.isEmpty()) {
            add(new Paragraph("Der Link ist ungültig, abgelaufen oder wurde schon benutzt. "
                    + "Bitte ändern Sie Ihre E-Mail-Adresse im Profil noch einmal."));
            return;
        }

        // E1 Schritt 7: Die neue Adresse ist jetzt der Anmeldename.
        // Wer noch mit der alten Adresse angemeldet ist, muss sich deshalb neu anmelden.
        add(new Paragraph("Ihre neue E-Mail-Adresse " + neueEmail.get() + " ist bestätigt."));
        add(new Paragraph("Bitte melden Sie sich ab jetzt mit dieser Adresse an."));
        add(new Button("Zur Anmeldung", klick -> zurAnmeldung()));
    }

    // Meldet eine noch angemeldete Sitzung ab (die alte Adresse gilt nicht mehr)
    // oder öffnet direkt die Login-Seite.
    private void zurAnmeldung() {
        if (authContext.isAuthenticated()) {
            authContext.logout();
        } else {
            UI.getCurrent().navigate("login");
        }
    }
}
