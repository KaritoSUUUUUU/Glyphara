package fr.glyphara.menus;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.logging.Logger;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import fr.glyphara.noyau.Textes;
import net.kyori.adventure.text.Component;

/** Dessine les menus en coffre, et protege tous nos coffres : rien n'y entre, rien n'en sort. */
public final class Coffres implements Listener {
    /**
     * Un menu en preparation. Deux sortes de fond : un dessin complet, fait pour ce menu, ou la fenetre de calcaire ou chaque objet pose creuse sa case.
     * Sans le pack de Nexo, un coffre ordinaire.
     */
    static final class Coffre implements InventoryHolder {
        private final int lignes;
        private final Component titre;
        /** Balises du dessin complet ou de la fenetre, null sans fond. */
        private final String fond;
        private final boolean enPieces;
        private final Map<Integer, ItemStack> objets = new HashMap<>();
        private final Map<Integer, String> actions = new HashMap<>();
        /** Cases dont le clic droit et Maj + clic font autre chose. */
        private final Map<Integer, String[]> autres = new HashMap<>();
        private final List<FondNexo.Piece> pieces = new ArrayList<>();
        private Inventory vue;

        private Coffre(int lignes, Component titre, String fond, boolean enPieces) {
            this.lignes = lignes;
            this.titre = titre;
            this.fond = fond;
            this.enPieces = enPieces;
        }

        @Override
        public Inventory getInventory() {
            return vue;
        }

        int taille() {
            return lignes * 9;
        }

        boolean avecFond() {
            return fond != null;
        }

        /** @param action null pour un objet qui ne fait rien */
        void poser(int ou, ItemStack objet, String action) {
            vide(ou);
            mettre(ou, objet, action);
        }

        /** Trois clics, trois actions : simple, droit, Maj + clic. */
        void poser(int ou, ItemStack objet, String simple, String droit, String maj) {
            poser(ou, objet, simple);
            autres.put(ou, new String[] {droit, maj});
        }

        private String action(int ou, ClickType clic) {
            String[] a = autres.get(ou);
            return a == null || !clic.isShiftClick() && !clic.isRightClick() ? actions.get(ou) : a[clic.isShiftClick() ? 1 : 0];
        }

        /** Quelques mots graves dans le fond. Rien sans le pack : ils ne doivent pas etre le seul endroit ou lire quelque chose. @param nom voir charte.py > LIBELLES */
        void libelle(int ou, int cases, String nom) {
            if (enPieces) pieces.add(new FondNexo.Piece("libelle_" + nom, ou, cases));
        }

        /** Une case creusee, sans objet. */
        void vide(int ou) {
            if (enPieces) pieces.add(new FondNexo.Piece("case", ou, 1));
        }

        /** Comme poser, dans une case de basalte : ce qui mene ailleurs. */
        void sombre(int ou, ItemStack objet, String action) {
            if (enPieces) pieces.add(new FondNexo.Piece("case_sombre", ou, 1));
            mettre(ou, objet, action);
        }

        /** Un bouton dessine, dont toutes les cases repondent. Sans fond, l'objet seul, au milieu. @param nom voir charte.py > BOUTONS */
        void bouton(int ou, int cases, String nom, ItemStack objet, String action) {
            if (!enPieces) {
                mettre(ou + cases / 2, objet, action);
                return;
            }
            pieces.add(new FondNexo.Piece("bouton_" + nom, ou, cases));
            for (int i = 0; i < cases; i++) mettre(ou + i, invisible(objet), action);
        }

        /** Derniere ligne d'un dessin complet : retour a gauche, achat a droite. Avec le fond, les deux boutons y sont dessines et toutes leurs cases repondent. */
        void pied(int debut, ItemStack retour, ItemStack achat, String action) {
            if (fond == null) {
                poser(debut + 1, retour, "menus");
                poser(debut + 5, achat, action);
                return;
            }
            for (int i = 0; i < 9; i++) poser(debut + i, invisible(i < 3 ? retour : achat), i < 3 ? "menus" : action);
        }

        private void mettre(int ou, ItemStack objet, String action) {
            objets.put(ou, objet);
            if (action != null) actions.put(ou, action);
        }

        void ouvrir(Player p) {
            vue = Bukkit.createInventory(this, taille(), fond == null ? titre : Component.text(fond + FondNexo.balises(pieces)).append(titre));
            objets.forEach(vue::setItem);
            p.openInventory(vue);
        }
    }

    /** Ticks pendant lesquels un second clic ne compte pas : un double clic ouvrait deux fois la page, et disait deux fois le meme message. */
    static final int PAUSE = 5;

    private final Plugin plugin;
    private final PackNexo pack;
    private final BiConsumer<Player, String> faire;
    private final Map<UUID, Integer> clics = new HashMap<>();

    /** @param faire recoit le joueur et l'action de la case cliquee, une fois le clic termine */
    public Coffres(Plugin plugin, PackNexo pack, BiConsumer<Player, String> faire) {
        this.plugin = plugin;
        this.pack = pack;
        this.faire = faire;
    }

    /** @param base dessin complet de ce menu, null sans le pack */
    static Coffre dessine(int lignes, Component titre, String base) {
        return new Coffre(lignes, titre, base == null ? null : FondNexo.balises(base), false);
    }

    /** La fenetre de calcaire, ou un coffre ordinaire sans le pack. De 3 a 6 lignes. */
    static Coffre fenetre(int lignes, String titre, boolean avecPack, Logger log) {
        boolean fond = avecPack && FondNexo.fenetreChargee(lignes, log);
        return new Coffre(lignes, Component.text(titre, Textes.ENCRE), fond ? FondNexo.balises(FondNexo.fenetre(lignes)) : null, fond);
    }

    /** Ferme un de nos coffres. Une page ouverte derriere un coffre resterait cachee. */
    public static void fermer(Player p) {
        if (ouvert(p)) p.closeInventory();
    }

    public static boolean ouvert(Player p) {
        return p.getOpenInventory().getTopInventory().getHolder(false) instanceof Coffre;
    }

    /** Cases de n entrees : lignes de 4 au plus, centrees, une case vide entre deux. La premiere ligne du coffre reste vide. */
    static List<Integer> cases(int n) {
        return cases(n, 4);
    }

    /** @param large entrees par ligne, 5 au plus : c'est toute la largeur */
    static List<Integer> cases(int n, int large) {
        List<Integer> r = new ArrayList<>();
        int lignes = (n + large - 1) / large, reste = n;
        for (int l = 0; l < lignes; l++) {
            int ici = (reste + lignes - l - 1) / (lignes - l);
            for (int i = 0; i < ici; i++) r.add(9 * (l + 1) + 5 - ici + 2 * i);
            reste -= ici;
        }
        return r;
    }

    public void ouvrir(Player p, Menu m) {
        List<Entree> l = m.entrees().stream().filter(x -> x.visible("coffre")).toList();
        List<Integer> cases = cases(l.size(), l.size() > 8 ? 5 : 4);
        int lignes = cases.getLast() / 9 + 2, pied = 9 * (lignes - 1);
        Coffre c = fenetre(lignes, m.titre(), pack.charge(p), plugin.getLogger());
        for (int i = 0; i < l.size(); i++) {
            Entree x = l.get(i);
            String titre = m.id().equals(Menu.TUTORIEL) || m.id().equals(Menu.REGLES) ? (i + 1) + ". " + x.titre() : x.titre();
            c.poser(cases.get(i), objet(x.icone(), titre, x.texte()), x.action().isEmpty() ? null : x.action());
        }
        switch (m.id()) {
            case Menu.REGLES -> c.bouton(pied + 1, 7, "accepter", objet(Material.LIME_DYE, m.mots().get("accepter"), ""), "accepter");
            case Menu.TUTORIEL -> c.bouton(pied + 2, 5, "partir", objet(Material.LIME_DYE, m.mots().get("fin"), ""), "depart");
            default -> c.bouton(pied + 3, 3, "fermer", objet(Material.BARRIER, m.mots().get("fermer"), ""), "fermer");
        }
        c.ouvrir(p);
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

    /** Une case de niveau ou de palier. @param etat passe, actuel ou futur */
    static ItemStack niveau(int n, String etat, String titre, String texte, boolean avecImages) {
        ItemStack o = objet(etat.equals("passe") ? Material.GREEN_STAINED_GLASS_PANE : etat.equals("actuel") ? Material.LIME_STAINED_GLASS_PANE : Material.GRAY_STAINED_GLASS_PANE, titre, texte);
        if (!avecImages) o.setAmount(n);
        return dessin(o, "niveau_" + n + "_" + etat, avecImages);
    }

    /** Remplace l'image de l'objet par une des notres, quand le joueur a le pack. @param nom voir charte.py > menus_nexo */
    static ItemStack dessin(ItemStack o, String nom, boolean avecImages) {
        if (avecImages) o.editMeta(m -> m.setItemModel(new NamespacedKey("glyphara", "menu/" + nom)));
        return o;
    }

    /** L'objet garde son infobulle, son image est dans le fond. */
    static ItemStack invisible(ItemStack o) {
        ItemStack i = o.clone();
        i.editMeta(m -> m.setItemModel(NamespacedKey.minecraft("air")));
        return i;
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
        String action = e.getClickedInventory() == c.vue ? c.action(e.getSlot(), e.getClick()) : null;
        if (action == null || !(e.getWhoClicked() instanceof Player p)) return;
        int maintenant = Bukkit.getCurrentTick();
        if (maintenant - clics.getOrDefault(p.getUniqueId(), maintenant - PAUSE) < PAUSE) return;
        clics.put(p.getUniqueId(), maintenant);
        p.playSound(p, org.bukkit.Sound.UI_BUTTON_CLICK, .4f, 1f);
        // au tick suivant : pendant le clic, le jeu ne laisse pas fermer un coffre proprement
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (p.isConnected()) faire.accept(p, action);
        });
    }

    @EventHandler
    public void depart(PlayerQuitEvent e) {
        clics.remove(e.getPlayer().getUniqueId());
    }

    @EventHandler
    public void glisse(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder(false) instanceof Coffre) e.setCancelled(true);
    }
}
