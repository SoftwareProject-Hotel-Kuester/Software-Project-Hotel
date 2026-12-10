package com.hsbi.hotelverwaltung.rezeption.ui;

import com.hsbi.hotelverwaltung.domain.Buchung;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.badge.Badge;
import com.vaadin.flow.component.card.Card;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

// Gemeinsame Bausteine für die Seiten Check-in (UC22) und Check-out (UC23),
// damit beide gleich aussehen: Kennzahl-Karten, Gästekarten, Status-Badges und die Suche.
// Farben und Rahmen kommen aus dem Design "Schlosspark" (DESIGN.md), nicht aus dem Java-Code.
final class RezeptionBausteine {

    // Status-Farben: fertige Farb-Klassen des Themes Aura, wie bei Simons Preisverwaltung.
    static final String GRUEN = "aura-accent-green";
    static final String ORANGE = "aura-accent-orange";
    static final String ROT = "aura-accent-red";
    static final String BLAU = "aura-accent-blue";
    static final String NEUTRAL = "aura-accent-neutral";

    // "Do, 10.12." für die Gästekarten und "Donnerstag, 10. Dezember 2026" für oben.
    static final DateTimeFormatter KURZES_DATUM = DateTimeFormatter.ofPattern("EE, dd.MM.", Locale.GERMAN);
    static final DateTimeFormatter LANGES_DATUM = DateTimeFormatter.ofPattern("EEEE, d. MMMM yyyy", Locale.GERMAN);

    // Nur statische Hilfsmethoden, deshalb kein Objekt nötig.
    private RezeptionBausteine() {
    }

    // Kennzahl oberhalb der Liste, z. B. "Anreisen heute: 3".
    // Card: fertiger Vaadin-Baustein für Kästen mit abgerundeten Ecken.
    // Bekommt: die Bezeichnung und die Zahl. Gibt zurück: die Karte.
    static Card kennzahl(String bezeichnung, int wert) {
        Span titel = new Span(bezeichnung);
        titel.addClassName("nebentext");
        // Die Zahl als größte Überschrift (H1): Schrift und Größe kommen aus dem Design,
        // so ist sie groß und auf einen Blick lesbar, ohne Schriftgröße im Java-Code.
        H1 zahl = new H1(String.valueOf(wert));
        zahl.getStyle().set("margin", "0");
        Card karte = new Card();
        // "aura-surface-solid": fertige Aura-Klasse für einen hellen, deckenden Kasten (siehe DESIGN.md).
        karte.addClassName("aura-surface-solid");
        karte.add(titel, zahl);
        return karte;
    }

    // Einheitliche Statusanzeige: überall gleich breit, Farbe über die Farb-Klasse.
    // Bekommt: den Text und eine der Farben oben. Gibt zurück: das Badge.
    static Badge status(String text, String farbe) {
        Badge badge = new Badge(text);
        badge.addClassName(farbe);
        badge.setMinWidth("9em");
        return badge;
    }

    // Eine Gästekarte: links Name und Details, daneben das wichtige Datum, dann Zimmer, Status und Knopf.
    // Bekommt: die Buchung, die Detailzeile, den Datumsblock (siehe datumsBlock), den Status
    // und den Knopf (darf null sein, z. B. in der Vorschau).
    // Gibt zurück: die fertige Karte.
    static Card gastKarte(Buchung buchung, String details, Component datum, Component status, Component knopf) {
        H4 name = new H4(buchung.getGast().getVollerName());
        name.getStyle().set("margin", "0");
        Span detailzeile = new Span(details);
        detailzeile.addClassName("nebentext");
        VerticalLayout links = new VerticalLayout(name, detailzeile);
        links.setPadding(false);
        links.setSpacing(false);

        // Zimmer: Nummer oben, Kategorie klein darunter.
        Span zimmerNr = new Span("Zimmer " + buchung.getZimmer().getZimmerNr());
        Span kategorie = new Span(buchung.getZimmer().getZimmerklasse().getBezeichnung() + ", "
                + buchung.getZimmer().getBelegungsart().getBezeichnung());
        kategorie.addClassName("nebentext");
        VerticalLayout zimmer = new VerticalLayout(zimmerNr, kategorie);
        zimmer.setPadding(false);
        zimmer.setSpacing(false);
        zimmer.setWidth("13em");

        HorizontalLayout zeile = new HorizontalLayout(links, datum, zimmer, status);
        if (knopf != null) {
            zeile.add(knopf);
        }
        zeile.setWidthFull();
        zeile.setAlignItems(FlexComponent.Alignment.CENTER);
        zeile.setFlexGrow(1, links);

        // Weiße Karte mit dezent abgerundeten Ecken: Card + Aura-Klasse "aura-surface-solid".
        Card karte = new Card();
        karte.addClassName("aura-surface-solid");
        karte.add(zeile);
        karte.setWidthFull();
        return karte;
    }

    // Gut lesbarer Datumsblock für die Gästekarte, z. B.
    //   ANREISE          (kleine goldene Überschrift, Klasse "eyebrow")
    //   Do, 10.12.       (als H4, also groß und deutlich)
    //   heute            (grau: heute, gestern, morgen, vor 3 Tagen, in 2 Tagen)
    // Bekommt: die Überschrift (z. B. "Anreise"), das Datum und heute.
    // Gibt zurück: den fertigen Block.
    static VerticalLayout datumsBlock(String bezeichnung, LocalDate datum, LocalDate heute) {
        Span titel = new Span(bezeichnung);
        titel.addClassName("eyebrow");
        H4 tag = new H4(datum.format(KURZES_DATUM));
        tag.getStyle().set("margin", "0");
        Span abstand = new Span(abstandZuHeute(datum, heute));
        abstand.addClassName("nebentext");

        VerticalLayout block = new VerticalLayout(titel, tag, abstand);
        block.setPadding(false);
        block.setSpacing(false);
        block.setWidth("9em");
        return block;
    }

    // "heute", "gestern", "morgen", "vor 3 Tagen" oder "in 2 Tagen".
    static String abstandZuHeute(LocalDate datum, LocalDate heute) {
        long tage = ChronoUnit.DAYS.between(heute, datum);
        if (tage == 0) {
            return "heute";
        }
        if (tage == -1) {
            return "gestern";
        }
        if (tage == 1) {
            return "morgen";
        }
        return tage < 0 ? "vor " + (-tage) + " Tagen" : "in " + tage + " Tagen";
    }

    // Überschrift-Block "HEUTE" + Datum für oben auf der Seite, z. B. "Donnerstag, 10. Dezember 2026".
    // Das Datum ist eine H3, also deutlich größer als normaler Text.
    static VerticalLayout heuteBlock(LocalDate heute) {
        Span titel = new Span("Heute");
        titel.addClassName("eyebrow");
        H3 datum = new H3(heute.format(LANGES_DATUM));
        datum.getStyle().set("margin", "0");
        VerticalLayout block = new VerticalLayout(titel, datum);
        block.setPadding(false);
        block.setSpacing(false);
        return block;
    }

    // Suche nach Gast, Zimmer und Buchungsnummer.
    // Leerer Suchbegriff → alles passt. Sonst muss der Begriff im Namen, in der
    // Zimmernummer oder in der Buchungsnummer vorkommen (Groß-/Kleinschreibung egal).
    // Bekommt: die Buchung und den Suchbegriff. Gibt zurück: true, wenn sie angezeigt werden soll.
    static boolean passtZurSuche(Buchung buchung, String suchbegriff) {
        String begriff = suchbegriff == null ? "" : suchbegriff.trim().toLowerCase();
        if (begriff.isEmpty()) {
            return true;
        }
        return buchung.getGast().getVollerName().toLowerCase().contains(begriff)
                || String.valueOf(buchung.getZimmer().getZimmerNr()).contains(begriff)
                || String.valueOf(buchung.getBuchungsNr()).contains(begriff);
    }

    // "1 Nacht" oder "3 Nächte".
    static String naechte(long anzahl) {
        return anzahl == 1 ? "1 Nacht" : anzahl + " Nächte";
    }
}
