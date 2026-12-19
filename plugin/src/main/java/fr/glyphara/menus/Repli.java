package fr.glyphara.menus;

import java.util.Collection;

import org.bukkit.event.player.PlayerResourcePackStatusEvent.Status;

/** Pourquoi un menu s'ouvre en coffre et pas en page. Chaque raison a son message dans textes/messages.yml. */
public enum Repli {
    /** /menus coffre, memorise d'une connexion a l'autre. */
    CHOIX("coffre-choisi"),
    /** Le jeu du joueur a dit non : packs desactives pour ce serveur. Renvoyer le pack ne sert a rien, il refuse tout seul. */
    PACK_REFUSE("coffre-pack-refuse"),
    PACK_ECHEC("coffre-pack-echec"),
    /** Aucune reponse definitive pour l'instant. */
    PACK_ATTENDU("coffre-pack-attendu"),
    /** Le pack est la, mais cette page ne s'est pas ouverte. */
    PAGE("coffre-page-impossible"),
    /** MC GUI absent ou en panne : le joueur n'y peut rien. */
    SERVEUR("coffre-serveur");

    public final String message;

    Repli(String message) {
        this.message = message;
    }

    /** @param reponses derniere reponse du jeu pour chaque pack propose, quand celui des menus n'est pas charge */
    static Repli selon(Collection<Status> reponses) {
        if (reponses.contains(Status.DECLINED)) return PACK_REFUSE;     // le reglage vaut pour tous les packs du serveur
        return reponses.stream().anyMatch(s -> s == Status.FAILED_DOWNLOAD || s == Status.FAILED_RELOAD || s == Status.INVALID_URL) ? PACK_ECHEC : PACK_ATTENDU;
    }
}
