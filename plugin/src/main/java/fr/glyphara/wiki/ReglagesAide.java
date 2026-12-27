package fr.glyphara.wiki;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.bukkit.Material;

import fr.glyphara.noyau.Lecteur;

/** textes/aide.yml : les commandes des joueurs, pour /aide et pour le wiki. */
public record ReglagesAide(String titre, String sousTitre, String fermer, List<Groupe> groupes) {
    /** Actions propres a cette liste ; les autres sont celles de menus.yml. */
    public static final String TAPER = "taper", LANCER = "lancer", RIEN = "rien", VALEURS = "valeurs";
    /** Une ligne par groupe dans le coffre : son icone, une case vide, puis ses commandes. */
    public static final int GROUPES = 4, COMMANDES = 7;
    private static final int COURT = 18;

    public record Groupe(String cle, String nom, String texte, String glyphe, Material icone, List<Commande> commandes) {
        /** Celles de /aide : elle-meme n'y est pas. */
        public List<Commande> cliquables() {
            return commandes.stream().filter(c -> !c.action().equals(RIEN)).toList();
        }
    }

    /** @param suite ce qu'il reste a faire dans le chat, pour l'action « taper » */
    public record Commande(String commande, String court, String texte, Material icone, String action, String suite) {
        /** Ce que recoit Glyphara.faire. */
        public String faire() {
            return switch (action) {
                case TAPER, LANCER -> action + ":" + commande;
                case VALEURS -> "wiki:valeurs";
                default -> action;
            };
        }
    }

    /** @param actions celles de menus.yml */
    public static ReglagesAide lire(Lecteur l, Set<String> actions) {
        List<Groupe> groupes = new ArrayList<>();
        Set<String> vues = new HashSet<>();
        for (Lecteur g : l.elements("groupes")) {
            List<Commande> commandes = new ArrayList<>();
            for (Lecteur x : g.elements("commandes")) {
                Commande c = new Commande(x.texte("commande"), x.texte("court"), x.texte("texte"), x.matiere("icone"), x.texte("action"), x.texte("suite", ""));
                if (!c.commande.matches("/[a-z]+( [a-z]+)*")) x.erreur("commande", "« /mot » attendu : " + c.commande);
                if (!vues.add(c.commande)) x.erreur("commande", "deux fois dans la liste : " + c.commande);
                if (c.court.length() > COURT) x.erreur("court", c.court.length() + " caracteres, " + COURT + " au plus");
                if (!actions.contains(c.action) && !Set.of(TAPER, LANCER, RIEN, VALEURS, "menus").contains(c.action)) x.erreur("action", "inconnue : " + c.action);
                if (c.action.equals(TAPER) == c.suite.isBlank()) x.erreur("suite", "obligatoire avec l'action « taper », et seulement avec elle");
                commandes.add(c);
            }
            Groupe lu = new Groupe(g.texte("cle"), g.texte("nom"), g.texte("texte"), g.glyphe("glyphe"), g.matiere("icone"), List.copyOf(commandes));
            if (lu.cliquables().size() > COMMANDES) g.erreur("commandes", lu.cliquables().size() + " commandes dans /aide, " + COMMANDES + " au plus");
            groupes.add(lu);
        }
        if (groupes.size() > GROUPES) l.erreur("groupes", groupes.size() + " groupes, " + GROUPES + " au plus");
        return new ReglagesAide(l.texte("titre"), l.texte("sous-titre"), l.texte("fermer"), List.copyOf(groupes));
    }

    /** null si la liste ne contient pas cette commande : un clic ne peut lancer que ce qui est ecrit dans aide.yml. */
    public Commande commande(String nom) {
        return groupes.stream().flatMap(g -> g.commandes().stream()).filter(c -> c.commande().equals(nom)).findFirst().orElse(null);
    }
}
