package fr.glyphara.menus;

import static fr.glyphara.menus.PagesHtml.*;

import java.util.List;
import java.util.logging.Logger;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import fr.glyphara.wiki.ReglagesAide;

/** /aide : toutes les commandes des joueurs, par groupe, chacune ouverte d'un clic. */
public final class MenuAide {
    /** Nom de la page. */
    public static final String PAGE = "aide";

    private MenuAide() { }

    /** Une colonne par groupe. */
    static String page(ReglagesAide a) {
        StringBuilder s = new StringBuilder(tete(a.titre(), """
                .stele { left: 52px; top: 34px; width: 920px; height: 508px; padding: 20px 26px; }
                %s.colonnes { display: flex; gap: 12px; margin-top: 14px; }
                .colonne { width: 206px; }
                .colonne h3 { display: flex; align-items: center; gap: 10px; height: 32px; margin-bottom: 8px; font-size: 16px; font-weight: 400; }
                .colonne h3 img { width: 18px; height: 18px; }
                .colonne h3 .niche { width: 32px; height: 32px; }
                .commande { display: block; height: 46px; padding: 0 8px; margin-bottom: 4px; cursor: pointer; white-space: nowrap;
                  background: var(--calcaire-clair); border: 2px solid var(--taille); box-shadow: inset -2px -2px 0 var(--calcaire-ombre); }
                .commande:hover { background: #EDE7D8; border-color: var(--jade); color: #0F6A4B; }
                .commande .doux { display: block; line-height: 18px; }
                """.formatted(ENTETE)));
        s.append("  <div class=\"stele\">\n").append(entete("commande", a.titre(), a.sousTitre())).append("    <div class=\"colonnes\">\n");
        for (ReglagesAide.Groupe g : a.groupes()) {
            s.append("      <div class=\"colonne\"><h3><span class=\"niche\">").append(image("", "g-" + g.glyphe() + "-jade")).append("</span>").append(e(g.nom())).append("</h3>\n");
            for (ReglagesAide.Commande c : g.cliquables()) {
                s.append("        <a class=\"commande\" ").append(action(c.faire())).append(">").append(e(c.commande())).append("<span class=\"doux\">").append(e(c.court())).append("</span></a>\n");
            }
            s.append("      </div>\n");
        }
        return s.append("    </div>\n  </div>\n</body>\n</html>\n").toString();
    }

    /** Une ligne par groupe. */
    public static void ouvrir(Player p, ReglagesAide a, boolean avecPack, Logger log) {
        Coffres.Coffre c = Coffres.fenetre(a.groupes().size() + 2, a.titre(), avecPack, log);
        for (int l = 0; l < a.groupes().size(); l++) {
            ReglagesAide.Groupe g = a.groupes().get(l);
            int ou = 9 * (l + 1);
            c.sombre(ou, Coffres.objet(g.icone(), g.nom(), g.texte()), "wiki-coffre:commandes-" + g.cle());
            for (ReglagesAide.Commande x : g.cliquables()) c.poser(++ou + 1, objet(x), x.faire());
        }
        c.bouton(c.taille() - 6, 3, "fermer", Coffres.objet(Material.BARRIER, a.fermer(), ""), "fermer");
        c.ouvrir(p);
    }

    static org.bukkit.inventory.ItemStack objet(ReglagesAide.Commande c) {
        return Coffres.objet(c.icone(), c.commande(), List.of(c.court() + ".", c.texte()));
    }
}
