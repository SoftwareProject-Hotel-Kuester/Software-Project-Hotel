package com.hsbi.hotelverwaltung.gaesteportal;

import com.hsbi.hotelverwaltung.domain.BenutzerRepository;
import com.hsbi.hotelverwaltung.layout.Kopfzeile;
import com.hsbi.hotelverwaltung.zimmerstatus.ui.ZimmerreinigungView;
import com.hsbi.hotelverwaltung.zimmersuche.ZimmersucheView;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.applayout.AppLayout;
import com.vaadin.flow.component.applayout.DrawerToggle;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.RouterLink;
import com.vaadin.flow.server.VaadinSession;
import com.vaadin.flow.server.WrappedSession;
import com.vaadin.flow.server.auth.AnonymousAllowed;
import com.vaadin.flow.spring.security.AuthenticationContext;

// Gemeinsamer Rahmen für alle Seiten des Gästeportals:
// oben die gemeinsame Kopfzeile (mit Anmelden/Abmelden), links das Menü
// "Startseite · Zimmersuche · Meine Buchungen · Profil".
//
// Eine Seite erscheint in diesem Rahmen, wenn sie
// @Route(value = "...", layout = GaesteportalLayout.class) angibt.
//
// extends AppLayout: Vaadin-Grundgerüst mit Kopfzeile (Navbar) und Inhaltsbereich.
// @AnonymousAllowed: Das Menü darf jeder sehen. Die Seiten selbst prüfen ihre Rechte.
// BeforeEnterObserver: Vaadin ruft beforeEnter(...) bei jedem Seitenwechsel im Gästeportal auf (UC17 E1).
@AnonymousAllowed
public class GaesteportalLayout extends AppLayout implements BeforeEnterObserver {

    // Adressen der Seiten. TODO: an die echten Seiten anpassen, sobald es sie gibt.
    static final String ROUTE_ZIMMERSUCHE = "zimmersuche";   // UC16 (Seite: ZimmersucheView)
    static final String ROUTE_PROFIL = "profil";             // UC21, Gästeportal

    // transient, weil AuthenticationContext nicht serialisierbar ist (wie in Kopfzeile).
    private final transient AuthenticationContext authContext;

    // Spring übergibt AuthenticationContext und BenutzerRepository automatisch.
    // Beides braucht die gemeinsame Kopfzeile aus dem Paket layout,
    // um den Namen des angemeldeten Benutzers und den Abmelden-Button anzuzeigen.
    public GaesteportalLayout(AuthenticationContext authContext,
                              BenutzerRepository benutzerRepository) {
        this.authContext = authContext;

        // Das Profil gibt es noch nicht, deshalb ein normaler Link über die Adresse.
        RouterLink zimmersuche = new RouterLink("Zimmersuche", ZimmersucheView.class); // UC16
        RouterLink meineBuchungen = new RouterLink("Meine Buchungen", MeineBuchungenView.class);
        Anchor profil = new Anchor(ROUTE_PROFIL, "Profil");
        RouterLink startseite = new RouterLink("Startseite", GaesteStartView.class);
        RouterLink zimmerreinigung = new RouterLink("Zimmerreinigung", ZimmerreinigungView.class); // UC07

        // Kopfzeile oben (mit Anmelden/Abmelden), Menü in der linken Seitenleiste.
        addToNavbar(new DrawerToggle(), new Kopfzeile("Gästeportal", authContext, benutzerRepository));
        addToDrawer(new VerticalLayout(startseite, zimmersuche, meineBuchungen, zimmerreinigung, profil));
    }

    // UC17 E1: Hat der Gast vor dem Login auf "Buchen" geklickt, hat ZimmerBuchenView.oeffnen(...)
    // sich die Zusammenfassung in der Sitzung gemerkt. Ist er jetzt angemeldet, geht es dorthin weiter.
    // Bekommt: das Event des Seitenwechsels. Gibt nichts zurück.
    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        WrappedSession sitzung = VaadinSession.getCurrent().getSession();
        Object ziel = sitzung.getAttribute(ZimmerBuchenView.NACH_LOGIN_ZIEL);

        if (ziel != null && authContext.isAuthenticated()) {
            sitzung.removeAttribute(ZimmerBuchenView.NACH_LOGIN_ZIEL);
            UI.getCurrent().getPage().setLocation(ziel.toString());
        }
    }
}
