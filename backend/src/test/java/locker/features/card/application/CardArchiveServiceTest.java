package locker.features.card.application;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import locker.features.card.persistence.entity.CardAccountEntity;
import locker.features.card.persistence.repository.CardAccountRepository;
import locker.features.card.persistence.repository.CardOperationRepository;
import locker.features.card.persistence.repository.CardSnapshotRepository;
import locker.features.kiosk.persistence.repository.RentalRepository;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;

class CardArchiveServiceTest {
    @Test
    void lightweightProfileReadPreservesPhotoWhileExplicitEmptyPhotoClearsIt() {
        var cards = mock(CardAccountRepository.class);
        var snapshots = mock(CardSnapshotRepository.class);
        var archive =
                new CardArchiveService(
                        cards,
                        snapshots,
                        mock(CardOperationRepository.class),
                        mock(RentalRepository.class));
        var card = new CardAccountEntity("KIOSK202612280000001");
        when(cards.findById(card.getCardId())).thenReturn(Optional.of(card));
        var full =
                Map.<String, Object>of(
                        "maND",
                        "U123",
                        "hoten",
                        "Owner",
                        "ngaysinh",
                        "2000-01-01",
                        "quequan",
                        "Hue",
                        "anh",
                        "stored-photo");
        archive.syncProfile(card.getCardId(), full, 1L);
        clearInvocations(snapshots);
        archive.syncProfile(
                card.getCardId(),
                Map.of(
                        "maND",
                        "U123",
                        "hoten",
                        "Owner",
                        "ngaysinh",
                        "2000-01-01",
                        "quequan",
                        "Hue"),
                1L);
        assertEquals("stored-photo", card.getPhotoBase64());
        verifyNoInteractions(snapshots);
        var emptyPhoto = new java.util.HashMap<>(full);
        emptyPhoto.put("anh", "");
        archive.syncProfile(card.getCardId(), emptyPhoto, 2L);
        assertEquals("", card.getPhotoBase64());
        verify(snapshots).save(argThat(snapshot -> "".equals(snapshot.getPhotoBase64())));
    }
}
