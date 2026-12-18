import ai.resourcepack.ui.html.HtmlRenderer;
import ai.resourcepack.ui.html.Page;
import ai.resourcepack.ui.html.css.Selector;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/** Dessine une page avec le moteur de MC GUI, sans serveur. Arguments : page.html sortie.png largeur hauteur fond.png|- [id a cocher] ... */
public class RendrePage {
    public static void main(String[] a) throws Exception {
        for (int i = 0; i + 5 < a.length; i += 6) {
            Page page = Page.load(Path.of(a[i]), new Page.Loader(false, null));
            if (!page.problems.isEmpty()) { System.out.println("[ECART] " + a[i] + " : " + page.problems); System.exit(1); }
            var doc = page.document.clone();
            if (!a[i + 5].equals("-")) {
                var choix = doc.getElementById(a[i + 5]);
                for (var autre : doc.select("input[type=radio]")) autre.removeAttr("checked");
                choix.attr("checked", "");
            }
            int l = Integer.parseInt(a[i + 2]), h = Integer.parseInt(a[i + 3]);
            long t = System.nanoTime();
            var f = HtmlRenderer.render(page, doc, l * 2, h * 2, 2, 0, Selector.State.NONE);
            long ms = (System.nanoTime() - t) / 1_000_000;
            BufferedImage im = new BufferedImage(l * 2, h * 2, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = im.createGraphics();
            if (!a[i + 4].equals("-")) g.drawImage(ImageIO.read(new File(a[i + 4])), 0, 0, l * 2, h * 2, null);
            else { g.setColor(new Color(0xE9E4D6)); g.fillRect(0, 0, l * 2, h * 2); }
            g.drawImage(f.image(), 0, 0, null);
            ImageIO.write(im, "png", new File(a[i + 1]));
            boolean bon = f.pageHeight() <= h;
            System.out.println((bon ? "[OK] " : "[ECART] ") + Path.of(a[i + 1]).getFileName() + " : hauteur " + f.pageHeight() + " / " + h + ", " + ms + " ms");
        }
    }
}
