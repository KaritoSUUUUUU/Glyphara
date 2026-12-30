package fr.glyphara.menus;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.logging.Logger;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import fr.glyphara.noyau.Textes;
import fr.glyphara.wiki.Fiche;
import fr.glyphara.wiki.ReglagesAide;
import fr.glyphara.wiki.Wiki;

/** Le wiki en coffre : memes fiches et memes liens que les pages. Ses clics restent en coffre. */
public final class CoffresWiki {
    private final Wiki w;
    private final boolean avecPack;
    private final Logger log;
    private final Predicate<Fiche> connue;

    private CoffresWiki(Wiki w, Predicate<Fiche> connue, boolean avecPack, Logger log) {
        this.w = w;
        this.connue = connue;
        this.avecPack = avecPack;
        this.log = log;
    }

    /** @param connue les fiches que ce joueur peut voir. @param avecPack le joueur a le pack de Nexo */
    public static void ouvrir(Player p, Wiki w, Wiki.Endroit ou, Predicate<Fiche> connue, boolean avecPack, Logger log) {
        CoffresWiki k = new CoffresWiki(w, connue, avecPack, log);
        (ou.categorie() == null ? k.accueil() : ou.fiche() == null ? k.categorie(ou.categorie()) : k.fiche(ou.categorie(), ou.fiche())).ouvrir(p);
    }

    /** @param cle fiche, rubrique, ou vide pour l'accueil du wiki */
    private static String vers(String cle) {
        return "wiki-coffre:" + cle;
    }

    private Coffres.Coffre grille(String titre, int n) {
        return Coffres.fenetre(Coffres.cases(n).getLast() / 9 + 2, titre, avecPack, log);
    }

    private Coffres.Coffre accueil() {
        List<Wiki.Categorie> l = w.categories();
        Coffres.Coffre c = grille(w.mot("titre"), l.size());
        List<Integer> cases = Coffres.cases(l.size());
        for (int i = 0; i < l.size(); i++) {
            var r = l.get(i).rubrique();
            c.poser(cases.get(i), Coffres.objet(r.icone(), r.nom(), List.of(r.texte(), Textes.remplir(w.mot("nombre"), "nombre", l.get(i).fiches().size()))), vers(l.get(i).cle()));
        }
        c.bouton(c.taille() - 6, 3, "fermer", Coffres.objet(Material.BARRIER, w.mot("fermer"), ""), "fermer");
        c.sombre(c.taille() - 1, Coffres.dessin(Coffres.objet(Material.SPYGLASS, w.mot("chercher"), w.mot("chercher-texte")), "chercher", c.avecFond()), null);
        return c;
    }

    private Coffres.Coffre categorie(Wiki.Categorie k) {
        List<Fiche> l = k.fiches().stream().filter(connue).toList();
        Coffres.Coffre c = grille(w.mot("titre") + ", " + k.rubrique().nom(), Math.max(1, l.size()));
        List<Integer> cases = Coffres.cases(l.size());
        if (l.isEmpty()) c.poser(13, Coffres.objet(Material.GRAY_DYE, k.rubrique().nom(), w.textes().phrases().get("personnage-inconnu")), null);
        for (int i = 0; i < l.size(); i++) {
            Fiche f = l.get(i);
            ItemStack o = Coffres.objet(f.icone(), f.titre(), f.court());
            if (f.image().startsWith("n-")) o.setAmount(Integer.parseInt(f.image().substring(2)));
            c.poser(cases.get(i), o, vers(f.cle()));
        }
        c.bouton(c.taille() - 6, 3, "retour", Coffres.objet(Material.ARROW, w.mot("accueil"), ""), vers(""));
        return c;
    }

    private Coffres.Coffre fiche(Wiki.Categorie k, Fiche f) {
        int n = f.barres().size() + f.objets().size() + f.commandes().size();
        Coffres.Coffre c = Coffres.fenetre(n == 0 ? 3 : 5, w.mot("titre") + ", " + f.titre(), avecPack, log);
        List<String> lignes = new ArrayList<>(List.of(f.texte()));
        lignes.addAll(f.faits());
        if (!f.detail().isEmpty()) lignes.add(f.detail() + " :");
        c.poser(n == 0 ? 13 : 4, Coffres.objet(f.icone(), f.titre(), lignes), null);
        int ou = 18 + (9 - Math.min(9, n)) / 2;
        for (Fiche.Barre b : f.barres()) {
            ItemStack o = b.valeur() == 0 ? Coffres.objet(Material.GRAY_STAINED_GLASS_PANE, b.nom() + " : 0 %", "") : Coffres.nombre(Coffres.objet(f.icone(), b.nom() + " : " + b.valeur() + " %", ""), b.valeur());
            c.poser(ou++, o, b.lien() == null ? null : vers(b.lien()));
        }
        for (Fiche.Objet o : f.objets()) {
            c.poser(ou++, Coffres.nombre(Coffres.objet(o.matiere(), o.nom() + " : " + o.valeur().replace("× ", ""), ""), o.nombre()), o.lien().isEmpty() ? null : vers(o.lien()));
        }
        for (ReglagesAide.Commande x : f.commandes()) c.poser(ou++, MenuAide.objet(x), x.action().equals(ReglagesAide.RIEN) ? null : x.faire());
        int pied = c.taille() - 5;
        c.sombre(pied, Coffres.objet(Material.BOOK, k.rubrique().toutes(), ""), vers(k.cle()));
        if (Wiki.feuilleter(k)) {
            Fiche avant = Wiki.voisine(k, f, -1), apres = Wiki.voisine(k, f, 1);
            c.sombre(pied - 2, Coffres.objet(Material.ARROW, "← " + avant.titre(), ""), vers(avant.cle()));
            c.sombre(pied + 2, Coffres.objet(Material.ARROW, apres.titre() + " →", ""), vers(apres.cle()));
        }
        return c;
    }
}
