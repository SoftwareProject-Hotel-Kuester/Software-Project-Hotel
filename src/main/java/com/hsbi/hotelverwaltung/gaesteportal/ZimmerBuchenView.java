// Leonard und Lukas
package com.hsbi.hotelverwaltung.gaesteportal;

import com.hsbi.hotelverwaltung.buchung.BuchungMitPreisen;
import com.hsbi.hotelverwaltung.design.Schrittleiste;
import com.hsbi.hotelverwaltung.domain.Belegungsart;
import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.Gast;
import com.hsbi.hotelverwaltung.domain.Zimmer;
import com.hsbi.hotelverwaltung.domain.Zimmerklasse;
import com.hsbi.hotelverwaltung.gast.GastDaten;
import com.hsbi.hotelverwaltung.gast.GastService;
import com.hsbi.hotelverwaltung.gast.ui.Anzeigebausteine;
import com.hsbi.hotelverwaltung.gast.ui.GastFormular;
import com.hsbi.hotelverwaltung.zimmersuche.ZimmersucheService;
import com.hsbi.hotelverwaltung.zimmersuche.ZimmersucheView;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.card.Card;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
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

// Maske 3 der Buchung (UC17 BucheZimmerAlsGast): Dateneingabe, Zusammenfassung und Buchen.
// Der Gast kommt aus Maske 2 (ZimmerkategorienView) mit gewählter Zimmerklasse, z. B.
//   /zimmer-buchen?klasse=STANDARD&anreise=2026-12-20&abreise=2026-12-23&personen=2
// Hier gibt er seine persönlichen Daten ein (Vorname, Nachname, Geburtsdatum, E-Mail und
// Adresse in einzelnen Feldern, alles Pflicht). Ein passendes freies Zimmer der Klasse wird
// beim Buchen automatisch gewählt.
// Danach zeigt die Seite eine Zusammenfassung (UC17 Schritt 2 und 3). Erst wenn der Gast dort
// alles geprüft hat und auf "Verbindlich buchen" klickt, wird gespeichert.
//
// @RolesAllowed("GAST"): Nur angemeldete Gäste dürfen buchen (UC17 E1: sonst Login,
// danach geht es über NACH_LOGIN_ZIEL hierher zurück).
@Route(value = ZimmerBuchenView.ROUTE, layout = GaesteportalLayout.class)
@PageTitle("Zimmer buchen | Hotel Sparrenhof")
@RolesAllowed("GAST")
public class ZimmerBuchenView extends VerticalLayout implements BeforeEnterObserver {

    static final String ROUTE = "zimmer-buchen";
    static final String NACH_LOGIN_ZIEL = "nachLoginZiel";

    private final AktuellerGast aktuellerGast;
    private final GaesteportalService gaesteportalService;
    private final ZimmersucheService zimmersucheService;
    private final GastService gastService;
    private final ProfilService profilService;

    // Maske 2 -> Maske 3. Merkt sich bei fehlender Anmeldung das Ziel für nach dem Login.
    public static void oeffnen(Zimmerklasse klasse, Belegungsart belegungsart,
                               LocalDate anreise, LocalDate abreise, int personen) {
        QueryParameters parameter = QueryParameters.simple(Map.of(
                "klasse", klasse.name(),
                "belegung", belegungsart.name(),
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
                            ZimmersucheService zimmersucheService, GastService gastService,
                            ProfilService profilService) {
        this.aktuellerGast = aktuellerGast;
        this.gaesteportalService = gaesteportalService;
        this.zimmersucheService = zimmersucheService;
        this.gastService = gastService;
        this.profilService = profilService;
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        removeAll();
        add(new H2("Zimmer buchen"));

        Optional<Gast> gast = aktuellerGast.get();
        if (gast.isEmpty()) {
            add(new Paragraph("Zum Buchen benötigen Sie ein Gästekonto."));
            return;
        }

        QueryParameters parameter = event.getLocation().getQueryParameters();
        try {
            Zimmerklasse klasse = Zimmerklasse.valueOf(parameter.getSingleParameter("klasse").orElseThrow());
            Belegungsart belegungsart = Belegungsart.valueOf(parameter.getSingleParameter("belegung").orElseThrow());
            LocalDate anreise = LocalDate.parse(parameter.getSingleParameter("anreise").orElseThrow());
            LocalDate abreise = LocalDate.parse(parameter.getSingleParameter("abreise").orElseThrow());
            int personen = Integer.parseInt(parameter.getSingleParameter("personen").orElseThrow());

            zeigeFormular(gast.get(), klasse, belegungsart, anreise, abreise, personen);
        } catch (NoSuchElementException | NumberFormatException | DateTimeParseException fehler) {
            zeigeFehler("Bitte wählen Sie zuerst eine Zimmerkategorie aus.");
        } catch (IllegalArgumentException fehler) {
            // Auch ungültiger Klassenname (valueOf) oder ungültiger Zeitraum.
            zeigeFehler(fehler.getMessage());
        } catch (IllegalStateException fehler) {
            zeigeFehler(fehler.getMessage());
        }
    }

    // Persönliche Daten eingeben. Oben stehen Kategorie, Zeitraum und Preis als Erinnerung.
    // Die Seite hat zwei Bereiche: "eingabe" (Formular) und "uebersicht" (Zusammenfassung).
    // Es ist immer nur einer davon sichtbar.
    private void zeigeFormular(Gast gast, Zimmerklasse klasse, Belegungsart belegungsart,
                               LocalDate anreise, LocalDate abreise, int personen) {
        Zimmer zimmer = zimmersucheService.waehleZimmer(anreise, abreise, personen, klasse, belegungsart);
        BuchungMitPreisen vorschau = gaesteportalService.buchungsvorschau(gast, zimmer.getZimmerNr(),
                anreise, abreise, LocalDate.now());

        VerticalLayout eingabe = new VerticalLayout();
        eingabe.setPadding(false);
        VerticalLayout uebersicht = new VerticalLayout();
        uebersicht.setPadding(false);
        uebersicht.setVisible(false);

        Paragraph kurzinfo = new Paragraph("Kategorie: " + klasse.getBezeichnung() + " "
                + belegungsart.getBezeichnung() + " · "
                + DatumUndPreisFormat.datum(anreise) + " bis " + DatumUndPreisFormat.datum(abreise)
                + " (" + vorschau.preise().anzahlNaechte() + " Nächte) · Gesamtpreis: "
                + DatumUndPreisFormat.preis(vorschau.preise().gesamtpreis()));

        // Vorbelegt mit den Daten des Kontos. Alle Pflichtfelder prüft der GastService.
        // Name und Geburtsdatum darf der Gast wie im Profil (UC21) nicht selbst ändern.
        GastFormular formular = new GastFormular();
        formular.fuelleMit(gast);
        formular.stammdatenSchreibschutz();
        Paragraph fehler = new Paragraph();
        fehler.addClassName("fehlertext");   // rote Schrift aus styles.css

        // Eingaben nur prüfen, noch nichts speichern. Dann weiter zur Zusammenfassung.
        Button weiter = new Button("Weiter zur Übersicht");
        weiter.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        weiter.addClickListener(klick -> {
            fehler.setText("");
            try {
                GastDaten daten = formular.leseEingaben();
                gastService.pruefeEingaben(daten);
                zeigeUebersicht(uebersicht, eingabe, gast, zimmer, vorschau, personen, daten);
            } catch (IllegalArgumentException ungueltig) {
                fehler.setText(ungueltig.getMessage());
            }
        });

        Button zurueck = new Button("Zurück", klick -> UI.getCurrent().getPage().getHistory().back());
        // Schrittleiste (Design "Schlosspark"): Dateneingabe ist Schritt 3 von 4.
        eingabe.add(new Schrittleiste(3), new H3("Persönliche Daten"), kurzinfo, formular, fehler,
                new HorizontalLayout(zurueck, weiter));
        add(eingabe, uebersicht);
    }

    // UC17 Schritt 2 und 3: Zusammenfassung mit Zimmer, Zeitraum, Gesamtpreis und den Angaben des Gastes.
    // Der Gast prüft alles. Erst "Verbindlich buchen" speichert Gästeprofil und Buchung.
    // Bekommt: die beiden Bereiche der Seite, den Gast, das Zimmer, die Vorschau mit Preis,
    // die Personenzahl und die geprüften Eingaben aus dem Formular.
    private void zeigeUebersicht(VerticalLayout uebersicht, VerticalLayout eingabe, Gast gast, Zimmer zimmer,
                                 BuchungMitPreisen vorschau, int personen, GastDaten daten) {
        Buchung buchung = vorschau.buchung();
        uebersicht.removeAll();

        // Schrittleiste (Design "Schlosspark"): Die Übersicht ist Schritt 4 von 4.
        // Buchung und Angaben stehen jeweils in zwei Spalten "Beschriftung – Wert"
        // (Klasse "datenliste") in einem Kasten (Card).
        uebersicht.add(new Schrittleiste(4), new H3("Bitte prüfen Sie Ihre Buchung"));
        Card buchungKarte = new Card();
        buchungKarte.add(Anzeigebausteine.datenliste(
                "Zimmer", zimmer.getKurzbeschreibung(),
                "Zeitraum", DatumUndPreisFormat.datum(buchung.getAnreise())
                        + " bis " + DatumUndPreisFormat.datum(buchung.getAbreise()),
                "Nächte", String.valueOf(vorschau.preise().anzahlNaechte()),
                "Personen", String.valueOf(personen),
                "Gesamtpreis", DatumUndPreisFormat.preis(vorschau.preise().gesamtpreis())));
        uebersicht.add(buchungKarte);

        // Leeres Land heißt Deutschland (so speichert es auch der GastService).
        String land = daten.land() == null || daten.land().isBlank() ? "Deutschland" : daten.land();
        // Eine neue E-Mail-Adresse gilt erst nach dem Klick auf den Bestätigungslink (wie in UC21).
        String email = daten.email().trim();
        if (!email.equalsIgnoreCase(gast.getEmail())) {
            email = email + " (gilt erst nach Bestätigung per Link)";
        }
        uebersicht.add(new H3("Ihre Angaben"));
        Card angabenKarte = new Card();
        angabenKarte.add(Anzeigebausteine.datenliste(
                "Name", daten.vorname() + " " + daten.nachname(),
                "Geboren am", DatumUndPreisFormat.datum(daten.geburtsdatum()),
                "E-Mail", email,
                "Adresse", daten.strasse() + " " + daten.hausnummer() + ", "
                        + daten.plz() + " " + daten.ort() + ", " + land));
        uebersicht.add(angabenKarte);

        // "Angaben ändern": zurück zum Formular, die Eingaben sind noch drin.
        Button aendern = new Button("Angaben ändern", klick -> {
            uebersicht.setVisible(false);
            eingabe.setVisible(true);
        });

        // UC17 Schritt 3: Erst hier wird verbindlich gebucht.
        // setDisableOnClick: Nach dem ersten Klick ist der Button aus. So wird nicht zweimal gebucht.
        Button buchen = new Button("Verbindlich buchen");
        buchen.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        buchen.setDisableOnClick(true);
        buchen.addClickListener(klick -> {
            try {
                // Erst jetzt speichern: zuerst das Gästeprofil, dann die Buchung.
                // Dafür dieselbe Methode wie im Profil (UC21). So lehnt auch der Server
                // geänderte Namen oder Geburtsdaten ab und eine neue E-Mail bekommt einen Link.
                boolean emailGeaendert = profilService.profilSpeichern(gast, daten);
                Gast aktualisiert = gastService.ladeGast(gast.getGastNr());
                bestaetigen(gaesteportalService.buchungsvorschau(aktualisiert, zimmer.getZimmerNr(),
                        buchung.getAnreise(), buchung.getAbreise(), LocalDate.now()));
                if (emailGeaendert) {
                    add(new Paragraph("Ihre neue E-Mail-Adresse " + daten.email().trim()
                            + " gilt erst, wenn Sie den Link in der E-Mail an diese Adresse öffnen."));
                }
            } catch (IllegalArgumentException ungueltig) {
                Notification.show(ungueltig.getMessage()).addThemeVariants(NotificationVariant.ERROR);
                buchen.setEnabled(true);
            }
        });

        uebersicht.add(new HorizontalLayout(aendern, buchen));
        eingabe.setVisible(false);
        uebersicht.setVisible(true);
    }

    // UC17 Schritt 4 bis 6: Buchung speichern und Bestätigung zeigen.
    private void bestaetigen(BuchungMitPreisen vorschau) {
        try {
            Buchung buchung = gaesteportalService.zimmerBuchen(vorschau);
            zeigeBestaetigung(buchung);
        } catch (IllegalStateException fehler) {
            // UC17 E2: Das Zimmer wurde inzwischen anderweitig gebucht. Zurück zur Suche.
            Notification.show(fehler.getMessage()).addThemeVariants(NotificationVariant.ERROR);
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
        add(new H2("Vielen Dank für Ihre Buchung!"));
        add(new Paragraph("Ihre Buchungsnummer: " + buchung.getBuchungsNr()));
        add(new Paragraph("Eine Bestätigung haben wir an " + buchung.getGast().getEmail() + " geschickt."));
        add(new Button("Zu meinen Buchungen", klick -> UI.getCurrent().navigate(MeineBuchungenView.class)));
    }

    // Zeigt eine Meldung und einen Weg zurück zur Zimmersuche.
    private void zeigeFehler(String meldung) {
        add(new Paragraph(meldung));
        add(new Button("Zur Zimmersuche", klick -> UI.getCurrent().navigate(ZimmersucheView.ROUTE)));
    }
}
