// Leonard
package com.hsbi.hotelverwaltung.gaesteportal;

import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.Gast;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.badge.Badge;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.card.Card;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;
import org.springframework.mail.MailException;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

// Seite "Meine Buchungen" (UC18 ZeigeEigeneBuchungen).
// Der Gast sieht seine Buchungen mit Zeitraum, Zimmer, Preis und Status.
// Ein Klick auf eine Zeile öffnet die Details. Dort kann er ändern (UC19) oder stornieren (UC20).
//
// @Route: Die Seite ist unter http://localhost:8080/meine-buchungen erreichbar.
//   layout = GaesteportalLayout.class: Die Seite erscheint im Rahmen des Gästeportals
//   (Kopfzeile mit Abmelden oben, Menü links).
// @PageTitle: Text im Browser-Tab.
// @RolesAllowed("GAST"): Nur angemeldete Gäste dürfen die Seite öffnen.
//   Wer nicht angemeldet ist, landet automatisch auf der Login-Seite.
// extends VerticalLayout: Die Seite ordnet ihre Bestandteile untereinander an.
@Route(value = "meine-buchungen", layout = GaesteportalLayout.class)
@PageTitle("Meine Buchungen | Hotel Sparrenhof")
@RolesAllowed("GAST")
public class MeineBuchungenView extends VerticalLayout {

    private final GaesteportalService gaesteportalService;

    // Konstruktor: Wird jedes Mal aufgerufen, wenn ein angemeldeter Gast die Seite öffnet.
    // Spring übergibt AktuellerGast und GaesteportalService automatisch (Dependency Injection).
    public MeineBuchungenView(AktuellerGast aktuellerGast, GaesteportalService gaesteportalService) {
        this.gaesteportalService = gaesteportalService;

        add(new H2("Meine Buchungen"));

        // Schritt 1: Wer ist angemeldet? AktuellerGast fragt dafür den Login (Spring Security).
        // Leer ist das Ergebnis nur, wenn es zum angemeldeten Konto kein Gästeprofil gibt.
        // Dann zeigen wir einen Hinweis, statt dass die Seite abstürzt.
        Optional<Gast> gast = aktuellerGast.get();
        if (gast.isEmpty()) {
            add(new Paragraph("Bitte melden Sie sich an, um Ihre Buchungen zu sehen."));
            return;
        }

        // Schritt 2: Buchungen über den Service laden. Er liefert nur die Buchungen dieses Gastes,
        // fertig sortiert (anstehende zuerst).
        List<Buchung> buchungen = gaesteportalService.eigeneBuchungen(gast.get(), LocalDate.now());

        // Schritt 3: Je nach Ergebnis Hinweis oder Tabelle anzeigen.
        if (buchungen.isEmpty()) {
            zeigeHinweisKeineBuchung();
        } else {
            zeigeTabelle(gast.get(), buchungen);
        }
    }

    // UC18 E1: Der Gast hat noch nichts gebucht. Er bekommt einen Button zur Zimmersuche.
    // Hinweis und Button stehen zusammen in einem Kasten (Card), damit die Seite nicht so leer wirkt.
    private void zeigeHinweisKeineBuchung() {
        Button zurSuche = new Button("Zimmer suchen",
                klick -> UI.getCurrent().navigate(com.hsbi.hotelverwaltung.zimmersuche.ZimmersucheView.ROUTE));
        Card karte = new Card();
        karte.add(new Paragraph("Sie haben noch keine Buchung."), zurSuche);
        add(karte);
    }

    // UC18 Schritt 2 und 3: Tabelle mit allen Buchungen des Gastes.
    private void zeigeTabelle(Gast gast, List<Buchung> buchungen) {
        // Grid = Tabelle. false: Spalten werden nicht automatisch erzeugt, wir legen sie selbst fest.
        Grid<Buchung> tabelle = new Grid<>(Buchung.class, false);

        // Jede Spalte bekommt eine Buchung und gibt den Text für die Zelle zurück.
        tabelle.addColumn(buchung -> buchung.getBuchungsNr()).setHeader("Nr.");
        tabelle.addColumn(buchung -> buchung.getZimmer().getKurzbeschreibung()).setHeader("Zimmer");
        tabelle.addColumn(buchung -> DatumUndPreisFormat.datum(buchung.getAnreise())).setHeader("Anreise");
        tabelle.addColumn(buchung -> DatumUndPreisFormat.datum(buchung.getAbreise())).setHeader("Abreise");
        tabelle.addColumn(buchung -> buchung.anzahlNaechte()).setHeader("Nächte");
        tabelle.addColumn(buchung -> DatumUndPreisFormat.preis(buchung.getGesamtpreis())).setHeader("Gesamtpreis");
        // Status als farbiges Kennzeichen (Badge) statt als reiner Text, siehe DESIGN.md Regel 2.
        // addComponentColumn: Die Zelle zeigt eine Komponente (hier das Badge) statt nur Text.
        tabelle.addComponentColumn(buchung -> statusBadge(buchung)).setHeader("Status");

        tabelle.setItems(buchungen);
        tabelle.setAllRowsVisible(true);

        // UC18 Schritt 4: Klick auf eine Zeile öffnet die Details.
        // Die Buchung wird dafür über den Service neu geladen. Der prüft, ob sie dem Gast gehört.
        // Dem Dialog geben wir mit, was beim Ändern (UC19) und beim Stornieren (UC20) passieren soll.
        // Nach dem Ändern lädt die Tabelle neu, damit der neue Zeitraum sofort zu sehen ist.
        tabelle.addItemClickListener(klick -> {
            try {
                Buchung buchung = gaesteportalService.eigeneBuchung(gast, klick.getItem().getBuchungsNr());
                Runnable tabelleNeuLaden = () -> tabelle.setItems(gaesteportalService.eigeneBuchungen(gast, LocalDate.now()));
                new BuchungDetailsDialog(buchung,
                        () -> new AendernDialog(gast, buchung, gaesteportalService, tabelleNeuLaden).open(),
                        () -> storniere(gast, buchung, tabelle)).open();
            } catch (BuchungNichtGefundenException fehler) {
                Notification.show(fehler.getMessage()).addThemeVariants(NotificationVariant.ERROR);
            }
        });

        // Hinweis in grauer, kleiner Schrift (Klasse "nebentext" aus styles.css).
        Paragraph hinweis = new Paragraph("Klicken Sie auf eine Buchung, um die Details zu sehen.");
        hinweis.addClassName("nebentext");
        add(hinweis, tabelle);
    }

    // Farbiges Kennzeichen für den Status, gleiche Farben wie beim Check-in und Check-out:
    // gebucht = blau, eingecheckt = grün, ausgecheckt = grau, storniert = rot.
    // Die Farbe kommt über eine fertige Farb-Klasse des Themes Aura, nicht aus dem Java-Code.
    // static: Das Detail-Fenster (BuchungDetailsDialog) nutzt dieselbe Methode.
    // Bekommt: die Buchung. Gibt zurück: das Badge für Tabelle und Detail-Fenster.
    static Badge statusBadge(Buchung buchung) {
        Badge badge = new Badge(buchung.getStatus().getBezeichnung());
        switch (buchung.getStatus()) {
            case GEBUCHT -> badge.addClassName("aura-accent-blue");
            case EINGECHECKT -> badge.addClassName("aura-accent-green");
            case AUSGECHECKT -> badge.addClassName("aura-accent-neutral");
            case STORNIERT -> badge.addClassName("aura-accent-red");
        }
        return badge;
    }

    // UC20 Schritt 4 bis 6: Buchung stornieren, Meldung zeigen, Tabelle neu laden.
    // Wird aufgerufen, wenn der Gast im StornierenDialog auf "Ja, stornieren" klickt.
    // Bekommt: den Gast, die Buchung und die Tabelle, die danach aktualisiert wird.
    private void storniere(Gast gast, Buchung buchung, Grid<Buchung> tabelle) {
        try {
            gaesteportalService.eigeneBuchungStornieren(gast, buchung.getBuchungsNr(), LocalDate.now());
            // Grüne Erfolgsmeldung (SUCCESS), rote Meldung bei Fehlern (ERROR).
            Notification.show("Buchung Nr. " + buchung.getBuchungsNr()
                    + " wurde storniert. Sie erhalten eine Bestätigung per E-Mail.")
                    .addThemeVariants(NotificationVariant.SUCCESS);
        } catch (BuchungNichtGefundenException | IllegalStateException fehler) {
            // Buchung gehört nicht dem Gast oder darf nicht mehr storniert werden.
            Notification.show(fehler.getMessage()).addThemeVariants(NotificationVariant.ERROR);
        } catch (MailException fehler) {
            // Die Buchung ist schon storniert, nur die E-Mail ging nicht raus.
            Notification.show("Buchung Nr. " + buchung.getBuchungsNr()
                    + " wurde storniert. Die Bestätigungs-E-Mail konnte aber nicht verschickt werden.");
        }

        // Tabelle neu laden, damit der neue Status "storniert" sofort zu sehen ist.
        tabelle.setItems(gaesteportalService.eigeneBuchungen(gast, LocalDate.now()));
    }
}
