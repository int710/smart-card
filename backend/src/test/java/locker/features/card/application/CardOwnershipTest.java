package locker.features.card.application;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import locker.features.card.domain.CardException;
import locker.features.card.persistence.entity.CardAccountEntity;
import locker.features.card.persistence.repository.CardAccountRepository;
import locker.features.kiosk.persistence.repository.RentalRepository;
import locker.features.user.application.UserAccountService;

import org.junit.jupiter.api.Test;

import java.util.Optional;

class CardOwnershipTest {
    @Test
    void cardAccessUsesAuthenticatedProfileInsteadOfArbitraryUsername() {
        var repo = mock(CardAccountRepository.class);
        var card = new CardAccountEntity("1234567890ABCDEF");
        card.setProfileCode("USER_A");
        when(repo.findById(card.getCardId())).thenReturn(Optional.of(card));
        var service =
                new CardLifecycleService(
                        repo,
                        mock(RentalRepository.class),
                        mock(UserAccountService.class),
                        mock(SmartCardService.class),
                        mock(CardIdAllocator.class),
                        new locker.features.card.infrastructure.crypto.CardRegistrySigner(
                                "test-registry-signing-key"));
        assertSame(card, service.requireOwner(card.getCardId(), "USER_A"));
        assertThrows(
                SecurityException.class, () -> service.requireOwner(card.getCardId(), "USER_B"));
    }

    @Test
    void unassignedDatabaseOnlyCardCannotAuthorizeReader() {
        var repo = mock(CardAccountRepository.class);
        var card = new CardAccountEntity("KOS2612110000001");
        card.setLifecycleStatus("ACTIVE");
        when(repo.findById(card.getCardId())).thenReturn(Optional.of(card));
        var service = new CardArchiveService(repo, null, null, null);
        assertThrows(CardException.class, () -> service.requireIssued(card.getCardId()));
        card.setProfileCode("USER_A");
        card.setAssignedUsername("usera");
        assertSame(card, service.requireIssued(card.getCardId()));
        card.setLifecycleStatus("LOCKED");
        assertThrows(CardException.class, () -> service.requireIssued(card.getCardId()));
    }
}
