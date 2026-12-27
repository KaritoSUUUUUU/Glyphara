package fr.glyphara.donnees;

import java.util.UUID;

/**
 * Ce que Glyphara retient d'une ile. Ses blocs, ses membres et son generateur restent dans le plugin d'iles.
 *
 * @param semaine lundi de la semaine en cours, en jours
 * @param lundi   plus haut niveau jamais atteint avant cette semaine : cacher ses blocs le dimanche ne fait rien gagner le lundi
 * @param record  plus haut niveau jamais atteint
 * @param compte  empreinte de valeurs.yml quand l'ile a ete recomptee, 0 si jamais
 */
public record FicheIle(UUID ile, int palier, long semaine, int lundi, int record, int compte) {
    public FicheIle palier(int p) {
        return new FicheIle(ile, p, semaine, lundi, record, compte);
    }

    /** L'ile vue a ce niveau, cette semaine-la. */
    public FicheIle niveau(long s, int niveau) {
        return new FicheIle(ile, palier, s, s == semaine ? lundi : record, Math.max(record, niveau), compte);
    }

    /**
     * Recomptee : les blocs retrouves n'ont pas ete poses cette semaine. L'ancien record ne compte plus : il a peut-etre ete mesure
     * a une autre echelle, et l'ile devrait le rattraper avant de reapparaitre au classement de la semaine.
     */
    public FicheIle recomptee(int empreinte, int niveau) {
        return new FicheIle(ile, palier, semaine, niveau, niveau, empreinte);
    }

    /** Niveaux gagnes cette semaine. */
    public int gagnes(int niveau) {
        return Math.max(0, niveau - lundi);
    }
}
