// Lukas
package com.hsbi.hotelverwaltung.buchung.ui;

import com.hsbi.hotelverwaltung.buchung.BucheZimmerAlsMitarbeiter;
import com.hsbi.hotelverwaltung.buchung.BuchungMitPreisen;
import com.hsbi.hotelverwaltung.buchung.Preisaufstellung;
import com.hsbi.hotelverwaltung.domain.Belegungsart;
import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.Gast;
import com.hsbi.hotelverwaltung.domain.Zimmer;
import com.hsbi.hotelverwaltung.domain.Zimmerklasse;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.Location;
import com.vaadin.flow.router.QueryParameters;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

// Autor: DogaHSBI (Lukas Pohlmann)
// Übernahme von Zimmer und Zeitraum aus "Verfügbarkeit prüfen" in "Neue Buchung".
class BuchungErfassenViewTest {

    private static final LocalDate ANREISE = LocalDate.of(2026, 12, 20);
    private static final LocalDate ABREISE = LocalDate.of(2026, 12, 21);

    private final Gast gast = new Gast("anna@web.de", "Anna", "Schmidt", LocalDate.of(1990, 1, 1));
    private final Zimmer zimmer = new Zimmer(101, 1, Belegungsart.DOPPEL, Zimmerklasse.STANDARD);

    private BucheZimmerAlsMitarbeiter service;
    private BuchungErfassenView view;
    // Vaadin merkt sich die aktuelle UI nur schwach referenziert. Ohne dieses Feld
    // kann die Garbage Collection sie im vollen Testlauf wegräumen, dann scheitert
    // Notification.show mit "No currently active UI found".
    private UI ui;

    @BeforeEach
    void setUp() {
        ui = new UI();
        UI.setCurrent(ui);   // für die Meldungen (Notification)
        service = mock(BucheZimmerAlsMitarbeiter.class);
        view = new BuchungErfassenView(service);

        Preisaufstellung preise = new Preisaufstellung(
                List.of(new Preisaufstellung.Nachtpreis(ANREISE, BigDecimal.TEN)), BigDecimal.TEN);
        when(service.erstelleBuchungsvorschau(any(), any(), any(), any()))
                .thenReturn(new BuchungMitPreisen(new Buchung(gast, zimmer, ANREISE, ABREISE, null), preise));
    }

    @AfterEach
    void tearDown() {
        UI.setCurrent(null);
    }

    private void oeffneMit(QueryParameters parameter) {
        BeforeEnterEvent event = mock(BeforeEnterEvent.class);
        when(event.getLocation()).thenReturn(new Location("buchungen/neu", parameter));
        view.beforeEnter(event);
    }

    @Test
    void vorgemerktesZimmerWirdNachGastwahlAusgewaehlt() {
        when(service.findeFreieZimmer(ANREISE, ABREISE, null, null)).thenReturn(List.of(zimmer));

        oeffneMit(new Zimmervormerkung(101, ANREISE, ABREISE).alsParameter());
        view.gastAuswaehlen(gast);

        verify(service).erstelleBuchungsvorschau(gast, zimmer, ANREISE, ABREISE);
    }

    @Test
    void vormerkungBleibtBeimGastwechselErhalten() {
        when(service.findeFreieZimmer(ANREISE, ABREISE, null, null)).thenReturn(List.of(zimmer));

        oeffneMit(new Zimmervormerkung(101, ANREISE, ABREISE).alsParameter());
        view.gastAuswaehlen(gast);
        view.gastAuswaehlen(gast);

        verify(service, times(2)).erstelleBuchungsvorschau(gast, zimmer, ANREISE, ABREISE);
    }

    @Test
    void inzwischenBelegtesZimmerWirdNichtAusgewaehlt() {
        when(service.findeFreieZimmer(ANREISE, ABREISE, null, null)).thenReturn(List.of());

        oeffneMit(new Zimmervormerkung(101, ANREISE, ABREISE).alsParameter());
        view.gastAuswaehlen(gast);

        verify(service, never()).erstelleBuchungsvorschau(any(), any(), any(), any());
    }

    @Test
    void ungueltigeParameterWerdenIgnoriert() {
        List<Map<String, String>> ungueltig = List.of(
                Map.of(),
                Map.of("zimmer", "abc", "anreise", "2026-12-20", "abreise", "2026-12-21"),
                Map.of("zimmer", "101", "anreise", "morgen", "abreise", "2026-12-21"),
                Map.of("zimmer", "101", "anreise", "2026-12-21", "abreise", "2026-12-20"),
                Map.of("zimmer", "101", "anreise", "2026-12-20"));

        for (Map<String, String> parameter : ungueltig) {
            oeffneMit(QueryParameters.simple(parameter));
            view.gastAuswaehlen(gast);
        }

        verifyNoInteractions(service);
    }
}