package com.hsbi.hotelverwaltung.rezeption.ui;

import com.hsbi.hotelverwaltung.buchung.ui.BuchungErfassenView;
import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.Zimmer;
import com.hsbi.hotelverwaltung.gast.ui.Anzeigebausteine;
import com.hsbi.hotelverwaltung.layout.MitarbeiterLayout;
import com.hsbi.hotelverwaltung.rezeption.CheckinService;
import com.vaadin.flow.component.UI;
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

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

// Seite "Check-in". Gehört zu UC22 FühreCheckInDurch.
// Aufbau von oben nach unten:
//   1. Kennzahlen: Anreisen heute, Zimmer bereit, Verspätet
//   2. Suche (Gast, Zimmer, Buchungsnummer) und "Neue Buchung erfassen" (E2 → UC08)
//   3. Reiter: Heute / Verspätet / Demnächst
//   4. Gästekarten mit Status und eigenem Knopf "Check-in" (Schritt 3 bis 5, E1)
// Die View prüft selbst keine Regeln, sie fragt den CheckinService.
//
// @Route: Die Seite ist unter /rezeption/checkin erreichbar, im Rahmen des Mitarbeiterportals.
// @RolesAllowed: Nur Mitarbeiter und Hotelleitung dürfen einchecken.
@Route(value = "rezeption/checkin", layout = MitarbeiterLayout.class)
@PageTitle("Check-in | Hotel Sparrenhof")
@RolesAllowed({"MITARBEITER", "HOTELLEITUNG"})
public class CheckinView extends VerticalLayout {

    static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    // Wie viele Tage voraus der Reiter "Demnächst" zeigt.
    private static final int VORSCHAU_TAGE = 2;

    private final CheckinService checkinService;

    // Geladene Buchungen, aufgeteilt auf die drei Reiter.
    private List<Buchung> heute = new ArrayList<>();
    private List<Buchung> verspaetet = new ArrayList<>();
    private List<Buchung> demnaechst = new ArrayList<>();

    private final HorizontalLayout kennzahlen = new HorizontalLayout();
    private final TextField suche = new TextField();
    private final Tab reiterHeute = new Tab();
    private final Tab reiterVerspaetet = new Tab();
    private final Tab reiterDemnaechst = new Tab();
    private final Tabs reiter = new Tabs(reiterHeute, reiterVerspaetet, reiterDemnaechst);
    private final VerticalLayout liste = new VerticalLayout();

    // Konstruktor: baut die Seite auf. Spring übergibt den CheckinService automatisch.
    public CheckinView(CheckinService checkinService) {
        this.checkinService = checkinService;

        kennzahlen.setWidthFull();
        liste.setPadding(false);
        reiter.setWidthFull();
        // Reiter wechseln → nur die Liste neu zeichnen, nichts neu laden.
        reiter.addSelectedChangeListener(event -> listeAnzeigen());

        add(erstelleKopfzeile(), Anzeigebausteine.heuteBlock(LocalDate.now()), kennzahlen, erstelleSuchzeile(), erstelleHinweisOhneBuchung(), reiter, liste);
        datenLaden();
    }

    // Überschrift links, Aktualisieren rechts.
    private HorizontalLayout erstelleKopfzeile() {
        Button aktualisieren = new Button(VaadinIcon.REFRESH.create(), event -> datenLaden());
        aktualisieren.addThemeVariants(ButtonVariant.TERTIARY);
        aktualisieren.setTooltipText("Liste aktualisieren");

        HorizontalLayout kopf = new HorizontalLayout(new H2("Check-in"), aktualisieren);
        kopf.setWidthFull();
        kopf.setAlignItems(FlexComponent.Alignment.CENTER);
        kopf.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        return kopf;
    }

    // Suchfeld (Gast, Zimmer, Buchungsnummer) und Knopf "Neue Buchung erfassen" (E2).
    private HorizontalLayout erstelleSuchzeile() {
        suche.setPlaceholder("Gast, Zimmer oder Buchungsnummer suchen …");
        suche.setPrefixComponent(VaadinIcon.SEARCH.create());
        suche.setClearButtonVisible(true);
        // LAZY: sucht erst, wenn man kurz aufhört zu tippen.
        suche.setValueChangeMode(ValueChangeMode.LAZY);
        suche.addValueChangeListener(event -> listeAnzeigen());

        Button neueBuchung = new Button("Neue Buchung erfassen", VaadinIcon.PLUS.create(),
                event -> UI.getCurrent().navigate(BuchungErfassenView.class));
        neueBuchung.addThemeVariants(ButtonVariant.PRIMARY);
        neueBuchung.setTooltipText("Für Gäste ohne Buchung, z. B. spontan an der Rezeption");

        HorizontalLayout zeile = new HorizontalLayout(suche, neueBuchung);
        zeile.setWidthFull();
        zeile.setFlexGrow(1, suche);
        zeile.setAlignItems(FlexComponent.Alignment.CENTER);
        return zeile;
    }

    // Kurze Erklärung zu E2: wann man "Neue Buchung erfassen" braucht.
    private Paragraph erstelleHinweisOhneBuchung() {
        Paragraph hinweis = new Paragraph("Gast ohne Buchung? Erst über „Neue Buchung erfassen“ eine Buchung ab heute "
                + "anlegen. Danach erscheint er hier unter „Heute“ und kann eingecheckt werden.");
        hinweis.addClassName("nebentext");
        hinweis.getStyle().set("margin", "0");
        return hinweis;
    }

    // Lädt alle Anreisen neu, verteilt sie auf die Reiter und aktualisiert die Kennzahlen.
    private void datenLaden() {
        LocalDate datum = LocalDate.now();
        heute = new ArrayList<>();
        verspaetet = new ArrayList<>();
        for (Buchung buchung : checkinService.ladeAnreisen(datum)) {
            if (buchung.getAnreise().isBefore(datum)) {
                verspaetet.add(buchung);
            } else {
                heute.add(buchung);
            }
        }
        demnaechst = checkinService.ladeKommendeAnreisen(datum, VORSCHAU_TAGE);

        // Kennzahlen oberhalb der Liste.
        int bereit = 0;
        for (Buchung buchung : heute) {
            if (checkinService.istBezugsfertig(buchung.getZimmer())) {
                bereit++;
            }
        }
        for (Buchung buchung : verspaetet) {
            if (checkinService.istBezugsfertig(buchung.getZimmer())) {
                bereit++;
            }
        }
        kennzahlen.removeAll();
        kennzahlen.add(
                Anzeigebausteine.kennzahl("Anreisen heute", heute.size()),
                Anzeigebausteine.kennzahl("Zimmer bereit", bereit),
                Anzeigebausteine.kennzahl("Verspätet", verspaetet.size()));
        kennzahlen.getChildren().forEach(karte -> kennzahlen.setFlexGrow(1, karte));

        listeAnzeigen();
    }

    // Zeigt die Gästekarten des gewählten Reiters, gefiltert nach dem Suchbegriff.
    // Die Zahlen in den Reitern zeigen, wie viele Treffer es dort gibt.
    private void listeAnzeigen() {
        List<Buchung> trefferHeute = gefiltert(heute);
        List<Buchung> trefferVerspaetet = gefiltert(verspaetet);
        List<Buchung> trefferDemnaechst = gefiltert(demnaechst);
        reiterHeute.setLabel("Heute (" + trefferHeute.size() + ")");
        reiterVerspaetet.setLabel("Verspätet (" + trefferVerspaetet.size() + ")");
        reiterDemnaechst.setLabel("Demnächst (" + trefferDemnaechst.size() + ")");

        liste.removeAll();
        Tab gewaehlt = reiter.getSelectedTab();
        if (gewaehlt == reiterVerspaetet) {
            karten(trefferVerspaetet, true, "Keine verspäteten Anreisen.");
        } else if (gewaehlt == reiterDemnaechst) {
            karten(trefferDemnaechst, false, "In den nächsten " + VORSCHAU_TAGE + " Tagen reist niemand an.");
        } else {
            karten(trefferHeute, true, "Heute reist niemand (mehr) an.");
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

    // Eine Karte pro Buchung, oder ein Hinweis, wenn die Liste leer ist.
    // eincheckbar = false: Vorschau, nur zur Info, ohne Knopf.
    private void karten(List<Buchung> buchungen, boolean eincheckbar, String leerText) {
        if (buchungen.isEmpty()) {
            Paragraph leer = new Paragraph(suche.getValue().isBlank() ? leerText : "Keine Treffer für die Suche.");
            leer.addClassName("nebentext");
            liste.add(leer);
            return;
        }
        LocalDate heuteDatum = LocalDate.now();
        for (Buchung buchung : buchungen) {
            // Die Anreise steht groß im Datumsblock, hier nur noch Abreise und Nächte.
            String details = "Buchung " + buchung.getBuchungsNr() + " · bis "
                    + buchung.getAbreise().format(Anzeigebausteine.KURZES_DATUM)
                    + " · " + Anzeigebausteine.naechte(buchung.anzahlNaechte());
            VerticalLayout anreise = Anzeigebausteine.datumsBlock("Anreise", buchung.getAnreise(), heuteDatum);
            if (eincheckbar) {
                liste.add(RezeptionBausteine.gastKarte(buchung, details, anreise,
                        zimmerStatus(buchung.getZimmer()), knopf(buchung)));
            } else {
                liste.add(RezeptionBausteine.gastKarte(buchung, details, anreise,
                        Anzeigebausteine.status("ab Anreisetag", Anzeigebausteine.NEUTRAL), null));
            }
        }
    }

    // Expliziter Knopf pro Gast: "Check-in" bei bereitem Zimmer, sonst "Ersatzzimmer" (E1).
    // Beide öffnen zuerst den Dialog zum Abgleichen der Gästedaten (Schritt 3).
    private Button knopf(Buchung buchung) {
        if (checkinService.istBezugsfertig(buchung.getZimmer())) {
            Button einchecken = new Button("Check-in", VaadinIcon.ARROW_RIGHT.create(), event -> dialogOeffnen(buchung));
            einchecken.setIconAfterText(true);
            return einchecken;
        }
        return new Button("Ersatzzimmer", event -> dialogOeffnen(buchung));
    }

    // Einheitliche Statusanzeige für das gebuchte Zimmer.
    // Der genaue Grund (z. B. Sperrgrund) steht im Tooltip.
    private Badge zimmerStatus(Zimmer zimmer) {
        if (checkinService.istBezugsfertig(zimmer)) {
            return Anzeigebausteine.status("✓ Bereit", Anzeigebausteine.GRUEN);
        }
        Badge badge;
        if (zimmer.istGesperrt()) {
            badge = Anzeigebausteine.status("Gesperrt", Anzeigebausteine.ROT);
        } else if (zimmer.istBelegt()) {
            badge = Anzeigebausteine.status("Belegt", Anzeigebausteine.ROT);
        } else {
            badge = Anzeigebausteine.status("Reinigung offen", Anzeigebausteine.ORANGE);
        }
        badge.getElement().setAttribute("title", "Zimmer " + zimmer.getZimmerNr() + " ist "
                + checkinService.grundNichtBezugsfertig(zimmer));
        return badge;
    }

    // Schritt 3: Bestätigungsdialog für die gewählte Buchung.
    // Die Buchung wird neu geladen, damit Gast- und Zimmerdaten aktuell sind.
    private void dialogOeffnen(Buchung angeklickt) {
        Buchung buchung;
        try {
            buchung = checkinService.ladeBuchung(angeklickt.getBuchungsNr());
        } catch (IllegalArgumentException fehler) {
            zeigeFehler(fehler.getMessage());
            datenLaden();
            return;
        }
        boolean bezugsfertig = checkinService.istBezugsfertig(buchung.getZimmer());
        String grund = checkinService.grundNichtBezugsfertig(buchung.getZimmer());
        new CheckinDialog(buchung, bezugsfertig, grund,
                () -> einchecken(buchung, null),
                () -> ersatzzimmerAnbieten(buchung)).open();
    }

    // E1: Ersatzzimmer anbieten (Schritt 5 und 6).
    private void ersatzzimmerAnbieten(Buchung buchung) {
        List<Zimmer> ersatz = checkinService.findeErsatzzimmer(buchung.getBuchungsNr(), LocalDate.now());
        new ErsatzzimmerDialog(buchung, ersatz, zimmer -> einchecken(buchung, zimmer)).open();
    }

    // Schritt 5 bzw. E1 Schritt 7: Check-in durchführen und die Zimmernummer melden.
    // ersatzzimmer = null → gebuchtes Zimmer.
    private void einchecken(Buchung buchung, Zimmer ersatzzimmer) {
        try {
            Buchung eingecheckt = checkinService.einchecken(buchung.getBuchungsNr(), ersatzzimmer, LocalDate.now());
            zeigeErfolg(eingecheckt.getGast().getVollerName() + " ist eingecheckt. Zimmer "
                    + eingecheckt.getZimmer().getZimmerNr());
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
