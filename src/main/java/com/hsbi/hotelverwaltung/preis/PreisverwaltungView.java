package com.hsbi.hotelverwaltung.preis;

import com.hsbi.hotelverwaltung.domain.Belegungsart;
import com.hsbi.hotelverwaltung.domain.Zimmerklasse;
import com.hsbi.hotelverwaltung.layout.MitarbeiterLayout;
import com.vaadin.flow.component.badge.Badge;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.grid.ColumnTextAlign;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;

import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

// Seite "Preise" der Hotelleitung. Gehört zu UC03 PflegePreise.
// Oben der Button "Neuen Preis festlegen", darunter die Preisliste. Eine Zeile anklicken wählt sie aus.
// @Route: erreichbar unter /verwaltung/preise, im gemeinsamen Rahmen mit Menü (MitarbeiterLayout).
// @RolesAllowed("HOTELLEITUNG"): Nur die Hotelleitung darf Preise pflegen.
@Route(value = "verwaltung/preise", layout = MitarbeiterLayout.class)
@PageTitle("Preise | Hotel Sparrenhof")
@RolesAllowed("HOTELLEITUNG")
public class PreisverwaltungView extends VerticalLayout {

    private static final DateTimeFormatter DATUMSFORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    // Geldformat für Deutschland, z. B. "120,00 €".
    private static final NumberFormat GELDFORMAT = NumberFormat.getCurrencyInstance(Locale.GERMANY);

    private final PreisService preisService;

    // Grid = Tabelle, jede Zeile ist ein Preis.
    private final Grid<Preis> tabelle = new Grid<>();

    // Nur klickbar, wenn eine Zeile ausgewählt ist.
    private final Button neuerPreis = new Button("Neuen Preis festlegen");

    // null heißt: Es ist keiner ausgewählt.
    private Preis ausgewaehlterPreis;

    // Baut die Seite auf (UC03, Schritt 1). Spring übergibt den PreisService automatisch.
    public PreisverwaltungView(PreisService preisService) {
        this.preisService = preisService;

        // Schritt 1: Button öffnet das Fenster für den gewählten Eintrag (UC03, Schritt 3).
        // Nach dem Speichern lädt tabelleAktualisieren() die Liste neu.
        neuerPreis.addClickListener(klick ->
                new PreisAnlegenDialog(preisService, ausgewaehlterPreis, this::tabelleAktualisieren).open());
        neuerPreis.addThemeVariants(ButtonVariant.PRIMARY);
        neuerPreis.setEnabled(false);

        // Schritt 2: Tabelle aufbauen und füllen (UC03, Schritt 2).
        erstelleTabelle();
        tabelleAktualisieren();

        // Schritt 3: Kurzer Hinweis in grauer Schrift (Klasse "nebentext" aus styles.css).
        Paragraph hinweis = new Paragraph("Nachtpreise je Zimmerklasse und Belegungsart. "
                + "Eine Zeile anklicken und dann \"Neuen Preis festlegen\" wählen. "
                + "Bestehende Buchungen behalten ihren Preis.");
        hinweis.addClassName("nebentext");
        hinweis.getStyle().set("margin-top", "0");

        add(new H2("Preise"), hinweis, neuerPreis, tabelle);
    }

    // Legt die Spalten der Preisliste fest und reagiert auf die Auswahl einer Zeile (UC03, Schritte 2 und 3).
    private void erstelleTabelle() {
        // addComponentColumn zeigt in jeder Zelle ein Bauteil statt Text, hier den Auswahlkreis.
        tabelle.addComponentColumn(preis -> erstelleAuswahlKreis(preis))
                .setAutoWidth(true)
                .setFlexGrow(0);

        // Alle Spalten gleich breit (setFlexGrow(1)) und mittig ausgerichtet.
        tabelle.addComponentColumn(preis -> klassenKennzeichen(preis)).setHeader("Klasse")
                .setFlexGrow(1).setTextAlign(ColumnTextAlign.CENTER);
        tabelle.addComponentColumn(preis -> belegungsKennzeichen(preis)).setHeader("Belegungsart")
                .setFlexGrow(1).setTextAlign(ColumnTextAlign.CENTER);
        tabelle.addColumn(preis -> GELDFORMAT.format(preis.getNachtpreis())).setHeader("Nachtpreis")
                .setFlexGrow(1).setTextAlign(ColumnTextAlign.CENTER);
        tabelle.addColumn(preis -> preis.getGueltigAb().format(DATUMSFORMAT)).setHeader("Gültig ab")
                .setFlexGrow(1).setTextAlign(ColumnTextAlign.CENTER);
        tabelle.addColumn(preis -> gueltigBisText(preis)).setHeader("Gültig bis")
                .setFlexGrow(1).setTextAlign(ColumnTextAlign.CENTER);
        tabelle.addComponentColumn(preis -> folgePreisText(preis)).setHeader("Folgepreis")
                .setFlexGrow(1).setTextAlign(ColumnTextAlign.CENTER);

        // Alle Zeilen ohne eigenen Scrollbalken, volle Breite, jede zweite Zeile leicht hinterlegt.
        tabelle.setAllRowsVisible(true);
        tabelle.setWidthFull();
        tabelle.addThemeVariants(GridVariant.ROW_STRIPES);

        // asSingleSelect: Es ist immer nur ein Preis gleichzeitig ausgewählt (UC03, Schritt 3).
        tabelle.asSingleSelect().addValueChangeListener(auswahl -> preisAuswaehlen(auswahl.getValue()));
    }

    // Gibt den Kreis vorne in der Zeile zurück: mit Punkt, wenn der Preis ausgewählt ist, sonst leer.
    private Icon erstelleAuswahlKreis(Preis preis) {
        // VaadinIcon: fertige, kostenlose Symbole von Vaadin.
        if (preis == ausgewaehlterPreis) {
            return VaadinIcon.DOT_CIRCLE.create();
        } else {
            return VaadinIcon.CIRCLE_THIN.create();
        }
    }

    // Farbiges Kennzeichen für die Zimmerklasse: Economy grau, Standard blau, Premium gelb.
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

    // Farbiges Kennzeichen für die Belegungsart: Einzel grün, Doppel lila, Familie orange.
    // Andere Farben als bei der Klasse, damit man nichts verwechselt.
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

    // Text für die Spalte "Folgepreis", z. B. "130,00 € ab 01.01.2027", in grauer Schrift.
    // Leer, wenn der Preis unbegrenzt gilt.
    private Span folgePreisText(Preis preis) {
        Preis folgePreis = preisService.folgePreis(preis);
        Span text;
        if (folgePreis == null) {
            text = new Span("");
        } else {
            text = new Span(GELDFORMAT.format(folgePreis.getNachtpreis()) + " ab "
                    + folgePreis.getGueltigAb().format(DATUMSFORMAT));
        }
        text.addClassName("nebentext");
        return text;
    }

    // Baut ein farbiges Kennzeichen mit fester Breite, damit alle bündig untereinander stehen.
    // Badge: fertiger Vaadin-Baustein für kurze Anzeigen. Die Farbe kommt über eine Aura-Farbklasse.
    private Badge kennzeichen(String text, String farbKlasse) {
        Badge badge = new Badge(text);
        badge.addClassName(farbKlasse);
        badge.setMinWidth("8.5em");
        return badge;
    }

    // Text für die Spalte "Gültig bis": das Enddatum oder "unbegrenzt" (UC03, E1).
    private String gueltigBisText(Preis preis) {
        if (preis.getGueltigBis() == null) {
            return "unbegrenzt";
        } else {
            return preis.getGueltigBis().format(DATUMSFORMAT);
        }
    }

    // Merkt sich den gewählten Preis (oder null) und schaltet den Button passend an oder aus.
    private void preisAuswaehlen(Preis preis) {
        ausgewaehlterPreis = preis;
        neuerPreis.setEnabled(preis != null);

        // Tabelle neu zeichnen, damit die Auswahlkreise stimmen.
        tabelle.getDataProvider().refreshAll();
    }

    // Lädt alle Preise neu (beim Öffnen und nach jedem neuen Preis). Danach ist nichts ausgewählt.
    private void tabelleAktualisieren() {
        tabelle.setItems(preisService.allePreise());
        tabelle.deselectAll();
        preisAuswaehlen(null);
    }
}
