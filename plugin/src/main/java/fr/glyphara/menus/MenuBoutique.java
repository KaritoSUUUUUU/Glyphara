package fr.glyphara.menus;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import fr.glyphara.boutique.Boutique.Stock;
import fr.glyphara.boutique.ReglagesBoutique;
import fr.glyphara.boutique.ReglagesBoutique.Article;
import fr.glyphara.boutique.ReglagesBoutique.Endroit;
import fr.glyphara.boutique.ReglagesBoutique.Rayon;
import fr.glyphara.noyau.Textes;

/** La boutique en coffre : un accueil de 3 lignes, puis un coffre par rayon. Les prix sont dans les infobulles, les clics vendent ou achetent. */
public final class MenuBoutique {
    /** Colonne du premier rayon d'achat, sur l'accueil : ceux de vente occupent les colonnes 0 a 2. */
    private static final int ACHATS = 4;
    private static final Stock RIEN = new Stock(0, 0, 0);

    private final ReglagesBoutique b;
    private final Map<String, Stock> stocks;
    private final long centimes;
    private final Map<String, String> mots;
    private final boolean avecPack;
    private final Logger log;

    private MenuBoutique(ReglagesBoutique b, Map<String, Stock> stocks, long centimes, Map<String, String> mots, boolean avecPack, Logger log) {
        this.b = b;
        this.stocks = stocks;
        this.centimes = centimes;
        this.mots = mots;
        this.avecPack = avecPack;
        this.log = log;
    }

    /** @param ou un article ouvre son rayon */
    public static void ouvrir(Player p, ReglagesBoutique b, Endroit ou, Map<String, Stock> stocks, long centimes, Map<String, String> mots, boolean avecPack, Logger log) {
        MenuBoutique m = new MenuBoutique(b, stocks, centimes, mots, avecPack, log);
        (ou.rayon() == null ? m.accueil() : m.rayon(ou.rayon())).ouvrir(p);
    }

    private static String vers(String cle) {
        return "boutique-coffre:" + cle;
    }

    private String mot(String cle, Object... valeurs) {
        return Textes.remplir(mots.get(cle), valeurs);
    }

    /** Ce que le joueur a d'un rayon, ou de tous. */
    private Stock somme(List<Rayon> l) {
        int n = 0, barre = 0;
        long prix = 0;
        for (Rayon r : l) for (Article a : r.articles()) {
            Stock s = stocks.getOrDefault(a.cle(), RIEN);
            n += s.nombre();
            prix += s.centimes();
            barre += s.barre();
        }
        return new Stock(n, prix, barre);
    }

    private ItemStack vendreTout(String titre, Stock s) {
        List<String> l = new ArrayList<>(List.of(Valeurs.sac(s.nombre(), mots)));
        if (s.nombre() > 0) l.add("`" + mot("tout") + " : " + Textes.prix(s.centimes()) + "`");
        l.add(mot("sac-barre"));
        return Coffres.objet(Material.LIME_DYE, titre, l);
    }

    private Coffres.Coffre accueil() {
        Coffres.Coffre c = Coffres.fenetre(3, mot("titre"), avecPack, log);
        c.libelle(0, 4, "vente");
        c.libelle(ACHATS, 5, "achat");
        for (boolean vente : new boolean[] {true, false}) {
            int ou = 9 + (vente ? 0 : ACHATS);
            for (Rayon r : b.rayons(vente)) {
                Stock s = somme(List.of(r));
                List<String> l = new ArrayList<>(List.of(mot(vente ? "tu-vends" : "tu-achetes") + ". " + r.texte()));
                if (vente) l.add(s.nombre() == 0 ? mot("rayon-vide") : "`" + mot("rayon-plein", "prix", Textes.prix(s.centimes())) + "`");
                c.poser(ou++, Coffres.objet(r.icone(), r.nom(), l), vers(r.cle()));
            }
        }
        c.bouton(18, 3, "retour", Coffres.objet(Material.ARROW, mot("retour"), ""), "menus");
        c.bouton(21, 6, "tout_vendre", vendreTout(mot("tout-vendre"), somme(b.rayons(true))), "vendre::0");
        return c;
    }

    private Coffres.Coffre rayon(Rayon ici) {
        Coffres.Coffre c = Coffres.fenetre(5, mot("titre") + ", " + ici.nom(), avecPack, log);
        int ou = 0;
        for (Rayon r : b.rayons()) {
            c.sombre(ou++, Coffres.dessin(Coffres.objet(r.icone(), r.nom(), mot(r.vente() ? "tu-vends" : "tu-achetes")), "rayon_" + r.glyphe() + (r == ici ? "_actuel" : ""), c.avecFond()), vers(r.cle()));
        }
        c.sombre(8, Coffres.dessin(Coffres.objet(Material.CHEST, mot("titre"), mot("sous-titre")), "rayon_boutique", c.avecFond()), vers(""));
        c.libelle(9, 5, (ici.vente() ? "clic_vendre" : "clic_acheter") + "_a");
        c.libelle(14, 4, (ici.vente() ? "clic_vendre" : "clic_acheter") + "_b");
        for (int i = 0; i < ici.articles().size(); i++) {
            Article a = ici.articles().get(i);
            int place = 18 + 9 * (i / 5) + 2 + i % 5;
            if (ici.vente()) vendre(c, place, a);
            else acheter(c, place, a);
        }
        c.bouton(36, 3, "retour", Coffres.objet(Material.ARROW, mot("retour"), ""), vers(""));
        if (ici.vente()) c.bouton(39, 6, "rayon", vendreTout(mot("vendre-rayon"), somme(List.of(ici))), "vendre:" + ici.cle() + ":0");
        return c;
    }

    private void vendre(Coffres.Coffre c, int ou, Article a) {
        Stock s = stocks.getOrDefault(a.cle(), RIEN);
        List<String> l = new ArrayList<>(List.of(a.texte(), mot("unite", "prix", Textes.prix(a.prix())) + ", " + mot("a-vendre", "nombre", Textes.nombre(s.nombre()))));
        if (s.nombre() > 0) l.add("`" + mot("tout") + " : " + Textes.prix(s.centimes()) + "`");
        if (s.barre() > 0) l.add(mot("barre", "nombre", Textes.nombre(s.barre())));
        if (!c.avecFond()) l.add(mot("clic-vendre"));
        String soixante = "vendre:" + a.cle() + ":64";
        c.poser(ou, Coffres.nombre(Coffres.objet(a.objet(), a.nom(), l), Math.max(1, s.nombre())), soixante, soixante, "vendre:" + a.cle() + ":0");
    }

    private void acheter(Coffres.Coffre c, int ou, Article a) {
        List<Integer> lots = a.lots();
        List<String> l = new ArrayList<>(List.of(a.texte()));
        for (int n : lots) l.add("`" + mot("lot", "nombre", n) + " : " + Textes.prix(n * a.prix()) + "`");
        l.add(mot("argent", "argent", Textes.prix(centimes)) + ", " + mot("sur-toi", "nombre", Textes.nombre(stocks.getOrDefault(a.cle(), RIEN).nombre())));
        // le fond annonce 1, 16 et 64 : les articles qui se vendent par moins le disent eux-memes
        if (!c.avecFond() || a.paquet() != 64) l.add(mot(a.paquet() == 64 ? "clic-acheter" : a.paquet() == 16 ? "clic-acheter-seize" : "clic-acheter-un"));
        String achat = "acheter:" + a.cle() + ":";
        c.poser(ou, Coffres.objet(a.objet(), a.nom(), l), achat + lots.getFirst(), achat + lots.get(lots.size() / 2), achat + lots.getLast());
    }
}
