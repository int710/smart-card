import javax.smartcardio.*;
import java.util.*;
import java.security.*;
import java.security.spec.*;
import java.math.BigInteger;
import java.nio.ByteBuffer;
class RsaProbe {
    static CardChannel channel;
    static byte[] read(int ins,int p1,int le)throws Exception {
        ResponseAPDU r=channel.transmit(new CommandAPDU(128,ins,p1,0,le));
        if(r.getSW()!=0x9000)throw new IllegalStateException("INS="+ins+" SW="+Integer.toHexString(r.getSW()));return r.getData();
    }
    public static void main(String[] args)throws Exception {
        CardTerminal reader=TerminalFactory.getDefault().terminals().list().get(0);Card card=reader.connect("*");channel=card.getBasicChannel();
        try {
            channel.transmit(new CommandAPDU(HexFormat.of().parseHex("00A4040008F001020304050600")));
            byte[] modulus=read(12,0,256),exponent=read(12,1,3),id=read(6,0,8),revision=read(7,0,4),request=new byte[37];
            new SecureRandom().nextBytes(request);Arrays.fill(request,0,5,(byte)0);
            long start=System.nanoTime();var response=channel.transmit(new CommandAPDU(128,14,0,0,request,256));
            System.out.println("RSA proof SW="+Integer.toHexString(response.getSW())+" bytes="+response.getData().length+" ms="+(System.nanoTime()-start)/1000000);
            if(response.getSW()!=0x9000){System.out.println("Diagnostic="+HexFormat.of().formatHex(read(15,0,8)));return;}
            var key=KeyFactory.getInstance("RSA").generatePublic(new RSAPublicKeySpec(new BigInteger(1,modulus),new BigInteger(1,exponent)));
            var verifier=Signature.getInstance("SHA256withRSA");verifier.initVerify(key);verifier.update(ByteBuffer.allocate(53).put(new byte[]{0x53,0x4c,0x34,0}).put(id).put(revision).put(request).array());
            System.out.println("SHA256withRSA verification="+verifier.verify(response.getData()));
        }finally{card.disconnect(false);}
    }
}
