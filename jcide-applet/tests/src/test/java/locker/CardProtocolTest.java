package locker;

import com.licel.jcardsim.base.Simulator;
import javacard.framework.AID;
import org.junit.jupiter.api.*;
import javax.smartcardio.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.spec.*;
import java.math.BigInteger;
import java.util.*;
import java.lang.reflect.Field;
import static org.junit.jupiter.api.Assertions.*;

class CardProtocolTest {
    static class Runtime extends com.licel.jcardsim.base.SimulatorRuntime {LockerCardApplet instance(AID id){return (LockerCardApplet)getApplet(id);}}
    Runtime runtime;
    Simulator sim; AID aid; LockerCardApplet applet;
    final byte[] id=HexFormat.of().parseHex("4B53261211000001"), key=HexFormat.of().parseHex("00112233445566778899AABBCCDDEEFF");
    ResponseAPDU send(int ins,int p1,int p2,byte[] data) {
        CommandAPDU cmd=data==null?new CommandAPDU(0x80,ins,p1,p2,256):(ins==14?new CommandAPDU(0x80,ins,p1,p2,data,256):new CommandAPDU(0x80,ins,p1,p2,data));
        return new ResponseAPDU(sim.transmitCommand(cmd.getBytes()));
    }
    byte[] ok(int ins,int p1,int p2,byte[] data) {var r=send(ins,p1,p2,data);assertEquals(0x9000,r.getSW(),String.format("INS %02x P1 %02x",ins,p1));return r.getData();}
    byte[] bytes(String s){return s.getBytes(StandardCharsets.UTF_8);}
    @BeforeEach void setup() throws Exception {
        runtime=new Runtime();sim=new Simulator(runtime);aid=new AID(HexFormat.of().parseHex("F001020304050600"),(short)0,(byte)8);
        sim.installApplet(aid,LockerCardApplet.class,new byte[]{8,(byte)0xF0,1,2,3,4,5,6,0},(short)0,(byte)9);assertTrue(sim.selectApplet(aid));
        applet=runtime.instance(aid);
        assertEquals(4,ok(13,0,0,null)[0]);
        ok(8,0,0,id);ok(8,1,0,bytes("U000000000000001"));ok(8,2,0,bytes("Nguyen Van A"));ok(8,3,0,bytes("2000-01-01"));ok(8,4,0,bytes("Hue"));ok(8,253,0,key);ok(8,254,0,bytes("123456"));ok(8,255,0,null);
        ok(1,0,0,bytes("1234561234"));verify("1234");
    }
    void verify(String pin){ok(2,0,0,bytes(pin));}
    void photo(byte[] image) throws Exception {
        ok(18,255,0,ByteBuffer.allocate(2).putShort((short)image.length).array());
        for(int offset=0;offset<image.length;offset+=128)ok(18,offset>>8,offset&255,Arrays.copyOfRange(image,offset,Math.min(offset+128,image.length)));
        ok(18,255,1,MessageDigest.getInstance("SHA-256").digest(image));
    }
    byte[] readPhoto(){var out=new java.io.ByteArrayOutputStream();for(int o=0;o<4096;o+=128){byte[] b=ok(19,o>>8,o&255,null);out.writeBytes(b);if(b.length<128)break;}return out.toByteArray();}
    Object field(Object object,String name) throws Exception {Field f=object.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(object);}
    @Test void hmacMatchesRfc4231AndPinEnvelopeMatchesJcePbkdf2() throws Exception {
        Object vault=field(applet,"vault");CardHmac hmac=(CardHmac)field(vault,"prf");
        byte[] key=new byte[20],out=new byte[32];Arrays.fill(key,(byte)0x0b);hmac.setKey(key,(short)0,(short)20);
        hmac.sign(bytes("Hi There"),(short)0,(short)8,out,(short)0);
        assertEquals("b0344c61d8db38535ca8afceaf0bf12b881dc200c9833da726e9376c2e32cff7",HexFormat.of().formatHex(out));
        byte[] salt=(byte[])field(vault,"salt");
        byte[] kek=javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(new javax.crypto.spec.PBEKeySpec("1234".toCharArray(),salt,2048,128)).getEncoded();
        var cipher=javax.crypto.Cipher.getInstance("AES/CBC/NoPadding");cipher.init(javax.crypto.Cipher.DECRYPT_MODE,new javax.crypto.spec.SecretKeySpec(kek,"AES"),new javax.crypto.spec.IvParameterSpec(new byte[16]));
        byte[] dek=cipher.doFinal((byte[])field(vault,"pinWrap"));
        var digest=MessageDigest.getInstance("SHA-256");digest.update(dek);byte[] expected=Arrays.copyOf(digest.digest(new byte[]{0x45}),16),actual=new byte[16];
        ((javacard.security.AESKey)field(vault,"enc")).getKey(actual,(short)0);assertArrayEquals(expected,actual);
    }
    @Test void aesRecordsAreEncryptedAuthenticatedAndUseFreshIv() throws Exception {
        assertEquals("Nguyen Van A",new String(ok(17,2,0,null),StandardCharsets.UTF_8));
        byte[] store=(byte[])field(applet,"profileStore");
        assertFalse(new String(store,StandardCharsets.ISO_8859_1).contains("Nguyen Van A"));
        byte[] before=store.clone();byte[] payload=bytes("Hue");ok(16,4,0,payload);ok(16,4,0,payload);assertFalse(Arrays.equals(before,store));
        int active=((Byte)field(applet,"profileBank"))*320;store[active+20]^=1;
        assertEquals(0x6984,send(17,2,0,null).getSW());
    }
    @Test void photo4096BytesSurvivesPinChangeResetAndReselect() throws Exception {
        byte[] image=new byte[4096];new SecureRandom().nextBytes(image);photo(image);assertArrayEquals(image,readPhoto());
        byte[] stored=(byte[])field(applet,"photo");assertFalse(Arrays.equals(Arrays.copyOf(stored,image.length),image));
        ok(3,0,0,bytes("\u00041234567890"));ok(5,0,0,null);assertEquals(0x6982,send(19,0,0,null).getSW());
        verify("567890");assertArrayEquals(image,readPhoto());
        ok(10,0,0,key);ok(11,1,0,bytes("654321"));ok(1,0,0,bytes("6543219988"));
        sim.reset();assertTrue(sim.selectApplet(aid));verify("9988");assertArrayEquals(image,readPhoto());
        assertEquals("Nguyen Van A",new String(ok(17,2,0,null),StandardCharsets.UTF_8));
    }
    @Test void incompleteAndWrongHashPhotoNeverReplaceActiveImage() throws Exception {
        byte[] old=bytes("old photo content");photo(old);ok(18,255,0,new byte[]{0,(byte)132});ok(18,0,0,new byte[128]);assertEquals(0x6985,send(18,255,1,new byte[32]).getSW());assertArrayEquals(old,readPhoto());
        ok(18,255,0,new byte[]{0,1});ok(18,0,0,new byte[]{42});assertEquals(0x6a80,send(18,255,1,new byte[32]).getSW());assertArrayEquals(old,readPhoto());
        ok(18,255,0,new byte[]{0,1});ok(5,0,0,null);verify("1234");assertEquals(0x6a80,send(18,0,0,new byte[]{42}).getSW());
    }
    @Test void rsaProofMatchesSha256withRsaAndBindsNonceAmountRevision() throws Exception {
        byte[] mod=ok(12,0,0,null),exp=ok(12,1,0,null),revision=ok(7,0,0,null);
        PublicKey pub=KeyFactory.getInstance("RSA").generatePublic(new RSAPublicKeySpec(new BigInteger(1,mod),new BigInteger(1,exp)));
        byte[] request=new byte[37];request[0]=0x20;request[4]=50;new SecureRandom().nextBytes(request);request[0]=0x20;Arrays.fill(request,1,5,(byte)0);request[4]=50;
        byte[] proof=ok(14,0,0,request),message=ByteBuffer.allocate(53).put(new byte[]{0x53,0x4c,0x34,0}).put(id).put(revision).put(request).array();
        Signature verifier=Signature.getInstance("SHA256withRSA");verifier.initVerify(pub);verifier.update(message);assertTrue(verifier.verify(proof));message[52]^=1;verifier.update(message);assertFalse(verifier.verify(proof));
        assertEquals(0x6982,send(32,0,0,new byte[]{0,0,0,51}).getSW());
        ok(14,0,0,request);ok(32,0,0,new byte[]{0,0,0,50});assertArrayEquals(new byte[]{0,0,0,50},ok(34,0,0,null));assertEquals(0x6982,send(32,0,0,new byte[]{0,0,0,50}).getSW());
    }
    @Test void wrongPinBlocksAndSamePinChangeIsRejected() {
        assertEquals(0x6a80,send(3,0,0,bytes("\u000412341234")).getSW());
        for(int i=0;i<3;i++)assertEquals(i==2?0x6983:0x63c2-i,send(2,0,0,bytes("0000")).getSW());
        assertEquals(0x6983,send(2,0,0,bytes("1234")).getSW());
    }
    @Test void manualRsaFallbackAlsoVerifiesWithStandardSha256withRsa() throws Exception {
        Object identity=field(applet,"identity");
        Field nativeField=identity.getClass().getDeclaredField("nativeSignature");nativeField.setAccessible(true);nativeField.set(identity,null);
        Field cipherField=identity.getClass().getDeclaredField("rsa");cipherField.setAccessible(true);cipherField.set(identity,javacardx.crypto.Cipher.getInstance(javacardx.crypto.Cipher.ALG_RSA_NOPAD,false));
        byte[] modulus=ok(12,0,0,null),exponent=ok(12,1,0,null),revision=ok(7,0,0,null),request=new byte[37];new SecureRandom().nextBytes(request);Arrays.fill(request,0,5,(byte)0);
        byte[] proof=ok(14,0,0,request);
        var key=KeyFactory.getInstance("RSA").generatePublic(new RSAPublicKeySpec(new BigInteger(1,modulus),new BigInteger(1,exponent)));
        var verifier=Signature.getInstance("SHA256withRSA");verifier.initVerify(key);verifier.update(ByteBuffer.allocate(53).put(new byte[]{0x53,0x4c,0x34,0}).put(id).put(revision).put(request).array());assertTrue(verifier.verify(proof));
    }
}
