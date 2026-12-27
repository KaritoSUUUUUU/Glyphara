package fr.glyphara.menus;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.jar.JarFile;

import org.bukkit.Bukkit;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInputEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.plugin.Plugin;

import ai.resourcepack.ui.MCGUI;
import ai.resourcepack.ui.event.PageClickEvent;
import ai.resourcepack.ui.event.PageCloseEvent;
import ai.resourcepack.ui.event.PageOpenEvent;
import ai.resourcepack.ui.framework.api.CloseReason;
import ai.resourcepack.ui.framework.api.UIFramework;
import ai.resourcepack.ui.framework.api.View;

/**
 * Nos pages dans MC GUI (https://github.com/resourcepack-ai/mcgui, AGPL-3.0), par son API publique seulement : MC GUI n'est ni copie ni modifie.
 * Seule classe, avec IlesSuperior pour les iles, a connaitre un plugin tiers.
 */
public final class PagesMcgui implements Pages, Listener {
    private static final String DOSSIER = "glyphara/";

    /** Ce qui arrive sur nos pages. */
    public interface Ecoute {
        void clic(Player p, String faire);

        /** « Retour » : aucune preuve que la page se voit, la touche suffit. */
        void retour(Player p, String faire);

        /** Le joueur s'est leve de lui-meme. */
        void quittee(Player p);

        /** Une page s'est fermee ou a laisse la place a une autre, quelle qu'en soit la raison. */
        void fermee(Player p);

        /** Espace, devant un dialogue, quand MC GUI ne l'a pas entendu. */
        void espace(Player p);
    }

    private final Plugin plugin;
    private final Ecoute ecoute;
    private final Path dossier;
    /** Joueur, puis pack, puis derniere reponse : MC GUI dit si le pack est charge, pas pourquoi il ne l'est pas. */
    private final Map<UUID, Map<UUID, PlayerResourcePackStatusEvent.Status>> reponses = new HashMap<>();
    /** Ce que la page ouverte affiche de personnel. Lu par MC GUI a travers PlaceholderAPI, depuis un autre fil. */
    private final Map<UUID, Map<String, String>> valeurs = new ConcurrentHashMap<>();
    private final boolean personnelles;
    /** Tick de la derniere fermeture par nos soins, pour chaque joueur. */
    private final Map<UUID, Integer> sorties = new HashMap<>();
    /** Joueurs arrives a leur page depuis /menus ou /aide : « Retour » les y ramene. Les autres ont tape une commande, il ferme. Valeur : la fin du nom des pages. */
    private final Map<UUID, String> origines = new HashMap<>();
    /** Devant un dialogue, sans avoir encore touche une touche : MC GUI ignorera la premiere. */
    private final Set<UUID> premiers = new HashSet<>();
    /** null si cette version de Paper ne le permet pas : E ouvre alors l'inventaire par-dessus la page. */
    private final ToucheInventaire inventaire;
    private Map<String, String> retours = Map.of();

    public PagesMcgui(Plugin plugin, Ecoute ecoute) {
        this.plugin = plugin;
        this.ecoute = ecoute;
        Plugin mcgui = Bukkit.getPluginManager().getPlugin("MCGUI");
        this.dossier = mcgui.getDataFolder().toPath().resolve(mcgui.getConfig().getString("pages-folder", "pages")).resolve(DOSSIER);
        this.personnelles = Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI") && new Expansion(plugin.getPluginMeta().getVersion(), valeurs).register();
        if (!personnelles) plugin.getLogger().severe("PlaceholderAPI absent : le palier et le classement s'ouvrent en coffre.");
        ToucheInventaire t = null;
        try {
            t = new ToucheInventaire(plugin, this::quitter);
        } catch (ReflectiveOperationException e) {
            plugin.getLogger().warning("La touche d'inventaire ne fermera pas les pages avec cette version de Paper (" + e + "). Shift et Q marchent.");
        }
        this.inventaire = t;
    }

    /** Ecrit nos pages et leurs images. Un fichier identique n'est pas touche : MC GUI recharge tout fichier qui change. */
    public void ecrire(Map<String, String> pages, Map<String, String> retours, java.io.File jar) throws IOException {
        this.retours = Map.copyOf(retours);
        Files.createDirectories(dossier);
        try (JarFile j = new JarFile(jar)) {
            for (var it = j.entries().asIterator(); it.hasNext(); ) {
                var f = it.next();
                if (f.isDirectory() || !f.getName().startsWith("pages/")) continue;
                try (InputStream in = j.getInputStream(f)) {
                    poser(f.getName().substring("pages/".length()), in.readAllBytes());
                }
            }
        }
        ecrire(pages);
    }

    public void ecrire(Map<String, String> pages) throws IOException {
        for (var p : pages.entrySet()) poser(p.getKey() + ".html", p.getValue().getBytes(StandardCharsets.UTF_8));
    }

    private void poser(String nom, byte[] contenu) throws IOException {
        Path f = dossier.resolve(nom);
        if (!Files.isRegularFile(f) || !Arrays.equals(Files.readAllBytes(f), contenu)) Files.write(f, contenu);
    }

    @Override
    public Repli repli(Player p) {
        if (!Bukkit.getPluginManager().isPluginEnabled("MCGUI")) return Repli.SERVEUR;
        return UIFramework.get().hasPack(p) ? null : Repli.selon(reponses.getOrDefault(p.getUniqueId(), Map.of()).values());
    }

    @EventHandler
    public void reponse(PlayerResourcePackStatusEvent e) {
        reponses.computeIfAbsent(e.getPlayer().getUniqueId(), x -> new HashMap<>()).put(e.getID(), e.getStatus());
    }

    @EventHandler
    public void depart(PlayerQuitEvent e) {
        UUID u = e.getPlayer().getUniqueId();
        reponses.remove(u);
        sorties.remove(u);
        origines.remove(u);
        premiers.remove(u);
        valeurs.remove(u);
        if (inventaire != null) inventaire.retirer(e.getPlayer());
    }

    @Override
    public Repli ouvrir(Player p, String page, Map<String, String> v) {
        if (!v.isEmpty() && !personnelles) return Repli.SERVEUR;
        String ici = MCGUI.page(p);
        if (ici == null) origines.remove(p.getUniqueId());
        else if (ici.equals(DOSSIER + Menu.ACCUEIL)) origines.put(p.getUniqueId(), PagesHtml.DEPUIS_MENUS);
        else if (ici.equals(DOSSIER + MenuAide.PAGE)) origines.put(p.getUniqueId(), PagesHtml.DEPUIS_AIDE);
        String fin = origines.get(p.getUniqueId());
        if (ici != null && ici.startsWith(DOSSIER + PagesHtml.PALIER) && retours.containsKey(page + PagesHtml.DEPUIS_PALIER)) page += PagesHtml.DEPUIS_PALIER;
        else if (ici != null && ici.startsWith(DOSSIER + "journal") && retours.containsKey(page + PagesHtml.DEPUIS_JOURNAL)) page += PagesHtml.DEPUIS_JOURNAL;
        else if (fin != null && retours.containsKey(page + fin)) page += fin;
        actualiser(p, v);
        descendre(p);       // MC GUI ferme la page precedente et ramene le joueur : voir ToucheInventaire.retirer
        if (PagesHistoire.estDialogue(page)) premiers.add(p.getUniqueId());
        else premiers.remove(p.getUniqueId());
        try {
            return MCGUI.open(p, DOSSIER + page) ? null : Repli.PAGE;
        } catch (IllegalStateException e) {     // pas la place de s'asseoir ici, ou pack perdu : le coffre prend le relais
            plugin.getLogger().info("Page " + page + " impossible pour " + p.getName() + " : " + e.getMessage());
            return Repli.PAGE;
        }
    }

    @Override
    public String page(Player p) {
        return devantNous(p) ? MCGUI.page(p).substring(DOSSIER.length()) : null;
    }

    @Override
    public void actualiser(Player p, Map<String, String> v) {
        Map<String, String> propres = new HashMap<>(v);
        propres.replaceAll((cle, texte) -> PagesHtml.insecable(texte));
        valeurs.put(p.getUniqueId(), Map.copyOf(propres));
    }

    @Override
    public void fermer(Player p) {
        if (!Bukkit.getPluginManager().isPluginEnabled("MCGUI")) return;
        descendre(p);
        MCGUI.close(p);
    }

    /** @return true si le jeu du joueur le croyait assis */
    private boolean descendre(Player p) {
        return inventaire != null && inventaire.retirer(p);
    }

    private static boolean nous(String page) {
        return page != null && page.startsWith(DOSSIER);
    }

    /** Une fois MC GUI installe devant le joueur, prepare la touche d'inventaire. Sur une connexion lente, cela prend quelques secondes. */
    @EventHandler
    public void ouverte(PageOpenEvent e) {
        Player p = e.getPlayer();
        if (inventaire == null || e.getScreen() != null || !nous(e.getPage())) return;
        int[] vus = {0, 0};     // ticks passes, dont ticks ou la page est affichee
        Bukkit.getScheduler().runTaskTimer(plugin, t -> {
            View v = p.isOnline() ? UIFramework.get().viewOf(p) : null;
            if (v != null && v.shown()) vus[1]++;
            if (vus[1] == 2 && nous(MCGUI.page(p))) inventaire.poser(p);
            if (!p.isOnline() || vus[1] >= 2 || ++vus[0] > 200) t.cancel();
        }, 1, 1);
    }

    @EventHandler
    public void clic(PageClickEvent e) {
        if (!nous(e.getPage()) || e.getScreen() != null) return;
        Player p = e.getPlayer();
        if (e.getAttribute("data-retour") != null) Bukkit.getScheduler().runTask(plugin, () -> remonter(p));
        else ecoute.clic(p, "glyphara".equals(e.getEvent()) ? e.getAttribute("data-faire") : "");
    }

    /** Un clic sur la page frappe aussi la cible invisible que MC GUI tient devant le joueur. Sans cela, WorldGuard le gronde a chaque clic dans le chat. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void frappe(EntityDamageByEntityEvent e) {
        if (e.getEntity() instanceof Interaction && e.getDamager() instanceof Player p && devantNous(p)) e.setCancelled(true);
    }

    /** Q ferme la page, puis le jeu traite la meme touche et jette l'objet tenu : on l'empeche. */
    @EventHandler(ignoreCancelled = true)
    public void jeter(PlayerDropItemEvent e) {
        Integer t = sorties.remove(e.getPlayer().getUniqueId());
        if (t != null && Bukkit.getCurrentTick() - t <= 5) e.setCancelled(true);
    }

    /**
     * Shift ferme tout, et c'est MC GUI qui s'en charge : ici, avant lui, on fait seulement descendre le joueur.
     * Sur un clavier AZERTY, la touche marquee Q est « aller a gauche », pas « jeter ». MC GUI sait la lire, mais il ignore toujours le premier appui :
     * on la lit ici. Une touche deja tenue a l'ouverture de la page ne compte pas.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void touches(PlayerInputEvent e) {
        if (e.getInput().isSneak()) descendre(e.getPlayer());
        else if (e.getInput().isLeft() && !e.getPlayer().getCurrentInput().isLeft()) remonter(e.getPlayer());
        else if (!premiers.isEmpty()) premiereTouche(e);
    }

    /** MC GUI prend le premier evenement de touches pour reference, sans y repondre : si c'est Espace, on y repond ici. Les suivants sont pour lui. */
    private void premiereTouche(PlayerInputEvent e) {
        Player p = e.getPlayer();
        View v = premiers.contains(p.getUniqueId()) ? UIFramework.get().viewOf(p) : null;
        if (v == null) return;
        premiers.remove(p.getUniqueId());
        if (v.shown() && e.getInput().isJump() && !p.getCurrentInput().isJump() && devantNous(p)) ecoute.espace(p);
    }

    private boolean devantNous(Player p) {
        return Bukkit.getPluginManager().isPluginEnabled("MCGUI") && nous(MCGUI.page(p));
    }

    /** Le bouton du haut et sa touche : un niveau plus haut, ou la sortie. */
    private void remonter(Player p) {
        if (!devantNous(p)) return;
        String faire = retours.getOrDefault(MCGUI.page(p).substring(DOSSIER.length()), "");
        if (faire.isEmpty()) quitter(p);
        else ecoute.retour(p, faire);
    }

    private void quitter(Player p) {
        if (!devantNous(p)) return;
        sorties.put(p.getUniqueId(), Bukkit.getCurrentTick());
        fermer(p);
        ecoute.quittee(p);
    }

    /** Secours, quand {@link ToucheInventaire} n'a pas pu servir : le jeu ne dit pas que l'inventaire s'ouvre par-dessus une page, mais il dit qu'il se ferme. */
    @EventHandler
    public void inventaire(InventoryCloseEvent e) {
        if (e.getReason() != InventoryCloseEvent.Reason.PLAYER || e.getView().getType() != InventoryType.CRAFTING || !(e.getPlayer() instanceof Player p)) return;
        Bukkit.getScheduler().runTask(plugin, () -> quitter(p));
    }

    @EventHandler
    public void ferme(PageCloseEvent e) {
        Player p = e.getPlayer();
        // ferme par un degat ou un autre plugin : encore assis, le jeu du joueur a ignore la teleportation de MC GUI
        if (descendre(p) && p.isOnline()) p.teleport(p.getLocation());
        if (inventaire != null && p.isOnline()) inventaire.oublierVol(p);
        if (!nous(e.getPage())) return;
        if (e.getReason() == CloseReason.PLAYER) ecoute.quittee(p);
        ecoute.fermee(p);
    }
}
