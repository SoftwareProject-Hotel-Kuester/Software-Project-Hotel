// Simon
package com.hsbi.hotelverwaltung.design;

import com.hsbi.hotelverwaltung.domain.Belegungsart;
import com.hsbi.hotelverwaltung.domain.Zimmerklasse;
import com.hsbi.hotelverwaltung.gaesteportal.DatumUndPreisFormat;
import com.hsbi.hotelverwaltung.gaesteportal.GaesteportalLayout;
import com.hsbi.hotelverwaltung.preis.Preis;
import com.hsbi.hotelverwaltung.preis.PreisService;
import com.hsbi.hotelverwaltung.zimmersuche.ZimmersucheView;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Image;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.auth.AnonymousAllowed;

import java.time.LocalDate;

// Startseite der Hotel-Website (Design "Schlosspark"). Hier landen Besucher und Gäste zuerst.
// Sie stellt das Hotel vor und führt mit "Verfügbarkeit prüfen" in die Zimmersuche (UC16).
// Die Preise kommen aus der Preisverwaltung (UC03), damit sie immer aktuell sind.
//
// @Route: erreichbar unter http://localhost:8080/hotel, im Rahmen der Website (GaesteportalLayout).
// @AnonymousAllowed: Die Seite darf jeder sehen, auch ohne Anmeldung.
@Route(value = "hotel", layout = GaesteportalLayout.class)
@PageTitle("Hotel Sparrenhof | Schlosshotel in Bielefeld")
@AnonymousAllowed
public class HotelseiteView extends Div {

    private final PreisService preisService;

    // Baut die Seite von oben nach unten. Spring übergibt den PreisService automatisch.
    public HotelseiteView(PreisService preisService) {
        this.preisService = preisService;
        addClassName("hotelseite");
        add(titelbild(), zimmerBereich(), lageBereich(), aufenthaltBereich());
    }

    // Großes Foto der Sparrenburg mit Begrüßung und dem Button zur Zimmersuche.
    private Div titelbild() {
        Div text = new Div(ueberschrift("Schlosshotel unter der Sparrenburg"),
                new H1("Ankommen, wo Geschichte wohnt"),
                new Paragraph("Historische Mauern, moderne Zimmer und der Blick über den Teutoburger Wald. "
                        + "Mitten in Bielefeld und doch ganz für sich."),
                zurZimmersuche("Verfügbarkeit prüfen"));
        text.addClassName("hero-text");
        Div titelbild = new Div(text);
        titelbild.addClassNames("titelbild", "hero");
        return titelbild;
    }

    // Abschnitt "Zimmer & Suiten" mit einer Karte je Zimmerklasse.
    private Div zimmerBereich() {
        Div karten = new Div(
                zimmerkarte(Zimmerklasse.ECONOMY, "Gemütlich und durchdacht, ideal für kurze Aufenthalte."),
                zimmerkarte(Zimmerklasse.STANDARD, "Mehr Raum, Sitzecke und Blick in den Burgpark."),
                zimmerkarte(Zimmerklasse.PREMIUM, "Großzügige Suite mit Sitzecke, für besondere Tage."));
        karten.addClassName("zimmer-raster");
        return abschnitt("Zimmer & Suiten", "Drei Kategorien, ein Haus", karten);
    }

    // Eine Karte mit Foto, Name, Beschreibung und Preis.
    // "ab" ist der heutige Preis für das Einzelzimmer, weil es in jeder Klasse das günstigste ist.
    // Bekommt: die Zimmerklasse und einen kurzen Text. Gibt die fertige Karte zurück.
    private Div zimmerkarte(Zimmerklasse klasse, String beschreibung) {
        Image foto = new Image("/images/Zimmerfotos/" + klasse.name().toLowerCase() + "-doppel.jpg",
                klasse.getBezeichnung());

        Preis preis = preisService.preisAmTag(klasse, Belegungsart.EINZEL, LocalDate.now());
        String preisText = "Preis auf Anfrage";
        if (preis != null) {
            preisText = "ab " + DatumUndPreisFormat.preis(preis.getNachtpreis()) + " pro Nacht";
        }

        Div inhalt = new Div(ueberschrift(klasse.getBezeichnung()), new H3(klasse.getBezeichnung() + "-Zimmer"),
                new Paragraph(beschreibung), new Span(preisText), zurZimmersuche("Prüfen"));
        Div karte = new Div(foto, inhalt);
        karte.addClassName("zimmerkarte");
        return karte;
    }

    // Abschnitt "Lage": Winterfoto der Burg und ein kurzer Text.
    private Div lageBereich() {
        Image foto = new Image("/images/sparrenburg-winter.jpg", "Sparrenburg im Winter");
        Div text = new Div(ueberschrift("Lage"), new H2("800 Jahre Burg, fünf Minuten zur Altstadt"),
                new Paragraph("Der Sparrenhof liegt direkt am Burgpark. Spazierwege, Aussichtsturm "
                        + "und die Bielefelder Altstadt erreichen Sie zu Fuß."));
        Div lage = new Div(foto, text);
        lage.addClassName("lage");
        return lage;
    }

    // Abschnitt "Ihr Aufenthalt": vier Dinge, die Gäste in unserem System selbst erledigen können.
    private Div aufenthaltBereich() {
        Div merkmale = new Div(
                merkmal(VaadinIcon.CALENDAR, "Online buchen", "Zimmer suchen und sofort buchen"),
                merkmal(VaadinIcon.EDIT, "Selbst ändern", "Buchungen ändern oder stornieren"),
                merkmal(VaadinIcon.BED, "Zimmerreinigung", "täglich oder nach Wunsch"),
                merkmal(VaadinIcon.USER, "Gästekonto", "alle Buchungen im Blick"));
        merkmale.addClassName("merkmale");
        return abschnitt("Ihr Aufenthalt", "Alles mit wenigen Klicks", merkmale);
    }

    // Ein Merkmal mit Symbol, Titel und kurzem Text.
    private Div merkmal(VaadinIcon symbol, String titel, String text) {
        Div merkmal = new Div(symbol.create(), new H3(titel), new Paragraph(text));
        merkmal.addClassName("merkmal");
        return merkmal;
    }

    // Ein Abschnitt mit kleiner Überschrift, großem Titel und Inhalt darunter.
    private Div abschnitt(String klein, String titel, Component inhalt) {
        Div abschnitt = new Div(ueberschrift(klein), new H2(titel), inhalt);
        abschnitt.addClassName("abschnitt");
        return abschnitt;
    }

    // Kleine Überschrift in Gold und Großbuchstaben über einem Titel.
    private Span ueberschrift(String text) {
        Span ueberschrift = new Span(text);
        ueberschrift.addClassName("eyebrow");
        return ueberschrift;
    }

    // Button, der die Zimmersuche öffnet (UC16).
    private Button zurZimmersuche(String text) {
        return new Button(text, VaadinIcon.SEARCH.create(), klick -> UI.getCurrent().navigate(ZimmersucheView.class));
    }
}
