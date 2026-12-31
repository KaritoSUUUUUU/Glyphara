package fr.glyphara.donnees;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Un joueur connecte. Utilise seulement depuis le fil principal du serveur. */
public final class Joueur {
    public final UUID uuid;
    public final String nom;
    public final long session;
    public final boolean nouveau;
    private boolean enCoffre, pageVue;
    private int regles;
    final Set<String> etapes = new HashSet<>();
    final Map<String, Long> totaux = new HashMap<>();
    /** Pas encore ecrit en base. */
    private Map<String, Long> gains = new HashMap<>();
    private Set<String> etapesNeuves = new HashSet<>(), etapesOubliees = new HashSet<>();
    private final Set<String> dits = new HashSet<>();
    /** Delai, en millisecondes, avant de redire le meme refus. */
    static final long SILENCE = 5_000;
    private final Map<String, Long> refus = new HashMap<>();

    Joueur(UUID uuid, String nom, long session, boolean nouveau, boolean enCoffre, boolean pageVue, int regles) {
        this.uuid = uuid;
        this.nom = nom;
        this.session = session;
        this.nouveau = nouveau;
        this.enCoffre = enCoffre;
        this.pageVue = pageVue;
        this.regles = regles;
    }

    public boolean enCoffre() {
        return enCoffre;
    }

    public void enCoffre(boolean v) {
        enCoffre = v;
    }

    public boolean pageVue() {
        return pageVue;
    }

    public void pageVue(boolean v) {
        pageVue = v;
    }

    /** Derniere version des regles acceptee, 0 si aucune. */
    public int regles() {
        return regles;
    }

    public void regles(int version) {
        regles = version;
    }

    public void compter(String type, String cle, long n) {
        totaux.merge(type + "/" + cle, n, Long::sum);
        gains.merge(type + "/" + cle, n, Long::sum);
    }

    public long total(String type, String cle) {
        return totaux.getOrDefault(type + "/" + cle, 0L);
    }

    public Map<String, Long> totaux() {
        return Map.copyOf(totaux);
    }

    public boolean aEtape(String nom) {
        return etapes.contains(nom);
    }

    /** @return true la premiere fois */
    public boolean etape(String nom) {
        return etapes.add(nom) && etapesNeuves.add(nom);
    }

    /** Efface une etape. Seul un responsable le demande, pour faire refaire un passage de l'histoire. */
    public void oublier(String nom) {
        if (!etapes.remove(nom)) return;
        etapesNeuves.remove(nom);
        etapesOubliees.add(nom);
    }

    /** Retient un message jusqu'a la deconnexion. @return true la premiere fois */
    public boolean dire(String message) {
        return dits.add(message);
    }

    /** Un refus repete a chaque clic remplit le chat. @return false si le meme a ete dit il y a moins de quelques secondes */
    public boolean redire(String message, long maintenant) {
        refus.values().removeIf(t -> maintenant - t >= SILENCE);
        return refus.putIfAbsent(message, maintenant) == null;
    }

    /** Ce qu'il faut ecrire maintenant. Les gains partent avec l'ecriture, qui est retentee telle quelle si elle echoue. */
    public Ecriture prelever(long maintenant) {
        Ecriture e = new Ecriture(uuid, nom, session, maintenant, enCoffre, pageVue, regles, gains, etapesNeuves, etapesOubliees);
        gains = new HashMap<>();
        etapesNeuves = new HashSet<>();
        etapesOubliees = new HashSet<>();
        return e;
    }

    /** @param oubliees a effacer avant d'ecrire les autres : une etape effacee puis refaite entre deux ecritures est dans les deux */
    public record Ecriture(UUID uuid, String nom, long session, long moment, boolean enCoffre, boolean pageVue, int regles, Map<String, Long> gains,
                           Set<String> etapes, Set<String> oubliees) { }
}
