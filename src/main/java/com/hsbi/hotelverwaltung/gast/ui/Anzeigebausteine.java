// Ben
package com.hsbi.hotelverwaltung.gast.ui;

import com.hsbi.hotelverwaltung.domain.Gast;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.badge.Badge;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.card.Card;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

// Gemeinsame Anzeige-Bausteine für alle Seiten aus Thema 4 "Gäste & Rezeption":
// Gast anlegen (UC11), bearbeiten (UC12), Aufenthaltshistorie (UC13), Check-in (UC22) und Check-out (UC23).
// So sehen Karten, Kennzahlen, Status-Badges, Meldungen, Datum und Preis überall gleich aus.
// Farben und Rahmen kommen aus dem Design "Schlosspark" (DESIGN.md), nicht aus dem Java-Code.
//
// Die Methoden sind static: Man ruft sie direkt auf, z. B. Anzeigebausteine.preis(...),
// ohne vorher ein Objekt zu erzeugen.
public final class Anzeigebausteine {

    // Status-Farben: fertige Farb-Klassen des Themes Aura, wie bei Simons Preisverwaltung.
    public static final String GRUEN = "aura-accent-green";
    public static final String ORANGE = "aura-accent-orange";
    public static final String ROT = "aura-accent-red";
    public static final String BLAU = "aura-accent-blue";
    public static final String NEUTRAL = "aura-accent-neutral";

    // "Do, 10.12." für die Karten, "Donnerstag, 10. Dezember 2026" für oben auf der Seite
    // und "10.12.2026" für Dialoge und Meldungen.
    public static final DateTimeFormatter KURZES_DATUM = DateTimeFormatter.ofPattern("EE, dd.MM.", Locale.GERMAN);
    public static final DateTimeFormatter LANGES_DATUM = DateTimeFormatter.ofPattern("EEEE, d. MMMM yyyy", Locale.GERMAN);
    private static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    // Nur statische Hilfsmethoden, deshalb kein Objekt nötig.
    private Anzeigebausteine() {
    }

    // ---------- Texte: Datum, Preis, Anzahl ----------

    // Bekommt: ein Datum. Gibt zurück: z. B. "04.03.1992", oder "–", wenn kein Datum da ist.
    public static String datum(LocalDate datum) {
        return datum == null ? "–" : datum.format(DATUM);
    }

    // Bekommt: einen Betrag. Gibt zurück: z. B. "360,00 €", oder "–", wenn kein Betrag da ist.
    public static String preis(BigDecimal betrag) {
        return betrag == null ? "–" : NumberFormat.getCurrencyInstance(Locale.GERMANY).format(betrag);
    }

    // "1 Nacht" oder "3 Nächte".
    public static String naechte(long anzahl) {
        return anzahl == 1 ? "1 Nacht" : anzahl + " Nächte";
    }

    // Leere oder fehlende Angaben als "–" anzeigen.
    public static String textOderStrich(String text) {
        return text == null || text.isBlank() ? "–" : text;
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

    // ---------- Kleine Bausteine ----------

    // Spalte ohne Rand und ohne Abstand: Die Teile stehen direkt untereinander.
    public static VerticalLayout eng(Component... teile) {
        VerticalLayout spalte = new VerticalLayout(teile);
        spalte.setPadding(false);
        spalte.setSpacing(false);
        return spalte;
    }

    // Grauer Text (Klasse "nebentext" aus styles.css), z. B. für Hinweise und leere Listen.
    public static Paragraph nebentext(String text) {
        Paragraph absatz = new Paragraph(text);
        absatz.addClassName("nebentext");
        return absatz;
    }

    // Kleine goldene Überschrift (Klasse "eyebrow"), z. B. "Zuletzt geändert" oder "Anreise".
    public static Span abschnittstitel(String text) {
        Span titel = new Span(text);
        titel.addClassName("eyebrow");
        return titel;
    }

    // Weiße Karte mit dezent abgerundeten Ecken: Card + fertige Aura-Klasse "aura-surface-solid" (DESIGN.md).
    public static Card helleKarte(Component... inhalt) {
        Card karte = new Card();
        karte.addClassName("aura-surface-solid");
        karte.add(inhalt);
        return karte;
    }

    // Einheitliche Statusanzeige: überall gleich breit, Farbe über die Farb-Klasse.
    // Bekommt: den Text und eine der Farben oben. Gibt zurück: das Badge.
    public static Badge status(String text, String farbe) {
        Badge badge = new Badge(text);
        badge.addClassName(farbe);
        badge.setMinWidth("9em");
        return badge;
    }

    // Knopf mit Art (PRIMARY = Hauptaktion, TERTIARY = dezent) und was beim Klick passiert.
    public static Button knopf(String text, ButtonVariant art, Runnable beiKlick) {
        Button knopf = new Button(text, event -> beiKlick.run());
        knopf.addThemeVariants(art);
        return knopf;
    }

    // Knopf für Dialoge: schließt zuerst den Dialog und führt dann die Aktion aus (z. B. "einchecken").
    public static Button dialogKnopf(Dialog dialog, String text, ButtonVariant art, Runnable danach) {
        return knopf(text, art, () -> {
            dialog.close();
            danach.run();
        });
    }

    // Knopf mit Pfeil rechts, z. B. "Check-in →" oder "Bearbeiten →".
    public static Button pfeilKnopf(String text, Runnable beiKlick) {
        Button knopf = new Button(text, VaadinIcon.ARROW_RIGHT.create(), event -> beiKlick.run());
        knopf.setIconAfterText(true);
        return knopf;
    }

    // Grüne Meldung unten links bzw. rote Meldung in der Mitte, beide 6 Sekunden lang.
    public static void meldeErfolg(String text) {
        Notification.show(text, 6000, Notification.Position.BOTTOM_START).addThemeVariants(NotificationVariant.SUCCESS);
    }

    public static void meldeFehler(String text) {
        Notification.show(text, 6000, Notification.Position.MIDDLE).addThemeVariants(NotificationVariant.ERROR);
    }

    // ---------- Daten in zwei Spalten (Dialoge, Profil) ----------

    // Liste "Bezeichnung – Wert" in zwei Spalten (Klasse "datenliste" aus styles.css).
    // Bekommt: abwechselnd Bezeichnung und Wert, z. B. "Zimmer", "102", "Etage", "1".
    public static Div datenliste(String... bezeichnungUndWert) {
        Div liste = new Div();
        liste.addClassName("datenliste");
        for (int i = 0; i + 1 < bezeichnungUndWert.length; i += 2) {
            datenzeile(liste, bezeichnungUndWert[i], new Span(bezeichnungUndWert[i + 1]));
        }
        return liste;
    }

    // Eine Zeile in einer Datenliste: Bezeichnung grau links, Wert rechts (Wert darf eine Komponente sein).
    public static void datenzeile(Div liste, String bezeichnung, Component wert) {
        Span titel = new Span(bezeichnung);
        titel.addClassName("nebentext");
        liste.add(titel, wert);
    }

    // ---------- Seitenaufbau ----------

    // Kopf einer Seite: kleine goldene Überschrift (z. B. "Gäste"), Titel und grauer Hinweis.
    public static VerticalLayout seitenkopf(String bereich, Component titel, String hinweis) {
        Span unten = new Span(hinweis);
        unten.addClassName("nebentext");
        return eng(abschnittstitel(bereich), titel, unten);
    }

    // Block "HEUTE" + Datum für oben auf der Seite, z. B. "Donnerstag, 10. Dezember 2026".
    // Das Datum ist eine H3, also deutlich größer als normaler Text.
    public static VerticalLayout heuteBlock(LocalDate heute) {
        H3 datum = new H3(heute.format(LANGES_DATUM));
        datum.getStyle().set("margin", "0");
        return eng(abschnittstitel("Heute"), datum);
    }

    // Kennzahl als Karte, z. B. "Anreisen heute" mit großer Zahl darunter.
    // Die Zahl ist eine H1: Schrift und Größe kommen aus dem Design, nicht aus dem Java-Code.
    public static Card kennzahl(String bezeichnung, long wert) {
        Span titel = new Span(bezeichnung);
        titel.addClassName("nebentext");
        H1 zahl = new H1(String.valueOf(wert));
        zahl.getStyle().set("margin", "0");
        return helleKarte(titel, zahl);
    }

    // Ersetzt die Kennzahlen in einer Zeile. Alle Karten werden gleich breit.
    public static void zeigeKennzahlen(HorizontalLayout zeile, Card... karten) {
        zeile.removeAll();
        zeile.add(karten);
        zeile.setWidthFull();
        for (Card karte : karten) {
            zeile.setFlexGrow(1, karte);
        }
    }

    // Eine Karte für die Listen: links Titel (Name) und graue Detailzeile, rechts beliebige Spalten
    // (z. B. Datumsblock, Zimmer, Status, Knopf). Null-Spalten werden übersprungen.
    // Bekommt: Titel, Detailzeile und die Spalten. Gibt zurück: die fertige Karte.
    public static Card karte(String titel, String details, Component... spalten) {
        H4 name = new H4(titel);
        name.getStyle().set("margin", "0");
        Span detailzeile = new Span(details);
        detailzeile.addClassName("nebentext");
        VerticalLayout links = eng(name, detailzeile);

        HorizontalLayout zeile = new HorizontalLayout(links);
        for (Component spalte : spalten) {
            if (spalte != null) {
                zeile.add(spalte);
            }
        }
        zeile.setWidthFull();
        zeile.setAlignItems(FlexComponent.Alignment.CENTER);
        zeile.setFlexGrow(1, links);

        Card karte = helleKarte(zeile);
        karte.setWidthFull();
        return karte;
    }

    // Kleine Spalte aus zwei Zeilen: oben normal, unten grau. Z. B. "Zimmer 502" / "Standard, Doppel".
    public static VerticalLayout zweizeilig(String oben, String unten, String breite) {
        Span zeile2 = new Span(unten);
        zeile2.addClassName("nebentext");
        VerticalLayout spalte = eng(new Span(oben), zeile2);
        spalte.setWidth(breite);
        return spalte;
    }

    // Gut lesbarer Datumsblock für eine Karte, z. B.
    //   ANREISE          (kleine goldene Überschrift, Klasse "eyebrow")
    //   Do, 10.12.       (als H4, also groß und deutlich)
    //   heute            (grau: heute, gestern, morgen, vor 3 Tagen, in 2 Tagen)
    // Bekommt: die Überschrift, das Datum, heute und einen Zusatz für die graue Zeile
    // (z. B. "10:24 Uhr", oder null). Gibt zurück: den fertigen Block.
    public static VerticalLayout datumsBlock(String bezeichnung, LocalDate datum, LocalDate heute, String zusatz) {
        H4 tag = new H4(datum.format(KURZES_DATUM));
        tag.getStyle().set("margin", "0");
        Span abstand = new Span(abstandZuHeute(datum, heute) + (zusatz == null ? "" : " · " + zusatz));
        abstand.addClassName("nebentext");
        VerticalLayout block = eng(abschnittstitel(bezeichnung), tag, abstand);
        block.setWidth("10em");
        return block;
    }

    // Bestätigungskarte oben auf der Seite nach dem Speichern (UC11 Schritt 4, UC12 Schritt 7).
    // Zwei Wege weiter: weitermachen (Karte schließen) oder in die Aufenthaltshistorie wechseln.
    // Die Seite scrollt zur Karte, damit man sie sicher sieht.
    // Bekommt: die Karte der Seite, den Titel, den Gast und die Beschriftung des Weiter-Knopfs.
    public static void zeigeBestaetigung(Card karte, String titel, Gast gast, String weiterText) {
        H4 ueberschrift = new H4(titel);
        ueberschrift.getStyle().set("margin", "0");
        Span nummer = new Span("Gastnummer " + gast.getGastNr());
        nummer.addClassName("nebentext");
        Button weiter = new Button(weiterText, event -> karte.setVisible(false));
        Button historie = knopf("Zur Aufenthaltshistorie", ButtonVariant.TERTIARY,
                () -> UI.getCurrent().navigate(AufenthaltshistorieView.class));

        karte.removeAll();
        karte.add(ueberschrift, nummer, new HorizontalLayout(weiter, historie));
        karte.setVisible(true);
        karte.scrollIntoView();
    }
}
