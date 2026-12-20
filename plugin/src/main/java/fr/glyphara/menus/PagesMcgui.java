package fr.glyphara.menus;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.jar.JarFile;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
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
import ai.resourcepack.ui.framework.api.CloseReason;
import ai.resourcepack.ui.framework.api.UIFramework;

/**
 * Nos pages dans MC GUI (https://github.com/resourcepack-ai/mcgui, AGPL-3.0), par son API publique seulement : MC GUI n'est ni copie ni modifie.
 * Seule classe, avec IlesSuperior pour les iles, a connaitre un plugin tiers.
 */
public final class PagesMcgui implements Pages, Listener {
    private static final String DOSSIER = "glyphara/";

    /** Ce qui arrive sur nos pages. */
    public interface Ecoute {
        void clic(Player p, String faire);

        /** Le joueur s'est leve de lui-meme. */
        void quittee(Player p);
    }

    private final Plugin plugin;
    private final Ecoute ecoute;
    private final Path dossier;
    /** Joueur, puis pack, puis derniere reponse : MC GUI dit si le pack est charge, pas pourquoi il ne l'est pas. */
    private final Map<UUID, Map<UUID, PlayerResourcePackStatusEvent.Status>> reponses = new HashMap<>();
    /** Ce que les pages affichent de personnel. Lu par MC GUI a travers PlaceholderAPI. */
    private final Map<UUID, Map<String, String>> valeurs = new java.util.concurrent.ConcurrentHashMap<>();
    private final boolean personnelles;
    /** Tick du dernier « Fermer » de chaque joueur. */
    private final Map<UUID, Integer> sorties = new HashMap<>();

    public PagesMcgui(Plugin plugin, Ecoute ecoute) {
        this.plugin = plugin;
        this.ecoute = ecoute;
        Plugin mcgui = Bukkit.getPluginManager().getPlugin("MCGUI");
        this.dossier = mcgui.getDataFolder().toPath().resolve(mcgui.getConfig().getString("pages-folder", "pages")).resolve(DOSSIER);
        this.personnelles = Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI") && new Expansion(plugin.getPluginMeta().getVersion(), valeurs).register();
        if (!personnelles) plugin.getLogger().severe("PlaceholderAPI absent : palier, classement et generateur s'ouvrent en coffre.");
    }

    /** Ecrit nos pages et leurs images. Un fichier identique n'est pas touche : MC GUI recharge tout fichier qui change. */
    public void ecrire(Map<String, String> pages, java.io.File jar) throws IOException {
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
        reponses.remove(e.getPlayer().getUniqueId());
        valeurs.remove(e.getPlayer().getUniqueId());
        sorties.remove(e.getPlayer().getUniqueId());
    }

    @Override
    public Repli ouvrir(Player p, String page, Map<String, String> v) {
        if (!v.isEmpty() && !personnelles) return Repli.SERVEUR;
        valeurs.put(p.getUniqueId(), Map.copyOf(v));
        try {
            return MCGUI.open(p, DOSSIER + page) ? null : Repli.PAGE;
        } catch (IllegalStateException e) {     // pas la place de s'asseoir ici, ou pack perdu : le coffre prend le relais
            plugin.getLogger().info("Page " + page + " impossible pour " + p.getName() + " : " + e.getMessage());
            return Repli.PAGE;
        }
    }

    @Override
    public void fermer(Player p) {
        if (Bukkit.getPluginManager().isPluginEnabled("MCGUI")) MCGUI.close(p);
    }

    private static boolean nous(String page) {
        return page != null && page.startsWith(DOSSIER);
    }

    @EventHandler
    public void clic(PageClickEvent e) {
        if (!nous(e.getPage()) || e.getScreen() != null) return;
        if ("close".equals(e.getAttribute("data-action"))) {        // ce clic peut etre la touche Q : il ne prouve pas que la page se voit
            sorties.put(e.getPlayer().getUniqueId(), Bukkit.getCurrentTick());
            ecoute.quittee(e.getPlayer());
        } else {
            ecoute.clic(e.getPlayer(), "glyphara".equals(e.getEvent()) ? e.getAttribute("data-faire") : "");
        }
    }

    /** Q ferme la page, puis le jeu traite la meme touche et jette l'objet tenu : on l'empeche. */
    @EventHandler(ignoreCancelled = true)
    public void jeter(PlayerDropItemEvent e) {
        Integer t = sorties.remove(e.getPlayer().getUniqueId());
        if (t != null && Bukkit.getCurrentTick() - t <= 5) e.setCancelled(true);
    }

    /**
     * Sur un clavier AZERTY, la touche marquee Q est « aller a gauche », pas « jeter ». MC GUI sait la lire, mais il ignore toujours le premier appui :
     * on la lit ici. Une touche deja tenue a l'ouverture de la page ne compte pas.
     */
    @EventHandler
    public void gauche(PlayerInputEvent e) {
        if (e.getInput().isLeft() && !e.getPlayer().getCurrentInput().isLeft()) quitter(e.getPlayer());
    }

    private void quitter(Player p) {
        if (!Bukkit.getPluginManager().isPluginEnabled("MCGUI") || !nous(MCGUI.page(p))) return;
        MCGUI.close(p);
        ecoute.quittee(p);
    }

    /**
     * Le jeu ne dit pas au serveur qu'Echap ou l'inventaire s'ouvre par-dessus une page, mais il dit que l'inventaire se ferme.
     * Le joueur voulait sortir : on ferme aussi la page.
     */
    @EventHandler
    public void inventaire(InventoryCloseEvent e) {
        if (e.getReason() != InventoryCloseEvent.Reason.PLAYER || e.getView().getType() != InventoryType.CRAFTING || !(e.getPlayer() instanceof Player p)) return;
        Bukkit.getScheduler().runTask(plugin, () -> quitter(p));
    }

    @EventHandler
    public void ferme(PageCloseEvent e) {
        if (nous(e.getPage()) && e.getReason() == CloseReason.PLAYER) ecoute.quittee(e.getPlayer());
    }
}
