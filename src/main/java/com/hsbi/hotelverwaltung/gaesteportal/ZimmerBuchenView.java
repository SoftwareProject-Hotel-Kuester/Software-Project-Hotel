package com.hsbi.hotelverwaltung.gaesteportal;

import com.hsbi.hotelverwaltung.buchung.BuchungMitPreisen;
import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.Gast;
import com.hsbi.hotelverwaltung.domain.Zimmer;
import com.hsbi.hotelverwaltung.domain.Zimmerklasse;
import com.hsbi.hotelverwaltung.gast.GastService;
import com.hsbi.hotelverwaltung.gast.ui.GastFormular;
import com.hsbi.hotelverwaltung.zimmersuche.ZimmersucheService;
import com.hsbi.hotelverwaltung.zimmersuche.ZimmersucheView;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.QueryParameters;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.VaadinService;
import com.vaadin.flow.server.VaadinSession;
import jakarta.annotation.security.RolesAllowed;
import org.springframework.mail.MailException;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;

// Maske 3 der Buchung (UC17 BucheZimmerAlsGast): Dateneingabe und Buchen.
// Der Gast kommt aus Maske 2 (ZimmerkategorienView) mit gewählter Zimmerklasse, z. B.
//   /zimmer-buchen?klasse=STANDARD&anreise=2026-12-20&abreise=2026-12-23&personen=2
// Hier gibt er seine persönlichen Daten ein (Vorname, Nachname, Geburtsdatum, E-Mail und
// Adresse in einzelnen Feldern, alles Pflicht). Ein passendes freies Zimmer der Klasse wird
// beim Buchen automatisch gewählt.
//
// @RolesAllowed("GAST"): Nur angemeldete Gäste dürfen buchen (UC17 E1: sonst Login,
// danach geht es über NACH_LOGIN_ZIEL hierher zurück).
@Route(value = ZimmerBuchenView.ROUTE, layout = GaesteportalLayout.class)
@PageTitle("Dateneingabe | Hotel Sparrenhof")
@RolesAllowed("GAST")
public class ZimmerBuchenView extends VerticalLayout implements BeforeEnterObserver {

    static final String ROUTE = "zimmer-buchen";
    static final String NACH_LOGIN_ZIEL = "nachLoginZiel";

    private final AktuellerGast aktuellerGast;
    private final GaesteportalService gaesteportalService;
    private final ZimmersucheService zimmersucheService;
    private final GastService gastService;

    // Maske 2 -> Maske 3. Merkt sich bei fehlender Anmeldung das Ziel für nach dem Login.
    public static void oeffnen(Zimmerklasse klasse, LocalDate anreise, LocalDate abreise, int personen) {
        QueryParameters parameter = QueryParameters.simple(Map.of(
                "klasse", klasse.name(),
                "anreise", anreise.toString(),
                "abreise", abreise.toString(),
                "personen", String.valueOf(personen)));

        if (VaadinService.getCurrentRequest().getUserPrincipal() == null) {
            VaadinSession.getCurrent().getSession()
                    .setAttribute(NACH_LOGIN_ZIEL, ROUTE + "?" + parameter.getQueryString());
        }
        UI.getCurrent().navigate(ROUTE, parameter);
    }

    public ZimmerBuchenView(AktuellerGast aktuellerGast, GaesteportalService gaesteportalService,
                            ZimmersucheService zimmersucheService, GastService gastService) {
        this.aktuellerGast = aktuellerGast;
        this.gaesteportalService = gaesteportalService;
        this.zimmersucheService = zimmersucheService;
        this.gastService = gastService;
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        removeAll();
        add(new H2("Persönliche Daten"));

        Optional<Gast> gast = aktuellerGast.get();
        if (gast.isEmpty()) {
            add(new Paragraph("Zum Buchen brauchst du ein Gästekonto."));
            return;
        }

        QueryParameters parameter = event.getLocation().getQueryParameters();
        try {
            Zimmerklasse klasse = Zimmerklasse.valueOf(parameter.getSingleParameter("klasse").orElseThrow());
            LocalDate anreise = LocalDate.parse(parameter.getSingleParameter("anreise").orElseThrow());
            LocalDate abreise = LocalDate.parse(parameter.getSingleParameter("abreise").orElseThrow());
            int personen = Integer.parseInt(parameter.getSingleParameter("personen").orElseThrow());

            zeigeFormular(gast.get(), klasse, anreise, abreise, personen);
        } catch (NoSuchElementException | NumberFormatException | DateTimeParseException fehler) {
            zeigeFehler("Bitte wähle zuerst eine Zimmerkategorie aus.");
        } catch (IllegalArgumentException fehler) {
            // Auch ungültiger Klassenname (valueOf) oder ungültiger Zeitraum.
            zeigeFehler(fehler.getMessage());
        } catch (IllegalStateException fehler) {
            zeigeFehler(fehler.getMessage());
        }
    }

    // Vorschau (Zimmer, Zeitraum, Preis) und Formular für die persönlichen Daten.
    private void zeigeFormular(Gast gast, Zimmerklasse klasse, LocalDate anreise, LocalDate abreise, int personen) {
        Zimmer zimmer = zimmersucheService.waehleZimmer(anreise, abreise, personen, klasse);
        BuchungMitPreisen vorschau = gaesteportalService.buchungsvorschau(gast, zimmer.getZimmerNr(),
                anreise, abreise, LocalDate.now());

        add(new Paragraph("Kategorie: " + klasse.getBezeichnung() + " · "
                + DatumUndPreisFormat.datum(anreise) + " bis " + DatumUndPreisFormat.datum(abreise)
                + " (" + vorschau.preise().anzahlNaechte() + " Nächte) · Gesamtpreis: "
                + DatumUndPreisFormat.preis(vorschau.preise().gesamtpreis())));

        // Vorbelegt mit den Daten des Kontos. Alle Pflichtfelder prüft der GastService.
        GastFormular formular = new GastFormular();
        formular.fuelleMit(gast);
        Paragraph fehler = new Paragraph();
        fehler.getStyle().set("color", "var(--lumo-error-text-color)");

        Button buchen = new Button("Verbindlich buchen");
        buchen.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        buchen.addClickListener(klick -> {
            fehler.setText("");
            try {
                // Daten prüfen und im Gästeprofil speichern, dann mit dem aktuellen Gast buchen.
                Gast aktualisiert = gastService.gastprofilBearbeiten(gast.getBenutzerId(), formular.leseEingaben());
                bestaetigen(gaesteportalService.buchungsvorschau(aktualisiert, zimmer.getZimmerNr(),
                        anreise, abreise, LocalDate.now()));
            } catch (IllegalArgumentException ungueltig) {
                fehler.setText(ungueltig.getMessage());
            }
        });

        Button zurueck = new Button("Zurück", klick -> UI.getCurrent().getPage().getHistory().back());
        add(formular, fehler, new HorizontalLayout(zurueck, buchen));
    }

    // UC17 Schritt 4 bis 6: Buchung speichern und Bestätigung zeigen.
    private void bestaetigen(BuchungMitPreisen vorschau) {
        try {
            Buchung buchung = gaesteportalService.zimmerBuchen(vorschau);
            zeigeBestaetigung(buchung);
        } catch (IllegalStateException fehler) {
            // UC17 E2: Das Zimmer wurde inzwischen anderweitig gebucht. Zurück zur Suche.
            Notification.show(fehler.getMessage());
            UI.getCurrent().navigate(ZimmersucheView.ROUTE);
        } catch (MailException fehler) {
            // Die Buchung ist gespeichert, nur die E-Mail ging nicht raus.
            zeigeBestaetigung(vorschau.buchung());
            Notification.show("Die Bestätigungs-E-Mail konnte nicht verschickt werden.");
        }
    }

    // UC17 Schritt 5: Bestätigung mit Buchungsnummer.
    private void zeigeBestaetigung(Buchung buchung) {
        removeAll();
        add(new H2("Vielen Dank für deine Buchung!"));
        add(new Paragraph("Deine Buchungsnummer: " + buchung.getBuchungsNr()));
        add(new Paragraph("Eine Bestätigung haben wir an " + buchung.getGast().getEmail() + " geschickt."));
        add(new Button("Zu meinen Buchungen", klick -> UI.getCurrent().navigate(MeineBuchungenView.class)));
    }

    // Zeigt eine Meldung und einen Weg zurück zur Zimmersuche.
    private void zeigeFehler(String meldung) {
        add(new Paragraph(meldung));
        add(new Button("Zur Zimmersuche", klick -> UI.getCurrent().navigate(ZimmersucheView.ROUTE)));
    }
}
