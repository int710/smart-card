package locker.features.kiosk.application;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import locker.features.card.application.CardContext;
import locker.features.card.application.SmartCardService;
import locker.features.card.domain.CardException;
import locker.features.kiosk.persistence.entity.KioskSettingEntity;
import locker.features.kiosk.persistence.entity.LockerEntity;
import locker.features.kiosk.persistence.entity.RentalEntity;
import locker.features.kiosk.persistence.repository.KioskSettingRepository;
import locker.features.kiosk.persistence.repository.LockerRepository;
import locker.features.kiosk.persistence.repository.RentalRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;

class KioskServiceTest {
    SmartCardService card;
    RentalWorkflowService workflow;
    KioskService kiosk;
    CardContext ctx;

    @BeforeEach
    void setup() {
        card = mock(SmartCardService.class);
        workflow = mock(RentalWorkflowService.class);
        var lockers = mock(LockerRepository.class);
        var settings = mock(KioskSettingRepository.class);
        var setting = mock(KioskSettingEntity.class);
        when(settings.findById((short) 1)).thenReturn(Optional.of(setting));
        when(lockers.findById(1)).thenReturn(Optional.of(new LockerEntity(1, "S", 5000)));
        when(card.ensureCard(any())).thenReturn("CARD-A");
        when(card.balance(any())).thenReturn(Map.of("balance", 100000L));
        kiosk = new KioskService(card, lockers, mock(RentalRepository.class), settings, workflow);
        ctx = new CardContext();
    }

    void rental(long elapsedSeconds, String cardId) {
        var rental =
                new RentalEntity(
                        1,
                        cardId,
                        Instant.now().minusSeconds(elapsedSeconds),
                        5000,
                        5000,
                        RentalEntity.Status.ACTIVE);
        when(workflow.activeRental(1)).thenReturn(Optional.of(rental));
    }

    @Test
    void freeRetrievalAlwaysVerifiesPinAndKeepsSuccessfulSession() {
        rental(600, "CARD-A");
        var result = kiosk.retrieve(ctx, 1, "1234");
        assertEquals(0L, result.get("charged"));
        verify(card).verifyPin(ctx, "1234");
        verify(card, never()).payForRentalEnd(any(), any(), any());
        verify(workflow).completeRetrievalWithoutCharge(null);
        verify(card, never()).logout(any());
    }

    @Test
    void freeRetrievalRejectsMissingOrWrongPinBeforeOpeningOrCompletingRental() {
        rental(600, "CARD-A");
        doThrow(new CardException("Sai PIN", 400, "63C2", 2)).when(card).verifyPin(ctx, null);
        doThrow(new CardException("Sai PIN", 400, "63C1", 1)).when(card).verifyPin(ctx, "0000");
        assertThrows(CardException.class, () -> kiosk.retrieve(ctx, 1, null));
        assertThrows(CardException.class, () -> kiosk.retrieve(ctx, 1, "0000"));
        verify(workflow, never()).completeRetrievalWithoutCharge(any());
        verify(workflow, never())
                .beginRetrieval(any(), any(), any(), anyLong(), anyLong(), anyLong());
        verify(card, never()).payForRentalEnd(any(), any(), any());
        rental(600, "CARD-B");
        assertThrows(CardException.class, () -> kiosk.retrieve(ctx, 1, "1234"));
        verify(card, never()).verifyPin(ctx, "1234");
    }

    @Test
    void paidRetrievalAndRentalEachVerifyPinAndKeepSuccessfulSession() {
        rental(7200, "CARD-A");
        when(card.payForRentalEnd(any(), any(), any())).thenReturn(Map.of("balance", 95000L));
        var result = kiosk.retrieve(ctx, 1, "1234");
        assertEquals(5000L, result.get("charged"));
        verify(card).verifyPin(ctx, "1234");
        clearInvocations(card);
        when(card.payForRentalStart(any(), any(), any())).thenReturn(Map.of("balance", 90000L));
        kiosk.rent(ctx, 1, "5678");
        verify(card).verifyPin(ctx, "5678");
        verify(card, never()).logout(any());
    }
}
