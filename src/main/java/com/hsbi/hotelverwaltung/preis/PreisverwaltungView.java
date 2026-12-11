package com.hsbi.hotelverwaltung.preis;

import com.hsbi.hotelverwaltung.domain.Belegungsart;
import com.hsbi.hotelverwaltung.domain.Zimmerklasse;
import com.hsbi.hotelverwaltung.layout.MitarbeiterLayout;
import com.vaadin.flow.component.badge.Badge;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.ColumnTextAlign;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;

import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

// Seite "Preise" der Hotelleitung. Gehört zu UC03 PflegePreise.
// Oben steht der Button "Neuen Preis festlegen", darunter die Preisliste (UC03, Schritt 2).
// Ein Klick auf eine Zeile wählt einen Eintrag aus (UC03, Schritt 3). Danach kann man
// für diese Zimmerklasse und Belegungsart einen neuen Preis festlegen.
//
// @Route: Die Seite ist unter http://localhost:8080/verwaltung/preise erreichbar.
//   layout = MitarbeiterLayout.class: Die Seite erscheint im gemeinsamen Rahmen mit Menü und Kopfzeile.
// @PageTitle: Text im Browser-Tab.
// @RolesAllowed("HOTELLEITUNG"): Nur die Hotelleitung darf Preise pflegen (primärer Nutzer in UC03).
// extends VerticalLayout: Die Bestandteile der Seite stehen untereinander.
@Route(value = "verwaltung/preise", layout = MitarbeiterLayout.class)
@PageTitle("Preise | Hotel Sparrenhof")
@RolesAllowed("HOTELLEITUNG")
public class PreisverwaltungView extends VerticalLayout {

    // Datumsformat für die Tabelle, z. B. "01.01.2027".
    private static final DateTimeFormatter DATUMSFORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    // Geldformat für Deutschland, z. B. "120,00 €" (Komma statt Punkt, Euro-Zeichen hinten).
    private static final NumberFormat GELDFORMAT = NumberFormat.getCurrencyInstance(Locale.GERMANY);

    // Über den Service werden die Preise geladen und gespeichert (View → Service → Datenbank).
    private final PreisService preisService;

    // Grid = Tabelle. Jede Zeile ist ein Preis.
    private final Grid<Preis> tabelle = new Grid<>();

    // Button für den ausgewählten Eintrag. Er ist nur klickbar, wenn eine Zeile ausgewählt ist.
    private final Button neuerPreis = new Button("Neuen Preis festlegen");

    // Button unten rechts zum Löschen. Nur klickbar, wenn ein Preis ausgewählt ist,
    // der gelöscht werden darf (zukünftig und der letzte seiner Kombination).
    private final Button preisLoeschen = new Button("Zukünftigen Preis löschen", VaadinIcon.TRASH.create());

    // Der Preis, der gerade ausgewählt ist. null heißt: Es ist keiner ausgewählt.
    private Preis ausgewaehlterPreis;

    // Baut die Seite auf. Wird jedes Mal aufgerufen, wenn jemand die Seite öffnet (UC03, Schritt 1).
    // Bekommt: den PreisService (Spring übergibt ihn automatisch). Gibt nichts zurück.
    public PreisverwaltungView(PreisService preisService) {
        this.preisService = preisService;

        // Schritt 1: Button vorbereiten. Am Anfang ist nichts ausgewählt, also ist er ausgegraut.
        // Der Klick öffnet das Fenster "Neuen Preis festlegen" für den gewählten Eintrag (UC03, Schritt 3).
        // Nach dem Speichern ruft das Fenster tabelleAktualisieren() auf, damit der neue Preis sofort erscheint.
        neuerPreis.addClickListener(klick ->
                new PreisAnlegenDialog(preisService, ausgewaehlterPreis, this::tabelleAktualisieren).open());
        neuerPreis.addThemeVariants(ButtonVariant.PRIMARY);
        neuerPreis.setEnabled(false);

        // Löschen-Button vorbereiten. ERROR färbt ihn rot, damit man sieht, dass er etwas entfernt.
        preisLoeschen.addClickListener(klick -> zeigeLoeschRueckfrage(ausgewaehlterPreis));
        preisLoeschen.addThemeVariants(ButtonVariant.ERROR);
        preisLoeschen.setEnabled(false);

        // Schritt 2: Tabelle mit Spalten aufbauen und mit allen Preisen füllen (UC03, Schritt 2).
        erstelleTabelle();
        tabelleAktualisieren();

        // Schritt 3: Kurzer Hinweis, wie die Seite benutzt wird.
        // Klasse "nebentext" aus styles.css: grau und klein, damit er nicht vom Inhalt ablenkt.
        Paragraph hinweis = new Paragraph("Nachtpreise je Zimmerklasse und Belegungsart. "
                + "Eine Zeile anklicken und dann \"Neuen Preis festlegen\" wählen. "
                + "Bestehende Buchungen behalten ihren Preis.");
        hinweis.addClassName("nebentext");
        hinweis.getStyle().set("margin-top", "0");

        // Schritt 4: Unter der Tabelle eine Zeile, die den Löschen-Button ganz rechts zeigt.
        // JustifyContentMode.END schiebt den Inhalt an das rechte Ende der Zeile.
        HorizontalLayout unten = new HorizontalLayout(preisLoeschen);
        unten.setWidthFull();
        unten.setJustifyContentMode(FlexComponent.JustifyContentMode.END);

        // Schritt 5: Alles untereinander auf die Seite setzen.
        add(new H2("Preise"), hinweis, neuerPreis, tabelle, unten);
    }

    // Legt die Spalten der Preisliste fest und reagiert auf die Auswahl einer Zeile (UC03, Schritte 2 und 3).
    // Bekommt: nichts. Gibt nichts zurück.
    private void erstelleTabelle() {
        // Erste Spalte: der Auswahlkreis, wie in der Zimmerverwaltung.
        // addComponentColumn zeigt in jeder Zelle ein Bauteil statt Text.
        tabelle.addComponentColumn(preis -> erstelleAuswahlKreis(preis))
                .setAutoWidth(true)
                .setFlexGrow(0);

        // Alle Spalten teilen sich die Seitenbreite gleichmäßig (setFlexGrow(1)).
        // ColumnTextAlign.CENTER: Inhalt und Überschrift stehen mittig, so wirkt alles einheitlich.

        // Die Klasse als farbiges Kennzeichen, damit man Economy, Standard und Premium sofort unterscheidet.
        tabelle.addComponentColumn(preis -> klassenKennzeichen(preis)).setHeader("Klasse")
                .setFlexGrow(1).setTextAlign(ColumnTextAlign.CENTER);
        // Die Belegungsart ebenfalls farbig, mit eigenen Farben, damit man nichts verwechselt.
        tabelle.addComponentColumn(preis -> belegungsKennzeichen(preis)).setHeader("Belegungsart")
                .setFlexGrow(1).setTextAlign(ColumnTextAlign.CENTER);
        // GELDFORMAT macht aus 120.00 den Text "120,00 €".
        tabelle.addColumn(preis -> GELDFORMAT.format(preis.getNachtpreis())).setHeader("Nachtpreis")
                .setFlexGrow(1).setTextAlign(ColumnTextAlign.CENTER);
        tabelle.addColumn(preis -> preis.getGueltigAb().format(DATUMSFORMAT)).setHeader("Gültig ab")
                .setFlexGrow(1).setTextAlign(ColumnTextAlign.CENTER);
        tabelle.addColumn(preis -> gueltigBisText(preis)).setHeader("Gültig bis")
                .setFlexGrow(1).setTextAlign(ColumnTextAlign.CENTER);
        // Der Preis, der nach "Gültig bis" kommt. Grau, damit er nicht vom aktuellen Preis ablenkt.
        tabelle.addComponentColumn(preis -> folgePreisText(preis)).setHeader("Folgepreis")
                .setFlexGrow(1).setTextAlign(ColumnTextAlign.CENTER);

        // Alle Zeilen anzeigen, ohne eigenen Scrollbalken in der Tabelle.
        tabelle.setAllRowsVisible(true);
        // Die Tabelle nutzt die ganze Breite der Seite. Die Schrift bleibt in Standardgröße,
        // wie auf den anderen Seiten der Anwendung.
        tabelle.setWidthFull();
        // ROW_STRIPES: Jede zweite Zeile ist leicht grau hinterlegt, so verrutscht man nicht in der Zeile.
        tabelle.addThemeVariants(GridVariant.ROW_STRIPES);

        // Ein Klick auf eine Zeile wählt den Preis aus (UC03, Schritt 3).
        // asSingleSelect: Es kann immer nur ein Preis gleichzeitig ausgewählt sein.
        tabelle.asSingleSelect().addValueChangeListener(auswahl -> preisAuswaehlen(auswahl.getValue()));
    }

    // Erstellt den Kreis vorne in einer Zeile.
    // Ausgewählter Preis: Kreis mit Punkt. Alle anderen: leerer Kreis.
    // Bekommt: den Preis der Zeile.
    // Gibt zurück: das passende Kreis-Symbol.
    private Icon erstelleAuswahlKreis(Preis preis) {
        // VaadinIcon: fertige Symbole, die bei Vaadin kostenlos dabei sind.
        if (preis == ausgewaehlterPreis) {
            return VaadinIcon.DOT_CIRCLE.create();
        } else {
            return VaadinIcon.CIRCLE_THIN.create();
        }
    }

    // Erstellt das farbige Kennzeichen für die Zimmerklasse.
    // Economy grau, Standard blau, Premium gelb (wie das Gold im Hotel-Logo).
    // Bekommt: den Preis der Zeile.
    // Gibt zurück: ein kleines farbiges Feld mit dem Namen der Klasse.
    private Badge klassenKennzeichen(Preis preis) {
        Zimmerklasse klasse = preis.getZimmerklasse();
        String text = klasse.getBezeichnung();
        if (klasse == Zimmerklasse.ECONOMY) {
            return kennzeichen(text, "aura-accent-neutral");
        } else if (klasse == Zimmerklasse.STANDARD) {
            return kennzeichen(text, "aura-accent-blue");
        } else {
            return kennzeichen(text, "aura-accent-yellow");
        }
    }

    // Erstellt das farbige Kennzeichen für die Belegungsart.
    // Einzelzimmer grün, Doppelzimmer lila, Familienzimmer orange.
    // Diese Farben kommen bei der Klasse nicht vor, damit man nichts verwechselt.
    // Bekommt: den Preis der Zeile.
    // Gibt zurück: ein kleines farbiges Feld mit dem Namen der Belegungsart.
    private Badge belegungsKennzeichen(Preis preis) {
        Belegungsart art = preis.getBelegungsart();
        String text = art.getBezeichnung();
        if (art == Belegungsart.EINZEL) {
            return kennzeichen(text, "aura-accent-green");
        } else if (art == Belegungsart.DOPPEL) {
            return kennzeichen(text, "aura-accent-purple");
        } else {
            return kennzeichen(text, "aura-accent-orange");
        }
    }

    // Gibt den Text für die Spalte "Folgepreis" zurück, z. B. "130,00 € ab 01.01.2027".
    // Grau und klein (Klasse "nebentext"), weil er nur eine Zusatzinfo ist.
    // Bekommt: den Preis der Zeile.
    // Gibt zurück: den Folgepreis als grauen Text, oder ein leeres Feld, wenn der Preis unbegrenzt gilt.
    private Span folgePreisText(Preis preis) {
        Preis folgePreis = preisService.folgePreis(preis);
        Span text;
        if (folgePreis == null) {
            // Kein Folgepreis: Die Zelle bleibt leer, damit die Tabelle ruhig wirkt.
            text = new Span("");
        } else {
            text = new Span(GELDFORMAT.format(folgePreis.getNachtpreis()) + " ab "
                    + folgePreis.getGueltigAb().format(DATUMSFORMAT));
        }
        text.addClassName("nebentext");
        return text;
    }

    // Baut ein kleines farbiges Kennzeichen.
    // Badge: fertiger Vaadin-Baustein für kurze Status- oder Kategorie-Anzeigen.
    // Die Farbe kommt über eine fertige Farb-Klasse des Themes Aura (z. B. "aura-accent-blue"),
    // so passt sie automatisch zum Design und zum Dunkelmodus.
    // Alle Kennzeichen sind gleich breit, damit sie in einer Spalte bündig untereinander stehen.
    // Bekommt: den Text und den Namen der Farb-Klasse.
    // Gibt zurück: das fertige Kennzeichen.
    private Badge kennzeichen(String text, String farbKlasse) {
        Badge badge = new Badge(text);
        badge.addClassName(farbKlasse);
        badge.setMinWidth("8.5em");
        return badge;
    }

    // Fragt nach, bevor der Preis gelöscht wird, damit ein Fehlklick nichts kaputt macht.
    // "Löschen" löscht den Preis, zeigt eine Meldung und lädt die Tabelle neu.
    // Bekommt: den Preis, der gelöscht werden soll. Gibt nichts zurück.
    private void zeigeLoeschRueckfrage(Preis preis) {
        Dialog rueckfrage = new Dialog();
        rueckfrage.setHeaderTitle("Preis löschen");
        rueckfrage.add(new Paragraph("Soll der Preis " + GELDFORMAT.format(preis.getNachtpreis())
                + " ab " + preis.getGueltigAb().format(DATUMSFORMAT) + " wirklich gelöscht werden? "
                + "Der vorherige Preis gilt dann wieder unbegrenzt."));

        Button abbrechen = new Button("Abbrechen", klick -> rueckfrage.close());
        Button jaLoeschen = new Button("Löschen", klick -> {
            rueckfrage.close();
            try {
                preisService.preisLoeschen(preis);
                Notification.show("Preis wurde gelöscht.").addThemeVariants(NotificationVariant.SUCCESS);
                tabelleAktualisieren();
            } catch (IllegalArgumentException fehler) {
                Notification.show(fehler.getMessage()).addThemeVariants(NotificationVariant.ERROR);
            }
        });
        jaLoeschen.addThemeVariants(ButtonVariant.PRIMARY, ButtonVariant.ERROR);
        rueckfrage.getFooter().add(abbrechen, jaLoeschen);
        rueckfrage.open();
    }

    // Gibt den Text für die Spalte "Gültig bis" zurück.
    // Bekommt: den Preis der Zeile.
    // Gibt zurück: das Enddatum, z. B. "31.12.2026", oder "unbegrenzt", wenn der Preis kein Ende hat.
    private String gueltigBisText(Preis preis) {
        // Ein leeres Enddatum heißt: Der Preis gilt, bis ein neuer Preis ihn beendet (UC03, E1).
        if (preis.getGueltigBis() == null) {
            return "unbegrenzt";
        } else {
            return preis.getGueltigBis().format(DATUMSFORMAT);
        }
    }

    // Merkt sich den ausgewählten Preis und schaltet den Button passend an oder aus.
    // Bekommt: den ausgewählten Preis oder null, wenn die Auswahl aufgehoben wurde.
    // Gibt nichts zurück.
    private void preisAuswaehlen(Preis preis) {
        ausgewaehlterPreis = preis;

        // Einen neuen Preis festlegen geht nur, wenn ein Eintrag ausgewählt ist (UC03, Schritt 3).
        neuerPreis.setEnabled(preis != null);

        // Löschen geht nur bei einem zukünftigen Preis, der der letzte seiner Kombination ist.
        preisLoeschen.setEnabled(preis != null && preisService.darfGeloeschtWerden(preis));

        // Die Tabelle neu zeichnen, damit die Kreise zur neuen Auswahl passen.
        tabelle.getDataProvider().refreshAll();
    }

    // Lädt alle Preise neu aus der Datenbank und zeigt sie in der Tabelle (UC03, Schritt 2).
    // Wird beim Öffnen der Seite und nach jedem neuen Preis aufgerufen.
    // Danach ist kein Preis mehr ausgewählt.
    // Bekommt: nichts. Gibt nichts zurück.
    private void tabelleAktualisieren() {
        tabelle.setItems(preisService.allePreise());
        tabelle.deselectAll();
        preisAuswaehlen(null);
    }
}
