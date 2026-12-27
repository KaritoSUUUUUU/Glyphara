package fr.glyphara.menus;

import java.util.ArrayList;
import java.util.List;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import fr.glyphara.noyau.Textes;
import fr.glyphara.wiki.Fiche;
import fr.glyphara.wiki.Wiki;
import net.kyori.adventure.text.Component;

/** Le wiki en coffre : memes fiches et memes liens que les pages. Ses clics restent en coffre. */
public final class CoffresWiki {
    private CoffresWiki() { }

    public static void ouvrir(Player p, Wiki w, Wiki.Endroit ou) {
        Coffres.Coffre c = ou.categorie() == null ? accueil(w) : ou.fiche() == null ? categorie(w, ou.categorie()) : fiche(w, ou.categorie(), ou.fiche());
        p.openInventory(c.vue);
    }

    private static void poser(Coffres.Coffre c, int ou, ItemStack objet, String cle) {
        c.vue.setItem(ou, objet);
        if (cle != null) c.actions.put(ou, "wiki-coffre:" + cle);
    }

    private static Coffres.Coffre grille(String titre, int n) {
        return Coffres.creer(Coffres.cases(n).getLast() / 9 + 2, Component.text(titre, Textes.ENCRE));
    }

    private static Coffres.Coffre accueil(Wiki w) {
        List<Wiki.Categorie> l = w.categories();
        Coffres.Coffre c = grille(w.mot("titre"), l.size());
        List<Integer> cases = Coffres.cases(l.size());
        for (int i = 0; i < l.size(); i++) {
            var r = l.get(i).rubrique();
            poser(c, cases.get(i), Coffres.objet(r.icone(), r.nom(), List.of(r.texte(), Textes.remplir(w.mot("nombre"), "nombre", l.get(i).fiches().size()))), l.get(i).cle());
        }
        int pied = c.vue.getSize() - 5;
        poser(c, pied - 1, Coffres.objet(Material.SPYGLASS, w.mot("chercher"), w.mot("chercher-texte")), null);
        c.vue.setItem(pied + 1, Coffres.objet(Material.BARRIER, w.mot("fermer"), ""));
        c.actions.put(pied + 1, "fermer");
        return c;
    }

    private static Coffres.Coffre categorie(Wiki w, Wiki.Categorie k) {
        Coffres.Coffre c = grille(w.mot("titre") + ", " + k.rubrique().nom(), k.fiches().size());
        List<Integer> cases = Coffres.cases(k.fiches().size());
        for (int i = 0; i < k.fiches().size(); i++) {
            Fiche f = k.fiches().get(i);
            ItemStack o = Coffres.objet(f.icone(), f.titre(), f.court());
            if (f.image().startsWith("n-")) o.setAmount(Integer.parseInt(f.image().substring(2)));
            poser(c, cases.get(i), o, f.cle());
        }
        poser(c, c.vue.getSize() - 5, Coffres.objet(Material.ARROW, w.mot("accueil"), ""), "");
        return c;
    }

    private static Coffres.Coffre fiche(Wiki w, Wiki.Categorie k, Fiche f) {
        int n = f.barres().size() + f.objets().size();
        Coffres.Coffre c = Coffres.creer(n == 0 ? 3 : 5, Component.text(w.mot("titre") + ", " + f.titre(), Textes.ENCRE));
        List<String> lignes = new ArrayList<>(List.of(f.texte()));
        lignes.addAll(f.faits());
        if (!f.detail().isEmpty()) lignes.add(f.detail() + " :");
        poser(c, n == 0 ? 13 : 4, Coffres.objet(f.icone(), f.titre(), lignes), null);
        int ou = 18 + (9 - Math.min(9, n)) / 2;
        for (Fiche.Barre b : f.barres()) {
            ItemStack o = b.valeur() == 0 ? Coffres.objet(Material.GRAY_STAINED_GLASS_PANE, b.nom() + " : 0 %", "") : Coffres.nombre(Coffres.objet(f.icone(), b.nom() + " : " + b.valeur() + " %", ""), b.valeur());
            poser(c, ou++, o, b.lien());
        }
        for (Fiche.Objet o : f.objets()) poser(c, ou++, Coffres.nombre(Coffres.objet(o.matiere(), o.nom() + " : " + o.valeur().replace("× ", ""), ""), o.nombre()), o.lien().isEmpty() ? null : o.lien());
        int pied = c.vue.getSize() - 5;
        poser(c, pied, Coffres.objet(Material.BOOK, k.rubrique().toutes(), ""), k.cle());
        if (k.fiches().size() > 1) {
            Fiche avant = Wiki.voisine(k, f, -1), apres = Wiki.voisine(k, f, 1);
            poser(c, pied - 2, Coffres.objet(Material.ARROW, "← " + avant.titre(), ""), avant.cle());
            poser(c, pied + 2, Coffres.objet(Material.ARROW, apres.titre() + " →", ""), apres.cle());
        }
        return c;
    }
}
