package locker.features.kiosk.application;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import locker.features.card.persistence.entity.CardAccountEntity;
import locker.features.card.persistence.repository.CardAccountRepository;
import locker.features.kiosk.persistence.entity.LockerEntity;
import locker.features.kiosk.persistence.entity.RentalEntity;
import locker.features.kiosk.persistence.repository.LockerRepository;
import locker.features.kiosk.persistence.repository.RentalRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
class RentalWorkflowServiceTest {
    private static final String CARD_ID = "0102030405060708";

    @Mock private LockerRepository lockers;
    @Mock private RentalRepository rentals;
    @Mock private CardAccountRepository cards;

    private RentalWorkflowService workflow;

    @BeforeEach
    void setUp() {
        workflow = new RentalWorkflowService(lockers, rentals, cards);
        when(lockers.findByIdForUpdate(1)).thenReturn(Optional.of(new LockerEntity(1, "S", 5000)));
        when(rentals.findOpenByLockerId(eq(1), anyCollection())).thenReturn(Optional.empty());
    }

    @Test
    void allowsRentingSecondLocker() {
        when(rentals.countOpenByCardId(eq(CARD_ID), anyCollection())).thenReturn(1L);
        when(cards.findById(CARD_ID)).thenReturn(Optional.of(new CardAccountEntity(CARD_ID)));
        when(rentals.saveAndFlush(any(RentalEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        assertDoesNotThrow(() -> workflow.reserveRent(1, CARD_ID, Instant.now()));

        verify(rentals).saveAndFlush(any(RentalEntity.class));
    }

    @Test
    void rejectsRentingThirdLocker() {
        when(rentals.countOpenByCardId(eq(CARD_ID), anyCollection())).thenReturn(2L);

        assertThrows(
                IllegalStateException.class, () -> workflow.reserveRent(1, CARD_ID, Instant.now()));

        verifyNoInteractions(cards);
        verify(rentals, never()).saveAndFlush(any(RentalEntity.class));
    }
}
