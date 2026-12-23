// Lukas
package com.hsbi.hotelverwaltung.statistik;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.radiobutton.RadioButtonGroup;
import com.vaadin.flow.server.streams.DownloadHandler;
import com.vaadin.flow.server.streams.DownloadResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayInputStream;
import java.time.LocalDateTime;

// Autor: DogaHSBI (Lukas Pohlmann)
// Dialog zum Exportieren der angezeigten Auswertung. Gehört zu UC32 ExportiereAuswertung.
class ExportDialog extends Dialog {

    private static final Logger LOG = LoggerFactory.getLogger(ExportDialog.class);

    private final ExportService exportService;
    private final Statistik statistik;

    private final RadioButtonGroup<Exportformat> format = new RadioButtonGroup<>("Format");
    private final VerticalLayout download = new VerticalLayout();

    ExportDialog(ExportService exportService, Statistik statistik) {
        this.exportService = exportService;
        this.statistik = statistik;

        setHeaderTitle("Auswertung exportieren");

        // Schritt 2: Formate zur Auswahl.
        format.setItems(Exportformat.values());
        format.setItemLabelGenerator(Exportformat::getBezeichnung);
        format.setValue(Exportformat.PDF);
        format.addValueChangeListener(wechsel -> download.removeAll());

        download.setPadding(false);
        add(format, download);

        Button herunterladen = new Button("Herunterladen", klick -> exportieren());
        herunterladen.addThemeVariants(ButtonVariant.PRIMARY);
        getFooter().add(new Button("Schließen", klick -> close()), herunterladen);
    }

    // Schritte 3 bis 5: Datei erzeugen, Download starten, Erfolg melden.
    private void exportieren() {
        download.removeAll();
        Exportformat gewaehlt = format.getValue();
        byte[] datei;
        try {
            // Erst vollständig erzeugen. So bekommt der Browser nie eine halbe Datei (E1).
            datei = exportService.exportiere(statistik, gewaehlt, LocalDateTime.now());
        } catch (ExportException fehler) {
            LOG.error("Export fehlgeschlagen", fehler);
            Notification meldung = Notification.show(fehler.getMessage()
                            + " Bitte erneut versuchen oder ein anderes Format wählen.",
                    5000, Notification.Position.MIDDLE);
            meldung.addThemeVariants(NotificationVariant.ERROR);
            return;
        }

        String name = exportService.dateiname(statistik, gewaehlt);
        Anchor link = new Anchor(DownloadHandler.fromInputStream(anfrage -> new DownloadResponse(
                new ByteArrayInputStream(datei), name, gewaehlt.getInhaltstyp(), datei.length)),
                name + " erneut herunterladen");
        download.add(link);
        // Download sofort starten. Der Link bleibt stehen, falls der Browser ihn blockiert.
        link.getElement().executeJs("setTimeout(() => this.click(), 0)");

        Notification.show("Export erstellt: " + name).addThemeVariants(NotificationVariant.SUCCESS);
    }
}
