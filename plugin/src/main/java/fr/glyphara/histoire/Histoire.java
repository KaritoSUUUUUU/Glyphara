package fr.glyphara.histoire;

import java.time.Duration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import java.util.function.Supplier;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import fr.glyphara.donnees.Joueur;
import fr.glyphara.donnees.Joueurs;
import fr.glyphara.histoire.Acteurs.Acteur;
import fr.glyphara.histoire.Chapitre.Besoin;
import fr.glyphara.histoire.Chapitre.Don;
import fr.glyphara.histoire.Chapitre.Etape;
import fr.glyphara.histoire.Chapitre.Genre;
import fr.glyphara.histoire.Chapitre.Geste;
import fr.glyphara.histoire.Chapitre.Rencontre;
import fr.glyphara.histoire.Progression.Ici;
import fr.glyphara.iles.Iles;
import fr.glyphara.noyau.Textes;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.title.Title;

/**
 * Joue les chapitres : qui parle, ce que le joueur doit faire, ce qu'il donne et ce qu'il recoit.
 * Chaque pas est verifie ici au moment ou il se fait : une page ou une fenetre restee ouverte, ou un double clic, ne donne rien.
 */
public final class Histoire implements Listener {
    /** Ce dont l'histoire a besoin dans le reste du plugin. */
    public interface Jeu {
        /** Ce joueur peut-il avoir des pages ? */
        boolean pages(Player p);

        /** @return false si la page ne s'est pas ouverte : la fenetre du jeu prend le relais, et le joueur sait pourquoi */
        boolean dialogueEnPage(Player p, String page);

        /** La page ouverte devant ce joueur, null s'il n'y en a pas. */
        String page(Player p);

        void fermer(Player p);

        void choisirIle(Player p);

        /** A-t-il le pack qui porte les peaux ? */
        boolean pack(Player p);
    }

    /** Un dialogue en page. */
    private static final class Dialogue {
        final Scene scene;
        final Acteur acteur;
        /** Ce qui se passe au dernier bouton, null si rien. */
        final Runnable fin;
        /** Sa premiere page est-elle ouverte ? Avant, une page qui se ferme est celle d'un menu. */
        boolean ouvert;
        /** Ce qu'il reste a dire dans le chat une fois la page fermee : le chat s'ecrit par-dessus le bandeau. */
        Runnable apres;

        Dialogue(Scene scene, Acteur acteur, Runnable fin) {
            this.scene = scene;
            this.acteur = acteur;
            this.fin = fin;
        }
    }

    /** Ticks entre deux clics sur un personnage. */
    private static final int PAUSE = 10;
    /** Blocs autour du point de depart ou le joueur est seul : la chambre est la meme pour tous. */
    private static final double CHAMBRE = 6;

    private final Plugin plugin;
    private final Supplier<ReglagesHistoire> reglages;
    private final Supplier<Textes> textes;
    private final Joueurs joueurs;
    private final Iles iles;
    private final Hubs hubs;
    private final Acteurs acteurs;
    private final Jeu jeu;
    /** Ceux qui jouent ensemble, le joueur compris. Lot 6 : /groupe. */
    private final Function<Player, List<Player>> groupe;
    private final NamespacedKey marque;
    private final Map<UUID, Dialogue> dialogues = new HashMap<>();
    private final Map<UUID, Integer> clics = new HashMap<>();
    /** Ticks entre deux retours des personnages disparus, et le tick du dernier. */
    private static final int RELEVE = 200;
    private int releve = -RELEVE;
    /** Ceux qui voyagent, et ce qui suivra quand leur jeu montrera le nouveau monde. */
    private final Map<UUID, Runnable> voyages = new HashMap<>();
    /** Ceux qui ne voient pas les autres joueurs en ce moment. */
    private final Set<UUID> seuls = new HashSet<>();

    public Histoire(Plugin plugin, Supplier<ReglagesHistoire> reglages, Supplier<Textes> textes, Joueurs joueurs, Iles iles, Hubs hubs, Jeu jeu, Function<Player, List<Player>> groupe) {
        this.plugin = plugin;
        this.reglages = reglages;
        this.textes = textes;
        this.joueurs = joueurs;
        this.iles = iles;
        this.hubs = hubs;
        this.acteurs = new Acteurs(plugin);
        this.jeu = jeu;
        this.groupe = groupe;
        this.marque = new NamespacedKey(plugin, "histoire");
    }

    // ------------------------------------------------------------------------------------------ mise en place
    /** Au demarrage et apres /glyphara recharger. */
    public void preparer() {
        acteurs.oublierTous();
        hubs.charger(reglages.get().hubs().values());
        acteurs.placer(reglages.get(), hubs);
    }

    public void retirer() {
        acteurs.retirer();
    }

    /** Les hubs ouverts. */
    public List<Hub> ouverts() {
        return reglages.get().hubs().values().stream().filter(hubs::ouvert).toList();
    }

    public Ici ici(Joueur j) {
        return Progression.de(reglages.get(), j);
    }

    private boolean ouverte(Ici ici) {
        return hubs.ouvert(ici.chapitre().hub());
    }

    /** Sans son hub, le chapitre ne peut pas se jouer : le journal et le tableau n'en parlent pas. */
    public boolean ouverte(Joueur j) {
        return ouverte(ici(j));
    }

    // ------------------------------------------------------------------------------------------ arrivee et deplacements
    /** Un joueur tout neuf se reveille a l'auberge. Les autres ne bougent pas : ils commenceront avec /journal ou /hub. */
    public void arrivee(Player p, Joueur j) {
        if (j.nouveau && ouverte(j)) j.etape(Progression.AUBERGE);
        if (auReveil(j)) hubs.aller(p, ici(j).chapitre().hub(), ici(j).etape().depart());
    }

    /** Dort-il encore a l'auberge, a attendre son premier dialogue ? */
    public boolean auReveil(Joueur j) {
        Ici ici = ici(j);
        return j.aEtape(Progression.AUBERGE) && ouverte(ici) && ici.etape() != null && !ici.etape().depart().isEmpty();
    }

    /** @param nom vide pour le hub le plus avance */
    public void aller(Player p, String nom) {
        Joueur j = joueurs.de(p);
        if (j == null) return;
        Ici ici = ici(j);
        Hub h = nom.isEmpty() || ouverts().isEmpty() ? ici.chapitre().hub() : reglages.get().hubs().get(nom.toLowerCase(java.util.Locale.ROOT));
        if (h == null || !hubs.ouvert(h)) {
            if (j.redire("hub " + nom, System.currentTimeMillis())) textes.get().envoyer(p, h == null ? "hub-inconnu" : "hub-ferme", "nom", h == null ? nom : h.nom(), "hubs", String.join(", ", ouverts().stream().map(Hub::cle).toList()));
            return;
        }
        String depart = ici.etape() != null && ici.chapitre().hub().equals(h) ? ici.etape().depart() : "";
        jeu.fermer(p);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!p.isConnected() || p.isDead()) return;
            boolean voyage = !h.equals(hubs.ici(p));
            Runnable suite = () -> {
                if (!depart.isEmpty()) commencer(p);
            };
            hubs.aller(p, h, depart).thenAccept(fait -> {
                if (!fait) return;
                montrer(p);
                if (!voyage) {
                    Bukkit.getScheduler().runTaskLater(plugin, suite, 5);
                    return;
                }
                voyages.put(p.getUniqueId(), suite);
                // Si rien ne le signale, la suite part quand meme au bout de 10 secondes
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (voyages.remove(p.getUniqueId(), suite)) suite.run();
                }, 200);
            });
        }, 2);
    }

    /**
     * MC GUI garde une image du monde derriere la page : ouverte pendant l'ecran de chargement, elle montrerait encore l'ancien monde.
     * Le jeu ne bouge pas le joueur tant que cet ecran est la, et Hubs le pose un peu au-dessus du sol : sa chute dit que le monde s'affiche.
     */
    @EventHandler
    public void charge(PlayerMoveEvent e) {
        Runnable suite = voyages.remove(e.getPlayer().getUniqueId());
        if (suite != null) Bukkit.getScheduler().runTaskLater(plugin, suite, 10);
    }

    /** Celui qui attend le joueur a son point de depart prend la parole de lui-meme. */
    public void commencer(Player p) {
        commencer(p, 10);
    }

    private void commencer(Player p, int essais) {
        Joueur j = joueurs.de(p);
        if (!p.isConnected() || j == null || dialogues.containsKey(p.getUniqueId())) return;
        Ici ici = ici(j);
        if (ici.etape() == null || ici.etape().depart().isEmpty() || !ici.chapitre().hub().equals(hubs.ici(p))) return;
        Acteur a = acteurs.de(ici.chapitre().hub(), ici.etape().rencontres().getFirst().avec(), ici);
        if (a != null) parler(p, j, a);
        else if (essais > 0) Bukkit.getScheduler().runTaskLater(plugin, () -> commencer(p, essais - 1), 10);
    }

    /** /histoire reprendre : ramene la ou se passe l'etape, et la redit. */
    public void reprendre(Player p) {
        Joueur j = joueurs.de(p);
        if (j == null) return;
        Ici ici = ici(j);
        annoncer(p, ici);
        if (ici.etape() == null || ici.etape().genre() != Genre.FAIRE) {
            aller(p, "");
        } else if (iles.aUneIle(p)) {
            jeu.fermer(p);
            Bukkit.getScheduler().runTaskLater(plugin, () -> iles.aller(p), 2);
        } else {
            jeu.choisirIle(p);
        }
    }

    /** /histoire aller, pour un responsable. @return false si ce chapitre ou cette etape n'existe pas */
    public boolean deplacer(Player p, String chapitre, String etape) {
        Joueur j = joueurs.de(p);
        ReglagesHistoire r = reglages.get();
        Chapitre c = r.chapitres().stream().filter(x -> String.valueOf(x.numero()).equals(chapitre)).findFirst().orElse(null);
        Etape e = c == null ? null : c.etape(etape);
        if (j == null || e == null) return false;
        if (dialogues.containsKey(p.getUniqueId())) jeu.fermer(p);
        Progression.aller(r, j, c, e);
        joueurs.ecrireTout();
        montrer(p);
        annoncer(p, ici(j));
        return true;
    }

    // ------------------------------------------------------------------------------------------ parler
    @EventHandler(priority = EventPriority.LOWEST)
    public void toucher(PlayerInteractEntityEvent e) {
        Acteur a = acteurs.de(e.getRightClicked());
        if (a == null) return;
        e.setCancelled(true);
        if (e.getHand() == EquipmentSlot.HAND) aborder(e.getPlayer(), a);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void toucher(PlayerInteractAtEntityEvent e) {
        if (acteurs.de(e.getRightClicked()) != null) e.setCancelled(true);
    }

    /** Un coup compte comme un bonjour : personne ne se vexe a Brumebourg. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void frapper(PrePlayerAttackEntityEvent e) {
        Acteur a = acteurs.de(e.getAttacked());
        if (a == null) return;
        e.setCancelled(true);
        aborder(e.getPlayer(), a);
    }

    private void aborder(Player p, Acteur a) {
        Joueur j = joueurs.de(p);
        int t = Bukkit.getCurrentTick();
        if (j == null || p.getGameMode() == GameMode.SPECTATOR || dialogues.containsKey(p.getUniqueId()) || t - clics.getOrDefault(p.getUniqueId(), t - PAUSE) < PAUSE) return;
        clics.put(p.getUniqueId(), t);
        parler(p, j, a);
    }

    private void parler(Player p, Joueur j, Acteur a) {
        ReglagesHistoire r = reglages.get();
        Personnage qui = a.qui();
        Ici ici = ici(j);
        j.etape(Progression.vu(qui.cle()));
        if (qui.renard()) {
            p.sendActionBar(Component.text(qui.salut().get(ThreadLocalRandom.current().nextInt(qui.salut().size())), Textes.CRAIE));
            p.playSound(p, Sound.ENTITY_FOX_SLEEP, .6f, 1.2f);
        } else if (!Progression.attendu(j, ici, qui.cle())) {
            dire(p, a, r.salut(qui, ThreadLocalRandom.current().nextInt(qui.salut().size())), null);
        } else if (ici.etape().genre() == Genre.LIVRER) {
            boolean pret = manques(p, ici.etape()).isEmpty();
            dire(p, a, r.livraison(ici.chapitre(), ici.etape(), pret ? "pret" : "demande"), pret ? () -> livrer(p, a, ici.chapitre(), ici.etape()) : null);
        } else {
            Rencontre x = ici.etape().rencontre(qui.cle());
            dire(p, a, r.rencontre(ici.chapitre(), ici.etape(), x, iles.aUneIle(p)), () -> rencontrer(p, ici.chapitre(), ici.etape(), x));
        }
    }

    /** @param fin au dernier bouton ; elle verifie elle-meme que le joueur en est toujours la */
    private void dire(Player p, Acteur a, Scene s, Runnable fin) {
        Dialogue avant = dialogues.put(p.getUniqueId(), new Dialogue(s, a, fin));
        if (!jeu.pages(p) || avant != null && avant.acteur == a) {     // une fenetre s'ouvre n'importe ou ; et s'il enchaine, le joueur est deja en face
            ouvrir(p, s, fin);
            return;
        }
        if (jeu.page(p) != null) jeu.fermer(p);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!enCours(p, s)) return;
            montrer(p);
            Location la = Hubs.devant(a.hub(), a.hub().reperes().get(a.repere()));
            p.setFallDistance(0);
            // MC GUI tourne la vue vers un point cardinal et garde la place du joueur : il faut etre en face, et tout pres
            p.teleportAsync(la).thenAccept(fait -> Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (enCours(p, s)) ouvrir(p, s, fin);
            }, 3));
        }, 2);
    }

    private boolean enCours(Player p, Scene s) {
        Dialogue d = dialogues.get(p.getUniqueId());
        if (d == null || d.scene != s) return false;
        if (p.isConnected() && !p.isDead()) return true;
        dialogues.remove(p.getUniqueId());
        return false;
    }

    private void ouvrir(Player p, Scene s, Runnable fin) {
        dialogues.get(p.getUniqueId()).ouvert = true;
        if (jeu.dialogueEnPage(p, s.page(1))) return;
        dialogues.remove(p.getUniqueId());
        montrer(p);
        fenetre(p, s, 1, fin);
    }

    /** Le meme dialogue dans la fenetre du jeu : elle marche sans pack, avec un shader, et Echap la ferme. */
    private void fenetre(Player p, Scene s, int i, Runnable fin) {
        boolean derniere = i == s.bulles().size();
        ActionButton suite = bouton(p, derniere ? s.bouton() : reglages.get().mot("continuer"), () -> {
            if (!derniere) fenetre(p, s, i + 1, fin);
            else if (fin != null) fin.run();
        });
        // ces deux formes gardent leurs boutons en bas de l'ecran : la souris reste sur « Continuer », quelle que soit la longueur du texte
        DialogType forme = derniere && fin == null ? DialogType.notice(suite) : DialogType.confirmation(suite, bouton(p, reglages.get().mot("plus-tard"), p::closeInventory));
        Component titre = Component.text(s.qui().nom(), Textes.CRAIE).append(Component.text("  " + s.qui().role(), Textes.CALCAIRE));
        p.showDialog(Dialog.create(b -> b.empty().base(DialogBase.builder(titre).canCloseWithEscape(true).pause(false)
                // entre deux bulles, la fenetre attend au lieu de se fermer : sinon la souris revient au centre
                .afterAction(derniere ? DialogBase.DialogAfterAction.CLOSE : DialogBase.DialogAfterAction.WAIT_FOR_RESPONSE)
                .body(List.of(DialogBody.plainMessage(Component.text(s.bulles().get(i - 1)), 310))).build())
                .type(forme)));
    }

    /** closeInventory ferme aussi l'ecran d'attente, que closeDialog laisse ouvert. */
    private ActionButton bouton(Player p, String texte, Runnable faire) {
        return ActionButton.builder(Component.text(texte)).width(150).action(DialogAction.customClick((vue, qui) -> Bukkit.getScheduler().runTask(plugin, () -> {
            // une fenetre gardee ouverte pendant un voyage ne vaut plus rien
            if (!p.isConnected()) return;
            if (hubs.ici(p) != null) faire.run();
            else p.closeInventory();
        }), ClickCallback.Options.builder().uses(1).lifetime(Duration.ofMinutes(10)).build())).build();
    }

    // ------------------------------------------------------------------------------------------ pages
    /** Le dernier bouton d'un dialogue en page. */
    public void suite(Player p) {
        Dialogue d = dialogues.get(p.getUniqueId());
        if (d == null || d.scene.bulle(jeu.page(p)) != d.scene.bulles().size()) return;
        if (d.fin != null) d.fin.run();
        if (dialogues.get(p.getUniqueId()) == d) {      // rien ne s'est enchaine
            jeu.fermer(p);
            finir(p);
        }
    }

    private void finir(Player p) {
        Dialogue d = dialogues.remove(p.getUniqueId());
        if (!p.isConnected()) return;
        montrer(p);
        if (d != null && d.apres != null) d.apres.run();
    }

    /** Le tout premier appui sur Espace, que MC GUI ignore : voir PagesMcgui.touches. */
    public void espace(Player p) {
        Dialogue d = dialogues.get(p.getUniqueId());
        int i = d == null ? 0 : d.scene.bulle(jeu.page(p));
        if (i == 0) return;
        if (i == d.scene.bulles().size()) suite(p);
        else jeu.dialogueEnPage(p, d.scene.page(i + 1));
    }

    /** Une de nos pages vient de se fermer, quelle qu'en soit la raison. Le personnage reprendra au debut de l'etape. */
    public void fermee(Player p) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            Dialogue d = dialogues.get(p.getUniqueId());
            String page = p.isConnected() ? jeu.page(p) : null;
            if (d == null || !d.ouvert || page != null && page.startsWith(Scene.PAGE)) return;
            finir(p);
        });
    }

    // ------------------------------------------------------------------------------------------ avancer
    private void rencontrer(Player p, Chapitre c, Etape e, Rencontre r) {
        Joueur j = joueurs.de(p);
        if (j == null || !ici(j).est(e) || Progression.rencontre(j, c, e, r)) return;
        if (!Progression.saluer(j, c, e, r)) {
            textes.get().envoyer(p, "histoire-salue", "nom", reglages.get().personnages().get(r.avec()).nom(), "fait", Progression.fait(j, c, e), "but", Progression.but(e));
            joueurs.ecrireTout();
            montrer(p);
            return;
        }
        if (!e.dons().isEmpty() && j.etape(Progression.recu(c, e))) e.dons().forEach(d -> donner(p, d));
        avancer(p, j, c, e);
        if (e.ensuite().equals("creer-ile") && !iles.aUneIle(p)) jeu.choisirIle(p);
    }

    /** Un objet d'histoire porte un nom et une marque : la boutique n'en veut pas. */
    private void donner(Player p, Don d) {
        ItemStack i = new ItemStack(d.objet(), d.nombre());
        i.editMeta(m -> {
            m.displayName(Textes.objet(d.nom(), Textes.LAITON));
            m.getPersistentDataContainer().set(marque, PersistentDataType.BYTE, (byte) 1);
        });
        p.getInventory().addItem(i).values().forEach(x -> p.getWorld().dropItem(p.getLocation(), x, o -> o.setOwner(p.getUniqueId())));
        textes.get().envoyer(p, "histoire-don", "nombre", d.nombre(), "nom", d.nom());
        p.playSound(p, Sound.ENTITY_ITEM_PICKUP, .6f, 1f);
    }

    /** Une action comptee sur les iles : voir Compteurs. */
    public void geste(Player p, Geste g, long n) {
        Joueur j = joueurs.de(p);
        if (j == null) return;
        Ici ici = ici(j);
        Etape e = ici.etape();
        if (e == null || e.genre() != Genre.FAIRE || e.geste() != g) return;
        if (Progression.compter(j, ici.chapitre(), e, n)) avancer(p, j, ici.chapitre(), e);
        else p.sendActionBar(Component.text(e.but() + "  " + Progression.fait(j, ici.chapitre(), e) + " / " + e.nombre(), Textes.LAITON));
    }

    /** Une pousse posee sur une ile. Elle n'entre pas dans les compteurs : la poser et la casser en boucle ne coute rien. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void pousse(BlockPlaceEvent e) {
        if (Tag.SAPLINGS.isTagged(e.getBlockPlaced().getType()) && e.getPlayer().getGameMode() == GameMode.SURVIVAL && iles.estMondeIle(e.getBlock().getWorld())) geste(e.getPlayer(), Geste.POUSSE, 1);
    }

    /** L'argent d'abord, les objets seulement s'il est verse, puis la marque : le tout sans rendre la main, et ecrit aussitot. */
    private void livrer(Player p, Acteur a, Chapitre c, Etape e) {
        Joueur j = joueurs.de(p);
        if (j == null) return;
        if (p.getGameMode() != GameMode.SURVIVAL && p.getGameMode() != GameMode.ADVENTURE) {
            textes.get().envoyer(p, "histoire-creatif");
            return;
        }
        List<Joueur> valides = Progression.livrer(reglages.get(), j, groupe.apply(p).stream().map(joueurs::de).filter(java.util.Objects::nonNull).toList(), c, e);
        if (valides.isEmpty() || !manques(p, e).isEmpty()) return;
        boolean payer = e.argent() > 0 && !j.aEtape(Progression.recu(c, e));
        if (payer && !iles.donner(p, e.argent())) {
            textes.get().envoyer(p, "histoire-echec");
            return;
        }
        for (Besoin b : e.livraison().besoins()) prendre(p.getInventory(), b);
        Progression.valider(valides, c, e);
        joueurs.ecrireTout();
        for (Joueur x : valides) {
            Player y = Bukkit.getPlayer(x.uuid);
            if (y != null && y != p) avancer(y, x, c, e);
        }
        dire(p, a, reglages.get().livraison(c, e, "merci"), null);
        Runnable suite = () -> {
            if (payer) textes.get().envoyer(p, "histoire-recompense", "montant", Textes.argent(e.argent()), "nom", a.qui().nom());
            avancer(p, j, c, e);
        };
        Dialogue d = dialogues.get(p.getUniqueId());
        if (d == null) suite.run();     // dans la fenetre du jeu, qui ne cache pas le chat
        else d.apres = suite;
    }

    /** Annonce l'etape suivante a ce joueur. */
    private void avancer(Player p, Joueur j, Chapitre c, Etape finie) {
        joueurs.ecrireTout();
        montrer(p);
        p.playSound(p, Sound.UI_TOAST_IN, .8f, 1.1f);
        if (finie == c.etapes().getFirst()) {
            p.showTitle(Title.title(Component.text(c.titre(), Textes.JADE), Component.text(Textes.remplir(reglages.get().mot("sous-titre"), "numero", c.numero(), "hub", c.hub().nom()), Textes.CRAIE)));
        }
        annoncer(p, ici(j));
    }

    private void annoncer(Player p, Ici ici) {
        if (ici.etape() == null) textes.get().envoyer(p, "histoire-fin", "suite", ici.chapitre().suite());
        else textes.get().envoyer(p, "histoire-objectif", "but", ici.etape().but(), "aide", ici.etape().aide().isEmpty() ? "" : " " + ici.etape().aide());
    }

    // ------------------------------------------------------------------------------------------ ressources
    /** Renomme, enchante, use ou marque : ce n'est plus une simple ressource, et le joueur y tient peut-etre. */
    private static boolean convient(ItemStack i, Besoin b) {
        return i != null && !i.isEmpty() && b.objets().contains(i.getType()) && i.isSimilar(new ItemStack(i.getType()));
    }

    static int stock(PlayerInventory inv, Besoin b) {
        int n = 0;
        for (ItemStack i : inv.getStorageContents()) if (convient(i, b)) n += i.getAmount();
        return n;
    }

    private static Map<Besoin, Integer> manques(Player p, Etape e) {
        return Progression.manques(e.livraison().besoins(), b -> stock(p.getInventory(), b));
    }

    /** Dans le sac d'abord, dans la barre du bas ensuite. */
    private static void prendre(PlayerInventory inv, Besoin b) {
        int reste = b.nombre(), cases = inv.getStorageContents().length;
        for (int k = 0; k < cases && reste > 0; k++) {
            int ou = (k + 9) % cases;
            ItemStack i = inv.getItem(ou);
            if (!convient(i, b)) continue;
            int n = Math.min(reste, i.getAmount());
            reste -= n;
            if (n == i.getAmount()) inv.setItem(ou, null);
            else i.setAmount(i.getAmount() - n);
        }
    }

    /** Ce que le joueur a deja reuni pour l'etape en cours. */
    public Map<Besoin, Integer> reuni(Player p, Etape e) {
        Map<Besoin, Integer> m = new LinkedHashMap<>();
        if (e != null && e.livraison() != null) for (Besoin b : e.livraison().besoins()) m.put(b, stock(p.getInventory(), b));
        return m;
    }

    // ------------------------------------------------------------------------------------------ ce que chacun voit
    /** A appeler chaque seconde. */
    public void rafraichir() {
        int t = Bukkit.getCurrentTick();
        if (t - releve >= RELEVE && acteurs.manquants()) {
            releve = t;
            acteurs.placer(reglages.get(), hubs);
        }
        for (Player p : Bukkit.getOnlinePlayers()) {
            Hub h = hubs.ici(p);
            if (h != null) hubs.rattraper(p, h);
            montrer(p);
        }
    }

    private void montrer(Player p) {
        Joueur j = joueurs.de(p);
        Hub h = hubs.ici(p);
        if (j == null || h == null) {
            acteurs.oublier(p);
            isoler(p, false);
            return;
        }
        Ici ici = ici(j);
        Dialogue d = dialogues.get(p.getUniqueId());
        acteurs.montrer(p, h, j, ici, jeu.pack(p), d == null ? null : d.acteur);
        String depart = ici.etape() == null || !ici.chapitre().hub().equals(h) ? "" : ici.etape().depart();
        isoler(p, d != null || !depart.isEmpty() && p.getLocation().distanceSquared(Hubs.lieu(h, h.reperes().get(depart))) < CHAMBRE * CHAMBRE);
    }

    /** Devant un personnage, et dans la chambre ou tous se reveillent, le joueur ne voit pas les autres : ils seraient tous au meme endroit. */
    private void isoler(Player p, boolean seul) {
        if (seul) {
            seuls.add(p.getUniqueId());
            for (Player x : p.getWorld().getPlayers()) if (x != p) p.hidePlayer(plugin, x);
        } else if (seuls.remove(p.getUniqueId())) {
            for (Player x : Bukkit.getOnlinePlayers()) if (x != p) p.showPlayer(plugin, x);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void monde(PlayerChangedWorldEvent e) {
        montrer(e.getPlayer());
    }

    @EventHandler
    public void depart(PlayerQuitEvent e) {
        UUID u = e.getPlayer().getUniqueId();
        dialogues.remove(u);
        clics.remove(u);
        voyages.remove(u);
        seuls.remove(u);
        acteurs.oublier(e.getPlayer());
    }
}
