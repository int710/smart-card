package locker.service.card;
import org.junit.jupiter.api.Test;
import locker.persistence.entity.CardAccountEntity;
import locker.persistence.repository.CardAccountRepository;
import locker.persistence.repository.RentalRepository;
import locker.service.user.UserAccountService;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class CardOwnershipTest {
    @Test void cardAccessUsesAuthenticatedProfileInsteadOfArbitraryUsername() {
        var repo=mock(CardAccountRepository.class);
        var card=new CardAccountEntity("1234567890ABCDEF");card.setProfileCode("USER_A");
        when(repo.findById(card.getCardId())).thenReturn(Optional.of(card));
        var service=new VirtualCardLifecycleService(repo,mock(RentalRepository.class),mock(UserAccountService.class),mock(SmartCardService.class),mock(CardIdAllocator.class));
        assertSame(card,service.requireOwner(card.getCardId(),"USER_A"));
        assertThrows(SecurityException.class,()->service.requireOwner(card.getCardId(),"USER_B"));
    }
    @Test void unassignedDatabaseOnlyCardCannotAuthorizeReader() {
        var repo=mock(CardAccountRepository.class); var card=new CardAccountEntity("KOS2612110000001");
        card.setLifecycleStatus("ACTIVE"); when(repo.findById(card.getCardId())).thenReturn(Optional.of(card));
        var service=new CardArchiveService(repo,null,null,null);
        assertThrows(SmartCardService.CardException.class,()->service.requireIssued(card.getCardId()));
        card.setProfileCode("USER_A");card.setAssignedUsername("usera");
        assertSame(card,service.requireIssued(card.getCardId()));
        card.setLifecycleStatus("LOCKED");
        assertThrows(SmartCardService.CardException.class,()->service.requireIssued(card.getCardId()));
    }
}
