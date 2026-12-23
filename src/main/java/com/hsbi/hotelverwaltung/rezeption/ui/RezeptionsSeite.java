// Ben
package com.hsbi.hotelverwaltung.rezeption.ui;

import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.gast.ui.Anzeigebausteine;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.card.Card;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.tabs.Tabs;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

// Gemeinsamer Aufbau der Seiten "Check-in" (UC22) und "Check-out" (UC23).
// Beide Seiten sehen gleich aus, von oben nach unten:
//   1. Überschrift mit Knopf "Aktualisieren", darunter das heutige Datum
//   2. Kennzahlen
//   3. Suche (Gast, Zimmer, Buchungsnummer), bei Bedarf mit Zusatzknopf, und ein kurzer Hinweis
//   4. Drei Reiter, z. B. Heute / Verspätet / Demnächst, mit der Anzahl Treffer
//   5. Gästekarten des gewählten Reiters, jeweils mit Status und eigenem Knopf
//
// "abstract": Von dieser Klasse selbst gibt es kein Objekt. CheckinView und CheckoutView erben
// den Aufbau ("extends RezeptionsSeite") und legen nur noch fest, WAS geladen wird
// (datenLaden) und WIE eine Karte aussieht (karte). So steht der gemeinsame Teil nur einmal im Code.
abstract class RezeptionsSeite extends VerticalLayout {

    private final HorizontalLayout kennzahlen = new HorizontalLayout();
    private final TextField suche = new TextField();
    private final Tabs reiter = new Tabs();
    private final VerticalLayout liste = new VerticalLayout();

    // Beschriftungen und Leer-Texte der Reiter, in derselben Reihenfolge wie die Reiter.
    private final String[] reiterNamen;
    private final String[] leerTexte;

    // Geladene Buchungen je Reiter (Index 0 = erster Reiter).
    private List<List<Buchung>> buchungenJeReiter = new ArrayList<>();

    // Baut die Seite auf. Die Unterklasse ruft danach datenLaden() auf.
    // Bekommt: Überschrift, Hinweis unter der Suche, einen Zusatzknopf neben der Suche (darf null sein),
    // die drei Reiter-Namen und was in einem leeren Reiter steht.
    RezeptionsSeite(String titel, String hinweis, Button zusatzknopf, String[] reiterNamen, String[] leerTexte) {
        this.reiterNamen = reiterNamen;
        this.leerTexte = leerTexte;
        for (String name : reiterNamen) {
            reiter.add(new Tab(name));
        }
        reiter.setWidthFull();
        // Reiter wechseln → nur die Liste neu zeichnen, nichts neu laden.
        reiter.addSelectedChangeListener(event -> listeAnzeigen());
        liste.setPadding(false);

        // Kopfzeile: Überschrift links, Aktualisieren rechts.
        Button aktualisieren = new Button(VaadinIcon.REFRESH.create(), event -> datenLaden());
        aktualisieren.addThemeVariants(ButtonVariant.TERTIARY);
        aktualisieren.setTooltipText("Liste aktualisieren");
        HorizontalLayout kopf = new HorizontalLayout(new H2(titel), aktualisieren);
        kopf.setWidthFull();
        kopf.setAlignItems(FlexComponent.Alignment.CENTER);
        kopf.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);

        // Suche nach Gast, Zimmer und Buchungsnummer. LAZY: sucht erst, wenn man kurz aufhört zu tippen.
        suche.setPlaceholder("Gast, Zimmer oder Buchungsnummer suchen …");
        suche.setPrefixComponent(VaadinIcon.SEARCH.create());
        suche.setClearButtonVisible(true);
        suche.setValueChangeMode(ValueChangeMode.LAZY);
        suche.addValueChangeListener(event -> listeAnzeigen());
        HorizontalLayout suchzeile = new HorizontalLayout(suche);
        if (zusatzknopf != null) {
            suchzeile.add(zusatzknopf);
        }
        suchzeile.setWidthFull();
        suchzeile.setFlexGrow(1, suche);
        suchzeile.setAlignItems(FlexComponent.Alignment.CENTER);

        Paragraph hinweisText = Anzeigebausteine.nebentext(hinweis);
        hinweisText.getStyle().set("margin", "0");

        add(kopf, Anzeigebausteine.heuteBlock(LocalDate.now()), kennzahlen, suchzeile, hinweisText, reiter, liste);
    }

    // Lädt alle Buchungen neu, zeigt die Kennzahlen (zeigeKennzahlen) und übergibt die Buchungen
    // je Reiter (zeigeReiter). Wird beim Öffnen, nach "Aktualisieren" und nach jeder Aktion aufgerufen.
    protected abstract void datenLaden();

    // Baut die Gästekarte für eine Buchung. reiterNr: 0, 1 oder 2 (z. B. für die Vorschau ohne Knopf).
    protected abstract Card karte(Buchung buchung, int reiterNr, LocalDate heute);

    // Für die Unterklassen: Kennzahlen oberhalb der Liste ersetzen.
    protected final void zeigeKennzahlen(Card... karten) {
        Anzeigebausteine.zeigeKennzahlen(kennzahlen, karten);
    }

    // Für die Unterklassen: neu geladene Buchungen je Reiter übergeben und die Liste neu zeichnen.
    @SafeVarargs
    protected final void zeigeReiter(List<Buchung>... jeReiter) {
        buchungenJeReiter = List.of(jeReiter);
        listeAnzeigen();
    }

    // Zeigt die Karten des gewählten Reiters, gefiltert nach dem Suchbegriff.
    // Die Zahlen in den Reitern zeigen, wie viele Treffer es dort gibt.
    private void listeAnzeigen() {
        liste.removeAll();
        LocalDate heute = LocalDate.now();
        int gewaehlt = Math.max(reiter.getSelectedIndex(), 0);
        for (int nr = 0; nr < buchungenJeReiter.size(); nr++) {
            List<Buchung> treffer = buchungenJeReiter.get(nr).stream().filter(this::passtZurSuche).toList();
            reiter.getTabAt(nr).setLabel(reiterNamen[nr] + " (" + treffer.size() + ")");
            if (nr != gewaehlt) {
                continue;
            }
            if (treffer.isEmpty()) {
                liste.add(Anzeigebausteine.nebentext(suche.getValue().isBlank() ? leerTexte[nr] : "Keine Treffer für die Suche."));
            }
            for (Buchung buchung : treffer) {
                liste.add(karte(buchung, nr, heute));
            }
        }
    }

    // Suche nach Gast, Zimmer und Buchungsnummer (Groß-/Kleinschreibung egal).
    // Leerer Suchbegriff → alles passt.
    private boolean passtZurSuche(Buchung buchung) {
        String begriff = suche.getValue().trim().toLowerCase();
        return begriff.isEmpty()
                || buchung.getGast().getVollerName().toLowerCase().contains(begriff)
                || String.valueOf(buchung.getZimmer().getZimmerNr()).contains(begriff)
                || String.valueOf(buchung.getBuchungsNr()).contains(begriff);
    }

    // Gästekarte einer Buchung: Name und Details, das wichtige Datum, Zimmer (Nummer und Kategorie),
    // Status und Knopf (darf null sein, z. B. in der Vorschau).
    protected static Card gastKarte(Buchung buchung, String details, Component datum, Component status, Component knopf) {
        Component zimmer = Anzeigebausteine.zweizeilig("Zimmer " + buchung.getZimmer().getZimmerNr(),
                buchung.getZimmer().getZimmerklasse().getBezeichnung() + ", "
                        + buchung.getZimmer().getBelegungsart().getBezeichnung(), "13em");
        return Anzeigebausteine.karte(buchung.getGast().getVollerName(), details, datum, zimmer, status, knopf);
    }
}
