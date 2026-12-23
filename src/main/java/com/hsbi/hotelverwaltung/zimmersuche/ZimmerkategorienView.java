// Lukas
package com.hsbi.hotelverwaltung.zimmersuche;

import com.hsbi.hotelverwaltung.design.Schrittleiste;
import com.hsbi.hotelverwaltung.domain.Belegungsart;
import com.hsbi.hotelverwaltung.domain.Zimmerklasse;
import com.vaadin.flow.component.details.Details;
import com.hsbi.hotelverwaltung.gaesteportal.DatumUndPreisFormat;
import com.hsbi.hotelverwaltung.gaesteportal.GaesteportalLayout;
import com.hsbi.hotelverwaltung.gaesteportal.ZimmerBuchenView;
import com.hsbi.hotelverwaltung.zimmersuche.ZimmersucheService.Kategorie;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Image;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.QueryParameters;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.auth.AnonymousAllowed;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Maske 2 der Buchung: Zimmerkategorien mit Bild und Preis.
 * Der Gast wählt eine Klasse und geht mit "Zur Dateneingabe" zu Maske 3 (ZimmerBuchenView).
 * Adresse: /zimmerkategorien?anreise=2026-12-20&abreise=2026-12-23&personen=2
 *
 * Die Bilder liegen unter META-INF/resources/images/Zimmerfotos/ (z. B. economy-doppel.jpg).
 * Aussehen der Karten und die Schrittleiste kommen aus dem Design "Schlosspark" (styles.css).
 *
 * @author DogaHSBI (Lukas Pohlmann)
 */
@Route(value = ZimmerkategorienView.ROUTE, layout = GaesteportalLayout.class)
@PageTitle("Zimmerkategorien | Hotel Sparrenhof")
@AnonymousAllowed
public class ZimmerkategorienView extends VerticalLayout implements BeforeEnterObserver {

    public static final String ROUTE = "zimmerkategorien";

    private final ZimmersucheService service;

    private Kategorie gewaehlt;
    private Button weiter;

    // Alle Karten der Seite, damit beim Anklicken nur eine grün markiert bleibt.
    private final List<Div> alleKarten = new ArrayList<>();

    public ZimmerkategorienView(ZimmersucheService service) {
        this.service = service;
    }

    /** Wechselt von Maske 1 zu Maske 2. */
    public static void oeffnen(LocalDate anreise, LocalDate abreise, int personen) {
        UI.getCurrent().navigate(ROUTE, QueryParameters.simple(Map.of(
                "anreise", anreise.toString(),
                "abreise", abreise.toString(),
                "personen", String.valueOf(personen))));
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        removeAll();
        gewaehlt = null;
        alleKarten.clear();
        add(new Schrittleiste(2), new H2("Zimmerkategorie wählen"));

        QueryParameters parameter = event.getLocation().getQueryParameters();
        Optional<String> an = parameter.getSingleParameter("anreise");
        Optional<String> ab = parameter.getSingleParameter("abreise");
        Optional<String> pers = parameter.getSingleParameter("personen");
        if (an.isEmpty() || ab.isEmpty() || pers.isEmpty()) {
            zeigeFehler("Bitte gib zuerst Zeitraum und Personenzahl an.");
            return;
        }
        try {
            LocalDate anreise = LocalDate.parse(an.get());
            LocalDate abreise = LocalDate.parse(ab.get());
            int personen = Integer.parseInt(pers.get());
            List<Kategorie> kategorien = service.kategorien(anreise, abreise, personen);
            if (kategorien.isEmpty()) {
                zeigeFehler("Im gewählten Zeitraum ist kein passendes Zimmer frei.");
                return;
            }
            zeige(kategorien, anreise, abreise, personen);
        } catch (NumberFormatException | DateTimeParseException fehler) {
            zeigeFehler("Bitte gib zuerst Zeitraum und Personenzahl an.");
        } catch (IllegalArgumentException fehler) {
            zeigeFehler(fehler.getMessage());
        }
    }

    private void zeige(List<Kategorie> kategorien, LocalDate anreise, LocalDate abreise, int personen) {
        long naechte = ChronoUnit.DAYS.between(anreise, abreise);
        add(new Paragraph(DatumUndPreisFormat.datum(anreise) + " bis " + DatumUndPreisFormat.datum(abreise)
                + " (" + naechte + " Nacht/Nächte), " + personen + " Person(en)"));

        weiter = new Button("Zur Dateneingabe", klick -> ZimmerBuchenView.oeffnen(
                gewaehlt.zimmerklasse(), gewaehlt.belegungsart(), anreise, abreise, personen));
        weiter.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        weiter.setEnabled(false);

        // Pro Belegungsart eine Reihe Karten. Die wichtigste Art steht offen da,
        // die zweite (z. B. Doppelzimmer bei 1 Person) kann der Gast aufklappen.
        boolean schonEtwasGezeigt = false;
        for (Belegungsart art : ZimmersucheService.passendeBelegungsarten(personen)) {
            // Klassen aus styles.css: "zimmer-raster" ordnet die Karten in drei Spalten an,
            // "auswahl" macht sie anklickbar.
            Div karten = new Div();
            karten.addClassNames("zimmer-raster", "auswahl");
            for (Kategorie kategorie : kategorien) {
                if (kategorie.belegungsart() == art) {
                    karten.add(karte(kategorie));
                }
            }
            if (karten.getChildren().count() == 0) {
                continue;   // in dieser Belegungsart ist nichts frei
            }
            if (!schonEtwasGezeigt) {
                add(new H3(art.getBezeichnung()), karten);
                schonEtwasGezeigt = true;
            } else {
                // Details: fertiger Vaadin-Baustein zum Auf- und Zuklappen (Pfeil vorne).
                add(new Details("Auch " + art.getBezeichnung() + " anzeigen", karten));
            }
        }
        add(weiter);
    }

    // Eine anklickbare Karte: Bild, Name, Beschreibung, Preis.
    private Div karte(Kategorie kategorie) {
        Zimmerklasse klasse = kategorie.zimmerklasse();

        // Foto passend zu Klasse und Belegungsart, z. B. premium-einzel.jpg.
        Image bild = new Image("/images/Zimmerfotos/" + klasse.name().toLowerCase() + "-"
                + kategorie.belegungsart().name().toLowerCase() + ".jpg",
                "Zimmer der Kategorie " + klasse.getBezeichnung());

        String preis = kategorie.gesamtpreis() == null
                ? "Kein Preis hinterlegt"
                : DatumUndPreisFormat.preis(kategorie.nachtpreis()) + " pro Nacht · Gesamt "
                + DatumUndPreisFormat.preis(kategorie.gesamtpreis());
        Paragraph preisText = new Paragraph(preis);
        preisText.addClassName("preis");

        Div text = new Div(new H3(klasse.getBezeichnung()), new Paragraph(beschreibung(klasse)), preisText);
        Div karte = new Div(bild, text);
        karte.addClassName("zimmerkarte");
        alleKarten.add(karte);

        // Ohne Preis (UC05 E2) darf nicht gebucht werden.
        if (kategorie.gesamtpreis() != null) {
            karte.addClickListener(klick -> {
                gewaehlt = kategorie;
                // Nur die angeklickte Karte bekommt den grünen Rahmen (Klasse "gewaehlt").
                for (Div andere : alleKarten) {
                    andere.removeClassName("gewaehlt");
                }
                karte.addClassName("gewaehlt");
                weiter.setEnabled(true);
            });
        } else {
            karte.addClassName("ohne-preis");
        }
        return karte;
    }

    private static String beschreibung(Zimmerklasse klasse) {
        return switch (klasse) {
            case ECONOMY -> "Kompakt und gemütlich – alles Wichtige für einen entspannten Aufenthalt.";
            case STANDARD -> "Komfortables Zimmer mit mehr Platz und zeitgemäßer Ausstattung.";
            case PREMIUM -> "Großzügig und hochwertig ausgestattet für höchste Ansprüche.";
        };
    }

    private void zeigeFehler(String meldung) {
        add(new Paragraph(meldung));
        add(new Button("Zur Zimmersuche", klick -> UI.getCurrent().navigate(ZimmersucheView.ROUTE)));
    }
}
