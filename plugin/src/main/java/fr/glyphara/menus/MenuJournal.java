package fr.glyphara.menus;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import fr.glyphara.donnees.Joueur;
import fr.glyphara.histoire.Chapitre;
import fr.glyphara.histoire.Chapitre.Besoin;
import fr.glyphara.histoire.Chapitre.Etape;
import fr.glyphara.histoire.Chapitre.Rencontre;
import fr.glyphara.histoire.Progression;
import fr.glyphara.histoire.ReglagesHistoire;
import fr.glyphara.noyau.Textes;

/** Le journal en coffre : les parties a gauche, l'etape en cours a droite. */
public final class MenuJournal {
    private MenuJournal() { }

    /** @param e null une fois le chapitre fini. @param reuni ce que le joueur a sur lui, pour une livraison */
    public static void ouvrir(Player p, ReglagesHistoire r, Joueur j, Chapitre c, Etape e, Map<Besoin, Integer> reuni, boolean avecPack, Logger log) {
        Coffres.Coffre k = Coffres.fenetre(4, c.titre(), avecPack, log);
        int ou = 9;
        for (PagesHistoire.Partie x : PagesHistoire.parties(r, c, e)) {
            ItemStack o = Coffres.objet(x.etat().equals("faite") ? Material.LIME_DYE : x.etat().equals("ici") ? Material.WRITABLE_BOOK : Material.GRAY_DYE, x.nom(), x.texte() + ".");
            if (x.etat().equals("apres")) k.sombre(ou++, o, null);
            else k.poser(ou++, o, null);
        }
        List<String> detail = new ArrayList<>(List.of(e == null ? r.mot("fin-texte") : e.aide()));
        if (e != null && e.argent() > 0) detail.add("`" + Textes.remplir(r.mot("recompense"), "montant", Textes.nombre(e.argent())) + "`");
        k.poser(14, Coffres.objet(Material.COMPASS, e == null ? r.mot("fin-titre") : e.but(), detail.stream().filter(x -> !x.isEmpty()).toList()), null);
        ou = 15;
        for (ItemStack o : details(r, j, c, e, reuni)) k.poser(ou++, o, null);
        k.poser(20, Coffres.objet(Material.OAK_DOOR, r.mot("village"), "`/hub`"), "hub");
        k.poser(22, Coffres.objet(Material.GRASS_BLOCK, r.mot("ile"), "`/ile`"), "ile");
        if (Valeurs.connus(r, j).containsValue("vu")) k.poser(24, Coffres.objet(Material.PLAYER_HEAD, r.mot("rencontres"), "`/wiki personnages`"), "wiki-coffre:personnages");
        k.bouton(30, 3, "fermer", Coffres.objet(Material.BARRIER, r.mot("fermer"), ""), "fermer");
        k.ouvrir(p);
    }

    private static List<ItemStack> details(ReglagesHistoire r, Joueur j, Chapitre c, Etape e, Map<Besoin, Integer> reuni) {
        List<ItemStack> l = new ArrayList<>();
        if (e == null) return l;
        if (e.livraison() != null) {
            for (Besoin b : e.livraison().besoins()) l.add(compte(r, b.icone(), b.nom(), Math.min(b.nombre(), reuni.getOrDefault(b, 0)), b.nombre()));
        } else if (e.genre() == Chapitre.Genre.FAIRE) {
            Material m = switch (e.geste()) {
                case BOIS -> Material.OAK_LOG;
                case GENERATEUR -> Material.COBBLESTONE;
                case POUSSE -> Material.OAK_SAPLING;
            };
            l.add(compte(r, m, e.but(), Progression.fait(j, c, e), e.nombre()));
        } else if (Progression.but(e) > 0) {
            for (Rencontre x : e.rencontres()) {
                boolean fait = Progression.rencontre(j, c, e, x);
                l.add(Coffres.objet(fait ? Material.LIME_DYE : Material.PAPER, x.but(), r.mot(fait ? "salue" : "pas-salue") + "."));
            }
        }
        return l;
    }

    private static ItemStack compte(ReglagesHistoire r, Material m, String nom, int a, int but) {
        return Coffres.nombre(Coffres.objet(m, nom + " : " + a + " / " + but, a == but ? r.mot("reuni") : Textes.remplir(r.mot("manque"), "n", but - a)), a);
    }
}
