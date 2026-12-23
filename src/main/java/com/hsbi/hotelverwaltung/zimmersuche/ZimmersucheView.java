// Lukas
package com.hsbi.hotelverwaltung.zimmersuche;

import com.hsbi.hotelverwaltung.design.Schrittleiste;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.orderedlayout.FlexLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.auth.AnonymousAllowed;

import java.time.LocalDate;

/**
 * Gehört zu UC16 (SucheZimmer), Maske 1 der Buchung.
 *
 * Der Gast gibt nur Zeitraum und Personenzahl ein (keine Zimmeranzahl).
 * "Verfügbarkeit prüfen" führt zu Maske 2 (ZimmerkategorienView) mit den Zimmerklassen.
 * Oben zeigt die Schrittleiste (Design "Schlosspark"), dass dies Schritt 1 von 4 ist.
 *
 * @author DogaHSBI (Lukas Pohlmann)
 */
@Route(value = ZimmersucheView.ROUTE, layout = com.hsbi.hotelverwaltung.gaesteportal.GaesteportalLayout.class)
@PageTitle("Zimmersuche")
@AnonymousAllowed
public class ZimmersucheView extends VerticalLayout {

    public static final String ROUTE = "zimmersuche";

    private final ZimmersucheService service;

    private final DatePicker anreise = new DatePicker("Anreise");
    private final DatePicker abreise = new DatePicker("Abreise");
    private final IntegerField personen = new IntegerField("Personen");
    private final Paragraph hinweis = new Paragraph();

    public ZimmersucheView(ZimmersucheService service) {
        this.service = service;

        personen.setMin(ZimmersucheService.MIN_PERSONEN);
        personen.setMax(ZimmersucheService.MAX_PERSONEN);
        personen.setStepButtonsVisible(true);
        personen.setValue(2);

        // Vorbelegung: Anreise heute, Abreise morgen. Vergangene Daten sind nicht wählbar.
        anreise.setMin(LocalDate.now());
        abreise.setMin(LocalDate.now().plusDays(1));
        anreise.setValue(LocalDate.now());
        abreise.setValue(LocalDate.now().plusDays(1));

        Button jetztBuchen = new Button("Verfügbarkeit prüfen", klick -> weiter());
        jetztBuchen.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

        // FlexLayout mit Umbruch: Auf dem Handy rutschen die Felder untereinander (QA2).
        FlexLayout formular = new FlexLayout(anreise, abreise, personen, jetztBuchen);
        formular.setFlexWrap(FlexLayout.FlexWrap.WRAP);
        formular.getStyle().set("gap", "1rem").set("align-items", "end");

        add(new Schrittleiste(1), new H2("Zimmer buchen"), formular, hinweis);
    }

    // Prüft die Eingaben und wechselt zu Maske 2. Ist nichts frei, bleibt der Gast hier (UC16 E1).
    private void weiter() {
        try {
            int anzahl = personen.getValue() == null ? 0 : personen.getValue();
            if (anreise.getValue() == null || abreise.getValue() == null) {
                throw new IllegalArgumentException("Bitte Anreise und Abreise angeben.");
            }
            if (service.kategorien(anreise.getValue(), abreise.getValue(), anzahl).isEmpty()) {
                hinweis.setText("Im gewählten Zeitraum ist kein passendes Zimmer frei. "
                        + "Bitte Zeitraum oder Personenzahl ändern.");
                return;
            }
            ZimmerkategorienView.oeffnen(anreise.getValue(), abreise.getValue(), anzahl);
        } catch (IllegalArgumentException fehler) {
            hinweis.setText(fehler.getMessage());
        }
    }
}
