package fr.glyphara.ecran;

import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import fr.glyphara.noyau.Lecteur;
import fr.glyphara.noyau.Textes;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

/**
 * Le tableau a droite de l'ecran et la barre du haut.
 *
 * @param lignes  une ligne dont une {valeur} manque en ce moment disparait : c'est ainsi que « Pas encore d'ile » laisse la place au niveau
 * @param astuces affichees l'une apres l'autre dans {astuce}
 */
public record ReglagesEcran(boolean tableau, boolean barre, String adresse, String site, int astuceSecondes, String titre, String texteBarre, List<String> lignes,
                            String sansIle, List<String> astuces) {
    /** {chapitre} n'a pas encore de valeur : le moteur d'histoire (Lot 5 du plan) la donnera, et sa ligne apparaitra. */
    static final Set<String> VALEURS = Set.of("niveau", "xp", "jauge", "sans-ile", "chapitre", "astuce", "adresse", "site");
    static final Pattern VALEUR = Pattern.compile("\\{([a-z-]+)}");
    /** Le jeu montre 15 lignes au plus. */
    private static final int LIGNES = 15, LARGEUR = 30;

    /** @param config config.yml, qui peut dater d'avant ces reglages */
    public static ReglagesEcran lire(Lecteur config, Lecteur textes) {
        ReglagesEcran r = new ReglagesEcran(config.ouiNon("ecran.tableau", true), config.ouiNon("ecran.barre", true), config.texte("ecran.adresse", "play.karito.fr"),
                config.texte("ecran.site", "karito.fr"), config.entier("ecran.astuce-secondes", 2, 600, 6), textes.texte("titre"), textes.texte("barre"),
                textes.liste("lignes"), textes.texte("sans-ile"), textes.liste("astuces"));
        if (r.lignes.size() > LIGNES) textes.erreur("lignes", r.lignes.size() + " lignes, " + LIGNES + " au plus");
        if (r.astuces.isEmpty()) textes.erreur("astuces", "une commande au moins");
        for (String a : r.astuces) {
            int n = PlainTextComponentSerializer.plainText().serialize(Textes.dessiner(a)).length();
            if (n > LARGEUR) textes.erreur("astuces", n + " caracteres, " + LARGEUR + " au plus : " + a);
        }
        for (String l : java.util.stream.Stream.concat(r.lignes.stream(), java.util.stream.Stream.of(r.texteBarre)).toList()) {
            Matcher m = VALEUR.matcher(l);
            while (m.find()) if (!VALEURS.contains(m.group(1))) textes.erreur("lignes", "valeur inconnue : {" + m.group(1) + "}");
        }
        return r;
    }
}
