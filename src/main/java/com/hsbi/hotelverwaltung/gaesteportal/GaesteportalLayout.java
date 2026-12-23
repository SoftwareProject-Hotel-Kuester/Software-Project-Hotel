// Leonard und Simon
package com.hsbi.hotelverwaltung.gaesteportal;

import com.hsbi.hotelverwaltung.design.Fusszeile;
import com.hsbi.hotelverwaltung.design.HotelseiteView;
import com.hsbi.hotelverwaltung.design.WebsiteKopf;
import com.hsbi.hotelverwaltung.domain.BenutzerRepository;
import com.vaadin.flow.component.HasElement;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.RouterLayout;
import com.vaadin.flow.server.VaadinSession;
import com.vaadin.flow.server.WrappedSession;
import com.vaadin.flow.server.auth.AnonymousAllowed;
import com.vaadin.flow.spring.security.AuthenticationContext;

// Gemeinsamer Rahmen für alle Seiten der Hotel-Website und des Gästeportals (Design "Schlosspark"):
// oben die Kopfzeile mit Menü und Anmelden, in der Mitte die jeweilige Seite, unten die Fußzeile.
// So sieht das Gästeportal aus wie eine normale Hotel-Website.
//
// Eine Seite erscheint in diesem Rahmen, wenn sie
// @Route(value = "...", layout = GaesteportalLayout.class) angibt.
//
// RouterLayout: Vaadin-Schnittstelle für einen Rahmen um Seiten. Vaadin ruft showRouterLayoutContent(...)
//   auf und übergibt die Seite, die gerade angezeigt werden soll.
// @AnonymousAllowed: Den Rahmen darf jeder sehen. Die Seiten selbst prüfen ihre Rechte.
// BeforeEnterObserver: Vaadin ruft beforeEnter(...) bei jedem Seitenwechsel im Gästeportal auf (UC17 E1).
@AnonymousAllowed
public class GaesteportalLayout extends Div implements RouterLayout, BeforeEnterObserver {

    // Adressen der Seiten, z. B. für Buttons, die dorthin wechseln.
    static final String ROUTE_ZIMMERSUCHE = "zimmersuche";   // UC16 (Seite: ZimmersucheView)
    static final String ROUTE_PROFIL = "profil";             // UC21 (Seite: ProfilView)

    // transient, weil AuthenticationContext nicht serialisierbar ist (wie in Kopfzeile).
    private final transient AuthenticationContext authContext;

    // Foto-Streifen unter der Kopfzeile. Er erscheint auf allen Seiten außer der Hotel-Startseite,
    // denn dort gibt es schon das große Foto.
    private final Div bildband = new Div();

    // Platz in der Mitte, in den Vaadin die jeweilige Seite setzt.
    private final Div inhalt = new Div();

    // Spring übergibt AuthenticationContext und BenutzerRepository automatisch.
    // Beides braucht die Kopfzeile, um Name und Anmelden/Abmelden anzuzeigen.
    public GaesteportalLayout(AuthenticationContext authContext,
                              BenutzerRepository benutzerRepository) {
        this.authContext = authContext;
        addClassName("website");
        bildband.addClassName("bildband");
        inhalt.addClassName("website-inhalt");
        add(new WebsiteKopf(authContext, benutzerRepository), bildband, inhalt, new Fusszeile());
    }

    // Setzt die aktuelle Seite in die Mitte zwischen Kopf- und Fußzeile.
    // Bekommt: die Seite, die Vaadin anzeigen will. Gibt nichts zurück.
    @Override
    public void showRouterLayoutContent(HasElement seite) {
        inhalt.getElement().removeAllChildren();
        inhalt.getElement().appendChild(seite.getElement());
        bildband.setVisible(!(seite instanceof HotelseiteView));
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
