package fr.glyphara.noyau;

import java.util.Map;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

/** Messages du chat et couleurs de la charte (memes valeurs que design/interface/charte.py). */
public final class Textes {
    public static final TextColor JADE = TextColor.color(0x5FE3B0), CRAIE = TextColor.color(0xF3EEDF), CALCAIRE = TextColor.color(0xC6BEA9),
            ARDOISE = TextColor.color(0x6A6353),
            LAITON = TextColor.color(0xE0A94A), ROUILLE = TextColor.color(0xD9705C), ENCRE = TextColor.color(0x2B2822);
    private static final MiniMessage MM = MiniMessage.builder().editTags(t -> t.resolvers(TagResolver.resolver("jade", Tag.styling(JADE)),
            TagResolver.resolver("craie", Tag.styling(CRAIE)), TagResolver.resolver("calcaire", Tag.styling(CALCAIRE)),
            TagResolver.resolver("ardoise", Tag.styling(ARDOISE)), TagResolver.resolver("laiton", Tag.styling(LAITON)),
            TagResolver.resolver("rouille", Tag.styling(ROUILLE)))).build();

    private final Map<String, String> messages;

    public Textes(Map<String, String> messages) {
        this.messages = Map.copyOf(messages);
    }

    /** Un texte des reglages, balises comprises. Jamais un texte ecrit par un joueur. */
    public static Component dessiner(String texte) {
        return MM.deserialize(texte);
    }

    public Component lire(String cle) {
        return MM.deserialize(messages.getOrDefault("prefixe", "") + messages.getOrDefault(cle, cle));
    }

    public void envoyer(Audience a, String cle) {
        a.sendMessage(lire(cle));
    }

    /** @param valeurs nom, valeur, nom, valeur... pour les {nom} du message. Une valeur ne peut pas y glisser de balise. */
    public void envoyer(Audience a, String cle, Object... valeurs) {
        Object[] v = valeurs.clone();
        for (int i = 1; i < v.length; i += 2) v[i] = MM.escapeTags(String.valueOf(v[i]));
        a.sendMessage(MM.deserialize(remplir(messages.getOrDefault("prefixe", "") + messages.getOrDefault(cle, cle), v)));
    }

    /** Une phrase deja prete, `commande` en laiton. Elle ne peut pas contenir de balise. */
    public void dire(Audience a, String phrase) {
        String[] m = MM.escapeTags(phrase).split("`", -1);
        StringBuilder s = new StringBuilder(messages.getOrDefault("prefixe", ""));
        for (int i = 0; i < m.length; i++) s.append(i % 2 == 0 ? m[i] : "<laiton>" + m[i] + "</laiton>");
        a.sendMessage(MM.deserialize(s.toString()));
    }

    /** remplir("Niveau {n}", "n", 3) */
    public static String remplir(String modele, Object... valeurs) {
        for (int i = 0; i + 1 < valeurs.length; i += 2) modele = modele.replace("{" + valeurs[i] + "}", String.valueOf(valeurs[i + 1]));
        return modele;
    }

    /** 20000 donne 20 000 */
    public static String nombre(long n) {
        return String.format(java.util.Locale.ROOT, "%,d", n).replace(',', ' ');
    }

    /** 20000 donne $20 000 */
    public static String argent(long n) {
        return "$" + nombre(n);
    }

    /** 2050 centimes donnent $20,50, et 2000 donnent $20 */
    public static String prix(long centimes) {
        return argent(centimes / 100) + (centimes % 100 == 0 ? "" : String.format(java.util.Locale.ROOT, ",%02d", centimes % 100));
    }

    /** Texte d'objet : sans l'italique que le jeu ajoute aux noms. */
    public static Component objet(String texte, TextColor couleur) {
        return Component.text(texte, couleur).decoration(TextDecoration.ITALIC, false);
    }
}
