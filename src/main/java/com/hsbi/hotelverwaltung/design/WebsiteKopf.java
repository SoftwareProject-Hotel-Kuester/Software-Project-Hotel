package com.hsbi.hotelverwaltung.design;

import com.hsbi.hotelverwaltung.domain.Benutzer;
import com.hsbi.hotelverwaltung.domain.BenutzerRepository;
import com.hsbi.hotelverwaltung.gaesteportal.MeineBuchungenView;
import com.hsbi.hotelverwaltung.gaesteportal.ProfilView;
import com.hsbi.hotelverwaltung.registrierung.RegistrationView;
import com.hsbi.hotelverwaltung.zimmerstatus.ui.ZimmerreinigungView;
import com.hsbi.hotelverwaltung.zimmersuche.ZimmersucheView;
import com.vaadin.flow.component.avatar.Avatar;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Header;
import com.vaadin.flow.component.html.Image;
import com.vaadin.flow.component.html.Nav;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.login.LoginI18n;
import com.vaadin.flow.component.login.LoginOverlay;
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
            LoginOverlay anmeldeFenster = anmeldeFenster();
            Button anmelden = new Button("Anmelden", VaadinIcon.SIGN_IN.create(),
                    klick -> anmeldeFenster.setOpened(true));
            rechts.add(anmelden, anmeldeFenster);
        }
        return rechts;
    }

    // LoginOverlay: fertiger Vaadin-Baustein, der das Anmelde-Formular als Fenster über die Seite legt.
    // Er schickt E-Mail und Passwort an dieselbe Adresse wie die Login-Seite ("login"), also an Spring Security.
    // Gibt das fertige, noch geschlossene Fenster zurück.
    private LoginOverlay anmeldeFenster() {
        LoginOverlay fenster = new LoginOverlay();
        fenster.setAction("login");
        fenster.setForgotPasswordButtonVisible(false);

        // Deutsche Texte. Was hier nicht gesetzt wird, bleibt Vaadin-Standard.
        LoginI18n texte = LoginI18n.createDefault();
        LoginI18n.Header kopf = new LoginI18n.Header();
        kopf.setTitle("Hotel Sparrenhof");
        kopf.setDescription("Anmeldung für Gäste, Mitarbeiter und Hotelleitung");
        texte.setHeader(kopf);
        texte.getForm().setTitle("Anmelden");
        texte.getForm().setUsername("E-Mail");
        texte.getForm().setPassword("Passwort");
        texte.getForm().setSubmit("Anmelden");
        fenster.setI18n(texte);

        // Unter dem Formular: Link zur Registrierung für neue Gäste (UC14).
        fenster.getFooter().add(new RouterLink("Noch kein Konto? Jetzt registrieren", RegistrationView.class));
        return fenster;
    }
}
