package com.hsbi.hotelverwaltung.zimmersuche;

import com.hsbi.hotelverwaltung.domain.Zimmerklasse;
import com.hsbi.hotelverwaltung.gaesteportal.GaesteportalLayout;
import com.hsbi.hotelverwaltung.gaesteportal.ZimmerBuchenView;
import com.hsbi.hotelverwaltung.zimmersuche.ZimmersucheService.Treffer;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.orderedlayout.FlexLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.auth.AnonymousAllowed;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;

/**
 * Gehört zu UC16 (SucheZimmer).
 *
 * Suchmaske im Gästeportal: Zeitraum, Personenzahl und optional die Klasse
 * eingeben, dann erscheinen die freien Zimmer mit Preisen, günstigstes zuerst.
 */
// @Route: Die Seite ist unter /zimmersuche erreichbar, im Rahmen des Gästeportals.
// @AnonymousAllowed: Die Suche braucht keine Anmeldung (UC16, Vorbedingung).
@Route(value = "zimmersuche", layout = GaesteportalLayout.class)
@PageTitle("Zimmersuche")
@AnonymousAllowed
public class ZimmersucheView extends VerticalLayout {

    private static final NumberFormat GELDFORMAT = NumberFormat.getCurrencyInstance(Locale.GERMANY);

    private final ZimmersucheService service;

    private final DatePicker anreise = new DatePicker("Anreise");
    private final DatePicker abreise = new DatePicker("Abreise");
    private final IntegerField personen = new IntegerField("Personen");
    private final ComboBox<Zimmerklasse> zimmerklasse = new ComboBox<>("Zimmerklasse");
    private final Grid<Treffer> tabelle = new Grid<>();
    private final Paragraph hinweis = new Paragraph();

    // Zeitraum der letzten Suche. Damit bucht der Gast genau das, was in der Tabelle steht,
    // auch wenn er die Datumsfelder danach noch ändert (UC17).
    private LocalDate gesuchteAnreise;
    private LocalDate gesuchteAbreise;

    public ZimmersucheView(ZimmersucheService service) {
        this.service = service;

        zimmerklasse.setItems(Zimmerklasse.values());
        zimmerklasse.setItemLabelGenerator(Zimmerklasse::getBezeichnung);
        zimmerklasse.setClearButtonVisible(true);

        personen.setMin(ZimmersucheService.MIN_PERSONEN);
        personen.setMax(ZimmersucheService.MAX_PERSONEN);
        personen.setStepButtonsVisible(true);
        personen.setValue(2);

        // Vorbelegung: Anreise heute, Abreise morgen. Ein Datum in der Vergangenheit ist nicht wählbar.
        anreise.setMin(LocalDate.now());
        abreise.setMin(LocalDate.now().plusDays(1));
        anreise.setValue(LocalDate.now());
        abreise.setValue(LocalDate.now().plusDays(1));

        Button suchen = new Button("Zimmer suchen", klick -> suchen());
        suchen.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

        // FlexLayout mit Umbruch: Auf dem Handy rutschen die Felder untereinander (QA2).
        FlexLayout formular = new FlexLayout(anreise, abreise, personen, zimmerklasse, suchen);
        formular.setFlexWrap(FlexLayout.FlexWrap.WRAP);
        formular.getStyle().set("gap", "var(--lumo-space-m)").set("align-items", "end");

        tabelle.addColumn(treffer -> treffer.zimmer().getZimmerNr()).setHeader("Zimmer");
        tabelle.addColumn(treffer -> treffer.zimmer().getBelegungsart().getBezeichnung()).setHeader("Belegungsart");
        tabelle.addColumn(treffer -> treffer.zimmer().getZimmerklasse().getBezeichnung()).setHeader("Zimmerklasse");
        tabelle.addColumn(treffer -> geld(treffer.nachtpreis())).setHeader("Nachtpreis");
        tabelle.addColumn(treffer -> geld(treffer.gesamtpreis())).setHeader("Gesamtpreis");

        // UC17 Schritt 1: In jeder Zeile ein Button "Buchen".
        // Ohne Preis (UC05 E2) darf nicht gebucht werden, dann ist der Button ausgegraut.
        tabelle.addComponentColumn(treffer -> {
            Button buchen = new Button("Buchen", klick -> buchen(treffer));
            buchen.setEnabled(treffer.gesamtpreis() != null);
            return buchen;
        });
        tabelle.setVisible(false);

        add(new H2("Zimmersuche"), formular, hinweis, tabelle);
    }

    /** Wird beim Klick auf den Button aufgerufen (UC16, Schritte 3 bis 5). */
    private void suchen() {
        try {
            List<Treffer> treffer = service.suche(anreise.getValue(), abreise.getValue(),
                    personen.getValue() == null ? 0 : personen.getValue(), zimmerklasse.getValue());

            if (treffer.isEmpty()) {
                // UC16 E1: Nichts frei. Der Gast ändert Zeitraum oder Filter und sucht erneut.
                tabelle.setVisible(false);
                hinweis.setText("Im gewählten Zeitraum ist kein passendes Zimmer frei. "
                        + "Bitte Zeitraum oder Filter ändern.");
            } else {
                gesuchteAnreise = anreise.getValue();
                gesuchteAbreise = abreise.getValue();
                tabelle.setItems(treffer);
                tabelle.setVisible(true);
                long naechte = ChronoUnit.DAYS.between(anreise.getValue(), abreise.getValue());
                hinweis.setText(treffer.size() + " freie(s) Zimmer für " + naechte + " Nacht/Nächte gefunden.");
            }
        } catch (IllegalArgumentException fehler) {
            // Ungültige Eingabe, z. B. Abreise vor Anreise.
            tabelle.setVisible(false);
            hinweis.setText(fehler.getMessage());
        }
    }

    // UC17: Weiter zur Zusammenfassung im Gästeportal (siehe ZimmerBuchenView).
    private void buchen(Treffer treffer) {
        ZimmerBuchenView.oeffnen(treffer.zimmer().getZimmerNr(), gesuchteAnreise, gesuchteAbreise);
    }

    private static String geld(BigDecimal betrag) {
        return betrag == null ? "kein Preis" : GELDFORMAT.format(betrag);
    }
}
