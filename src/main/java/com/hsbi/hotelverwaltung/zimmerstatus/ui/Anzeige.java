package com.hsbi.hotelverwaltung.zimmerstatus.ui;

import com.hsbi.hotelverwaltung.domain.Reinigungsstatus;
import com.hsbi.hotelverwaltung.domain.Zimmerstatus;
import com.hsbi.hotelverwaltung.zimmerstatus.ReinigungService;
import com.hsbi.hotelverwaltung.zimmerstatus.ZimmerInfo;
import com.vaadin.flow.component.badge.Badge;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;

import java.time.format.DateTimeFormatter;

/**
 * Kleine Bausteine, die mehrere Ansichten nutzen: farbige Status-Kennzeichen,
 * Sperrgrund-Kasten und Benachrichtigungen. Die Farben kommen aus dem Design
 * „Schlosspark“ (Aura-Farbklassen und Klassen aus styles.css, siehe DESIGN.md).
 */
final class Anzeige {

    static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    static final DateTimeFormatter ZEITPUNKT = DateTimeFormatter.ofPattern("dd.MM. HH:mm");

    private Anzeige() {
    }

    /** Kennzeichen für die Belegung: frei, belegt oder gesperrt. */
    static Badge status(Zimmerstatus status) {
        return switch (status) {
            case BELEGT -> kennzeichen(status.getBezeichnung(), "aura-accent-blue");
            case NICHT_BELEGT -> kennzeichen(status.getBezeichnung(), "aura-accent-neutral");
            case GESPERRT -> kennzeichen(status.getBezeichnung(), "aura-accent-red");
        };
    }

    /** Kennzeichen für die Reinigung: gereinigt, zu reinigen, nicht reinigen. */
    static Badge status(Reinigungsstatus status) {
        return switch (status) {
            case GEREINIGT -> kennzeichen(status.getBezeichnung(), "aura-accent-green");
            case ZU_REINIGEN -> kennzeichen(status.getBezeichnung(), "aura-accent-orange");
            case NICHT_REINIGEN -> kennzeichen(status.getBezeichnung(), "aura-accent-purple");
        };
    }

    /** Sperrgrund und Herkunft, wird beim Öffnen eines gesperrten Zimmers gezeigt (UC26). */
    static Div sperrgrund(ZimmerInfo zimmer) {
        Span titel = new Span("Sperrgrund");
        // Klasse aus styles.css (Design „Schlosspark“)
        titel.addClassName("fehlertext");
        titel.getStyle().set("font-weight", "600");

        Div grund = new Div(zimmer.sperrgrund() == null ? "Kein Sperrgrund hinterlegt." : zimmer.sperrgrund());
        grund.getStyle().set("white-space", "pre-wrap");

        Div kasten = new Div(titel, grund);
        if (zimmer.gemeldetAm() != null && zimmer.gemeldetVon() != null) {
            Span herkunft = new Span("gemeldet am " + zimmer.gemeldetAm().format(DATUM)
                    + " von: " + zimmer.gemeldetVon().getBezeichnung());
            herkunft.addClassName("nebentext");
            kasten.add(herkunft);
        }
        kasten.getStyle()
                .set("display", "flex")
                .set("flex-direction", "column")
                .set("gap", "0.25rem")
                .set("padding", "0.5rem 0.75rem")
                .set("width", "100%")
                .set("box-sizing", "border-box");
        kasten.addClassName("aura-surface-solid");
        return kasten;
    }

    /** Informationsmeldung an den Mitarbeiter über die letzte tägliche Reinigung (UC25, Schritt 6). */
    static String reinigungstext(ReinigungService.Reinigungsergebnis ergebnis) {
        String datum = ergebnis.datum().format(DATUM);
        String versand = ergebnis.versendet() ? "" : " Achtung: Die Liste konnte nicht an das Reinigungsteam geschickt werden.";
        if (!ergebnis.abgeschlossen()) {
            return "Reinigung " + datum + " läuft: " + ergebnis.anzahlAufListe()
                    + " Zimmer auf der Liste, Status werden um 12 Uhr angepasst." + versand;
        }
        return "Reinigung " + datum + " abgeschlossen (" + ergebnis.abgeschlossenUm().format(ZEITPUNKT) + "): "
                + ergebnis.anzahlGereinigt() + " Zimmer gereinigt, "
                + ergebnis.anzahlNeuZuReinigen() + " Zimmer wieder „zu reinigen“." + versand;
    }

    /** Grüne Erfolgsmeldung unten links. */
    static void erfolg(String text) {
        Notification notification = Notification.show(text, 4000, Notification.Position.BOTTOM_START);
        notification.addThemeVariants(NotificationVariant.SUCCESS);
    }

    /** Rote Fehlermeldung in der Mitte, bleibt etwas länger stehen. */
    static void fehler(String text) {
        Notification notification = Notification.show(text, 6000, Notification.Position.MIDDLE);
        notification.addThemeVariants(NotificationVariant.ERROR);
    }

    private static Badge kennzeichen(String text, String farbKlasse) {
        // Badge: fertiger Vaadin-Baustein für kurze Status-Anzeigen. Die Farbe kommt über eine Aura-Farbklasse, z. B. "aura-accent-green".
        Badge kennzeichen = new Badge(text);
        kennzeichen.addClassName(farbKlasse);
        return kennzeichen;
    }
}
