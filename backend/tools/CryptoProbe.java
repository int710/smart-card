import javax.smartcardio.*;
import java.util.HexFormat;
public class CryptoProbe {
  public static void main(String[] args) throws Exception {
    for(CardTerminal terminal:TerminalFactory.getDefault().terminals().list()) {
      System.out.println("Reader: "+terminal.getName()+"; present="+terminal.isCardPresent());
      if(!terminal.isCardPresent()) continue;
      Card card;
      try { card=terminal.connect("*"); } catch(CardException e) { System.out.println("Cannot connect this reader: "+e.getMessage()); continue; }
      try {
        CardChannel channel=card.getBasicChannel();
        ResponseAPDU selected=channel.transmit(new CommandAPDU(HexFormat.of().parseHex("00A4040008F001020304050600")));
        System.out.println("SELECT SW="+Integer.toHexString(selected.getSW()));
        if(selected.getSW()!=0x9000) continue;
        for(int ins:new int[]{15,13}) {
          ResponseAPDU response=channel.transmit(new CommandAPDU(0x80,ins,0,0,ins==6?8:ins==7?4:ins==15?8:ins==4?4:2));
          System.out.println("INS="+Integer.toHexString(ins)+" SW="+Integer.toHexString(response.getSW())+" data="+HexFormat.of().withUpperCase().formatHex(response.getData()));
        }
      } finally {card.disconnect(false);}
    }
  }
}
