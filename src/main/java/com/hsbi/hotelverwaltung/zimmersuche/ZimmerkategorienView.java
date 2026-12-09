package com.hsbi.hotelverwaltung.zimmersuche;

import com.hsbi.hotelverwaltung.domain.Zimmerklasse;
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
import com.vaadin.flow.component.orderedlayout.FlexLayout;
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
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Maske 2 der Buchung: Zimmerkategorien mit Bild und Preis.
 * Der Gast wählt eine Klasse und geht mit "Zur Dateneingabe" zu Maske 3 (ZimmerBuchenView).
 * Adresse: /zimmerkategorien?anreise=2026-12-20&abreise=2026-12-23&personen=2
 *
 * Die Bilder liegen unter META-INF/resources/images/zimmer/ (economy.jpg, standard.jpg, premium.jpg).
 */
@Route(value = ZimmerkategorienView.ROUTE, layout = GaesteportalLayout.class)
@PageTitle("Zimmerkategorien | Hotel Sparrenhof")
@AnonymousAllowed
public class ZimmerkategorienView extends VerticalLayout implements BeforeEnterObserver {

    public static final String ROUTE = "zimmerkategorien";

    private final ZimmersucheService service;

    private Zimmerklasse gewaehlt;
    private Button weiter;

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
        add(new H2("Zimmerkategorie wählen"));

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
                gewaehlt, anreise, abreise, personen));
        weiter.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        weiter.setEnabled(false);

        FlexLayout karten = new FlexLayout();
        karten.setFlexWrap(FlexLayout.FlexWrap.WRAP);
        karten.getStyle().set("gap", "var(--lumo-space-l)");
        for (Kategorie kategorie : kategorien) {
            karten.add(karte(kategorie, karten));
        }
        add(karten, weiter);
    }

    // Eine anklickbare Karte: Bild, Name, Beschreibung, Preis.
    private Div karte(Kategorie kategorie, FlexLayout alle) {
        Zimmerklasse klasse = kategorie.zimmerklasse();

        Image bild = new Image("images/zimmer/" + klasse.name().toLowerCase() + ".jpg",
                "Zimmer der Kategorie " + klasse.getBezeichnung());
        bild.setWidth("100%");
        bild.setHeight("180px");
        bild.getStyle().set("object-fit", "cover").set("border-radius", "var(--lumo-border-radius-m)");

        String preis = kategorie.gesamtpreis() == null
                ? "Kein Preis hinterlegt"
                : DatumUndPreisFormat.preis(kategorie.nachtpreis()) + " pro Nacht · Gesamt "
                + DatumUndPreisFormat.preis(kategorie.gesamtpreis());
        Paragraph preisText = new Paragraph(preis);
        preisText.getStyle().set("font-weight", "bold");

        Div karte = new Div(bild, new H3(klasse.getBezeichnung()), new Paragraph(beschreibung(klasse)), preisText);
        karte.getStyle().set("width", "280px").set("padding", "var(--lumo-space-m)")
                .set("border", "2px solid var(--lumo-contrast-20pct)")
                .set("border-radius", "var(--lumo-border-radius-l)").set("cursor", "pointer");

        // Ohne Preis (UC05 E2) darf nicht gebucht werden.
        if (kategorie.gesamtpreis() != null) {
            karte.addClickListener(klick -> {
                gewaehlt = klasse;
                alle.getChildren().forEach(k -> k.getElement().getStyle()
                        .set("border-color", "var(--lumo-contrast-20pct)"));
                karte.getStyle().set("border-color", "var(--lumo-primary-color)");
                weiter.setEnabled(true);
            });
        } else {
            karte.getStyle().set("opacity", "0.5").set("cursor", "not-allowed");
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
