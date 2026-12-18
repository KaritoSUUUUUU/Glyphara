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
            LAITON = TextColor.color(0xE0A94A), ROUILLE = TextColor.color(0xD9705C), ENCRE = TextColor.color(0x2B2822);
    private static final MiniMessage MM = MiniMessage.builder().editTags(t -> t.resolvers(TagResolver.resolver("jade", Tag.styling(JADE)),
            TagResolver.resolver("craie", Tag.styling(CRAIE)), TagResolver.resolver("laiton", Tag.styling(LAITON)),
            TagResolver.resolver("rouille", Tag.styling(ROUILLE)))).build();

    private final Map<String, String> messages;

    public Textes(Map<String, String> messages) {
        this.messages = Map.copyOf(messages);
    }

    public Component lire(String cle) {
        return MM.deserialize(messages.getOrDefault("prefixe", "") + messages.getOrDefault(cle, cle));
    }

    public void envoyer(Audience a, String cle) {
        a.sendMessage(lire(cle));
    }

    /** Texte d'objet : sans l'italique que le jeu ajoute aux noms. */
    public static Component objet(String texte, TextColor couleur) {
        return Component.text(texte, couleur).decoration(TextDecoration.ITALIC, false);
    }
}
