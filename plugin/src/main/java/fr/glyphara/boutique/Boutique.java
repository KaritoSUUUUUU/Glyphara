package fr.glyphara.boutique;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import fr.glyphara.boutique.ReglagesBoutique.Article;
import fr.glyphara.boutique.ReglagesBoutique.Endroit;
import fr.glyphara.boutique.ReglagesBoutique.Rayon;
import fr.glyphara.compteurs.Compteurs;
import fr.glyphara.compteurs.Type;
import fr.glyphara.iles.Iles;
import fr.glyphara.noyau.Textes;

/**
 * Vend et achete. Tout se fait d'un bloc sur le fil principal : l'argent bouge d'abord, et les objets seulement s'il a bouge.
 * Une vente depuis un menu, ou « tout vendre », ne prend rien dans la barre du bas : seul /vendre vend l'objet tenu en main.
 */
public final class Boutique {
    /** Cases 0 a 8 : la barre du bas. */
    static final int BARRE = 9;

    /** Compte rendu d'un echange. cle : un texte de textes/boutique.yml, valeurs pour ses {mots}. */
    public record Resultat(boolean fait, String cle, Object... valeurs) { }

    /**
     * Ce que le joueur a d'un article.
     *
     * @param nombre   pour un article a vendre, sans compter la barre du bas ; pour un achat, tout ce qu'il a deja
     * @param centimes ce que ce nombre rapporterait
     * @param barre    ce qui reste dans la barre du bas, et ne se vend pas d'ici
     */
    public record Stock(int nombre, long centimes, int barre) {
        static final Stock RIEN = new Stock(0, 0, 0);

        Stock plus(Stock s) {
            return new Stock(nombre + s.nombre, centimes + s.centimes, barre + s.barre);
        }
    }

    private final Supplier<ReglagesBoutique> reglages;
    private final Iles iles;
    private final Compteurs compteurs;

    /** @param reglages la boutique sans les prix refuses, voir Controle */
    public Boutique(Supplier<ReglagesBoutique> reglages, Iles iles, Compteurs compteurs) {
        this.reglages = reglages;
        this.iles = iles;
        this.compteurs = compteurs;
    }

    // ------------------------------------------------------------------------------------------ vendre
    /** Renomme, enchante, use, marque par un plugin, ou dans la liste noire : cet objet n'est pas une marchandise. */
    private boolean special(ItemStack i) {
        return reglages.get().interdits().stream().anyMatch(x -> x.vise(i)) || !i.isSimilar(new ItemStack(i.getType()));
    }

    /** L'article sous lequel cet objet se vend, null s'il ne se vend pas. */
    private Article article(Map<Material, Article> ventes, ItemStack i) {
        Article a = i == null || i.isEmpty() ? null : ventes.get(i.getType());
        return a == null || special(i) ? null : a;
    }

    /** Ce que le joueur a sur lui, par article : ceux des deux sens, en un seul passage. */
    public Map<String, Stock> stocks(Player p) {
        Map<Material, Article> ventes = reglages.get().ventes();
        Map<Material, String> achats = new HashMap<>();
        for (Rayon r : reglages.get().rayons(false)) for (Article a : r.articles()) achats.put(a.objet(), a.cle());
        Map<String, Stock> m = new HashMap<>();
        ItemStack[] sac = p.getInventory().getStorageContents();
        for (int k = 0; k < sac.length; k++) {
            ItemStack i = sac[k];
            if (i == null || i.isEmpty()) continue;
            int n = i.getAmount();
            if (achats.containsKey(i.getType())) m.merge(achats.get(i.getType()), new Stock(n, 0, 0), Stock::plus);
            Article a = article(ventes, i);
            if (a != null) m.merge(a.cle(), k < BARRE ? new Stock(0, 0, n) : new Stock(n, n * a.formes().get(i.getType()), 0), Stock::plus);
        }
        return m;
    }

    /**
     * @param ou     un article, un rayon, ou l'accueil pour tout ce qui se vend
     * @param max    0 pour tout vendre
     * @param entier refuse d'en vendre moins que max
     */
    public Resultat vendre(Player p, Endroit ou, int max, boolean entier) {
        Map<Integer, Integer> prises = new LinkedHashMap<>();
        Map<Material, Article> ventes = reglages.get().ventes();
        ItemStack[] sac = p.getInventory().getStorageContents();
        int reste = max == 0 ? Integer.MAX_VALUE : max;
        boolean barre = false;
        for (int k = 0; k < sac.length && reste > 0; k++) {
            Article a = article(ventes, sac[k]);
            if (a == null || ou.article() != null && !a.cle().equals(ou.article().cle()) || ou.rayon() != null && !ou.rayon().articles().contains(a)) continue;
            if (k < BARRE) {
                barre = true;
                continue;
            }
            int n = Math.min(reste, sac[k].getAmount());
            prises.put(k, n);
            reste -= n;
        }
        if (prises.isEmpty() && marchand(p)) return new Resultat(false, barre ? "rien-barre" : "rien");
        if (entier && reste > 0) return new Resultat(false, "pas-assez", "nombre", max);
        return vendre(p, ventes, prises, ou.article());
    }

    /** L'objet tenu en main, et lui seul. */
    public Resultat vendreMain(Player p) {
        Map<Material, Article> ventes = reglages.get().ventes();
        ItemStack i = p.getInventory().getItemInMainHand();
        if (i.isEmpty()) return new Resultat(false, "main-vide");
        if (special(i)) return new Resultat(false, "special");
        Article a = article(ventes, i);
        if (a == null) return new Resultat(false, "sans-prix");
        return vendre(p, ventes, Map.of(p.getInventory().getHeldItemSlot(), i.getAmount()), a);
    }

    /** @param prises case du sac, puis nombre d'objets a y prendre. @param article null pour en vendre plusieurs */
    private Resultat vendre(Player p, Map<Material, Article> ventes, Map<Integer, Integer> prises, Article article) {
        if (!marchand(p)) return new Resultat(false, "creatif");
        PlayerInventory inv = p.getInventory();
        long total = 0;
        int nombre = 0;
        Map<Article, Long> comptes = new HashMap<>();
        for (var e : prises.entrySet()) {
            ItemStack i = inv.getItem(e.getKey());
            Article a = ventes.get(i.getType());
            long un = a.formes().get(i.getType());
            total += un * e.getValue();
            nombre += e.getValue();
            comptes.merge(a, e.getValue() * Math.max(1, un / a.prix()), Long::sum);      // une botte compte pour neuf bles
        }
        if (!iles.donnerCentimes(p, total)) return new Resultat(false, "echec");
        for (var e : prises.entrySet()) {
            ItemStack i = inv.getItem(e.getKey());
            int garde = i.getAmount() - e.getValue();
            if (garde > 0) i.setAmount(garde);
            inv.setItem(e.getKey(), garde > 0 ? i : null);
        }
        comptes.forEach((a, n) -> compteurs.compter(p, Type.VENTE, a.objet().name(), n));
        return article == null ? new Resultat(true, "vendu-sac", "nombre", Textes.nombre(nombre), "prix", Textes.prix(total))
                : new Resultat(true, "vendu", "nombre", Textes.nombre(nombre), "nom", article.nom(), "prix", Textes.prix(total));
    }

    // ------------------------------------------------------------------------------------------ acheter
    public Resultat acheter(Player p, Article a, int n) {
        if (!marchand(p)) return new Resultat(false, "creatif");
        if (!a.lots().contains(n)) return new Resultat(false, "echec");
        long prix = a.prix() * n, manque = prix - iles.centimes(p);
        if (manque > 0) return new Resultat(false, "trop-cher", "manque", Textes.prix(manque));
        if (place(p.getInventory(), new ItemStack(a.objet())) < n) return new Resultat(false, "sans-place");
        if (!iles.prendreCentimes(p, prix)) return new Resultat(false, "echec");
        for (int reste = n, max = new ItemStack(a.objet()).getMaxStackSize(); reste > 0; reste -= max) {
            // la place vient d'etre comptee : rien ne devrait tomber, mais un objet paye ne disparait jamais
            p.getInventory().addItem(new ItemStack(a.objet(), Math.min(max, reste))).values().forEach(x -> p.getWorld().dropItem(p.getLocation(), x));
        }
        compteurs.compter(p, Type.ACHAT, a.objet().name(), n);
        return new Resultat(true, "achete", "nombre", n, "nom", a.nom(), "prix", Textes.prix(prix));
    }

    private static int place(PlayerInventory inv, ItemStack objet) {
        int n = 0;
        for (ItemStack i : inv.getStorageContents()) {
            if (i == null || i.isEmpty()) n += objet.getMaxStackSize();
            else if (i.isSimilar(objet)) n += Math.max(0, i.getMaxStackSize() - i.getAmount());
        }
        return n;
    }

    private static boolean marchand(Player p) {
        return p.getGameMode() != GameMode.CREATIVE && p.getGameMode() != GameMode.SPECTATOR;
    }
}
