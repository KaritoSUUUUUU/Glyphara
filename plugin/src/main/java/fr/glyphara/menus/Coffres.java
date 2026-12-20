package fr.glyphara.menus;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;

import fr.glyphara.noyau.Textes;
import net.kyori.adventure.text.Component;

/** Dessine les menus en coffre, et protege tous nos coffres : rien n'y entre, rien n'en sort. */
public final class Coffres implements Listener {
    static final class Coffre implements InventoryHolder {
        final Map<Integer, String> actions = new HashMap<>();
        Inventory vue;

        @Override
        public Inventory getInventory() {
            return vue;
        }

        /** @param action null pour un objet qui ne fait rien */
        void poser(int ou, ItemStack objet, String action) {
            vue.setItem(ou, objet);
            if (action != null) actions.put(ou, action);
        }

        /** Derniere ligne d'un menu : retour a gauche, achat a droite. Avec un fond, les deux boutons y sont dessines et toutes leurs cases repondent. */
        void pied(int debut, ItemStack retour, ItemStack achat, String action, boolean fond) {
            if (!fond) {
                poser(debut + 1, retour, "menus");
                poser(debut + 5, achat, action);
                return;
            }
            for (ItemStack o : List.of(retour, achat)) o.editMeta(m -> m.setItemModel(NamespacedKey.minecraft("air")));
            for (int i = 0; i < 9; i++) poser(debut + i, i < 3 ? retour : achat, i < 3 ? "menus" : action);
        }
    }

    private final BiConsumer<Player, String> faire;

    /** @param faire recoit le joueur et l'action de la case cliquee */
    public Coffres(BiConsumer<Player, String> faire) {
        this.faire = faire;
    }

    static Coffre creer(int lignes, Component titre) {
        Coffre c = new Coffre();
        c.vue = Bukkit.createInventory(c, lignes * 9, titre);
        return c;
    }

    /** Cases de n entrees : lignes de 4 au plus, centrees, une case vide entre deux. La premiere ligne du coffre reste vide. */
    static List<Integer> cases(int n) {
        List<Integer> r = new ArrayList<>();
        int lignes = (n + 3) / 4, reste = n;
        for (int l = 0; l < lignes; l++) {
            int ici = (reste + lignes - l - 1) / (lignes - l);
            for (int i = 0; i < ici; i++) r.add(9 * (l + 1) + 5 - ici + 2 * i);
            reste -= ici;
        }
        return r;
    }

    /** Cases des noeuds de l'arbre du menu principal, dessine dans un fond de cinq lignes : voir design/interface/fenetre.py. */
    static List<Integer> arbre(int n) {
        List<Integer> r = new ArrayList<>();
        int branches = Fenetre.branches(n);
        for (int b = 0; b < branches; b++) {
            int ici = (n - r.size() + branches - b - 1) / (branches - b), ligne = branches == 1 ? 2 : branches == 2 ? 1 + 2 * b : 2 * b;
            for (int k = 0; k < ici; k++) r.add(9 * ligne + 2 + 2 * k);
        }
        return r;
    }

    /** @param avecPack le joueur a nos images : le menu principal s'ouvre alors en arbre */
    public void ouvrir(Player p, Menu m, boolean avecPack, java.util.logging.Logger log) {
        List<Entree> l = m.entrees().stream().filter(x -> x.visible("coffre")).toList();
        String fond = "glyphara_menus_" + l.size();
        boolean arbre = m.id().equals(Menu.ACCUEIL) && avecPack && FondNexo.charge(fond, log);
        List<Integer> cases = arbre ? arbre(l.size()) : cases(l.size());
        int lignes = arbre ? 5 : cases.getLast() / 9 + 2;
        Component nom = Component.text(m.titre(), Textes.ENCRE);
        Coffre c = creer(lignes, arbre ? Component.text(FondNexo.balises(fond)).append(nom) : nom);
        for (int i = 0; i < l.size(); i++) {
            Entree x = l.get(i);
            String titre = m.id().equals(Menu.TUTORIEL) || m.id().equals(Menu.REGLES) ? (i + 1) + ". " + x.titre() : x.titre();
            c.vue.setItem(cases.get(i), objet(x.icone(), titre, x.texte()));
            if (!x.action().isEmpty()) c.actions.put(cases.get(i), x.action());
        }
        int pied = lignes * 9 - 5;
        switch (m.id()) {
            case Menu.REGLES -> bouton(c, pied, Material.LIME_DYE, m.mots().get("accepter"), "accepter");
            case Menu.TUTORIEL -> bouton(c, pied, Material.LIME_DYE, m.mots().get("fin"), "depart");
            default -> bouton(c, arbre ? pied - 4 : pied, Material.BARRIER, m.mots().get("fermer"), "fermer");
        }
        p.openInventory(c.vue);
    }

    private static void bouton(Coffre c, int ou, Material icone, String titre, String action) {
        c.vue.setItem(ou, objet(icone, titre, ""));
        c.actions.put(ou, action);
    }

    static ItemStack objet(Material icone, String titre, String texte) {
        return objet(icone, titre, List.of(texte));
    }

    /** @param textes un paragraphe par element */
    static ItemStack objet(Material icone, String titre, List<String> textes) {
        ItemStack i = new ItemStack(icone);
        i.editMeta(m -> {
            m.displayName(Textes.objet(titre, Textes.JADE));
            m.lore(textes.stream().flatMap(x -> lignes(x, 38).stream()).map(Coffres::riche).toList());
            m.addItemFlags(ItemFlag.values());
        });
        return i;
    }

    /** Une case de niveau. @param etat passe, actuel ou futur */
    static ItemStack niveau(int n, String etat, String titre, String texte, boolean avecImages) {
        ItemStack o = objet(etat.equals("passe") ? Material.GREEN_STAINED_GLASS_PANE : etat.equals("actuel") ? Material.LIME_STAINED_GLASS_PANE : Material.GRAY_STAINED_GLASS_PANE, titre, texte);
        if (avecImages) modele(o, "menu/niveau_" + n + "_" + etat);
        else o.setAmount(n);
        return o;
    }

    private static void modele(ItemStack o, String nom) {
        o.editMeta(m -> m.setItemModel(new NamespacedKey("glyphara", nom)));
    }

    /** Quantite affichee sur l'objet, jusqu'a 99. Le jeu n'ecrit rien pour 1. */
    static ItemStack nombre(ItemStack i, int n) {
        i.editMeta(m -> m.setMaxStackSize(99));
        i.setAmount(Math.clamp(n, 1, 99));
        return i;
    }

    /** `commande` ressort en laiton. Une commande n'est jamais coupee entre deux lignes. */
    private static Component riche(String ligne) {
        Component c = Component.empty();
        String[] m = ligne.split("`", -1);
        for (int i = 0; i < m.length; i++) if (!m[i].isEmpty()) c = c.append(Textes.objet(m[i], i % 2 == 0 ? Textes.CALCAIRE : Textes.LAITON));
        return c;
    }

    static List<String> lignes(String texte, int max) {
        List<String> r = new ArrayList<>();
        StringBuilder l = new StringBuilder();
        for (String mot : texte.split(" (?=(?:[^`]*`[^`]*`)*[^`]*$)")) {
            boolean ponctuation = mot.matches("[:!?;]");
            if (!l.isEmpty() && l.length() + 1 + mot.length() > max && !ponctuation) {
                r.add(l.toString());
                l.setLength(0);
            }
            if (!l.isEmpty()) l.append(' ');
            l.append(mot);
        }
        if (!l.isEmpty()) r.add(l.toString());
        return r;
    }

    @EventHandler
    public void clic(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder(false) instanceof Coffre c)) return;
        e.setCancelled(true);
        String action = e.getClickedInventory() == c.vue ? c.actions.get(e.getSlot()) : null;
        if (action != null && e.getWhoClicked() instanceof Player p) {
            p.playSound(p, org.bukkit.Sound.UI_BUTTON_CLICK, .4f, 1f);
            faire.accept(p, action);
        }
    }

    @EventHandler
    public void glisse(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder(false) instanceof Coffre) e.setCancelled(true);
    }
}
