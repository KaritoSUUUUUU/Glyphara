package fr.glyphara.paliers;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.bukkit.entity.Player;

import fr.glyphara.donnees.Donnees;
import fr.glyphara.donnees.FicheIle;
import fr.glyphara.iles.Iles;
import fr.glyphara.paliers.ReglagesPaliers.Manque;
import fr.glyphara.paliers.ReglagesPaliers.Palier;

/** Niveau, palier et classement des iles. Utilise seulement depuis le fil principal. */
public final class Paliers {
    /** Une ligne de classement. valeur : le niveau, ou les niveaux gagnes depuis lundi. */
    public record Rang(UUID ile, String chef, int palier, int valeur) { }

    public record Classement(List<Rang> niveaux, List<Rang> semaine) {
        /** Place d'une ile, a partir de 1 ; 0 si elle n'y est pas. */
        public static int place(List<Rang> l, UUID ile) {
            for (int i = 0; i < l.size(); i++) if (l.get(i).ile().equals(ile)) return i + 1;
            return 0;
        }
    }

    /** L'ile d'un joueur, au moment ou il la regarde. suivant : null au dernier palier. */
    public record Vue(UUID ile, Palier palier, Palier suivant, int niveau, int generateur, int membres, long argent, List<Manque> manques) {
        public boolean pret() {
            return suivant != null && manques.isEmpty();
        }
    }

    /**
     * Le niveau d'une ile et le chemin vers le suivant, pour le tableau a droite de l'ecran.
     *
     * @param xp de 0 a XP_PAR_NIVEAU - 1, quel que soit points-par-niveau
     */
    public record Progres(long niveau, int xp) {
        public static final int XP_PAR_NIVEAU = 100;

        static Progres de(long points, int parNiveau) {
            return new Progres(points / parNiveau, (int) (points % parNiveau * XP_PAR_NIVEAU / parNiveau));
        }
    }

    public enum Passage { FAIT, PAS_PRET, SANS_DROIT, SANS_ILE }

    private final Supplier<ReglagesPaliers> reglages;
    private final Supplier<ReglagesValeurs> valeurs;
    private final Iles iles;
    private final Donnees donnees;
    private final ZoneId zone;
    private final Logger log;
    private final Map<UUID, FicheIle> fiches;
    private Classement classement = new Classement(List.of(), List.of());
    private long rafraichi;
    /** Iles en cours de recomptage : une a la fois, chaque recomptage charge des chunks. */
    private UUID enCompte;

    public Paliers(Supplier<ReglagesPaliers> reglages, Supplier<ReglagesValeurs> valeurs, Iles iles, Donnees donnees, ZoneId zone, Logger log) {
        this.reglages = reglages;
        this.valeurs = valeurs;
        this.iles = iles;
        this.donnees = donnees;
        this.zone = zone;
        this.log = log;
        this.fiches = donnees.iles().join();        // au demarrage, quelques lignes : mieux vaut attendre que repondre faux
    }

    /** Le lundi de cette semaine de jeu, qui change a 4 h du matin comme les quetes. */
    public static long semaine(long moment, ZoneId zone) {
        return Instant.ofEpochMilli(moment).atZone(zone).minusHours(4).toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toEpochDay();
    }

    private FicheIle fiche(Iles.Etat e) {
        FicheIle f = fiches.get(e.id());
        if (f != null) return f;
        // une ile deja la avant les paliers a peut-etre ete comptee avec l'ancienne liste : compte = 0 la fera recompter
        f = new FicheIle(e.id(), 1, semaine(System.currentTimeMillis(), zone), 0, 0, 0);
        garder(f);
        iles.agrandir(e.id(), reglages.get().palier(1).rayon(), reglages.get().palier(1).membres());
        return f;
    }

    private void garder(FicheIle f) {
        fiches.put(f.ile(), f);
        donnees.ecrireIles(List.of(f)).whenComplete((v, err) -> {
            if (err != null) log.log(Level.SEVERE, "Ile " + f.ile() + " pas ecrite : palier " + f.palier(), err);
        });
    }

    /** Une ile vient d'etre creee : ses blocs sont ceux de depart, rien a recompter. */
    public void creee(Player p) {
        Iles.Etat e = iles.etat(p);
        if (e != null) garder(fiche(e).recomptee(valeurs.get().empreinte(), 0));
    }

    public void supprimee(UUID ile) {
        fiches.remove(ile);
        donnees.oublierIle(ile);
    }

    /** Palier de l'ile, 1 si elle n'est pas encore connue. */
    public int palier(UUID ile) {
        FicheIle f = fiches.get(ile);
        return f == null ? 1 : f.palier();
    }

    /** null sans ile */
    public Vue vue(Player p) {
        Iles.Etat e = iles.etat(p);
        if (e == null) return null;
        FicheIle f = fiche(e);
        Palier suivant = reglages.get().palier(f.palier() + 1);
        int niveau = valeurs.get().niveau(e.blocs()), generateur = iles.niveauGenerateur(p);
        long argent = iles.argent(p);
        return new Vue(e.id(), reglages.get().palier(f.palier()), suivant, niveau, generateur, e.membres(), argent,
                suivant == null ? List.of() : ReglagesPaliers.manques(suivant, niveau, generateur, argent));
    }

    /** null sans ile. Appele chaque seconde : ne lit que les blocs, sans rien ecrire. */
    public Progres progres(Player p) {
        Iles.Etat e = iles.etat(p);
        return e == null ? null : Progres.de(valeurs.get().points(e.blocs()), valeurs.get().parNiveau());
    }

    /** Achete le palier suivant. Les conditions sont relues ici : ce que le joueur voyait a pu changer. */
    public Passage passer(Player p) {
        Vue v = vue(p);
        if (v == null) return Passage.SANS_ILE;
        if (!iles.peutAmeliorer(p)) return Passage.SANS_DROIT;
        if (!v.pret() || !iles.prendre(p, v.suivant().prix())) return Passage.PAS_PRET;
        garder(fiches.get(v.ile()).palier(v.suivant().numero()));
        iles.agrandir(v.ile(), v.suivant().rayon(), v.suivant().membres());
        return Passage.FAIT;
    }

    // ------------------------------------------------------------------------------------------ classement
    public Classement classement() {
        return classement;
    }

    /** Pour un joueur qui ouvre le classement : il y cherche le palier qu'il vient de passer. */
    public void aJour(long moment) {
        if (moment - rafraichi >= 10_000) rafraichir(moment);
    }

    /** Relit toutes les iles, ouvre la nouvelle semaine s'il le faut, et recompte une ile en retard. */
    public void rafraichir(long moment) {
        rafraichi = moment;
        long s = semaine(moment, zone);
        List<Rang> niveaux = new ArrayList<>(), gagnes = new ArrayList<>();
        List<FicheIle> aEcrire = new ArrayList<>();
        UUID enRetard = null;
        for (Iles.Etat e : iles.toutes()) {
            FicheIle f = fiche(e);
            int n = valeurs.get().niveau(e.blocs());
            FicheIle vue = f.niveau(s, n);
            if (!vue.equals(f)) {
                f = vue;
                fiches.put(f.ile(), f);
                aEcrire.add(f);
            }
            if (f.compte() != valeurs.get().empreinte()) enRetard = f.ile();
            if (n > 0) niveaux.add(new Rang(e.id(), e.chef(), f.palier(), n));
            if (f.gagnes(n) > 0) gagnes.add(new Rang(e.id(), e.chef(), f.palier(), f.gagnes(n)));
        }
        Comparator<Rang> ordre = Comparator.comparingInt(Rang::valeur).reversed().thenComparing(Rang::chef);
        niveaux.sort(ordre);
        gagnes.sort(ordre);
        classement = new Classement(List.copyOf(niveaux), List.copyOf(gagnes));
        if (!aEcrire.isEmpty()) donnees.ecrireIles(aEcrire);
        if (enRetard != null) recompter(enRetard);
    }

    private void recompter(UUID ile) {
        if (enCompte != null) return;
        enCompte = ile;
        int empreinte = valeurs.get().empreinte();
        iles.recompter(ile, () -> {
            enCompte = null;
            FicheIle f = fiches.get(ile);
            if (f == null) return;
            int n = iles.toutes().stream().filter(e -> e.id().equals(ile)).mapToInt(e -> valeurs.get().niveau(e.blocs())).findFirst().orElse(0);
            garder(f.recomptee(empreinte, n));
            rafraichir(System.currentTimeMillis());     // la suivante, s'il en reste
        });
    }
}
