package fr.glyphara.menus;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Logger;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import fr.glyphara.noyau.Textes;
import fr.glyphara.paliers.Paliers.Classement;
import fr.glyphara.paliers.Paliers.Rang;
import fr.glyphara.paliers.Paliers.Vue;
import fr.glyphara.paliers.ReglagesPaliers;
import fr.glyphara.paliers.ReglagesPaliers.Manque;
import fr.glyphara.paliers.ReglagesPaliers.Palier;
import fr.glyphara.wiki.Wiki;
import net.kyori.adventure.text.Component;

/**
 * Palier et classement en coffre. Le palier, 9 x 4 : les paliers 2 a 10, puis les conditions a gauche, les gains au milieu et deux raccourcis a droite,
 * puis Retour et Passer. Avec le pack, les libelles et les boutons sont dessines dans le fond : design/interface/charte.py.
 */
public final class MenuPalier {
    private static final String FOND = "glyphara_palier";
    private static final int CONDITIONS = 18, GAINS = 21, RACCOURCIS = 25, PIED = 27;

    private MenuPalier() { }

    /** @param mots textes/palier.yml */
    public static void ouvrir(Player p, Vue v, ReglagesPaliers r, Map<String, String> mots, boolean avecPack, Logger log) {
        String nom = FOND + (v.suivant() == null ? "_max" : v.pret() ? "" : "_attente");
        boolean fond = avecPack && FondNexo.charge(nom, log);
        int ici = v.palier().numero();
        Component titre = Component.text(Textes.remplir(mots.get("titre"), "palier", ici, "nom", v.palier().nom()), Textes.ENCRE);
        Coffres.Coffre c = Coffres.creer(4, fond ? Component.text(FondNexo.balises(nom)).append(titre) : titre);
        for (Palier x : r.paliers()) {
            if (x.numero() == 1) continue;      // donne d'office : neuf cases pour les neuf autres
            String etat = x.numero() < ici ? "passe" : x.numero() == ici ? "actuel" : "futur";
            c.poser(x.numero() - 2, Coffres.niveau(x.numero(), etat, Textes.remplir(mots.get("titre"), "palier", x.numero(), "nom", x.nom()), mots.get("etat-" + etat), fond), "wiki:" + Wiki.cle(x.nom()));
        }
        ItemStack passer;
        if (v.suivant() == null) {
            c.poser(CONDITIONS, Coffres.objet(Material.BEACON, mots.get("dernier-titre"), mots.get("dernier-texte")), null);
            passer = Coffres.objet(Material.GRAY_DYE, mots.get("dernier-titre"), "");
        } else {
            int i = 0;
            for (Manque m : Manque.values()) {
                if (m == (v.suivant().prix() > 0 ? Manque.GENERATEUR : Manque.ARGENT)) continue;       // comme sur la page : le prix, ou le generateur deja paye
                boolean ok = !v.manques().contains(m);
                ItemStack o = Coffres.nombre(Coffres.objet(icone(m), Valeurs.condition(v, m, mots), ok ? mots.get("ok") : "`" + Valeurs.etat(v, m, mots) + "`"), nombre(v, m));
                if (ok) o.editMeta(x -> x.setEnchantmentGlintOverride(true));
                c.poser(CONDITIONS + i++, o, m == Manque.GENERATEUR ? "ameliorations" : m == Manque.NIVEAU ? "wiki:valeurs" : null);
            }
            List<PagesHtml.Gain> gains = PagesHtml.gains(mots, v.palier(), v.suivant());
            for (int k = 0; k < gains.size(); k++) c.poser(GAINS + k, Coffres.nombre(Coffres.objet(gains.get(k).icone(), gains.get(k).titre(), gains.get(k).avant()), gains.get(k).nombre()), null);
            passer = Coffres.objet(v.pret() ? Material.LIME_DYE : Material.GRAY_DYE, Textes.remplir(mots.get("passer"), "palier", ici + 1, "nom", v.suivant().nom()), bouton(v, gains, mots));
        }
        c.poser(RACCOURCIS, Coffres.dessin(Coffres.objet(Material.GOLD_BLOCK, mots.get("valeurs"), ""), "valeur", fond), "wiki:valeurs");
        c.poser(RACCOURCIS + 1, Coffres.dessin(Coffres.objet(Material.SPYGLASS, mots.get("classement"), ""), "classement", fond), "classement");
        c.pied(PIED, Coffres.objet(Material.ARROW, mots.get("retour"), ""), passer, v.suivant() == null ? null : "passer:" + ici, fond);
        p.openInventory(c.vue);
    }

    /** Sous « Passer » : ce qui manque, ou ce qu'on gagne. */
    static List<String> bouton(Vue v, List<PagesHtml.Gain> gains, Map<String, String> mots) {
        List<String> r = new ArrayList<>();
        for (Manque m : v.manques()) {
            String etat = Valeurs.etat(v, m, mots);
            r.add(Valeurs.condition(v, m, mots) + " : `" + etat.substring(0, 1).toLowerCase(Locale.ROOT) + etat.substring(1) + "`");
        }
        if (!r.isEmpty()) return r;
        gains.forEach(g -> r.add(g.titre()));
        r.add("`" + mots.get("clique") + "`");
        return r;
    }

    private static Material icone(Manque m) {
        return switch (m) {
            case GENERATEUR -> Material.LAVA_BUCKET;
            case NIVEAU -> Material.STONE_BRICKS;
            case ARGENT -> Material.GOLD_INGOT;
        };
    }

    /** Ecrit sur l'objet. 1, qui ne s'affiche pas, au-dela de ce que le jeu sait ecrire. */
    private static int nombre(Vue v, Manque m) {
        int n = m == Manque.GENERATEUR ? v.suivant().generateur() : m == Manque.NIVEAU ? v.suivant().niveau() : 1;
        return n > 99 ? 1 : n;
    }

    /** Les niveaux a gauche, la semaine a droite. @param monIle la ligne qui resume l'ile du joueur */
    public static void classement(Player p, Classement k, String monIle, Map<String, String> mots) {
        Coffres.Coffre c = Coffres.creer(6, Component.text(mots.get("titre"), Textes.ENCRE));
        colonne(c, 0, Material.BEACON, mots.get("niveau"), mots.get("valeur-niveau"), k.niveaux(), mots);
        colonne(c, 5, Material.CLOCK, mots.get("semaine"), mots.get("valeur-semaine"), k.semaine(), mots);
        c.poser(47, Coffres.objet(Material.ARROW, mots.get("retour"), ""), "menus");
        c.poser(51, Coffres.objet(Material.GRASS_BLOCK, mots.get("mon-palier"), monIle), "palier");
        p.openInventory(c.vue);
    }

    private static void colonne(Coffres.Coffre c, int gauche, Material icone, String titre, String valeur, List<Rang> l, Map<String, String> mots) {
        c.poser(gauche, Coffres.objet(icone, titre, l.isEmpty() ? mots.get("vide") : ""), null);
        for (int i = 0; i < Math.min(PagesHtml.RANGS, l.size()); i++) {
            Rang r = l.get(i);
            ItemStack o = Coffres.objet(Valeurs.medaille(i + 1), (i + 1) + ". " + r.chef(),
                    List.of("`" + Textes.remplir(valeur, "valeur", Textes.nombre(r.valeur())) + "`", Textes.remplir(mots.get("palier"), "palier", r.palier())));
            c.poser(9 * (1 + i / 4) + gauche + i % 4, Coffres.nombre(o, i + 1), null);
        }
    }
}
