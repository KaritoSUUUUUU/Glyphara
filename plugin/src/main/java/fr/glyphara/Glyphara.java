package fr.glyphara;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.plugin.java.JavaPlugin;

import fr.glyphara.compteurs.Compteurs;
import fr.glyphara.donnees.Donnees;
import fr.glyphara.donnees.Joueur;
import fr.glyphara.donnees.Joueurs;
import fr.glyphara.iles.IleDepart;
import fr.glyphara.iles.IlesSuperior;
import fr.glyphara.menus.Coffres;
import fr.glyphara.menus.CreationIle;
import fr.glyphara.menus.Menu;
import fr.glyphara.menus.Pages;
import fr.glyphara.menus.PagesHtml;
import fr.glyphara.menus.PagesMcgui;
import fr.glyphara.noyau.ErreurReglages;
import fr.glyphara.noyau.Reglages;
import net.kyori.adventure.text.Component;

/** Branche les modules entre eux. Les regles de jeu sont dans les modules et les YAML, pas ici. */
public final class Glyphara extends JavaPlugin implements Listener, PagesMcgui.Ecoute {
    /** Etapes du parcours d'un nouveau joueur, dans l'ordre : /glyphara stats montre ou les joueurs s'arretent. */
    private static final List<String> PARCOURS = List.of("arrivee", "regles", "tutoriel", "ile", "premier-bloc", "premiere-recolte");

    private Reglages reglages;
    private Donnees donnees;
    private Joueurs joueurs;
    private Compteurs compteurs;
    private IlesSuperior iles;
    private Coffres coffres;
    private Pages pages = Pages.AUCUNE;

    // ------------------------------------------------------------------------------------------ demarrage et arret
    @Override
    public void onEnable() {
        for (String f : Reglages.FICHIERS) if (!new File(getDataFolder(), f).isFile()) saveResource(f, false);
        try {
            reglages = Reglages.lire(this::duDossier);
        } catch (ErreurReglages e) {
            e.erreurs().forEach(x -> getLogger().severe(x));
            getLogger().severe("Reglages invalides : ceux d'origine sont utilises. Corrige les fichiers puis /glyphara recharger.");
            try {
                reglages = Reglages.lire(this::duJar);
            } catch (ErreurReglages impossible) {
                throw new IllegalStateException(impossible);
            }
        }
        try {
            donnees = new Donnees(new File(getDataFolder(), "glyphara.db"), ZoneId.systemDefault());
        } catch (java.sql.SQLException e) {
            getLogger().log(Level.SEVERE, "Base de donnees inutilisable : Glyphara s'arrete plutot que de perdre des progres.", e);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        joueurs = new Joueurs(this, donnees, this::fichePrete);
        iles = new IlesSuperior(this, () -> reglages.iles(), () -> reglages.coffre(), this::choisirIle, this::ileCreee);
        compteurs = new Compteurs(new NamespacedKey(this, "poses"), () -> reglages.compteurs(), joueurs, iles);
        coffres = new Coffres(this::faire);
        for (Listener l : List.of(this, joueurs, iles, compteurs, coffres)) getServer().getPluginManager().registerEvents(l, this);
        if (getServer().getPluginManager().isPluginEnabled("MCGUI")) {
            PagesMcgui p = new PagesMcgui(this, this);
            getServer().getPluginManager().registerEvents(p, this);
            pages = p;
        } else {
            getLogger().warning("MC GUI absent : tous les menus s'ouvrent en coffre.");
        }
        ecrirePages();
        long t = reglages.ecritureSecondes() * 20L;
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            joueurs.ecrireTout();
            compteurs.ecrireBlocsPoses();
        }, t, t);
        Bukkit.getScheduler().runTask(this, () -> {       // SuperiorSkyblock2 charge ses iles apres son demarrage
            List<String> p = iles.problemes();
            p.forEach(x -> getLogger().severe(x));
            if (p.isEmpty()) getLogger().info("Pret : " + reglages.iles().size() + " iles de depart, menus en " + (pages == Pages.AUCUNE ? "coffre" : "page et en coffre") + ".");
        });
        Bukkit.getOnlinePlayers().forEach(joueurs::charger);
    }

    @Override
    public void onDisable() {
        if (compteurs != null) compteurs.ecrireBlocsPoses();
        if (joueurs != null) joueurs.ecrireTout();
        if (donnees != null) {
            try {
                donnees.close();
            } catch (java.sql.SQLException e) {
                getLogger().log(Level.SEVERE, "Fermeture de la base", e);
            }
        }
    }

    private String duDossier(String f) throws IOException {
        return Files.readString(getDataFolder().toPath().resolve(f));
    }

    private String duJar(String f) throws IOException {
        try (InputStream in = getResource(f)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private void ecrirePages() {
        if (!(pages instanceof PagesMcgui p)) return;
        try {
            p.ecrire(Map.of(Menu.ACCUEIL, PagesHtml.accueil(reglages.accueil()), Menu.TUTORIEL, PagesHtml.tutoriel(reglages.tutoriel(), false),
                    Menu.TUTORIEL + "-verifier", PagesHtml.tutoriel(reglages.tutoriel(), true), Menu.REGLES, PagesHtml.regles(reglages.regles())), getFile());
        } catch (IOException e) {
            getLogger().log(Level.SEVERE, "Pages impossibles a ecrire : menus en coffre", e);
            pages = Pages.AUCUNE;
        }
    }

    // ------------------------------------------------------------------------------------------ arrivee d'un joueur
    private void fichePrete(Player p, Joueur j) {
        j.etape("arrivee");
        if (reglages.ouvrirRegles() && !aAccepte(j)) ouvrirDesQuePossible(p, reglages.regles(), reglages.attentePack() * 2);
    }

    /** Attend le pack des menus, une demi-seconde a la fois, puis se contente du coffre. */
    private void ouvrirDesQuePossible(Player p, Menu m, int essais) {
        Bukkit.getScheduler().runTaskLater(this, () -> {
            Joueur j = joueurs.de(p);
            if (!p.isConnected() || j == null || aAccepte(j)) return;
            if (essais > 0 && pages != Pages.AUCUNE && !j.enCoffre() && !pages.peut(p)) ouvrirDesQuePossible(p, m, essais - 1);
            else ouvrir(p, m);
        }, 10);
    }

    private boolean aAccepte(Joueur j) {
        return j.regles() >= reglages.versionRegles();
    }

    // ------------------------------------------------------------------------------------------ menus
    private void ouvrir(Player p, Menu m) {
        Joueur j = joueurs.de(p);
        boolean page = j != null && !j.enCoffre() && pages.peut(p);
        String nom = m.id().equals(Menu.TUTORIEL) && page && !j.pageVue() ? m.id() + "-verifier" : m.id();
        if (page && pages.ouvrir(p, nom)) return;
        enCoffre(p, () -> coffres.ouvrir(p, m));
    }

    /** Un coffre ne s'ouvre pas tant que le joueur est assis devant une page. */
    private void enCoffre(Player p, Runnable suite) {
        pages.fermer(p);
        Bukkit.getScheduler().runTaskLater(this, () -> {
            if (p.isConnected()) suite.run();
        }, 2);
    }

    private void choisirIle(Player p) {
        Joueur j = joueurs.de(p);
        if (j == null) return;
        if (!aAccepte(j)) {
            reglages.textes().envoyer(p, "regles-d-abord");
            ouvrir(p, reglages.regles());
        } else if (iles.aUneIle(p)) {
            reglages.textes().envoyer(p, "ile-deja");
        } else {
            enCoffre(p, () -> CreationIle.ouvrir(p, reglages.iles(), pages.peut(p), getLogger()));
        }
    }

    private void ileCreee(Player p, IleDepart d) {
        Joueur j = joueurs.de(p);
        if (j != null) j.etape("ile");
    }

    /** Toutes les actions des menus, quel que soit l'afficheur. */
    private void faire(Player p, String action) {
        Joueur j = joueurs.de(p);
        if (j == null) return;
        if (action.startsWith("creer:")) {
            p.closeInventory();
            IleDepart d = reglages.iles().stream().filter(i -> action.endsWith(":" + i.cle())).findFirst().orElse(null);
            reglages.textes().envoyer(p, d != null && iles.creer(p, d) ? "ile-en-creation" : "ile-impossible");
            return;
        }
        switch (action) {
            case "tutoriel" -> ouvrir(p, reglages.tutoriel());
            case "regles" -> ouvrir(p, reglages.regles());
            case "accepter" -> {
                boolean premiere = j.regles() == 0;
                if (!aAccepte(j)) reglages.textes().envoyer(p, "regles-acceptees");
                j.regles(reglages.versionRegles());
                j.etape("regles");
                if (premiere) ouvrir(p, reglages.tutoriel());
                else fermer(p);
            }
            case "depart" -> {
                j.etape("tutoriel");
                if (iles.aUneIle(p)) fermer(p);
                else choisirIle(p);
            }
            case "ile" -> {
                if (iles.aUneIle(p)) {
                    fermer(p);
                    enCoffre(p, () -> iles.aller(p));
                } else {
                    choisirIle(p);
                }
            }
            case "affichage-coffre" -> affichage(p, j, true);
            case "affichage-page" -> affichage(p, j, false);
            case "fermer" -> fermer(p);
            default -> { }      // page-vue : le clic lui-meme est la preuve
        }
    }

    private void fermer(Player p) {
        pages.fermer(p);
        if (p.getOpenInventory().getTopInventory().getHolder(false) != null) p.closeInventory();
    }

    private void affichage(Player p, Joueur j, boolean enCoffre) {
        j.enCoffre(enCoffre);
        j.pageVue(!enCoffre);
        boolean sansPack = !enCoffre && !pages.peut(p);
        reglages.textes().envoyer(p, sansPack ? "pack-absent" : enCoffre ? "affichage-coffre" : "affichage-page");
        ouvrir(p, reglages.accueil());
    }

    /** Un clic sur une de nos pages prouve que le joueur la voit. */
    @Override
    public void clic(Player p, String faire) {
        Joueur j = joueurs.de(p);
        if (j == null) return;
        j.pageVue(true);
        if (!faire.isEmpty()) Bukkit.getScheduler().runTask(this, () -> faire(p, faire));
    }

    /** Parti sans un seul clic : un shader cachait peut-etre la page, et le serveur ne peut pas le savoir. */
    @Override
    public void quittee(Player p) {
        Joueur j = joueurs.de(p);
        if (j != null && !j.pageVue()) reglages.textes().envoyer(p, "page-illisible");
    }

    // ------------------------------------------------------------------------------------------ mort
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void mort(PlayerDeathEvent e) {
        if (!reglages.garderInventaire()) return;
        e.setKeepInventory(true);
        e.getDrops().clear();
        e.setKeepLevel(true);
        e.setDroppedExp(0);
    }

    // ------------------------------------------------------------------------------------------ commandes
    @Override
    public boolean onCommand(CommandSender s, Command c, String nom, String[] a) {
        if (c.getName().equals("glyphara")) return administrer(s, a);
        if (!(s instanceof Player p)) {
            reglages.textes().envoyer(s, "reserve-joueur");
            return true;
        }
        Joueur j = joueurs.de(p);
        if (j == null) return true;
        switch (c.getName()) {
            case "tutoriel" -> ouvrir(p, reglages.tutoriel());
            case "regles" -> ouvrir(p, reglages.regles());
            default -> {
                if (a.length == 0) ouvrir(p, reglages.accueil());
                else if (a.length == 1 && (a[0].equals("page") || a[0].equals("coffre"))) affichage(p, j, a[0].equals("coffre"));
                else return false;
            }
        }
        return true;
    }

    private boolean administrer(CommandSender s, String[] a) {
        switch (a.length == 0 ? "" : a[0]) {
            case "recharger" -> {
                try {
                    reglages = Reglages.lire(this::duDossier);
                    ecrirePages();
                    List<String> p = iles.problemes();
                    p.forEach(x -> s.sendMessage(Component.text(x)));
                    s.sendMessage(Component.text(p.isEmpty() ? "Reglages recharges." : "Reglages recharges, avec les problemes ci-dessus."));
                } catch (ErreurReglages e) {
                    e.erreurs().forEach(x -> s.sendMessage(Component.text("- " + x)));
                    s.sendMessage(Component.text("Rien n'a change : corrige ces erreurs puis recommence."));
                }
            }
            case "stats" -> repondre(s, donnees.mesurer(System.currentTimeMillis()), m -> {
                StringBuilder t = new StringBuilder("Joueurs : " + m.joueurs() + ", actifs sur 7 jours : " + m.actifs7() + ", session moyenne : " + m.minutesMoyennes() + " min");
                for (var r : m.retours()) {
                    t.append("\nRevenus apres ").append(r.jours()).append(r.jours() == 1 ? " jour : " : " jours : ")
                            .append(r.joueurs() == 0 ? "pas encore mesurable" : r.revenus() + " sur " + r.joueurs() + " (" + 100 * r.revenus() / r.joueurs() + " %)");
                }
                t.append("\nParcours :");
                for (String e : PARCOURS) t.append(' ').append(e).append(' ').append(m.etapes().getOrDefault(e, 0)).append(e.equals(PARCOURS.getLast()) ? "" : ",");
                return t.toString();
            });
            case "compteurs" -> {
                if (a.length != 2) return false;
                joueurs.ecrireTout();
                repondre(s, donnees.compteursDe(a[1]), m -> {
                    if (m == null) return a[1] + " est inconnu.";
                    if (m.isEmpty()) return a[1] + " n'a encore rien fait de compte.";
                    StringBuilder t = new StringBuilder("Compteurs de " + a[1] + " :");
                    m.forEach((k, n) -> t.append("\n  ").append(k).append(" : ").append(n));
                    return t.toString();
                });
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private <T> void repondre(CommandSender s, java.util.concurrent.CompletableFuture<T> demande, java.util.function.Function<T, String> texte) {
        demande.whenComplete((r, err) -> {
            if (err != null) getLogger().log(Level.SEVERE, "Lecture de la base", err);
            String t = err == null ? texte.apply(r) : "Lecture impossible, details dans la console.";
            Bukkit.getScheduler().runTask(this, () -> s.sendMessage(Component.text(t)));
        });
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String nom, String[] a) {
        List<String> l = a.length != 1 ? List.of() : switch (c.getName()) {
            case "menus" -> List.of("page", "coffre");
            case "glyphara" -> List.of("recharger", "stats", "compteurs");
            default -> List.of();
        };
        if (a.length == 2 && c.getName().equals("glyphara")) return null;       // noms des joueurs
        return l.stream().filter(x -> x.startsWith(a[0])).toList();
    }
}
