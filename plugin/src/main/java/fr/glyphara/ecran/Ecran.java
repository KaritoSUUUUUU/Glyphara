package fr.glyphara.ecran;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Score;
import org.bukkit.scoreboard.Scoreboard;

import fr.glyphara.noyau.Textes;
import fr.glyphara.paliers.Paliers.Progres;
import io.papermc.paper.scoreboard.numbers.NumberFormat;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;

/**
 * Le tableau a droite de l'ecran et la barre du haut, en permanence. MC GUI les cache de lui-meme devant une page, puis les remet.
 * Un joueur a qui un autre plugin montre deja un tableau garde le sien ; le notre revient quand l'autre a fini.
 */
public final class Ecran implements Listener {
    private static final int CRANS = 10, LIGNE = 24;

    private final Supplier<ReglagesEcran> reglages;
    private final Function<Player, Progres> progres;
    private final Function<Player, Map<String, String>> histoire;
    private final Map<UUID, Tableau> tableaux = new HashMap<>();
    private final BossBar barre = BossBar.bossBar(Component.empty(), 1, BossBar.Color.WHITE, BossBar.Overlay.PROGRESS);

    /** @param progres niveau de l'ile du joueur, null sans ile. @param histoire son etape en cours, voir etape */
    public Ecran(Supplier<ReglagesEcran> reglages, Function<Player, Progres> progres, Function<Player, Map<String, String>> histoire) {
        this.reglages = reglages;
        this.progres = progres;
        this.histoire = histoire;
    }

    /** Le tableau d'un joueur. Seules les lignes qui changent sont renvoyees. */
    private static final class Tableau {
        final Scoreboard board = Bukkit.getScoreboardManager().getNewScoreboard();
        final Objective objectif = board.registerNewObjective("glyphara", Criteria.DUMMY, Component.empty());
        List<Component> lignes = List.of();

        Tableau() {
            objectif.setDisplaySlot(DisplaySlot.SIDEBAR);
            objectif.numberFormat(NumberFormat.blank());
        }

        void montrer(Component titre, List<Component> l) {
            if (!titre.equals(objectif.displayName())) objectif.displayName(titre);
            for (int i = 0; i < l.size(); i++) {
                if (i < lignes.size() && l.get(i).equals(lignes.get(i))) continue;
                Score s = objectif.getScore("glyphara" + i);
                s.customName(l.get(i));
                s.setScore(100 - i);        // jamais selon le nombre de lignes : celles qui ne changent pas gardent leur score
            }
            for (int i = l.size(); i < lignes.size(); i++) board.resetScores("glyphara" + i);
            lignes = l;
        }
    }

    // ------------------------------------------------------------------------------------------ contenu
    /** Les valeurs de ce joueur maintenant. Une valeur absente fait disparaitre sa ligne. */
    static Map<String, String> valeurs(ReglagesEcran r, Progres ile, long seconde) {
        Map<String, String> v = new HashMap<>(Map.of("adresse", r.adresse(), "site", r.site(),
                "astuce", r.astuces().get((int) (seconde / r.astuceSecondes() % r.astuces().size()))));
        if (ile == null) {
            v.put("sans-ile", r.sansIle());
        } else {
            int pleins = ile.xp() * CRANS / Progres.XP_PAR_NIVEAU;
            v.put("niveau", Textes.nombre(ile.niveau()));
            v.put("xp", ile.xp() + " / " + Progres.XP_PAR_NIVEAU);
            v.put("jauge", "<jade>" + "■".repeat(pleins) + "</jade><ardoise>" + "■".repeat(CRANS - pleins) + "</ardoise>");
        }
        return v;
    }

    /** L'etape en cours, sur deux lignes au plus : une seule, trop longue, elargirait tout le tableau. @param sur 0 s'il n'y a rien a compter */
    public static Map<String, String> etape(String but, int fait, int sur) {
        int coupe = but.length() <= LIGNE ? but.length() : but.lastIndexOf(' ', LIGNE);
        if (coupe < 0) coupe = but.length();
        Map<String, String> v = new HashMap<>(Map.of("chapitre", but.substring(0, coupe)));
        if (coupe < but.length()) v.put("chapitre-suite", but.substring(coupe + 1));
        if (sur > 0) v.put("avance", fait + " / " + sur);
        return v;
    }

    static List<Component> lignes(ReglagesEcran r, Map<String, String> valeurs) {
        List<Component> l = new ArrayList<>();
        for (String ligne : r.lignes()) {
            if (ReglagesEcran.VALEUR.matcher(ligne).results().allMatch(m -> valeurs.containsKey(m.group(1)))) l.add(Textes.dessiner(remplir(ligne, valeurs)));
        }
        return l;
    }

    private static String remplir(String modele, Map<String, String> valeurs) {
        return ReglagesEcran.VALEUR.matcher(modele).replaceAll(m -> java.util.regex.Matcher.quoteReplacement(valeurs.getOrDefault(m.group(1), "")));
    }

    // ------------------------------------------------------------------------------------------ affichage
    /** A appeler chaque seconde. */
    public void rafraichir() {
        ReglagesEcran r = reglages.get();
        long seconde = System.currentTimeMillis() / 1000;
        for (Player p : Bukkit.getOnlinePlayers()) montrer(p, r, seconde);
    }

    private void montrer(Player p, ReglagesEcran r, long seconde) {
        Scoreboard commun = Bukkit.getScoreboardManager().getMainScoreboard();
        Tableau t = tableaux.get(p.getUniqueId());
        boolean lui = t != null && p.getScoreboard() == t.board, libre = lui || p.getScoreboard() == commun;
        if (!r.tableau() || commun.getObjective(DisplaySlot.SIDEBAR) != null || !libre) {
            if (lui) p.setScoreboard(commun);
            return;
        }
        if (t == null) tableaux.put(p.getUniqueId(), t = new Tableau());
        Map<String, String> v = valeurs(r, progres.apply(p), seconde);
        v.putAll(histoire.apply(p));
        t.montrer(Textes.dessiner(r.titre()), lignes(r, v));
        if (!lui) p.setScoreboard(t.board);
    }

    /** Au demarrage et apres /glyphara recharger. */
    public void appliquer() {
        ReglagesEcran r = reglages.get();
        barre.name(Textes.dessiner(remplir(r.texteBarre(), Map.of("site", r.site(), "adresse", r.adresse()))));
        for (Player p : Bukkit.getOnlinePlayers()) montrerBarre(p);
        rafraichir();
    }

    private void montrerBarre(Player p) {
        if (reglages.get().barre()) p.showBossBar(barre);
        else p.hideBossBar(barre);
    }

    /** A l'arret : un tableau qui ne se met plus a jour ne doit pas rester a l'ecran. */
    public void retirer() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            Tableau t = tableaux.get(p.getUniqueId());
            if (t != null && p.getScoreboard() == t.board) p.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
            p.hideBossBar(barre);
        }
    }

    @EventHandler
    public void arrivee(PlayerJoinEvent e) {
        montrerBarre(e.getPlayer());
        montrer(e.getPlayer(), reglages.get(), System.currentTimeMillis() / 1000);
    }

    @EventHandler
    public void depart(PlayerQuitEvent e) {
        tableaux.remove(e.getPlayer().getUniqueId());
    }
}
