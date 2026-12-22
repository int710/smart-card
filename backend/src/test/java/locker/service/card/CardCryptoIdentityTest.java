package locker.service.card;

import locker.persistence.entity.CardAccountEntity;
import locker.persistence.repository.CardAccountRepository;
import org.junit.jupiter.api.Test;
import java.util.*;
import java.security.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CardCryptoIdentityTest {
    @Test void enrollmentNeverReplacesPinnedKeyAndCannotTrustFirstKeyAfterIssuance() throws Exception {
        var generator=KeyPairGenerator.getInstance("RSA");generator.initialize(2048);
        String key=Base64.getEncoder().encodeToString(generator.generateKeyPair().getPublic().getEncoded());
        var repo=mock(CardAccountRepository.class);var row=new CardAccountEntity("1234567890ABCDEF");row.setLifecycleStatus("PERSONALIZING");when(repo.findById(row.getCardId())).thenReturn(Optional.of(row));
        var archive=new CardArchiveService(repo,null,null,null);
        archive.registerRsaKey(row.getCardId(),key);assertEquals(key,archive.pinnedRsaKey(row.getCardId()));assertEquals(64,row.getRsaFingerprint().length());
        assertThrows(SmartCardService.CardException.class,()->archive.registerRsaKey(row.getCardId(),"another key"));assertEquals(key,row.getRsaPublicKey());
        row.setRsaPublicKey(null);row.setLifecycleStatus("ACTIVE");assertThrows(SmartCardService.CardException.class,()->archive.registerRsaKey(row.getCardId(),key));assertThrows(SmartCardService.CardException.class,()->archive.pinnedRsaKey(row.getCardId()));
    }
    @Test void validProofCannotBeReplayedForDifferentNonceAmountIdRevisionOrKey() throws Exception {
        var generator=KeyPairGenerator.getInstance("RSA");generator.initialize(2048);var key=generator.generateKeyPair();String encoded=Base64.getEncoder().encodeToString(key.getPublic().getEncoded());
        byte[] id=HexFormat.of().parseHex("4B53261211000001"),request=new byte[37];new SecureRandom().nextBytes(request);request[0]=32;
        var signer=Signature.getInstance("SHA256withRSA");signer.initSign(key.getPrivate());signer.update(CardCrypto.message(id,12,request));byte[] proof=signer.sign();
        CardCrypto.verify(encoded,id,12,request,proof);
        for(int offset:new int[]{0,4,36}) {byte[] changed=request.clone();changed[offset]^=1;assertThrows(SmartCardService.CardException.class,()->CardCrypto.verify(encoded,id,12,changed,proof));}
        assertThrows(SmartCardService.CardException.class,()->CardCrypto.verify(encoded,id,13,request,proof));
        byte[] wrongId=id.clone();wrongId[7]^=1;assertThrows(SmartCardService.CardException.class,()->CardCrypto.verify(encoded,wrongId,12,request,proof));
        String wrongKey=Base64.getEncoder().encodeToString(generator.generateKeyPair().getPublic().getEncoded());assertThrows(SmartCardService.CardException.class,()->CardCrypto.verify(wrongKey,id,12,request,proof));
    }
}
