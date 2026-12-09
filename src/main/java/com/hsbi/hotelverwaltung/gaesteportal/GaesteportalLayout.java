package com.hsbi.hotelverwaltung.gaesteportal;

import com.hsbi.hotelverwaltung.domain.BenutzerRepository;
import com.hsbi.hotelverwaltung.layout.Kopfzeile;
import com.hsbi.hotelverwaltung.zimmerstatus.ui.ZimmerreinigungView;
import com.hsbi.hotelverwaltung.zimmersuche.ZimmersucheView;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.applayout.AppLayout;
import com.vaadin.flow.component.applayout.DrawerToggle;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.sidenav.SideNav;
import com.vaadin.flow.component.sidenav.SideNavItem;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.server.VaadinSession;
import com.vaadin.flow.server.WrappedSession;
import com.vaadin.flow.server.auth.AnonymousAllowed;
import com.vaadin.flow.spring.security.AuthenticationContext;

// Gemeinsamer Rahmen für alle Seiten des Gästeportals:
// oben die gemeinsame Kopfzeile (mit Anmelden/Abmelden), links das Menü
// "Start · Aufenthalt · Konto" (wie beim Mitarbeiterportal).
//
// Eine Seite erscheint in diesem Rahmen, wenn sie
// @Route(value = "...", layout = GaesteportalLayout.class) angibt.
//
// extends AppLayout: Vaadin-Grundgerüst mit Kopfzeile (Navbar) und Inhaltsbereich.
// @AnonymousAllowed: Das Menü darf jeder sehen. Die Seiten selbst prüfen ihre Rechte.
// BeforeEnterObserver: Vaadin ruft beforeEnter(...) bei jedem Seitenwechsel im Gästeportal auf (UC17 E1).
@AnonymousAllowed
public class GaesteportalLayout extends AppLayout implements BeforeEnterObserver {

    // Adressen der Seiten, z. B. für Buttons, die dorthin wechseln.
    static final String ROUTE_ZIMMERSUCHE = "zimmersuche";   // UC16 (Seite: ZimmersucheView)
    static final String ROUTE_PROFIL = "profil";             // UC21 (Seite: ProfilView)

    // transient, weil AuthenticationContext nicht serialisierbar ist (wie in Kopfzeile).
    private final transient AuthenticationContext authContext;

    // Spring übergibt AuthenticationContext und BenutzerRepository automatisch.
    // Beides braucht die gemeinsame Kopfzeile aus dem Paket layout,
    // um den Namen des angemeldeten Benutzers und den Abmelden-Button anzuzeigen.
    public GaesteportalLayout(AuthenticationContext authContext,
                              BenutzerRepository benutzerRepository) {
        this.authContext = authContext;

        // Menü in der linken Seitenleiste, aufgebaut wie beim Mitarbeiterportal:
        // Gruppen mit Überschrift, die aktuelle Seite ist hervorgehoben.
        VerticalLayout menue = new VerticalLayout();
        menue.add(gruppe("Start",
                new SideNavItem("Startseite", GaesteStartView.class)));
        menue.add(gruppe("Aufenthalt",
                new SideNavItem("Zimmersuche", ZimmersucheView.class),                // UC16
                new SideNavItem("Meine Buchungen", MeineBuchungenView.class),
                new SideNavItem("Zimmerreinigung", ZimmerreinigungView.class)));      // UC07
        menue.add(gruppe("Konto",
                new SideNavItem("Profil", ProfilView.class)));                        // UC21

        // Kopfzeile oben (mit Anmelden/Abmelden), Menü in der linken Seitenleiste.
        addToNavbar(new DrawerToggle(), new Kopfzeile("Gästeportal", authContext, benutzerRepository));
        addToDrawer(menue);
    }

    // Eine Menügruppe mit Überschrift.
    private SideNav gruppe(String titel, SideNavItem... eintraege) {
        SideNav gruppe = new SideNav(titel);
        gruppe.addItem(eintraege);
        return gruppe;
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
