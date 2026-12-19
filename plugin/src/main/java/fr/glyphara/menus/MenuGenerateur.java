package fr.glyphara.menus;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import fr.glyphara.iles.Generateur;
import fr.glyphara.noyau.Textes;
import fr.glyphara.wiki.ReglagesWiki.Minerai;
import net.kyori.adventure.text.Component;

/**
 * Menu du generateur, 9 x 6 : les niveaux, les taux d'aujourd'hui, ceux du niveau suivant, puis Retour et Ameliorer.
 * Une colonne par minerai, la quantite est le taux. Avec le pack, les libelles et les boutons sont dessines dans le fond.
 */
public final class MenuGenerateur {
    private static final String FOND = "glyphara_generateur";
    private static final int MAINTENANT = 18, ENSUITE = 36, PIED = 45;

    private MenuGenerateur() { }

    /** @param mots textes/generateur.yml */
    public static void ouvrir(Player p, Generateur g, int niveau, long argent, Map<Material, Minerai> minerais, Map<String, String> mots, boolean avecPack, Logger log) {
        Generateur.Niveau ici = g.niveau(niveau), suivant = g.niveau(niveau + 1);
        String nom = suivant == null ? FOND + "_max" : FOND;
        boolean fond = avecPack && FondNexo.charge(nom, log);
        Component titre = Component.text(Textes.remplir(mots.get("titre"), "niveau", niveau), Textes.ENCRE);
        Coffres.Coffre c = Coffres.creer(6, fond ? Component.text(FondNexo.balises(nom)).append(titre) : titre);
        for (Generateur.Niveau n : g.niveaux()) {
            if (n.numero() > 8) break;
            String etat = n.numero() < niveau ? "passe" : n.numero() == niveau ? "actuel" : "futur";
            ItemStack o = Coffres.objet(etat.equals("passe") ? Material.GREEN_STAINED_GLASS_PANE : etat.equals("actuel") ? Material.LIME_STAINED_GLASS_PANE : Material.GRAY_STAINED_GLASS_PANE,
                    Textes.remplir(mots.get("niveau"), "niveau", n.numero()), mots.get("niveau-" + etat));
            if (fond) modele(o, "menu/niveau_" + n.numero() + "_" + etat);
            else o.setAmount(n.numero());
            c.vue.setItem(n.numero() - 1, o);
        }
        ItemStack wiki = Coffres.objet(Material.BOOK, mots.get("wiki"), mots.get("wiki-texte"));
        if (fond) modele(wiki, "menu/wiki");
        placer(c, 8, wiki, "wiki:generateur");
        taux(c, MAINTENANT, ici, minerais, mots);
        if (suivant != null) taux(c, ENSUITE, suivant, minerais, mots);
        ItemStack retour = Coffres.objet(Material.ARROW, mots.get("retour"), ""), monter = suivant == null ? Coffres.objet(Material.GRAY_DYE, mots.get("maximum"), "")
                : Coffres.objet(Material.LIME_DYE, Textes.remplir(mots.get("ameliorer"), "niveau", niveau + 1), gains(ici, suivant, argent, minerais, mots));
        String action = suivant == null ? null : "ameliorer:" + niveau;
        if (!fond) {
            placer(c, PIED + 1, retour, "menus");
            placer(c, PIED + 5, monter, action);
        } else {
            for (ItemStack o : List.of(retour, monter)) o.editMeta(m -> m.setItemModel(NamespacedKey.minecraft("air")));     // le bouton est dans le fond
            for (int i = 0; i < 9; i++) placer(c, PIED + i, i < 3 ? retour : monter, i < 3 ? "menus" : action);
        }
        p.openInventory(c.vue);
    }

    private static void modele(ItemStack o, String nom) {
        o.editMeta(m -> m.setItemModel(new NamespacedKey("glyphara", nom)));
    }

    private static void placer(Coffres.Coffre c, int ou, ItemStack o, String action) {
        c.vue.setItem(ou, o);
        if (action != null) c.actions.put(ou, action);
    }

    private static void taux(Coffres.Coffre c, int debut, Generateur.Niveau n, Map<Material, Minerai> minerais, Map<String, String> mots) {
        int i = debut;
        for (var m : minerais.entrySet()) {
            int t = n.taux(m.getKey());
            if (t > 0) c.vue.setItem(i, Coffres.nombre(Coffres.objet(m.getKey(), Textes.remplir(mots.get("taux"), "nom", m.getValue().nom(), "taux", t), m.getValue().texte()), t));
            i++;
        }
    }

    /** Ce qui augmente au niveau suivant, le prix et l'argent du joueur. */
    static List<String> gains(Generateur.Niveau ici, Generateur.Niveau suivant, long argent, Map<Material, Minerai> minerais, Map<String, String> mots) {
        List<String> r = new ArrayList<>();
        minerais.forEach((m, x) -> {
            int a = ici.taux(m), b = suivant.taux(m);
            if (b > a) r.add(Textes.remplir(mots.get(a == 0 ? "gain-nouveau" : "gain"), "nom", x.nom(), "avant", a, "apres", b));
        });
        r.add("`" + Textes.remplir(mots.get("prix"), "prix", Textes.argent(ici.prixSuivant())) + "`");
        r.add(Textes.remplir(mots.get("argent"), "argent", Textes.argent(argent)));
        return r;
    }
}
