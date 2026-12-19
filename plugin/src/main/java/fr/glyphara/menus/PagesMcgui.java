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

    public PagesMcgui(Plugin plugin, Ecoute ecoute) {
        this.plugin = plugin;
        this.ecoute = ecoute;
        Plugin mcgui = Bukkit.getPluginManager().getPlugin("MCGUI");
        this.dossier = mcgui.getDataFolder().toPath().resolve(mcgui.getConfig().getString("pages-folder", "pages")).resolve(DOSSIER);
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
    }

    @Override
    public boolean ouvrir(Player p, String page) {
        try {
            return MCGUI.open(p, DOSSIER + page);
        } catch (IllegalStateException e) {     // pas la place de s'asseoir ici, ou pack perdu : le coffre prend le relais
            plugin.getLogger().info("Page " + page + " impossible pour " + p.getName() + " : " + e.getMessage());
            return false;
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
        if (nous(e.getPage()) && e.getScreen() == null) ecoute.clic(e.getPlayer(), "glyphara".equals(e.getEvent()) ? e.getAttribute("data-faire") : "");
    }

    @EventHandler
    public void ferme(PageCloseEvent e) {
        if (nous(e.getPage()) && e.getReason() == CloseReason.PLAYER) ecoute.quittee(e.getPlayer());
    }
}
