package fr.glyphara.menus;

import java.util.List;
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
import net.kyori.adventure.text.Component;

/** Palier et classement en coffre. Le palier suit le menu du generateur : les niveaux, les conditions, les gains, puis Retour et Passer. */
public final class MenuPalier {
    private static final String FOND = "glyphara_palier";
    private static final int CONDITIONS = 18, GAINS = 36, PIED = 45;

    private MenuPalier() { }

    /** @param mots textes/palier.yml */
    public static void ouvrir(Player p, Vue v, ReglagesPaliers r, Map<String, String> mots, boolean avecPack, Logger log) {
        String nom = v.suivant() == null ? FOND + "_max" : FOND;
        boolean fond = avecPack && FondNexo.charge(nom, log);
        int ici = v.palier().numero(), premier = Math.clamp(ici - 4, 1, Math.max(1, r.paliers().size() - 7));
        Component titre = Component.text(Textes.remplir(mots.get("dernier"), "palier", ici, "nom", v.palier().nom()), Textes.ENCRE);
        Coffres.Coffre c = Coffres.creer(6, fond ? Component.text(FondNexo.balises(nom)).append(titre) : titre);
        for (int i = 0; i < 8 && premier + i <= r.paliers().size(); i++) {
            Palier x = r.palier(premier + i);
            String etat = x.numero() < ici ? "passe" : x.numero() == ici ? "actuel" : "futur";
            c.poser(i, Coffres.niveau(x.numero(), etat, x.numero() + ". " + x.nom(), mots.get("etat-" + etat), fond), "wiki:" + fr.glyphara.wiki.Wiki.cle(x.nom()));
        }
        c.poser(8, Coffres.objet(Material.KNOWLEDGE_BOOK, mots.get("wiki"), mots.get("wiki-texte")), "wiki:paliers");
        if (v.suivant() != null) {
            int i = 0;
            for (Manque m : Manque.values()) {
                if (m == Manque.ARGENT && v.suivant().prix() == 0) continue;
                boolean ok = !v.manques().contains(m);
                ItemStack o = Coffres.objet(icone(m), Valeurs.condition(v, m, mots), ok ? mots.get("ok") : "`" + Valeurs.etat(v, m, mots) + "`");
                if (ok) o.editMeta(x -> x.setEnchantmentGlintOverride(true));
                c.poser(CONDITIONS + i++, o, m == Manque.GENERATEUR ? "ameliorations" : m == Manque.NIVEAU ? "wiki:valeurs" : null);
            }
            i = 0;
            for (PagesHtml.Gain g : PagesHtml.gains(mots, v.palier(), v.suivant())) c.poser(GAINS + i++, Coffres.objet(g.icone(), g.titre(), g.avant()), null);
        } else {
            c.poser(CONDITIONS, Coffres.objet(Material.BEACON, Textes.remplir(mots.get("dernier"), "palier", ici, "nom", v.palier().nom()), mots.get("dernier-texte")), null);
        }
        c.poser(CONDITIONS + 7, Coffres.objet(Material.GOLD_BLOCK, mots.get("valeurs"), ""), "wiki:valeurs");
        c.poser(CONDITIONS + 8, Coffres.objet(Material.SPYGLASS, mots.get("classement"), ""), "classement");
        ItemStack passer = v.suivant() == null ? Coffres.objet(Material.GRAY_DYE, mots.get("ok"), "")
                : Coffres.objet(v.pret() ? Material.LIME_DYE : Material.GRAY_DYE, Textes.remplir(mots.get("passer"), "palier", ici + 1), v.manques().stream().map(m -> Valeurs.condition(v, m, mots)).toList());
        c.pied(PIED, Coffres.objet(Material.ARROW, mots.get("retour"), ""), passer, v.suivant() == null ? null : "passer:" + ici, fond);
        p.openInventory(c.vue);
    }

    private static Material icone(Manque m) {
        return switch (m) {
            case GENERATEUR -> Material.LAVA_BUCKET;
            case NIVEAU -> Material.GRASS_BLOCK;
            case ARGENT -> Material.GOLD_INGOT;
        };
    }

    /** Les niveaux a gauche, la semaine a droite. @param monIle la ligne qui resume l'ile du joueur */
    public static void classement(Player p, Classement k, String monIle, Map<String, String> mots) {
        Coffres.Coffre c = Coffres.creer(6, Component.text(mots.get("titre"), Textes.ENCRE));
        colonne(c, 0, Material.BEACON, mots.get("niveau"), mots.get("valeur-niveau"), k.niveaux(), mots);
        colonne(c, 5, Material.CLOCK, mots.get("semaine"), mots.get("valeur-semaine"), k.semaine(), mots);
        c.poser(47, Coffres.objet(Material.ARROW, mots.get("retour"), ""), "menus");
        c.poser(51, Coffres.objet(Material.GRASS_BLOCK, monIle, ""), "palier");
        p.openInventory(c.vue);
    }

    private static void colonne(Coffres.Coffre c, int gauche, Material icone, String titre, String valeur, List<Rang> l, Map<String, String> mots) {
        c.poser(gauche, Coffres.objet(icone, titre, l.isEmpty() ? mots.get("vide") : ""), null);
        for (int i = 0; i < Math.min(10, l.size()); i++) {
            Rang r = l.get(i);
            ItemStack o = Coffres.objet(Valeurs.medaille(i + 1), (i + 1) + ". " + r.chef(), List.of("`" + Textes.remplir(valeur, "valeur", r.valeur()) + "`", Textes.remplir(mots.get("palier"), "palier", r.palier())));
            c.poser(9 * (1 + i / 4) + gauche + i % 4, Coffres.nombre(o, i + 1), null);
        }
    }
}
