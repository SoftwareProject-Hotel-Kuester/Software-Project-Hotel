// Simon
package com.hsbi.hotelverwaltung.design;

import com.hsbi.hotelverwaltung.domain.Benutzer;
import com.hsbi.hotelverwaltung.domain.BenutzerRepository;
import com.hsbi.hotelverwaltung.gaesteportal.MeineBuchungenView;
import com.hsbi.hotelverwaltung.gaesteportal.ProfilView;
import com.hsbi.hotelverwaltung.security.LoginView;
import com.hsbi.hotelverwaltung.zimmerstatus.ui.ZimmerreinigungView;
import com.hsbi.hotelverwaltung.zimmersuche.ZimmersucheView;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.avatar.Avatar;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Header;
import com.vaadin.flow.component.html.Image;
import com.vaadin.flow.component.html.Nav;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.RouterLink;
import com.vaadin.flow.spring.security.AuthenticationContext;

import java.util.Optional;

// Kopfzeile der Hotel-Website (Design "Schlosspark"): links Logo, in der Mitte das Menü,
// rechts "Anmelden" oder der Name der angemeldeten Person mit "Abmelden".
// Die Anmeldung selbst prüft weiterhin Spring Security (UC15), hier ändert sich nur das Aussehen.
public class WebsiteKopf extends Header {

    // transient, weil AuthenticationContext nicht serialisierbar ist (wie in der Kopfzeile der Verwaltung).
    private final transient AuthenticationContext authContext;

    // Baut die Kopfzeile. Bekommt: wer angemeldet ist und das Repository, um den Namen zu laden.
    public WebsiteKopf(AuthenticationContext authContext, BenutzerRepository benutzerRepository) {
        this.authContext = authContext;
        addClassName("website-kopf");

        // Links: Logo und Hotelname. Ein Klick führt zurück zur Startseite des Hotels.
        // RouterLink: Link auf eine andere Seite der Anwendung, ohne die Seite neu zu laden.
        RouterLink marke = new RouterLink(HotelseiteView.class);
        marke.add(new Image("/images/logo.png", "Hotel Sparrenhof"), new Span("Sparrenhof"));
        marke.addClassName("website-marke");

        // Mitte: das Menü. Die Seiten für Gäste erscheinen erst, wenn ein Gast angemeldet ist.
        Nav menue = new Nav(new RouterLink("Hotel", HotelseiteView.class),
                new RouterLink("Zimmer suchen", ZimmersucheView.class));
        if (authContext.hasRole("GAST")) {
            menue.add(new RouterLink("Meine Buchungen", MeineBuchungenView.class),
                    new RouterLink("Zimmerreinigung", ZimmerreinigungView.class),
                    new RouterLink("Profil", ProfilView.class));
        }
        menue.addClassName("website-menue");

        add(marke, menue, rechterBereich(benutzerRepository));
    }

    // Rechts: Ist jemand angemeldet, stehen dort Name und "Abmelden". Sonst der Button "Anmelden".
    // Bekommt: das Repository, um den Namen zu laden. Gibt den fertigen Bereich zurück.
    private Div rechterBereich(BenutzerRepository benutzerRepository) {
        Optional<Benutzer> benutzer = authContext.getPrincipalName()
                .flatMap(benutzerRepository::findByEmailIgnoreCase);
        Div rechts = new Div();
        rechts.addClassName("website-rechts");

        if (benutzer.isPresent()) {
            String name = benutzer.get().getVollerName();
            rechts.add(new Avatar(name), new Span(name), new Button("Abmelden", klick -> authContext.logout()));
        } else {
            // Führt zur Anmeldeseite mit Foto (LoginView), dieselbe wie in der Kopfzeile der Verwaltung.
            Button anmelden = new Button("Anmelden", VaadinIcon.SIGN_IN.create(),
                    klick -> UI.getCurrent().navigate(LoginView.class));
            rechts.add(anmelden);
        }
        return rechts;
    }
}
