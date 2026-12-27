package fr.glyphara.boutique;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.CookingRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.inventory.SmithingTransformRecipe;
import org.bukkit.inventory.StonecuttingRecipe;

import fr.glyphara.boutique.ReglagesBoutique.Article;
import fr.glyphara.noyau.Textes;

/**
 * La regle de la boutique : pour chaque objet, acheter coute strictement plus cher que ce que rapporte la vente. Un prix qui ne la respecte pas
 * n'est pas charge. Vaut aussi pour ce qui se fabrique avec des objets achetes, meme en chaine : toutes les recettes du serveur y passent.
 * Le temps, le combustible et les pertes ne sont pas comptes : le cout trouve est le plus bas possible.
 */
public final class Controle {
    /** Plafond, en pour cent, des bonus de vente prevus (plan, section 3.8). Le compter des maintenant evite de rouvrir une boucle avec les metiers. */
    public static final int BONUS = 15;
    /** Rendus vides par la recette : ils ne coutent donc rien. */
    private static final Set<Material> RENDUS = Set.of(Material.WATER_BUCKET, Material.LAVA_BUCKET, Material.MILK_BUCKET, Material.HONEY_BOTTLE, Material.DRAGON_BREATH);

    /** @param ingredients pour chaque case, les objets acceptes */
    public record Recette(Material resultat, int nombre, List<Set<Material>> ingredients) { }

    /** Ce que le jeu change sans recette : un bloc casse, un seau vide. Au mieux, Fortune comprise. */
    private static final List<Recette> A_LA_MAIN = List.of(casse(Material.CLAY, Material.CLAY_BALL, 4), casse(Material.GRAVEL, Material.FLINT, 1), casse(Material.GLOWSTONE, Material.GLOWSTONE_DUST, 4),
            casse(Material.MELON, Material.MELON_SLICE, 9), casse(Material.SEA_LANTERN, Material.PRISMARINE_CRYSTALS, 5), casse(Material.BOOKSHELF, Material.BOOK, 3), casse(Material.STONE, Material.COBBLESTONE, 1),
            casse(Material.GRASS_BLOCK, Material.DIRT, 1), casse(Material.MYCELIUM, Material.DIRT, 1), casse(Material.SNOW_BLOCK, Material.SNOWBALL, 4), casse(Material.COBWEB, Material.STRING, 1),
            casse(Material.LAVA_BUCKET, Material.BUCKET, 1), casse(Material.LAVA_BUCKET, Material.OBSIDIAN, 1));

    private static Recette casse(Material avant, Material apres, int nombre) {
        return new Recette(apres, nombre, List.of(Set.of(avant)));
    }

    private Controle() { }

    /** @param cout pour obtenir l'objet. @param vente ce qu'il rapporte, sans bonus */
    static boolean sur(double cout, double vente) {
        return cout * 100 > vente * (100 + BONUS);
    }

    /** Ce que coute au mieux chaque objet qu'on peut acheter ou fabriquer, en centimes. Un objet absent demande du travail. */
    public static Map<Material, Double> couts(Map<Material, Long> achats, Collection<Recette> recettes) {
        Map<Material, Double> c = new EnumMap<>(Material.class);
        achats.forEach((m, p) -> c.put(m, (double) p));
        boolean change = true;
        for (int tour = 0; change && tour < 200; tour++) {      // une boucle qui s'enrichit a chaque tour n'a pas de fin : le cout tend vers zero
            change = false;
            for (Recette r : recettes) change |= baisser(c, r, true);
            for (Recette r : A_LA_MAIN) change |= baisser(c, r, false);
        }
        return c;
    }

    /** @param rendus un seau vide revient-il avec le resultat ? */
    private static boolean baisser(Map<Material, Double> c, Recette r, boolean rendus) {
        double total = 0;
        for (Set<Material> choix : r.ingredients()) {
            double moindre = Double.POSITIVE_INFINITY;
            for (Material m : choix) if (c.containsKey(m)) moindre = Math.min(moindre, rendus && RENDUS.contains(m) ? 0 : c.get(m));
            total += moindre;
        }
        double un = total / r.nombre();
        if (un >= c.getOrDefault(r.resultat(), Double.POSITIVE_INFINITY) - 1e-6) return false;
        c.put(r.resultat(), un);
        return true;
    }

    /** Les prix a ne pas charger, avec l'explication pour la console. Vide quand tout est coherent. */
    public static Map<Material, String> refus(ReglagesBoutique b, Collection<Recette> recettes) {
        Map<Material, Long> achats = b.achats();
        Map<Material, Double> c = couts(achats, recettes);
        Map<Material, String> r = new TreeMap<>();
        b.ventes().forEach((m, a) -> {
            long vente = a.formes().get(m);
            Long achat = achats.get(m);
            double cout = c.getOrDefault(m, Double.POSITIVE_INFINITY);
            if (achat != null && !sur(achat, vente)) {
                r.put(m, m + " s'achete " + Textes.prix(achat) + " et se vend " + Textes.prix(vente) + " : l'achat doit couter plus que la vente, bonus de +" + BONUS + " % compris.");
            } else if (!sur(cout, vente)) {
                r.put(m, m + " se vend " + Textes.prix(vente) + " et revient a " + Textes.prix(Math.round(cout)) + " en le fabriquant avec ce que vend la boutique.");
            }
        });
        for (var i : b.interdits()) {
            if (i.objet() != null && (b.ventes().containsKey(i.objet()) || achats.containsKey(i.objet()))) r.put(i.objet(), i.objet() + " a un prix, mais il est dans la liste jamais-vendre.");
        }
        return r;
    }

    /** Un marchand du jeu paie-t-il un objet plus cher que ce que coutent, a la boutique, ceux qu'il demande ? @param demande objet puis nombre */
    public static boolean troc(Map<Material, Double> couts, Map<Material, Article> ventes, Map<Material, Integer> demande, Material recu, int nombre) {
        Article a = ventes.get(recu);
        if (a == null || demande.isEmpty()) return false;
        double cout = 0;
        for (var e : demande.entrySet()) cout += couts.getOrDefault(e.getKey(), Double.POSITIVE_INFINITY) * e.getValue();
        return !sur(cout, (double) a.formes().get(recu) * nombre);
    }

    /** Les recettes du serveur, celles des autres plugins comprises. */
    public static List<Recette> duServeur() {
        List<Recette> l = new ArrayList<>();
        for (Iterator<Recipe> i = Bukkit.recipeIterator(); i.hasNext(); ) {
            Recipe r = i.next();
            List<RecipeChoice> cases = switch (r) {
                case ShapedRecipe x -> {
                    List<RecipeChoice> m = new ArrayList<>();
                    for (String ligne : x.getShape()) for (char c : ligne.toCharArray()) m.add(x.getChoiceMap().get(c));
                    yield m;
                }
                case ShapelessRecipe x -> x.getChoiceList();
                case CookingRecipe<?> x -> List.of(x.getInputChoice());
                case StonecuttingRecipe x -> List.of(x.getInputChoice());
                case SmithingTransformRecipe x -> List.of(x.getTemplate(), x.getBase(), x.getAddition());
                default -> List.of();       // teindre, reparer, recopier : rien ne change de valeur
            };
            List<Set<Material>> ingredients = cases.stream().map(Controle::matieres).filter(s -> !s.isEmpty()).toList();
            // un objet a part, fabrique par un autre plugin : il ne se vend pas, sa recette ne compte pas
            if (!ingredients.isEmpty() && !r.getResult().isEmpty() && r.getResult().isSimilar(new ItemStack(r.getResult().getType()))) l.add(new Recette(r.getResult().getType(), r.getResult().getAmount(), ingredients));
        }
        return l;
    }

    private static Set<Material> matieres(RecipeChoice c) {
        Set<Material> s = new TreeSet<>();
        if (c instanceof RecipeChoice.MaterialChoice m) s.addAll(m.getChoices());
        else if (c instanceof RecipeChoice.ExactChoice e) e.getChoices().forEach(i -> s.add(i.getType()));
        return s;
    }
}
