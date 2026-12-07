package com.hsbi.hotelverwaltung.rezeption.ui;

import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.Gast;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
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

        uebersicht.getStyle()
                .set("display", "grid")
                .set("grid-template-columns", "max-content 1fr")
                .set("column-gap", "1.5rem")
                .set("row-gap", "0.35rem")
                .set("background-color", "#eef1f5")
                .set("border-radius", "8px")
                .set("padding", "0.75rem 1rem");

        // Schritt 4: Aufenthaltsübersicht wie gebucht.
        zeigeUebersicht(buchung.getAbreise(), buchung.anzahlNaechte(), new Span(preis(buchung.getGesamtpreis())));
        add(uebersicht, hinweis);

        if (reistFrueherAb) {
            // E1, Schritt 4: Das System fragt, ob der Aufenthalt verkürzt werden soll.
            hinweis.setText("Gebucht ist der Aufenthalt bis " + buchung.getAbreise().format(CheckinView.DATUM)
                    + ". Reist der Gast heute ab, wird der Aufenthalt auf heute verkürzt und der Preis neu berechnet.");
            hinweis.getStyle().set("color", "#2f5b8a");
            Button verkuerzen = new Button("Aufenthalt auf heute verkürzen", event -> verkuerzen(verkuerzterPreis));
            verkuerzen.addThemeVariants(ButtonVariant.PRIMARY);
            getFooter().add(abbrechenKnopf(), verkuerzen);
        } else {
            if (ueberfaellig) {
                hinweis.setText("Die gebuchte Abreise war am " + buchung.getAbreise().format(CheckinView.DATUM)
                        + ". Der Preis bleibt wie gebucht.");
                hinweis.getStyle().set("color", "#b3261e");
            } else {
                hinweis.setText("Bitte den Aufenthalt mit dem Gast durchgehen. Das Zimmer wird danach auf „zu reinigen“ gesetzt.");
            }
            getFooter().add(abbrechenKnopf(), auscheckenKnopf(false));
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
            hinweis.getStyle().set("color", "#b3261e");
            return;
        }

        // Neuer Preis, der alte durchgestrichen daneben.
        Span alt = new Span(preis(buchung.getGesamtpreis()));
        alt.getStyle().set("text-decoration", "line-through").set("color", "#5f6b7a").set("margin-right", "0.5rem");
        Span neu = new Span(preis(neuerPreis));
        neu.getStyle().set("font-weight", "600");
        Span preisAnzeige = new Span(alt, neu);

        long naechte = ChronoUnit.DAYS.between(buchung.getAnreise(), heute);
        zeigeUebersicht(heute, naechte, preisAnzeige);

        String text = "Aufenthalt auf heute verkürzt. Der Preis wurde neu berechnet.";
        if (naechte == 0) {
            text += " Abreise am Anreisetag: Eine Nacht wird berechnet.";
        }
        hinweis.setText(text);
        hinweis.getStyle().set("color", "#1b7a3a");

        getFooter().removeAll();
        getFooter().add(abbrechenKnopf(), auscheckenKnopf(true));
    }

    // Füllt den Übersichtskasten (Schritt 4 bzw. E1 Schritt 6).
    private void zeigeUebersicht(LocalDate abreise, long naechte, Component preis) {
        uebersicht.removeAll();
        zeile("Gastnummer", new Span(String.valueOf(buchung.getGast().getGastNr())));
        zeile("Buchung", new Span("Nr. " + buchung.getBuchungsNr()));
        zeile("Zimmer", new Span(buchung.getZimmer().getKurzbeschreibung()));
        zeile("Zeitraum", new Span(buchung.getAnreise().format(CheckinView.DATUM) + " bis " + abreise.format(CheckinView.DATUM)));
        zeile("Nächte", new Span(String.valueOf(naechte)));
        zeile("Gesamtpreis", preis);
    }

    // "Auschecken": schließt den Dialog und gibt der View Bescheid (Schritt 6).
    private Button auscheckenKnopf(boolean verkuerzen) {
        Button auschecken = new Button("Auschecken", event -> {
            close();
            beiAuschecken.accept(verkuerzen);
        });
        auschecken.addThemeVariants(ButtonVariant.PRIMARY);
        return auschecken;
    }

    private Button abbrechenKnopf() {
        Button abbrechen = new Button("Abbrechen", event -> close());
        abbrechen.addThemeVariants(ButtonVariant.TERTIARY);
        return abbrechen;
    }

    // Eine Zeile "Bezeichnung (grau) – Wert" im Übersichtskasten.
    private void zeile(String bezeichnung, Component wert) {
        Span titel = new Span(bezeichnung);
        titel.getStyle().set("color", "#5f6b7a");
        uebersicht.add(titel, wert);
    }

    // Betrag als Text, z. B. "360,00 €". Wird auch von der CheckoutView benutzt.
    static String preis(BigDecimal betrag) {
        if (betrag == null) {
            return "–";
        }
        return NumberFormat.getCurrencyInstance(Locale.GERMANY).format(betrag);
    }
}
