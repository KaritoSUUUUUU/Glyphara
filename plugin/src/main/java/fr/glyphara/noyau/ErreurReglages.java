package fr.glyphara.noyau;

import java.util.List;

/** Un ou plusieurs fichiers de reglages invalides. Toutes les erreurs sont donnees d'un coup. */
public final class ErreurReglages extends Exception {
    private final transient List<String> erreurs;

    public ErreurReglages(List<String> erreurs) {
        super(String.join(" ; ", erreurs));
        this.erreurs = List.copyOf(erreurs);
    }

    public List<String> erreurs() {
        return erreurs;
    }
}
