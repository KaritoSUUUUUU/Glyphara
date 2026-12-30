package fr.glyphara;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

import fr.glyphara.boutique.Boutique;
import fr.glyphara.boutique.Controle;
import fr.glyphara.boutique.Marchands;
import fr.glyphara.boutique.ReglagesBoutique;
import fr.glyphara.compteurs.Compteurs;
import fr.glyphara.compteurs.Type;
import fr.glyphara.donnees.Donnees;
import fr.glyphara.donnees.Joueur;
import fr.glyphara.donnees.Joueurs;
import fr.glyphara.ecran.Ecran;
import fr.glyphara.histoire.Chapitre;
import fr.glyphara.histoire.Histoire;
import fr.glyphara.histoire.Hub;
import fr.glyphara.histoire.Hubs;
import fr.glyphara.histoire.Progression;
import fr.glyphara.histoire.ReglagesHistoire;
import fr.glyphara.iles.Generateur;
import fr.glyphara.iles.ArgentGratuit;
import fr.glyphara.iles.IleDepart;
import fr.glyphara.iles.Iles;
import fr.glyphara.iles.IlesSuperior;
import fr.glyphara.menus.Coffres;
import fr.glyphara.menus.CoffresWiki;
import fr.glyphara.menus.CreationIle;
import fr.glyphara.menus.Menu;
import fr.glyphara.menus.MenuAide;
import fr.glyphara.menus.PackNexo;
import fr.glyphara.menus.MenuBoutique;
import fr.glyphara.menus.MenuGenerateur;
import fr.glyphara.menus.MenuJournal;
import fr.glyphara.menus.MenuPalier;
import fr.glyphara.menus.Pages;
import fr.glyphara.menus.PagesBoutique;
import fr.glyphara.menus.PagesHistoire;
import fr.glyphara.menus.PagesHtml;
import fr.glyphara.menus.PagesMcgui;
import fr.glyphara.menus.PagesWiki;
import fr.glyphara.menus.Repli;
import fr.glyphara.menus.Valeurs;
import fr.glyphara.noyau.ErreurReglages;
import fr.glyphara.noyau.Reglages;
import fr.glyphara.noyau.Textes;
import fr.glyphara.paliers.Paliers;
import fr.glyphara.paliers.ReglagesPaliers;
import fr.glyphara.wiki.Fiche;
import fr.glyphara.wiki.ReglagesAide;
import fr.glyphara.wiki.Wiki;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;

/** Branche les modules entre eux. Les regles de jeu sont dans les modules et les YAML, pas ici. */
public final class Glyphara extends JavaPlugin implements Listener, PagesMcgui.Ecoute, IlesSuperior.Ecoute, Histoire.Jeu {
    /** Etapes du parcours d'un nouveau joueur, dans l'ordre : /glyphara stats montre ou les joueurs s'arretent. */
    private static final List<String> PARCOURS = List.of("arrivee", "regles", "tutoriel", "ile", "premier-bloc", "premiere-recolte");

    /** Debut du nom des fiches de valeur dans le wiki. */
    private static final String VALEUR = "valeur-";

    private Reglages reglages;
    private Donnees donnees;
    private Joueurs joueurs;
    private Compteurs compteurs;
    private IlesSuperior iles;
    private PackNexo packNexo;
    private Coffres coffres;
    private Pages pages = Pages.AUCUNE;
    private Wiki wiki;
    private Ecran ecran;
    private Paliers paliers;
    private Boutique boutique;
    private Histoire histoire;
    /** Ce que coute au mieux, avec l'argent de la boutique, chaque objet qu'on peut y acheter ou en fabriquer. Voir Controle. */
    private Map<Material, Double> couts = Map.of();
    /** Dernier echange de chaque joueur, redit sur sa page jusqu'a son prochain clic. */
    private final Map<UUID, Valeurs.Note> echanges = new HashMap<>();
    private long prochainClassement;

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
        iles = new IlesSuperior(this, () -> reglages.iles(), () -> reglages.coffre(), this);
        suivreBlocs();
        paliers = new Paliers(() -> reglages.paliers(), () -> reglages.valeurs(), iles, donnees, ZoneId.systemDefault(), getLogger());
        Hubs hubs = new Hubs(this);
        histoire = new Histoire(this, () -> reglages.histoire(), () -> reglages.textes(), joueurs, iles, hubs, this, List::of);
        compteurs = new Compteurs(new NamespacedKey(this, "poses"), () -> reglages.compteurs(), joueurs, iles, (p, type, n) -> {
            if (type == Type.BOIS) histoire.geste(p, Chapitre.Geste.BOIS, n);
            else if (type == Type.MINE) histoire.geste(p, Chapitre.Geste.GENERATEUR, n);
        });
        boutique = new Boutique(() -> reglages.rayons(), iles, compteurs);
        Marchands marchands = new Marchands(() -> couts, () -> reglages.rayons(), p -> refuserEchange(p, reglages.boutique().get("troc")));
        packNexo = new PackNexo();
        coffres = new Coffres(this, packNexo, this::faire);
        ecran = new Ecran(() -> reglages.ecran(), paliers::progres, this::etape);
        for (Listener l : List.of(this, joueurs, iles, compteurs, marchands, packNexo, coffres, ecran, hubs, histoire)) getServer().getPluginManager().registerEvents(l, this);
        if (getServer().getPluginManager().isPluginEnabled("MCGUI")) {
            PagesMcgui p = new PagesMcgui(this, this);
            getServer().getPluginManager().registerEvents(p, this);
            pages = p;
        } else {
            getLogger().warning("MC GUI absent : tous les menus s'ouvrent en coffre.");
        }
        long t = reglages.ecritureSecondes() * 20L;
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            joueurs.ecrireTout();
            compteurs.ecrireBlocsPoses();
        }, t, t);
        Bukkit.getScheduler().runTaskTimer(this, ecran::rafraichir, 20, 20);
        histoire.preparer();
        Bukkit.getScheduler().runTaskTimer(this, histoire::rafraichir, 20, 20);
        Bukkit.getScheduler().runTask(this, () -> {       // SuperiorSkyblock2 charge ses iles apres son demarrage
            controlerPrix().forEach(x -> getLogger().severe(x));
            commandesPrises().forEach(x -> getLogger().warning(x));
            // hors de problemes() : sans la ligne « Pret », la mise a jour automatique remettrait l'ancienne version
            ArgentGratuit.ouverts(new File(Bukkit.getPluginsFolder(), "SuperiorSkyblock2/modules")).forEach(x -> getLogger().severe(x));
            preparerWiki();
            ecran.appliquer();
            List<String> p = problemes();
            p.forEach(x -> getLogger().severe(x));
            Bukkit.getScheduler().runTaskTimer(this, this::classer, 100, 20 * 20);      // SuperiorSkyblock2 rend les blocs des iles un peu apres elles
            if (p.isEmpty()) getLogger().info("Pret : " + reglages.iles().size() + " iles de depart, " + iles.generateur().niveaux().size() + " niveaux de generateur, " + reglages.paliers().paliers().size() + " paliers, " + wiki.nombre() + " fiches de wiki, " + reglages.rayons().nombre() + " articles en boutique, menus en " + (pages == Pages.AUCUNE ? "coffre" : "page et en coffre") + ".");
        });
        Bukkit.getOnlinePlayers().forEach(joueurs::charger);
    }

    @Override
    public void onDisable() {
        if (ecran != null) ecran.retirer();
        if (histoire != null) histoire.retirer();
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

    private List<String> problemes() {
        List<String> r = new java.util.ArrayList<>(iles.problemes());
        r.addAll(iles.generateur().problemes());
        r.addAll(wiki.problemes());
        r.addAll(reglages.histoire().problemes(iles.generateur(), reglages.compteurs()));
        if (iles.generateur().niveaux().size() != ReglagesPaliers.GENERATEURS) r.add("paliers.yml compte sur " + ReglagesPaliers.GENERATEURS + " niveaux de generateur, SuperiorSkyblock2 en a " + iles.generateur().niveaux().size());
        return r;
    }

    /** Nos commandes et leurs raccourcis qu'un autre plugin a pris avant nous. Le reste marche : un avertissement, pas un des problemes(). */
    private List<String> commandesPrises() {
        List<String> r = new java.util.ArrayList<>();
        getDescription().getCommands().forEach((nom, x) -> {
            List<String> noms = new java.util.ArrayList<>(List.of(nom));
            if (x.get("aliases") instanceof List<?> l) l.forEach(a -> noms.add(String.valueOf(a)));
            for (String n : noms) {
                Command c = Bukkit.getCommandMap().getCommand(n);
                if (c instanceof org.bukkit.command.PluginIdentifiableCommand q && q.getPlugin() == this) continue;
                r.add("Commande /" + n + " deja prise" + (c instanceof org.bukkit.command.PluginIdentifiableCommand q ? " par " + q.getPlugin().getName() : "") + " : tape /glyphara:" + n + ", ou coupe l'autre.");
            }
        });
        return r;
    }

    private void suivreBlocs() {
        iles.suivre(reglages.valeurs().suivis(), reglages.valeurs().parNiveau());
    }

    /**
     * La regle de la boutique, sur les recettes de ce serveur : acheter coute plus que vendre. Un prix refuse n'est pas charge.
     * Ce n'est pas un des problemes() : le reste marche, et une mise a jour ne doit pas etre annulee pour cela.
     *
     * @return une ligne par prix refuse
     */
    private List<String> controlerPrix() {
        List<Controle.Recette> recettes = Controle.duServeur();
        Map<Material, String> refus = Controle.refus(reglages.rayons(), recettes);
        if (!refus.isEmpty()) reglages = reglages.avec(reglages.rayons().sans(refus.keySet()));
        couts = Controle.couts(reglages.rayons().achats(), recettes);
        return refus.values().stream().map(x -> "Prix refuse, l'objet n'est ni vendu ni achete : " + x + " Corrige boutique.yml puis /glyphara recharger.").toList();
    }

    /** Relit les niveaux au rythme de paliers.yml, puis les murs du spawn s'ils ont change. */
    private void classer() {
        long t = System.currentTimeMillis();
        if (t < prochainClassement) return;
        prochainClassement = t + reglages.paliers().minutes() * 60_000L - 5_000;
        paliers.rafraichir(t);
        if (!(pages instanceof PagesMcgui p)) return;
        try {
            p.ecrire(Map.of("mur-niveau", PagesHtml.mur(reglages.classement(), false, paliers.classement().niveaux()), "mur-semaine", PagesHtml.mur(reglages.classement(), true, paliers.classement().semaine())));
        } catch (IOException e) {
            getLogger().log(Level.WARNING, "Murs du classement pas ecrits", e);
        }
    }

    /** L'outil qu'il faut pour recolter un bloc, d'apres le jeu. */
    private static String outil(Material m) {
        return Tag.NEEDS_DIAMOND_TOOL.isTagged(m) ? "diamant" : Tag.NEEDS_IRON_TOOL.isTagged(m) ? "fer" : Tag.NEEDS_STONE_TOOL.isTagged(m) ? "pierre" : "bois";
    }

    /** Refait les fiches a partir des reglages charges, puis toutes les pages. */
    private void preparerWiki() {
        wiki = Wiki.faire(reglages, iles.generateur(), Glyphara::outil);
        if (!(pages instanceof PagesMcgui p)) return;
        try {
            p.ecrire(PagesHtml.toutes(reglages, wiki), PagesHtml.retours(reglages, wiki), getFile());
        } catch (IOException e) {
            getLogger().log(Level.SEVERE, "Pages impossibles a ecrire : menus en coffre", e);
            pages = Pages.AUCUNE;
        }
    }

    // ------------------------------------------------------------------------------------------ arrivee d'un joueur
    private void fichePrete(Player p, Joueur j) {
        j.etape("arrivee");
        recompenser(p, j);
        histoire.arrivee(p, j);
        if (reglages.ouvrirRegles() && !aAccepte(j)) {
            desQuePossible(p, reglages.attentePack() * 2, () -> {
                if (!aAccepte(j)) ouvrir(p, reglages.regles());
            });
        } else if (histoire.auReveil(j)) {
            desQuePossible(p, reglages.attentePack() * 2, () -> histoire.commencer(p));
        }
    }

    /** Attend le pack des menus, une demi-seconde a la fois, puis se contente du coffre ou de la fenetre du jeu. */
    private void desQuePossible(Player p, int essais, Runnable suite) {
        Bukkit.getScheduler().runTaskLater(this, () -> {
            Joueur j = joueurs.de(p);
            if (!p.isConnected() || j == null) return;
            if (essais > 0 && pages != Pages.AUCUNE && !j.enCoffre() && !pages.peut(p)) desQuePossible(p, essais - 1, suite);
            else suite.run();
        }, 10);
    }

    private boolean aAccepte(Joueur j) {
        return j.regles() >= reglages.versionRegles();
    }

    /** Un refus, que le joueur peut provoquer a chaque clic. */
    private void refuser(Player p, String cle, Object... valeurs) {
        Joueur j = joueurs.de(p);
        if (j == null || j.redire(cle + Arrays.toString(valeurs), System.currentTimeMillis())) reglages.textes().envoyer(p, cle, valeurs);
    }

    // ------------------------------------------------------------------------------------------ menus
    private void ouvrir(Player p, Menu m) {
        Joueur j = joueurs.de(p);
        if (j != null && enPage(p, j, m.id().equals(Menu.TUTORIEL) && !j.pageVue() ? m.id() + "-verifier" : m.id(), Map.of())) return;
        enCoffre(p, () -> coffres.ouvrir(p, m));
    }

    /**
     * Ouvre la page, ou explique au joueur pourquoi il aura le coffre.
     *
     * @param valeurs ce qu'elle affiche de personnel, voir Valeurs
     * @return false s'il faut ouvrir le coffre
     */
    private boolean enPage(Player p, Joueur j, String page, Map<String, String> valeurs) {
        Repli r = j.enCoffre() ? Repli.CHOIX : pages.repli(p);
        if (r == null) {
            Coffres.fermer(p);
            r = pages.ouvrir(p, page, valeurs);
        }
        if (r == null) return true;
        // une fois par raison et par connexion : repete a chaque menu, le message lasserait
        if (j.dire(r.message)) reglages.textes().envoyer(p, r.message);
        return false;
    }

    private void ouvrirEtape(Player p, Joueur j, int i) {
        if (i < 1 || i > reglages.tutoriel().entrees().size() || !enPage(p, j, PagesHtml.etape(i), Map.of())) ouvrir(p, reglages.tutoriel());
    }

    /** Un coffre ne s'ouvre pas tant que le joueur est assis devant une page. */
    private void enCoffre(Player p, Runnable suite) {
        pages.fermer(p);
        Bukkit.getScheduler().runTaskLater(this, () -> {
            if (p.isConnected()) suite.run();
        }, 2);
    }

    private void ouvrirGenerateur(Player p) {
        int niveau = iles.niveauGenerateur(p);
        Generateur g = iles.generateur();
        if (!iles.aUneIle(p)) {
            choisirIle(p);
        } else if (g.niveau(niveau) == null) {
            refuser(p, "generateur-absent");
        } else {
            int palier = paliers.palier(iles.etat(p).id());
            enCoffre(p, () -> MenuGenerateur.ouvrir(p, g, niveau, iles.argent(p), palier, wiki.nomsDesMinerais(), reglages.generateur(), packNexo.charge(p), getLogger()));
        }
    }

    /** @param vu niveau affiche quand le joueur a clique : si un membre l'a change entre-temps, rien n'est achete */
    private void ameliorer(Player p, int vu) {
        if (iles.niveauGenerateur(p) == vu) {
            if (!peutAcheter(p, iles.etat(p).id(), vu + 1)) return;
            switch (iles.ameliorerGenerateur(p)) {
                case FAITE -> {
                    for (Player x : iles.equipe(p)) x.playSound(x, Sound.BLOCK_BEACON_POWER_SELECT, .7f, 1.2f);
                    p.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, p.getLocation().add(0, 1, 0), 30, .6, .8, .6);
                }
                case TROP_CHER -> {
                    refuser(p, "generateur-argent", "prix", Textes.argent(iles.generateur().niveau(vu).prixSuivant()), "argent", Textes.argent(iles.argent(p)));
                    return;
                }
                case SANS_DROIT -> {
                    refuser(p, "generateur-droit");
                    return;
                }
                case REFUSEE -> {       // SuperiorSkyblock2 vient de dire pourquoi
                    return;
                }
            }
        }
        ouvrirGenerateur(p);
    }

    /** Le palier n ouvre le generateur n + 1. SuperiorSkyblock2 pose la meme question pour /is rankup. */
    @Override
    public boolean peutAcheter(Player p, UUID ile, int niveau) {
        if (niveau <= ReglagesPaliers.generateurMax(paliers.palier(ile))) return true;
        refuser(p, "generateur-palier", "palier", niveau - 1);
        return false;
    }

    @Override
    public int niveau(Iles.Etat ile) {
        return reglages.valeurs().niveau(ile.blocs());
    }

    private void ouvrirPalier(Player p) {
        Paliers.Vue v = paliers.vue(p);
        Joueur j = joueurs.de(p);
        if (j == null) return;
        if (v == null) choisirIle(p);
        else if (!enPage(p, j, PagesHtml.PALIER + v.palier().numero(), Valeurs.palier(v, reglages.palier()))) {
            enCoffre(p, () -> MenuPalier.ouvrir(p, v, reglages.paliers(), reglages.palier(), packNexo.charge(p), getLogger()));
        }
    }

    /** @param vu palier affiche quand le joueur a clique : si un membre l'a change entre-temps, rien n'est achete */
    private void passerPalier(Player p, int vu) {
        Paliers.Vue v = paliers.vue(p);
        if (v != null && v.palier().numero() == vu) {
            switch (paliers.passer(p)) {
                case FAIT -> {
                    ReglagesPaliers.Palier n = v.suivant();
                    for (Player x : iles.equipe(p)) {
                        reglages.textes().envoyer(x, "palier-passe", "palier", n.numero(), "nom", n.nom(), "cote", n.cote(), "membres", n.membres());
                        x.playSound(x, Sound.UI_TOAST_CHALLENGE_COMPLETE, .8f, 1f);
                        x.spawnParticle(Particle.TOTEM_OF_UNDYING, x.getLocation().add(0, 1, 0), 60, .6, 1, .6, .2);
                    }
                }
                case PAS_PRET -> {
                    refuser(p, "palier-pas-pret", "manques", String.join(", ", v.manques().stream().map(m -> Valeurs.condition(v, m, reglages.palier())).toList()));
                    return;
                }
                case SANS_DROIT -> {
                    refuser(p, "palier-droit");
                    return;
                }
                case SANS_ILE -> { }
            }
        }
        ouvrirPalier(p);
    }

    private void ouvrirClassement(Player p) {
        Joueur j = joueurs.de(p);
        if (j == null) return;
        paliers.aJour(System.currentTimeMillis());
        Paliers.Vue v = paliers.vue(p);
        Map<String, String> m = Valeurs.classement(paliers.classement(), v == null ? null : v.ile(), v == null ? 0 : v.niveau(), reglages.classement());
        if (!enPage(p, j, PagesHtml.CLASSEMENT, m)) enCoffre(p, () -> MenuPalier.classement(p, paliers.classement(), m.get("mon_ile"), reglages.classement(), packNexo.charge(p), getLogger()));
    }

    /** SuperiorSkyblock2 allait ouvrir un de ses menus. */
    @Override
    public void menu(Player p, IlesSuperior.Ecran e) {
        switch (e) {
            case CREATION -> choisirIle(p);
            case AMELIORATIONS -> ouvrirGenerateur(p);
            case CLASSEMENT -> ouvrirClassement(p);
            case VALEURS -> ouvrirWiki(p, "valeurs", false);
            case PALIER -> ouvrirPalier(p);
        }
    }

    @Override
    public void supprimee(UUID ile) {
        paliers.supprimee(ile);
    }

    /** @param enCoffre reste en coffre, quel que soit l'affichage choisi par le joueur */
    private void ouvrirWiki(Player p, String cle, boolean enCoffre) {
        Joueur j = joueurs.de(p);
        Wiki.Endroit ou = wiki.aller(cle);
        if (j == null || ou == null) return;
        if (ou.fiche() != null && !connue(j, ou.fiche())) {
            refuser(p, "personnage-inconnu");
            return;
        }
        if (!enCoffre && enPage(p, j, PagesWiki.nom(cle), cle.equals(Wiki.PERSONNAGES) ? Valeurs.connus(reglages.histoire(), j) : Map.of())) return;
        enCoffre(p, () -> CoffresWiki.ouvrir(p, wiki, ou, f -> connue(j, f), packNexo.charge(p), getLogger()));
    }

    /** Une fiche de personnage n'existe, pour un joueur, qu'une fois la rencontre faite. */
    private boolean connue(Joueur j, Fiche f) {
        return PagesHistoire.connaissables(reglages.histoire()).stream().noneMatch(x -> PagesHistoire.fiche(x).equals(f.cle()) && !j.aEtape(Progression.vu(x.cle())));
    }

    private void chercherWiki(Player p, String texte) {
        if (texte.equalsIgnoreCase("coffre")) {
            ouvrirWiki(p, "", true);
            return;
        }
        if (wiki.aller(Wiki.cle(texte)) != null) {
            ouvrirWiki(p, Wiki.cle(texte), false);
            return;
        }
        Joueur j = joueurs.de(p);
        List<Fiche> l = wiki.chercher(texte, f -> connue(j, f));
        if (l.size() == 1) {
            ouvrirWiki(p, l.getFirst().cle(), false);
        } else if (l.isEmpty()) {
            reglages.textes().envoyer(p, "wiki-rien", "recherche", texte);
        } else {
            reglages.textes().envoyer(p, "wiki-plusieurs", "recherche", texte);
            Component c = Component.empty();
            for (Fiche f : l) c = c.append(Component.text("[" + f.titre() + "]", Textes.JADE).clickEvent(ClickEvent.runCommand("/wiki " + f.cle()))).append(Component.text(" "));
            p.sendMessage(c);
        }
    }

    // ------------------------------------------------------------------------------------------ boutique
    private Map<String, String> valeursBoutique(Player p) {
        return Valeurs.boutique(reglages.rayons(), boutique.stocks(p), iles.centimes(p), echanges.get(p.getUniqueId()), reglages.boutique());
    }

    /** @param cle un rayon, un article, ou vide pour l'accueil. @param enCoffre reste en coffre, quel que soit l'affichage choisi par le joueur */
    private void ouvrirBoutique(Player p, String cle, boolean enCoffre) {
        Joueur j = joueurs.de(p);
        ReglagesBoutique.Endroit ou = reglages.rayons().aller(cle);
        if (j == null || ou == null) return;
        echanges.remove(p.getUniqueId());
        if (!enCoffre && enPage(p, j, PagesBoutique.nom(cle), valeursBoutique(p))) return;
        enCoffre(p, () -> MenuBoutique.ouvrir(p, reglages.rayons(), ou, boutique.stocks(p), iles.centimes(p), reglages.boutique(), packNexo.charge(p), getLogger()));
    }

    /** Un echange demande par un clic. Sur une page, le compte rendu s'y ecrit ; ailleurs, il va dans le chat. @param quoi article ou rayon, puis « : » et un nombre */
    private void echanger(Player p, String sens, String quoi) {
        String cle = quoi.substring(0, quoi.lastIndexOf(':'));
        int n = Integer.parseInt(quoi.substring(cle.length() + 1));
        ReglagesBoutique.Endroit ou = reglages.rayons().aller(cle);
        // un prix a pu changer, ou disparaitre, pendant que le joueur regardait
        if (ou == null || sens.equals("acheter") == (ou.rayon() == null || ou.rayon().vente()) || sens.equals("acheter") && ou.article() == null) return;
        Boutique.Resultat r = sens.equals("acheter") ? boutique.acheter(p, ou.article(), n) : boutique.vendre(p, ou, n, sens.equals("lot"));
        if (surBoutique(p)) {
            echanges.put(p.getUniqueId(), new Valeurs.Note(cle, Textes.remplir(reglages.boutique().get(r.fait() && ou.article() != null ? r.cle() + "-ici" : r.cle()), r.valeurs()), r.fait()));
            pages.actualiser(p, valeursBoutique(p));
            if (r.fait()) p.playSound(p, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, .4f, 1.2f);
        } else {
            rendreCompte(p, r);
            if (r.fait() && Coffres.ouvert(p)) ouvrirBoutique(p, cle, true);
        }
    }

    private boolean surBoutique(Player p) {
        String page = pages.page(p);
        return page != null && page.startsWith(PagesBoutique.nom(""));
    }

    private String phrase(Boutique.Resultat r) {
        return Textes.remplir(reglages.boutique().get(r.cle()), r.valeurs());
    }

    private void rendreCompte(Player p, Boutique.Resultat r) {
        if (!r.fait()) {
            refuserEchange(p, phrase(r));
            return;
        }
        reglages.textes().dire(p, phrase(r));
        p.playSound(p, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, .4f, 1.2f);
    }

    private void refuserEchange(Player p, String phrase) {
        Joueur j = joueurs.de(p);
        if (j == null || j.redire(phrase, System.currentTimeMillis())) reglages.textes().dire(p, phrase);
    }

    /** /boutique graines : le nom d'un rayon, sans accents, ou sa cle. */
    private void allerAuRayon(Player p, String nom) {
        String cle = Wiki.cle(nom);
        ouvrirBoutique(p, reglages.rayons().rayons().stream().filter(x -> x.cle().equals(cle) || Wiki.cle(x.nom()).equals(cle)).map(ReglagesBoutique.Rayon::cle).findFirst().orElse(""), false);
    }

    // ------------------------------------------------------------------------------------------ commandes rapides
    private void ouvrirAide(Player p) {
        Joueur j = joueurs.de(p);
        if (j != null && !enPage(p, j, MenuAide.PAGE, Map.of())) enCoffre(p, () -> MenuAide.ouvrir(p, reglages.aide(), packNexo.charge(p), getLogger()));
    }

    /** Un clic sur une commande qui repond ou qui s'ecrit dans le chat : le menu laisse la place. */
    private void commander(Player p, ReglagesAide.Commande c) {
        fermer(p);
        enCoffre(p, () -> {
            if (c.action().equals(ReglagesAide.LANCER)) p.performCommand(c.commande().substring(1));
            else reglages.textes().envoyer(p, "aide-taper", "commande", c.commande(), "suite", c.suite());
        });
    }

    /** /valeurs metaux : une famille de blocs, ou toutes. */
    private void ouvrirValeurs(Player p, String famille) {
        String cle = VALEUR + Wiki.cle(famille);
        ouvrirWiki(p, wiki.aller(cle) == null ? "valeurs" : cle, false);
    }

    /** Verse la recompense du tutoriel, une seule fois. Vaut aussi pour ceux qui l'ont fini avant qu'elle existe. */
    private void recompenser(Player p, Joueur j) {
        if (reglages.recompense() == 0 || !j.aEtape("tutoriel") || j.aEtape("recompense-tutoriel") || !iles.donner(p, reglages.recompense())) return;
        j.etape("recompense-tutoriel");
        joueurs.ecrireTout();
        reglages.textes().envoyer(p, "recompense-tutoriel", "montant", Textes.argent(reglages.recompense()));
    }

    // ------------------------------------------------------------------------------------------ histoire
    @Override
    public boolean pages(Player p) {
        Joueur j = joueurs.de(p);
        return j != null && !j.enCoffre() && pages.peut(p);
    }

    @Override
    public boolean dialogueEnPage(Player p, String page) {
        Joueur j = joueurs.de(p);
        return j != null && enPage(p, j, page, Map.of());
    }

    @Override
    public String page(Player p) {
        return pages.page(p);
    }

    @Override
    public boolean pack(Player p) {
        return packNexo.charge(p);
    }

    private void ouvrirJournal(Player p) {
        Joueur j = joueurs.de(p);
        if (j == null) return;
        if (!histoire.ouverte(j)) {
            refuser(p, "histoire-fermee");
            return;
        }
        Progression.Ici ici = histoire.ici(j);
        ReglagesHistoire r = reglages.histoire();
        if (enPage(p, j, PagesHistoire.journal(ici.chapitre(), ici.etape()), Valeurs.journal(r, j, ici.chapitre(), ici.etape(), histoire.reuni(p, ici.etape())))) return;
        enCoffre(p, () -> MenuJournal.ouvrir(p, r, j, ici.chapitre(), ici.etape(), histoire.reuni(p, ici.etape()), packNexo.charge(p), getLogger()));
    }

    /** L'etape en cours, pour le tableau a droite. */
    private Map<String, String> etape(Player p) {
        Joueur j = joueurs.de(p);
        if (j == null || !histoire.ouverte(j)) return Map.of();
        Progression.Ici ici = histoire.ici(j);
        return ici.etape() == null ? Ecran.etape(reglages.histoire().mot("a-suivre"), 0, 0) : Ecran.etape(ici.etape().but(), Progression.fait(j, ici.chapitre(), ici.etape()), Progression.but(ici.etape()));
    }

    /** /histoire aller, pour un responsable. */
    private boolean deplacer(CommandSender s, String[] a) {
        Player p = a.length == 4 ? Bukkit.getPlayerExact(a[1]) : null;
        if (a.length != 4) return false;
        s.sendMessage(Component.text(p == null ? a[1] + " n'est pas en ligne." : histoire.deplacer(p, a[2], a[3]) ? p.getName() + " en est maintenant au chapitre " + a[2] + ", etape " + a[3] + ". Ce qui a deja ete recu n'est pas redonne."
                : "Chapitre ou etape inconnus."));
        return true;
    }

    @Override
    public void choisirIle(Player p) {
        Joueur j = joueurs.de(p);
        if (j == null) return;
        if (!aAccepte(j)) {
            refuser(p, "regles-d-abord");
            ouvrir(p, reglages.regles());
        } else if (iles.aUneIle(p)) {
            refuser(p, "ile-deja");
        } else {
            enCoffre(p, () -> CreationIle.ouvrir(p, reglages.iles(), packNexo.charge(p), getLogger()));
        }
    }

    @Override
    public void creee(Player p, IleDepart d) {
        paliers.creee(p);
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
        if (action.startsWith("ameliorer:")) {
            ameliorer(p, Integer.parseInt(action.substring("ameliorer:".length())));
            return;
        }
        if (action.startsWith("tutoriel:")) {
            ouvrirEtape(p, j, Integer.parseInt(action.substring("tutoriel:".length())));
            return;
        }
        if (action.startsWith("passer:")) {
            passerPalier(p, Integer.parseInt(action.substring("passer:".length())));
            return;
        }
        for (String sens : List.of(ReglagesAide.TAPER, ReglagesAide.LANCER)) {
            if (!action.startsWith(sens + ":")) continue;
            ReglagesAide.Commande c = reglages.aide().commande(action.substring(sens.length() + 1));
            if (c != null && c.action().equals(sens)) commander(p, c);
            return;
        }
        if (action.startsWith("wiki:") || action.startsWith("wiki-coffre:")) {
            ouvrirWiki(p, action.substring(action.indexOf(':') + 1), action.startsWith("wiki-coffre:"));
            return;
        }
        if (action.startsWith("boutique:") || action.startsWith("boutique-coffre:")) {
            ouvrirBoutique(p, action.substring(action.indexOf(':') + 1), action.startsWith("boutique-coffre:"));
            return;
        }
        for (String sens : List.of("vendre", "lot", "acheter")) {
            if (!action.startsWith(sens + ":")) continue;
            echanger(p, sens, action.substring(sens.length() + 1));
            return;
        }
        switch (action) {
            case "boutique" -> ouvrirBoutique(p, "", false);
            case "menus" -> ouvrir(p, reglages.accueil());
            case "aide" -> ouvrirAide(p);
            case "ameliorations" -> ouvrirGenerateur(p);
            case "journal" -> ouvrirJournal(p);
            case "hub" -> histoire.aller(p, "");
            case "histoire:suite" -> histoire.suite(p);
            case "palier" -> ouvrirPalier(p);
            case "classement" -> ouvrirClassement(p);
            case "wiki" -> ouvrirWiki(p, "", false);
            case "tutoriel" -> ouvrir(p, reglages.tutoriel());
            case "regles" -> ouvrir(p, reglages.regles());
            case "accepter" -> {
                boolean premiere = j.regles() == 0;
                // au reveil, Lysa parle aussitot : le chat s'ecrirait par-dessus
                if (!aAccepte(j) && !histoire.auReveil(j)) reglages.textes().envoyer(p, "regles-acceptees");
                j.regles(reglages.versionRegles());
                j.etape("regles");
                if (histoire.auReveil(j)) {     // le chapitre 1 lui apprendra le reste ; le tutoriel l'attend dans /menus
                    fermer(p);
                    histoire.commencer(p);
                } else if (premiere) {
                    ouvrir(p, reglages.tutoriel());
                } else {
                    fermer(p);
                }
            }
            case "depart" -> {
                j.etape("tutoriel");
                recompenser(p, j);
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

    @Override
    public void fermer(Player p) {
        pages.fermer(p);
        if (p.getOpenInventory().getTopInventory().getHolder(false) != null) p.closeInventory();
    }

    /** Le message ne sort que si l'affichage change : redemander les pages les ouvre, sans rien redire. */
    private void affichage(Player p, Joueur j, boolean enCoffre) {
        boolean change = j.enCoffre() != enCoffre;
        j.enCoffre(enCoffre);
        j.pageVue(!enCoffre);
        Repli r = enCoffre ? Repli.CHOIX : pages.repli(p);
        if (r != null) j.dire(r.message);       // dit ici, pas une seconde fois a l'ouverture
        if (!enCoffre && r != null) reglages.textes().envoyer(p, r.message);
        else if (change) reglages.textes().envoyer(p, enCoffre ? "affichage-coffre" : "affichage-page");
        ouvrir(p, reglages.accueil());
    }

    /** Un clic sur une de nos pages prouve que le joueur la voit. */
    @Override
    public void clic(Player p, String faire) {
        Joueur j = joueurs.de(p);
        if (j == null) return;
        j.pageVue(true);
        // un lien vers une autre page de la boutique : ce qu'elle montre est refait, et le dernier compte rendu s'efface
        if (faire.isEmpty() && surBoutique(p)) {
            echanges.remove(p.getUniqueId());
            pages.actualiser(p, valeursBoutique(p));
        }
        if (!faire.isEmpty()) Bukkit.getScheduler().runTask(this, () -> faire(p, faire));
    }

    @Override
    public void retour(Player p, String faire) {
        faire(p, faire);
    }

    /** Parti sans un seul clic : un shader cachait peut-etre la page, et le serveur ne peut pas le savoir. */
    @Override
    public void quittee(Player p) {
        Joueur j = joueurs.de(p);
        if (j != null && !j.pageVue()) reglages.textes().envoyer(p, "page-illisible");
    }

    @Override
    public void fermee(Player p) {
        histoire.fermee(p);
    }

    @Override
    public void espace(Player p) {
        histoire.espace(p);
    }

    @EventHandler
    public void depart(PlayerQuitEvent e) {
        echanges.remove(e.getPlayer().getUniqueId());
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
        if (c.getName().equals("histoire") && a.length > 0 && a[0].equals("aller") && s.hasPermission("glyphara.admin")) return deplacer(s, a);
        if (!(s instanceof Player p)) {
            reglages.textes().envoyer(s, "reserve-joueur");
            return true;
        }
        Joueur j = joueurs.de(p);
        if (j == null) return true;
        switch (c.getName()) {
            case "tutoriel" -> ouvrir(p, reglages.tutoriel());
            case "regles" -> ouvrir(p, reglages.regles());
            case "journal" -> ouvrirJournal(p);
            case "hub" -> histoire.aller(p, String.join(" ", a));
            case "histoire" -> {
                if (a.length > 1 || a.length == 1 && !a[0].equals("reprendre")) return false;
                if (histoire.ouverte(j)) histoire.reprendre(p);
                else refuser(p, "histoire-fermee");
            }
            case "palier" -> ouvrirPalier(p);
            case "ile" -> {
                if (a.length == 0 && !iles.aUneIle(p)) choisirIle(p);
                else p.performCommand(("is " + String.join(" ", a)).trim());
            }
            case "generateur" -> ouvrirGenerateur(p);
            case "valeurs" -> ouvrirValeurs(p, String.join(" ", a));
            case "aide" -> ouvrirAide(p);
            case "classement" -> ouvrirClassement(p);
            case "boutique" -> allerAuRayon(p, String.join(" ", a));
            case "vendre" -> {
                if (a.length > 1 || a.length == 1 && !a[0].equalsIgnoreCase("tout")) return false;
                rendreCompte(p, a.length == 0 ? boutique.vendreMain(p) : boutique.vendre(p, reglages.rayons().aller(""), 0, false));
            }
            case "wiki" -> {
                if (a.length == 0) ouvrirWiki(p, "", false);
                else chercherWiki(p, String.join(" ", a));
            }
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
                    List<String> p = new java.util.ArrayList<>(controlerPrix());
                    p.forEach(x -> getLogger().severe(x));
                    suivreBlocs();
                    preparerWiki();
                    histoire.preparer();
                    ecran.appliquer();
                    prochainClassement = 0;     // les murs aussi
                    p.addAll(problemes());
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
                for (Chapitre x : reglages.histoire().chapitres()) {
                    t.append("\nChapitre ").append(x.numero()).append(", etapes finies : ").append(String.join(", ", x.etapes().stream().map(e -> e.id() + " " + m.etapes().getOrDefault(Progression.marque(x, e), 0)).toList()));
                }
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
        if (c.getName().equals("ile")) return Bukkit.getCommandMap().tabComplete(s, "is " + String.join(" ", a));
        boolean admin = s.hasPermission("glyphara.admin");
        if (c.getName().equals("histoire") && a.length > 1) {
            if (!admin || !a[0].equals("aller")) return List.of();
            Chapitre x = a.length == 4 ? reglages.histoire().chapitres().stream().filter(y -> String.valueOf(y.numero()).equals(a[2])).findFirst().orElse(null) : null;
            return a.length == 2 ? null : (a.length == 3 ? reglages.histoire().chapitres().stream().map(y -> String.valueOf(y.numero())) : x == null ? java.util.stream.Stream.<String>of() : x.etapes().stream().map(Chapitre.Etape::id))
                    .filter(y -> y.startsWith(a[a.length - 1])).toList();
        }
        Joueur j = s instanceof Player p ? joueurs.de(p) : null;
        List<String> l = a.length != 1 ? List.of() : switch (c.getName()) {
            case "hub" -> histoire.ouverts().stream().map(Hub::cle).toList();
            case "histoire" -> admin ? List.of("reprendre", "aller") : List.of("reprendre");
            case "menus" -> List.of("page", "coffre");
            case "boutique" -> reglages.rayons().rayons().stream().map(ReglagesBoutique.Rayon::cle).toList();
            case "vendre" -> List.of("tout");
            case "valeurs" -> wiki.cles(f -> true).stream().filter(x -> x.startsWith(VALEUR)).map(x -> x.substring(VALEUR.length())).toList();
            case "wiki" -> java.util.stream.Stream.concat(java.util.stream.Stream.of("coffre"), wiki.cles(f -> j == null || connue(j, f)).stream()).toList();
            case "glyphara" -> List.of("recharger", "stats", "compteurs");
            default -> List.of();
        };
        if (a.length == 2 && c.getName().equals("glyphara")) return null;       // noms des joueurs
        return l.stream().filter(x -> x.startsWith(List.of("wiki", "valeurs").contains(c.getName()) ? Wiki.cle(a[0]) : a[0])).toList();
    }
}
