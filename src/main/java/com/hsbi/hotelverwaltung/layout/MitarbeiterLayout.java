// Philipp Fast
package com.hsbi.hotelverwaltung.layout;

import com.hsbi.hotelverwaltung.rezeption.ui.CheckinView;
import com.hsbi.hotelverwaltung.rezeption.ui.CheckoutView;
import com.hsbi.hotelverwaltung.buchung.ui.BuchungAendernView;
import com.hsbi.hotelverwaltung.buchung.ui.BuchungErfassenView;
import com.hsbi.hotelverwaltung.buchung.ui.BuchungStornierenView;
import com.hsbi.hotelverwaltung.belegung.BelegungsuebersichtView;
import com.hsbi.hotelverwaltung.mitarbeiter.MitarbeiterView;
import com.hsbi.hotelverwaltung.startseite.MitarbeiterStartView;
import com.hsbi.hotelverwaltung.domain.BenutzerRepository;
import com.hsbi.hotelverwaltung.gast.ui.GastAnlegenView;
import com.hsbi.hotelverwaltung.gast.ui.GastBearbeitenView;
import com.hsbi.hotelverwaltung.kosten.KostenView;
import com.hsbi.hotelverwaltung.gast.ui.AufenthaltshistorieView;
import com.hsbi.hotelverwaltung.preis.PreisverwaltungView;
import com.hsbi.hotelverwaltung.statistik.StatistikView;
import com.hsbi.hotelverwaltung.verfuegbarkeit.VerfuegbarkeitView;
import com.hsbi.hotelverwaltung.zimmer.ZimmerverwaltungView;
import com.hsbi.hotelverwaltung.zimmerstatus.ui.ZimmerstatusView;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.applayout.AppLayout;
import com.vaadin.flow.component.applayout.DrawerToggle;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.sidenav.SideNav;
import com.vaadin.flow.component.sidenav.SideNavItem;
import com.vaadin.flow.spring.security.AuthenticationContext;

/**
 * Rahmen für alle Seiten des Mitarbeiterportals: oben die Kopfzeile, links das
 * Menü. Mitarbeiter und Hotelleitung benutzen denselben Rahmen, nur die Gruppe
 * "Verwaltung" sehen allein die Hotelleitung.
 *
 * Begriffe:
 * AppLayout: Vaadin-Grundgerüst mit Kopfzeile (Navbar) und Seitenleiste (Drawer).
 * SideNav: Menü in der Seitenleiste. Ein SideNavItem ist ein Menüpunkt darin.
 * RolesAllowed: Vaadin prüft diese Regel auch für das Layout, nicht nur für die Seite. Ohne sie ist keine Seite im Layout erreichbar.
 */
import jakarta.annotation.security.RolesAllowed;
@RolesAllowed({"MITARBEITER", "HOTELLEITUNG"})
public class MitarbeiterLayout extends AppLayout {

    public MitarbeiterLayout(AuthenticationContext authContext,
                             BenutzerRepository benutzerRepository) {

        addToNavbar(new DrawerToggle(), new Kopfzeile("Verwaltung", authContext, benutzerRepository));

        VerticalLayout menue = new VerticalLayout();

        // Jeder Menüpunkt hat ein Symbol (Design "Schlosspark"), so findet man sich schneller zurecht.
        menue.add(gruppe("Start",
                eintrag("Übersicht", MitarbeiterStartView.class, VaadinIcon.HOME)));

        menue.add(gruppe("Rezeption",
                eintrag("Check-in", CheckinView.class, VaadinIcon.SIGN_IN),
                eintrag("Check-out", CheckoutView.class, VaadinIcon.SIGN_OUT)));

        menue.add(gruppe("Buchungen",
                eintrag("Verfügbarkeit prüfen", VerfuegbarkeitView.class, VaadinIcon.SEARCH),
                eintrag("Neue Buchung", BuchungErfassenView.class, VaadinIcon.PLUS),
                eintrag("Buchung ändern", BuchungAendernView.class, VaadinIcon.EDIT),
                eintrag("Buchung stornieren", BuchungStornierenView.class, VaadinIcon.CLOSE_CIRCLE_O),
                eintrag("Belegungsübersicht", BelegungsuebersichtView.class, VaadinIcon.CALENDAR)));

        menue.add(gruppe("Gäste",
                eintrag("Gast anlegen", GastAnlegenView.class, VaadinIcon.USER),
                eintrag("Gast bearbeiten", GastBearbeitenView.class, VaadinIcon.USER_CARD),
                eintrag("Aufenthaltshistorie", AufenthaltshistorieView.class, VaadinIcon.TIME_BACKWARD)));

        menue.add(gruppe("Zimmer & Reinigung",
                eintrag("Zimmerstatus", ZimmerstatusView.class, VaadinIcon.BED)));

        // Nur für die Hotelleitung sichtbar. Der eigentliche Schutz liegt
        // trotzdem an den Seiten selbst (@RolesAllowed), das hier ist nur Anzeige.
        if (authContext.hasRole("HOTELLEITUNG")) {
            menue.add(gruppe("Verwaltung",
                    eintrag("Zimmerverwaltung", ZimmerverwaltungView.class, VaadinIcon.BUILDING),
                    eintrag("Preise", PreisverwaltungView.class, VaadinIcon.EURO),
                    eintrag("Kosten", KostenView.class, VaadinIcon.CALC),
                    eintrag("Mitarbeiter & Rollen", MitarbeiterView.class, VaadinIcon.USERS),
                    eintrag("Statistik & Export", StatistikView.class, VaadinIcon.BAR_CHART)));
        }

        addToDrawer(menue);
    }

    // Ein Menüpunkt mit Text, Ziel-Seite und Symbol vorne.
    // VaadinIcon: fertige Symbole, die bei Vaadin kostenlos dabei sind.
    private SideNavItem eintrag(String text, Class<? extends Component> seite, VaadinIcon symbol) {
        return new SideNavItem(text, seite, symbol.create());
    }

    // Eine Menügruppe mit Überschrift.
    private SideNav gruppe(String titel, SideNavItem... eintraege) {
        SideNav gruppe = new SideNav(titel);
        gruppe.addItem(eintraege);
        return gruppe;
    }
}