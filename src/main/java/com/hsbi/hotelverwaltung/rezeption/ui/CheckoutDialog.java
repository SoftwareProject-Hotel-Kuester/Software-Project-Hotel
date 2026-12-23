// Ben
package com.hsbi.hotelverwaltung.rezeption.ui;

import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.Gast;
import com.hsbi.hotelverwaltung.gast.ui.Anzeigebausteine;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.function.Consumer;
import java.util.function.Supplier;

// Popup mit der Aufenthaltsübersicht vor dem Check-out. Gehört zu UC23, Schritt 4 bis 6.
// Zeigt Gast, Zimmer, Zeitraum, Nächte und Gesamtpreis.
//   - Abreise heute oder überfällig → Knopf "Auschecken"
//   - Abreise erst später (E1)      → Frage "Aufenthalt auf heute verkürzen?"
//                                     → nach dem Verkürzen: geänderte Übersicht mit neuem Preis → "Auschecken"
// Gespeichert wird erst beim Klick auf "Auschecken". "Abbrechen" ändert nichts.
// Wie die anderen Dialoge entscheidet er nichts selbst: Was beim Klick passiert, gibt die View mit.
class CheckoutDialog extends Dialog {

    private final Buchung buchung;
    private final LocalDate heute;
    private final Consumer<Boolean> beiAuschecken;

    // Kasten mit der Aufenthaltsübersicht. Wird bei E1 nach dem Verkürzen neu gefüllt.
    private final Div uebersicht = new Div();
    // Hinweistext unter der Übersicht (z. B. "überfällig" oder die Frage zum Verkürzen).
    private final Paragraph hinweis = new Paragraph();

    // Bekommt:
    //   buchung           – die Buchung des Gastes
    //   heute             – das heutige Datum
    //   reistFrueherAb    – gebuchte Abreise liegt in der Zukunft (E1)
    //   ueberfaellig      – gebuchte Abreise ist schon vorbei
    //   verkuerzterPreis  – berechnet den neuen Preis bei Abreise heute (E1, ändert nichts)
    //   beiAuschecken     – Check-out durchführen; true = Aufenthalt dabei verkürzen (E1)
    CheckoutDialog(Buchung buchung, LocalDate heute, boolean reistFrueherAb, boolean ueberfaellig,
                   Supplier<BigDecimal> verkuerzterPreis, Consumer<Boolean> beiAuschecken) {
        this.buchung = buchung;
        this.heute = heute;
        this.beiAuschecken = beiAuschecken;

        Gast gast = buchung.getGast();
        setHeaderTitle("Check-out · " + gast.getVollerName());
        setWidth("min(34rem, 95vw)");

        // Zwei Spalten "Bezeichnung – Wert" mit der Klasse "datenliste" aus styles.css (DESIGN.md).
        uebersicht.addClassName("datenliste");

        // Schritt 4: Aufenthaltsübersicht wie gebucht.
        zeigeUebersicht(buchung.getAbreise(), buchung.anzahlNaechte(), new Span(Anzeigebausteine.preis(buchung.getGesamtpreis())));
        add(uebersicht, hinweis);

        if (reistFrueherAb) {
            // E1, Schritt 4: Das System fragt, ob der Aufenthalt verkürzt werden soll.
            hinweis.setText("Gebucht ist der Aufenthalt bis " + Anzeigebausteine.datum(buchung.getAbreise())
                    + ". Reist der Gast heute ab, wird der Aufenthalt auf heute verkürzt und der Preis neu berechnet.");
            zeigeKnoepfe(new Button("Aufenthalt auf heute verkürzen", event -> verkuerzen(verkuerzterPreis)));
        } else {
            if (ueberfaellig) {
                hinweis.setText("Die gebuchte Abreise war am " + Anzeigebausteine.datum(buchung.getAbreise())
                        + ". Der Preis bleibt wie gebucht.");
                hinweis.addClassName("warntext");
            } else {
                hinweis.setText("Bitte den Aufenthalt mit dem Gast durchgehen. Das Zimmer wird danach auf „zu reinigen“ gesetzt.");
            }
            zeigeKnoepfe(auscheckenKnopf(false));
        }
    }

    // E1, Schritte 5 und 6: Der Mitarbeiter bestätigt die Verkürzung → geänderte Übersicht zeigen.
    // Gespeichert wird noch nichts, erst beim Klick auf "Auschecken".
    private void verkuerzen(Supplier<BigDecimal> verkuerzterPreis) {
        BigDecimal neuerPreis;
        try {
            neuerPreis = verkuerzterPreis.get();
        } catch (IllegalArgumentException fehler) {
            // Z. B. kein Preis hinterlegt (UC05, E2).
            hinweis.setText(fehler.getMessage());
            hinweis.removeClassName("warntext");
            hinweis.addClassName("fehlertext");
            return;
        }

        // Neuer Preis, der alte klein und grau dahinter (Klasse "nebentext" aus styles.css).
        Span alt = new Span(" (vorher " + Anzeigebausteine.preis(buchung.getGesamtpreis()) + ")");
        alt.addClassName("nebentext");
        Span preisAnzeige = new Span(new Span(Anzeigebausteine.preis(neuerPreis)), alt);

        long naechte = ChronoUnit.DAYS.between(buchung.getAnreise(), heute);
        zeigeUebersicht(heute, naechte, preisAnzeige);

        String text = "Aufenthalt auf heute verkürzt. Der Preis wurde neu berechnet.";
        if (naechte == 0) {
            text += " Abreise am Anreisetag: Eine Nacht wird berechnet.";
        }
        hinweis.setText(text);
        hinweis.removeClassName("fehlertext");

        zeigeKnoepfe(auscheckenKnopf(true));
    }

    // Füllt den Übersichtskasten (Schritt 4 bzw. E1 Schritt 6).
    private void zeigeUebersicht(LocalDate abreise, long naechte, Component preis) {
        uebersicht.removeAll();
        Anzeigebausteine.datenzeile(uebersicht, "Gastnummer", new Span(String.valueOf(buchung.getGast().getGastNr())));
        Anzeigebausteine.datenzeile(uebersicht, "Buchung", new Span("Nr. " + buchung.getBuchungsNr()));
        Anzeigebausteine.datenzeile(uebersicht, "Zimmer", new Span(buchung.getZimmer().getKurzbeschreibung()));
        Anzeigebausteine.datenzeile(uebersicht, "Zeitraum", new Span(Anzeigebausteine.datum(buchung.getAnreise())
                + " bis " + Anzeigebausteine.datum(abreise)));
        Anzeigebausteine.datenzeile(uebersicht, "Nächte", new Span(String.valueOf(naechte)));
        Anzeigebausteine.datenzeile(uebersicht, "Gesamtpreis", preis);
    }

    // Knöpfe unten: "Abbrechen" ändert nichts, "Auschecken" schließt den Dialog und gibt der View Bescheid (Schritt 6).
    private void zeigeKnoepfe(Button weiter) {
        weiter.addThemeVariants(ButtonVariant.PRIMARY);
        getFooter().removeAll();
        getFooter().add(Anzeigebausteine.knopf("Abbrechen", ButtonVariant.TERTIARY, () -> close()), weiter);
    }

    private Button auscheckenKnopf(boolean verkuerzen) {
        return Anzeigebausteine.dialogKnopf(this, "Auschecken", ButtonVariant.PRIMARY, () -> beiAuschecken.accept(verkuerzen));
    }
}
