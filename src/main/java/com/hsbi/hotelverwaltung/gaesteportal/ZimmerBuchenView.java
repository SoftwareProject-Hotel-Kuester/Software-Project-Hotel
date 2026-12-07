package com.hsbi.hotelverwaltung.gaesteportal;

import com.hsbi.hotelverwaltung.buchung.BuchungMitPreisen;
import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.Gast;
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
import java.util.Optional;

// Seite "Zimmer buchen" (UC17 BucheZimmerAlsGast).
// Der Gast kommt aus der Zimmersuche (UC16), nachdem er bei einem Zimmer auf "Buchen" geklickt hat.
// Zimmer und Zeitraum stehen in der Adresse, z. B.
//   /zimmer-buchen?zimmer=202&anreise=2026-12-20&abreise=2026-12-23
//
// @RolesAllowed("GAST"): Nur angemeldete Gäste dürfen buchen.
//   UC17 E1: Wer nicht angemeldet ist, schickt Vaadin automatisch zum Login.
//   Damit der Gast danach wieder hier landet, merkt sich oeffnen(...) die Adresse
//   und GaesteportalLayout leitet nach dem Login dorthin weiter.
// BeforeEnterObserver: Vaadin ruft beforeEnter(...) auf, bevor die Seite angezeigt wird.
//   Dort lesen wir Zimmer und Zeitraum aus der Adresse.
@Route(value = ZimmerBuchenView.ROUTE, layout = GaesteportalLayout.class)
@PageTitle("Zimmer buchen | Hotel Sparrenhof")
@RolesAllowed("GAST")
public class ZimmerBuchenView extends VerticalLayout implements BeforeEnterObserver {

    // Adresse der Seite.
    static final String ROUTE = "zimmer-buchen";

    // Name, unter dem wir uns in der Sitzung die Zusammenfassung merken,
    // wenn der Gast vorher noch zum Login muss (UC17 E1).
    static final String NACH_LOGIN_ZIEL = "nachLoginZiel";

    private final AktuellerGast aktuellerGast;
    private final GaesteportalService gaesteportalService;

    // UC17 Schritt 1: Wechselt zur Zusammenfassung für ein Zimmer und einen Zeitraum.
    // Die Zimmersuche (UC16) ruft diese Methode beim Klick auf "Buchen" auf.
    // static: Man ruft sie ohne Objekt auf, z. B. ZimmerBuchenView.oeffnen(202, anreise, abreise).
    // Bekommt: Zimmernummer, Anreise und Abreise. Gibt nichts zurück.
    public static void oeffnen(int zimmerNr, LocalDate anreise, LocalDate abreise) {
        // Zimmer und Zeitraum kommen in die Adresse, z. B. zimmer-buchen?zimmer=202&anreise=...
        QueryParameters parameter = QueryParameters.simple(Map.of(
                "zimmer", String.valueOf(zimmerNr),
                "anreise", anreise.toString(),
                "abreise", abreise.toString()));

        // UC17 E1: Ist niemand angemeldet (kein "Principal"), geht es gleich zum Login.
        // Wir merken uns vorher in der Sitzung, wohin es danach weitergehen soll.
        if (VaadinService.getCurrentRequest().getUserPrincipal() == null) {
            VaadinSession.getCurrent().getSession()
                    .setAttribute(NACH_LOGIN_ZIEL, ROUTE + "?" + parameter.getQueryString());
        }
        UI.getCurrent().navigate(ROUTE, parameter);
    }

    // Konstruktor: Spring übergibt AktuellerGast und GaesteportalService automatisch.
    public ZimmerBuchenView(AktuellerGast aktuellerGast, GaesteportalService gaesteportalService) {
        this.aktuellerGast = aktuellerGast;
        this.gaesteportalService = gaesteportalService;
    }

    // Wird aufgerufen, bevor die Seite erscheint.
    // Bekommt: das Event mit der aufgerufenen Adresse.
    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        removeAll();
        add(new H2("Zimmer buchen"));

        Optional<Gast> gast = aktuellerGast.get();
        if (gast.isEmpty()) {
            add(new Paragraph("Zum Buchen brauchst du ein Gästekonto."));
            return;
        }

        // Schritt 1: Zimmer und Zeitraum aus der Adresse lesen.
        QueryParameters parameter = event.getLocation().getQueryParameters();
        Optional<String> zimmer = parameter.getSingleParameter("zimmer");
        Optional<String> anreise = parameter.getSingleParameter("anreise");
        Optional<String> abreise = parameter.getSingleParameter("abreise");

        if (zimmer.isEmpty() || anreise.isEmpty() || abreise.isEmpty()) {
            zeigeFehler("Bitte wähle zuerst ein Zimmer in der Zimmersuche aus.");
            return;
        }

        try {
            // Schritt 2: Zusammenfassung mit Preis vorbereiten. Gespeichert wird noch nichts.
            BuchungMitPreisen vorschau = gaesteportalService.buchungsvorschau(gast.get(),
                    Integer.parseInt(zimmer.get()), LocalDate.parse(anreise.get()),
                    LocalDate.parse(abreise.get()), LocalDate.now());
            zeigeZusammenfassung(vorschau);
        } catch (NumberFormatException | DateTimeParseException fehler) {
            // Die Adresse wurde von Hand verändert und passt nicht mehr.
            zeigeFehler("Bitte wähle zuerst ein Zimmer in der Zimmersuche aus.");
        } catch (IllegalArgumentException fehler) {
            // Zimmer gibt es nicht, Anreise liegt in der Vergangenheit oder es fehlt ein Preis.
            zeigeFehler(fehler.getMessage());
        }
    }

    // UC17 Schritt 2: Zusammenfassung mit Zimmer, Zeitraum und Gesamtpreis.
    private void zeigeZusammenfassung(BuchungMitPreisen vorschau) {
        Buchung buchung = vorschau.buchung();

        add(new Paragraph("Bitte prüfe deine Angaben:"));
        add(new Paragraph("Zimmer: " + buchung.getZimmer().getKurzbeschreibung()));
        add(new Paragraph("Zeitraum: " + DatumUndPreisFormat.datum(buchung.getAnreise())
                + " bis " + DatumUndPreisFormat.datum(buchung.getAbreise())));
        add(new Paragraph("Nächte: " + vorschau.preise().anzahlNaechte()));
        add(new Paragraph("Gesamtpreis: " + DatumUndPreisFormat.preis(vorschau.preise().gesamtpreis())));

        // Schritt 3: Der Gast bestätigt verbindlich.
        // setDisableOnClick: Nach dem ersten Klick ist der Button aus. So wird bei einem Doppelklick nicht zweimal gebucht.
        Button buchen = new Button("Verbindlich buchen", klick -> bestaetigen(vorschau));
        buchen.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        buchen.setDisableOnClick(true);

        Button zurueck = new Button("Zurück zur Suche",
                klick -> UI.getCurrent().navigate(GaesteportalLayout.ROUTE_ZIMMERSUCHE));

        add(new HorizontalLayout(zurueck, buchen));
    }

    // UC17 Schritt 4 bis 6: Buchung speichern und Bestätigung zeigen.
    private void bestaetigen(BuchungMitPreisen vorschau) {
        try {
            Buchung buchung = gaesteportalService.zimmerBuchen(vorschau);
            zeigeBestaetigung(buchung);
        } catch (IllegalStateException fehler) {
            // UC17 E2: Das Zimmer wurde inzwischen anderweitig gebucht. Zurück zur Suche.
            Notification.show(fehler.getMessage());
            UI.getCurrent().navigate(GaesteportalLayout.ROUTE_ZIMMERSUCHE);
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
        add(new Button("Zur Zimmersuche", klick -> UI.getCurrent().navigate(GaesteportalLayout.ROUTE_ZIMMERSUCHE)));
    }
}
