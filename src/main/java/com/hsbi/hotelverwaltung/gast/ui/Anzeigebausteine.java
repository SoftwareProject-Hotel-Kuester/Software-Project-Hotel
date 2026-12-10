package com.hsbi.hotelverwaltung.gast.ui;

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

// Gemeinsame Anzeige-Bausteine für alle Seiten aus Thema 4 "Gäste & Rezeption":
// Check-in (UC22), Check-out (UC23), Gästeprofil bearbeiten (UC12) und Aufenthaltshistorie (UC13).
// So sehen Karten, Kennzahlen, Status-Badges und Datumsangaben überall gleich aus.
// Farben und Rahmen kommen aus dem Design "Schlosspark" (DESIGN.md), nicht aus dem Java-Code.
public final class Anzeigebausteine {

    // Status-Farben: fertige Farb-Klassen des Themes Aura, wie bei Simons Preisverwaltung.
    public static final String GRUEN = "aura-accent-green";
    public static final String ORANGE = "aura-accent-orange";
    public static final String ROT = "aura-accent-red";
    public static final String BLAU = "aura-accent-blue";
    public static final String NEUTRAL = "aura-accent-neutral";

    // "Do, 10.12." für die Karten und "Donnerstag, 10. Dezember 2026" für oben auf der Seite.
    public static final DateTimeFormatter KURZES_DATUM = DateTimeFormatter.ofPattern("EE, dd.MM.", Locale.GERMAN);
    public static final DateTimeFormatter LANGES_DATUM = DateTimeFormatter.ofPattern("EEEE, d. MMMM yyyy", Locale.GERMAN);

    // Nur statische Hilfsmethoden, deshalb kein Objekt nötig.
    private Anzeigebausteine() {
    }

    // Kennzahl als Karte, z. B. "Anreisen heute" mit großer Zahl darunter.
    // Die Zahl ist eine H1: Schrift und Größe kommen aus dem Design, nicht aus dem Java-Code.
    // Bekommt: die Bezeichnung und die Zahl. Gibt zurück: die Karte.
    public static Card kennzahl(String bezeichnung, long wert) {
        Span titel = new Span(bezeichnung);
        titel.addClassName("nebentext");
        H1 zahl = new H1(String.valueOf(wert));
        zahl.getStyle().set("margin", "0");
        Card karte = new Card();
        // "aura-surface-solid": fertige Aura-Klasse für einen hellen, deckenden Kasten (siehe DESIGN.md).
        karte.addClassName("aura-surface-solid");
        karte.add(titel, zahl);
        return karte;
    }

    // Mehrere Kennzahl-Karten nebeneinander, alle gleich breit.
    public static HorizontalLayout kennzahlenzeile(Card... karten) {
        HorizontalLayout zeile = new HorizontalLayout(karten);
        zeile.setWidthFull();
        for (Card karte : karten) {
            zeile.setFlexGrow(1, karte);
        }
        return zeile;
    }

    // Einheitliche Statusanzeige: überall gleich breit, Farbe über die Farb-Klasse.
    // Bekommt: den Text und eine der Farben oben. Gibt zurück: das Badge.
    public static Badge status(String text, String farbe) {
        Badge badge = new Badge(text);
        badge.addClassName(farbe);
        badge.setMinWidth("9em");
        return badge;
    }

    // Eine Karte für die Listen: links Titel (Name) und graue Detailzeile, rechts beliebige Spalten
    // (z. B. Datumsblock, Zimmer, Status, Knopf). Null-Spalten werden übersprungen.
    // Weiße Karte mit dezent abgerundeten Ecken: Card + Aura-Klasse "aura-surface-solid".
    // Bekommt: Titel, Detailzeile und die Spalten. Gibt zurück: die fertige Karte.
    public static Card karte(String titel, String details, Component... spalten) {
        H4 name = new H4(titel);
        name.getStyle().set("margin", "0");
        Span detailzeile = new Span(details);
        detailzeile.addClassName("nebentext");
        VerticalLayout links = new VerticalLayout(name, detailzeile);
        links.setPadding(false);
        links.setSpacing(false);

        HorizontalLayout zeile = new HorizontalLayout(links);
        for (Component spalte : spalten) {
            if (spalte != null) {
                zeile.add(spalte);
            }
        }
        zeile.setWidthFull();
        zeile.setAlignItems(FlexComponent.Alignment.CENTER);
        zeile.setFlexGrow(1, links);

        Card karte = new Card();
        karte.addClassName("aura-surface-solid");
        karte.add(zeile);
        karte.setWidthFull();
        return karte;
    }

    // Kleine Spalte aus zwei Zeilen: oben normal, unten grau. Z. B. "Zimmer 502" / "Standard, Doppel".
    // Bekommt: beide Texte und die Breite. Gibt zurück: die Spalte.
    public static VerticalLayout zweizeilig(String oben, String unten, String breite) {
        Span zeile1 = new Span(oben);
        Span zeile2 = new Span(unten);
        zeile2.addClassName("nebentext");
        VerticalLayout spalte = new VerticalLayout(zeile1, zeile2);
        spalte.setPadding(false);
        spalte.setSpacing(false);
        spalte.setWidth(breite);
        return spalte;
    }

    // Gut lesbarer Datumsblock für eine Karte, z. B.
    //   ANREISE          (kleine goldene Überschrift, Klasse "eyebrow")
    //   Do, 10.12.       (als H4, also groß und deutlich)
    //   heute            (grau: heute, gestern, morgen, vor 3 Tagen, in 2 Tagen)
    // Bekommt: die Überschrift (z. B. "Anreise"), das Datum und heute.
    // Gibt zurück: den fertigen Block.
    public static VerticalLayout datumsBlock(String bezeichnung, LocalDate datum, LocalDate heute) {
        return datumsBlock(bezeichnung, datum, heute, null);
    }

    // Wie oben, mit einem Zusatz in der grauen Zeile, z. B. "heute · 10:24 Uhr".
    public static VerticalLayout datumsBlock(String bezeichnung, LocalDate datum, LocalDate heute, String zusatz) {
        Span titel = new Span(bezeichnung);
        titel.addClassName("eyebrow");
        H4 tag = new H4(datum.format(KURZES_DATUM));
        tag.getStyle().set("margin", "0");
        String grau = abstandZuHeute(datum, heute) + (zusatz == null ? "" : " · " + zusatz);
        Span abstand = new Span(grau);
        abstand.addClassName("nebentext");

        VerticalLayout block = new VerticalLayout(titel, tag, abstand);
        block.setPadding(false);
        block.setSpacing(false);
        block.setWidth("10em");
        return block;
    }

    // "heute", "gestern", "morgen", "vor 3 Tagen" oder "in 2 Tagen".
    public static String abstandZuHeute(LocalDate datum, LocalDate heute) {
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

    // Block "HEUTE" + Datum für oben auf der Seite, z. B. "Donnerstag, 10. Dezember 2026".
    // Das Datum ist eine H3, also deutlich größer als normaler Text.
    public static VerticalLayout heuteBlock(LocalDate heute) {
        Span titel = new Span("Heute");
        titel.addClassName("eyebrow");
        H3 datum = new H3(heute.format(LANGES_DATUM));
        datum.getStyle().set("margin", "0");
        VerticalLayout block = new VerticalLayout(titel, datum);
        block.setPadding(false);
        block.setSpacing(false);
        return block;
    }

    // Kopf einer Seite: kleine goldene Überschrift (z. B. "Gäste"), Titel und grauer Hinweis.
    public static VerticalLayout seitenkopf(String bereich, Component titel, String hinweis) {
        Span oben = new Span(bereich);
        oben.addClassName("eyebrow");
        Span unten = new Span(hinweis);
        unten.addClassName("nebentext");
        VerticalLayout kopf = new VerticalLayout(oben, titel, unten);
        kopf.setPadding(false);
        kopf.setSpacing(false);
        return kopf;
    }

    // Kleine goldene Abschnittsüberschrift, z. B. "Zuletzt geändert".
    public static Span abschnittstitel(String text) {
        Span titel = new Span(text);
        titel.addClassName("eyebrow");
        return titel;
    }

    // "1 Nacht" oder "3 Nächte".
    public static String naechte(long anzahl) {
        return anzahl == 1 ? "1 Nacht" : anzahl + " Nächte";
    }
}
