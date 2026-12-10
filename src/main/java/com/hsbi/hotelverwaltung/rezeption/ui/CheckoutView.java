package com.hsbi.hotelverwaltung.rezeption.ui;

import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.gast.ui.Anzeigebausteine;
import com.hsbi.hotelverwaltung.layout.MitarbeiterLayout;
import com.hsbi.hotelverwaltung.rezeption.CheckoutService;
import com.vaadin.flow.component.badge.Badge;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.tabs.Tabs;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

// Seite "Check-out". Gehört zu UC23 FühreCheckOutDurch.
// Aufgebaut wie die Check-in-Seite:
//   1. Kennzahlen: Abreisen heute, Überfällig, Eingecheckt
//   2. Suche (Gast, Zimmer, Buchungsnummer)
//   3. Reiter: Heute / Überfällig / Später (Später = Check-out nur als vorzeitige Abreise, E1)
//   4. Gästekarten mit Status und eigenem Knopf "Check-out" → CheckoutDialog (Schritt 4 bis 6)
// Die View prüft selbst keine Regeln, sie fragt den CheckoutService.
//
// @Route: Die Seite ist unter /rezeption/checkout erreichbar, im Rahmen des Mitarbeiterportals.
// @RolesAllowed: Nur Mitarbeiter und Hotelleitung dürfen auschecken.
@Route(value = "rezeption/checkout", layout = MitarbeiterLayout.class)
@PageTitle("Check-out | Hotel Sparrenhof")
@RolesAllowed({"MITARBEITER", "HOTELLEITUNG"})
public class CheckoutView extends VerticalLayout {

    private final CheckoutService checkoutService;

    // Eingecheckte Gäste, aufgeteilt auf die drei Reiter.
    private List<Buchung> heute = new ArrayList<>();
    private List<Buchung> ueberfaellig = new ArrayList<>();
    private List<Buchung> spaeter = new ArrayList<>();

    private final HorizontalLayout kennzahlen = new HorizontalLayout();
    private final TextField suche = new TextField();
    private final Tab reiterHeute = new Tab();
    private final Tab reiterUeberfaellig = new Tab();
    private final Tab reiterSpaeter = new Tab();
    private final Tabs reiter = new Tabs(reiterHeute, reiterUeberfaellig, reiterSpaeter);
    private final VerticalLayout liste = new VerticalLayout();

    // Konstruktor: baut die Seite auf. Spring übergibt den CheckoutService automatisch.
    public CheckoutView(CheckoutService checkoutService) {
        this.checkoutService = checkoutService;

        kennzahlen.setWidthFull();
        liste.setPadding(false);
        reiter.setWidthFull();
        // Reiter wechseln → nur die Liste neu zeichnen, nichts neu laden.
        reiter.addSelectedChangeListener(event -> listeAnzeigen());

        add(erstelleKopfzeile(), Anzeigebausteine.heuteBlock(LocalDate.now()), kennzahlen, erstelleSuchzeile(), erstelleHinweis(), reiter, liste);
        datenLaden();
    }

    // Überschrift links, Aktualisieren rechts.
    private HorizontalLayout erstelleKopfzeile() {
        Button aktualisieren = new Button(VaadinIcon.REFRESH.create(), event -> datenLaden());
        aktualisieren.addThemeVariants(ButtonVariant.TERTIARY);
        aktualisieren.setTooltipText("Liste aktualisieren");

        HorizontalLayout kopf = new HorizontalLayout(new H2("Check-out"), aktualisieren);
        kopf.setWidthFull();
        kopf.setAlignItems(FlexComponent.Alignment.CENTER);
        kopf.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        return kopf;
    }

    // Suchfeld für Gast, Zimmer und Buchungsnummer.
    private HorizontalLayout erstelleSuchzeile() {
        suche.setPlaceholder("Gast, Zimmer oder Buchungsnummer suchen …");
        suche.setPrefixComponent(VaadinIcon.SEARCH.create());
        suche.setClearButtonVisible(true);
        // LAZY: sucht erst, wenn man kurz aufhört zu tippen.
        suche.setValueChangeMode(ValueChangeMode.LAZY);
        suche.addValueChangeListener(event -> listeAnzeigen());

        HorizontalLayout zeile = new HorizontalLayout(suche);
        zeile.setWidthFull();
        zeile.setFlexGrow(1, suche);
        return zeile;
    }

    // Kurze Erklärung zu E1: was bei einer früheren Abreise passiert.
    private Paragraph erstelleHinweis() {
        Paragraph hinweis = new Paragraph("Reist ein Gast früher ab als gebucht, steht er unter „Später“. "
                + "Beim Check-out wird sein Aufenthalt dann auf heute verkürzt und der Preis neu berechnet.");
        hinweis.addClassName("nebentext");
        hinweis.getStyle().set("margin", "0");
        return hinweis;
    }

    // Lädt alle eingecheckten Gäste neu, verteilt sie auf die Reiter und aktualisiert die Kennzahlen.
    private void datenLaden() {
        LocalDate datum = LocalDate.now();
        heute = new ArrayList<>();
        ueberfaellig = new ArrayList<>();
        spaeter = new ArrayList<>();
        List<Buchung> eingecheckt = checkoutService.ladeEingecheckte();
        for (Buchung buchung : eingecheckt) {
            if (checkoutService.istUeberfaellig(buchung, datum)) {
                ueberfaellig.add(buchung);
            } else if (checkoutService.reistFrueherAb(buchung, datum)) {
                spaeter.add(buchung);
            } else {
                heute.add(buchung);
            }
        }

        // Kennzahlen oberhalb der Liste.
        kennzahlen.removeAll();
        kennzahlen.add(
                Anzeigebausteine.kennzahl("Abreisen heute", heute.size()),
                Anzeigebausteine.kennzahl("Überfällig", ueberfaellig.size()),
                Anzeigebausteine.kennzahl("Eingecheckt", eingecheckt.size()));
        kennzahlen.getChildren().forEach(karte -> kennzahlen.setFlexGrow(1, karte));

        listeAnzeigen();
    }

    // Zeigt die Gästekarten des gewählten Reiters, gefiltert nach dem Suchbegriff.
    private void listeAnzeigen() {
        List<Buchung> trefferHeute = gefiltert(heute);
        List<Buchung> trefferUeberfaellig = gefiltert(ueberfaellig);
        List<Buchung> trefferSpaeter = gefiltert(spaeter);
        reiterHeute.setLabel("Heute (" + trefferHeute.size() + ")");
        reiterUeberfaellig.setLabel("Überfällig (" + trefferUeberfaellig.size() + ")");
        reiterSpaeter.setLabel("Später (" + trefferSpaeter.size() + ")");

        liste.removeAll();
        Tab gewaehlt = reiter.getSelectedTab();
        if (gewaehlt == reiterUeberfaellig) {
            karten(trefferUeberfaellig, "Keine überfälligen Gäste.");
        } else if (gewaehlt == reiterSpaeter) {
            karten(trefferSpaeter, "Kein Gast reist später ab.");
        } else {
            karten(trefferHeute, "Heute reist planmäßig niemand ab.");
        }
    }

    // Nur die Buchungen, die zum Suchbegriff passen (Gast, Zimmer, Buchungsnummer).
    private List<Buchung> gefiltert(List<Buchung> buchungen) {
        List<Buchung> treffer = new ArrayList<>();
        for (Buchung buchung : buchungen) {
            if (RezeptionBausteine.passtZurSuche(buchung, suche.getValue())) {
                treffer.add(buchung);
            }
        }
        return treffer;
    }

    // Eine Karte pro Gast, oder ein Hinweis, wenn die Liste leer ist.
    private void karten(List<Buchung> buchungen, String leerText) {
        if (buchungen.isEmpty()) {
            Paragraph leer = new Paragraph(suche.getValue().isBlank() ? leerText : "Keine Treffer für die Suche.");
            leer.addClassName("nebentext");
            liste.add(leer);
            return;
        }
        LocalDate datum = LocalDate.now();
        for (Buchung buchung : buchungen) {
            // Die Abreise steht groß im Datumsblock, hier nur noch Anreise, Nächte und Preis.
            String details = "Buchung " + buchung.getBuchungsNr() + " · seit "
                    + buchung.getAnreise().format(Anzeigebausteine.KURZES_DATUM)
                    + " · " + Anzeigebausteine.naechte(buchung.anzahlNaechte())
                    + " · " + CheckoutDialog.preis(buchung.getGesamtpreis());
            VerticalLayout abreise = Anzeigebausteine.datumsBlock("Abreise", buchung.getAbreise(), datum);
            Button auschecken = new Button("Check-out", VaadinIcon.ARROW_RIGHT.create(), event -> dialogOeffnen(buchung));
            auschecken.setIconAfterText(true);
            liste.add(RezeptionBausteine.gastKarte(buchung, details, abreise, abreiseStatus(buchung, datum), auschecken));
        }
    }

    // Einheitliche Statusanzeige zur Abreise: rot = überfällig, grün = heute, blau = vorzeitig (E1).
    private Badge abreiseStatus(Buchung buchung, LocalDate datum) {
        if (checkoutService.istUeberfaellig(buchung, datum)) {
            long tageZuSpaet = ChronoUnit.DAYS.between(buchung.getAbreise(), datum);
            return Anzeigebausteine.status("Überfällig · " + (tageZuSpaet == 1 ? "1 Tag" : tageZuSpaet + " Tage"),
                    Anzeigebausteine.ROT);
        }
        if (checkoutService.reistFrueherAb(buchung, datum)) {
            return Anzeigebausteine.status("Vorzeitig", Anzeigebausteine.BLAU);
        }
        return Anzeigebausteine.status("Abreise heute", Anzeigebausteine.GRUEN);
    }

    // Schritt 3 und 4: Aufenthaltsübersicht für die gewählte Buchung.
    // Die Buchung wird neu geladen, damit Zeitraum und Preis aktuell sind.
    private void dialogOeffnen(Buchung angeklickt) {
        Buchung buchung;
        try {
            buchung = checkoutService.ladeBuchung(angeklickt.getBuchungsNr());
        } catch (IllegalArgumentException fehler) {
            zeigeFehler(fehler.getMessage());
            datenLaden();
            return;
        }
        LocalDate datum = LocalDate.now();
        new CheckoutDialog(buchung, datum,
                checkoutService.reistFrueherAb(buchung, datum),
                checkoutService.istUeberfaellig(buchung, datum),
                () -> checkoutService.berechneVerkuerztenPreis(buchung, datum),
                verkuerzen -> auschecken(buchung, verkuerzen)).open();
    }

    // Schritt 5 und 6 bzw. E1: Check-out durchführen und Ergebnis melden.
    private void auschecken(Buchung buchung, boolean verkuerzen) {
        try {
            Buchung ausgecheckt = checkoutService.auschecken(buchung.getBuchungsNr(), verkuerzen, LocalDate.now());
            String text = ausgecheckt.getGast().getVollerName() + " ist ausgecheckt.";
            if (!ausgecheckt.getZimmer().istBelegt()) {
                text += " Zimmer " + ausgecheckt.getZimmer().getZimmerNr() + " ist jetzt „zu reinigen“.";
            }
            if (verkuerzen) {
                BigDecimal preis = ausgecheckt.getGesamtpreis();
                text += " Neuer Gesamtpreis: " + CheckoutDialog.preis(preis) + ".";
            }
            zeigeErfolg(text);
        } catch (IllegalStateException | IllegalArgumentException fehler) {
            // Nichts wurde gespeichert (Transaktion). Meldung zeigen.
            zeigeFehler(fehler.getMessage());
        }
        datenLaden();
    }

    private void zeigeErfolg(String text) {
        Notification meldung = Notification.show(text, 6000, Notification.Position.BOTTOM_START);
        meldung.addThemeVariants(NotificationVariant.SUCCESS);
    }

    private void zeigeFehler(String text) {
        Notification meldung = Notification.show(text, 6000, Notification.Position.MIDDLE);
        meldung.addThemeVariants(NotificationVariant.ERROR);
    }
}
