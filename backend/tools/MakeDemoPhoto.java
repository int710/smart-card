import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
/** Synthetic avatar fixture; contains no real person's photo. */
class MakeDemoPhoto {
    public static void main(String[] args) throws Exception {
        BufferedImage image=new BufferedImage(128,128,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=image.createGraphics();g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(227,239,248));g.fillRect(0,0,128,128);g.setColor(new Color(70,112,147));g.fillOval(37,17,54,54);g.fillRoundRect(18,76,92,70,44,44);g.dispose();
        File target=new File(args[0]);ImageIO.write(image,"JPEG",target);System.out.println("Synthetic JPEG fixture: "+target.length()+" bytes");
    }
}
